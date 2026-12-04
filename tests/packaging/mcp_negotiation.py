# SPDX-License-Identifier: Apache-2.0
"""Verify HTTP negotiation on two fresh packaged installations with an independent HTTPS client."""
import http.client
import importlib.util
import json
from pathlib import Path
import re
import subprocess
import sys
from urllib.parse import urlsplit


spec = importlib.util.spec_from_file_location("packaging_client", Path(__file__).with_name("verify-mcp.py"))
client = importlib.util.module_from_spec(spec)
spec.loader.exec_module(client)

DEFAULT = "application/json, text/event-stream"
WEIGHTED = "application/json;q=1.0, text/event-stream;q=1.0"
TOOLS = {"semantic_search", "semantic_concepts", "semantic_describe"}


def send(api, label, fields, token, method="tools/list", tool=None, arguments=None, overrides=None):
    """Write field lines individually. Emit only status, media type and entity length."""
    target = urlsplit(api.resource)
    body = json.dumps(client.rpc_body(method, tool, arguments)).encode()
    headers = {"Content-Type": "application/json", "Content-Length": str(len(body)),
               "Mcp-Method": method, "MCP-Protocol-Version": client.VERSION}
    if token:
        headers["Authorization"] = "Bearer " + token
    if tool:
        headers["Mcp-Name"] = tool
    headers.update(overrides or {})
    connection = http.client.HTTPSConnection(target.hostname, target.port, context=api.tls, timeout=10)
    try:
        connection.putrequest("POST", target.path)
        for name, value in headers.items():
            if value is not None:
                connection.putheader(name, value)
        for value in fields:
            connection.putheader("Accept", value)
        connection.endheaders(body)
        response = connection.getresponse()
        data = response.read()
        media = response.headers.get("Content-Type")
        print("NEGOTIATION", label, response.status, media, len(data), flush=True)
        if response.status == 200:
            assert response.headers.get_content_type() == "application/json"
            doc = json.loads(data)
            assert doc["jsonrpc"] == "2.0" and doc["id"] == 1
            return response.status, doc["result"]
        if response.status in (401, 403, 406):
            assert not data, label
        if response.headers.get_content_type() == "application/json" and data:
            doc = json.loads(data)
            assert doc["jsonrpc"] == "2.0"
            return response.status, doc["error"]
        return response.status, None
    finally:
        connection.close()


def consumer(api):
    return api.token("catalog", api.resource, "concepts:read describe:read discovery:read")


def matrix(api):
    token = consumer(api)
    cases = [
        ("implicit", [DEFAULT], 200),
        ("ones", ["application/json;q=1, text/event-stream;q=1"], 200),
        ("one-decimal", [WEIGHTED], 200),
        ("three-decimals", ["application/json;q=1.000, text/event-stream;q=1.000"], 200),
        ("fractional", ["application/json;q=0.8, text/event-stream;q=0.5"], 200),
        ("prefer-stream", ["application/json;q=0.001, text/event-stream;q=1"], 200),
        ("mixed", ["text/event-stream, application/json;q=1"], 200),
        ("exclude-json", ["application/json;q=0, text/event-stream;q=1"], 406),
        ("exclude-both", ["application/json;q=0, text/event-stream;q=0"], 406),
        ("exclude-stream", ["application/json;q=1, text/event-stream;q=0"], 200),
        ("exclude-json-wild", ["*/*, application/*, application/json;q=0"], 406),
        ("exclude-stream-wild", ["*/*, text/event-stream;q=0"], 200),
        ("explicit-over-wild", ["application/*;q=0, */*;q=0, application/json"], 200),
        ("application-over-wild", ["application/*;q=0, */*"], 406),
        ("wildcard", ["*/*"], 200),
        ("case-ows", ["TEXT/EVENT-STREAM,\t APPLICATION/JSON ; Q=1"], 200),
        ("field-lines", ["text/event-stream", "application/json;q=1"], 200),
        ("quoted-list", ['text/html;title="a,b;c", ' + DEFAULT], 200),
        ("quoted-field-lines", ['text/html;title="a', 'b;c", ' + DEFAULT], 200),
        ("unsupported-param", ["application/json;profile=custom"], 406),
        ("different-variant", ["application/json;profile=custom;q=0, application/json"], 200),
        ("utf8", ['application/json;charset="utf-8"'], 200),
        ("exclude-utf8", ["application/json, application/json;q=0;charset=utf-8"], 406),
        ("unterminated-quote", ['application/json, text/html;title="unfinished'], 406),
        ("empty", [""], 406),
        ("absent", [], 200),
        ("unsupported", ["image/png, text/event-stream"], 406),
    ]
    for label, fields, expected in cases:
        status, result = send(api, label, fields, token)
        assert status == expected, label
        if result is not None:
            assert {tool["name"] for tool in result["tools"]} == TOOLS


def operations(api):
    token = consumer(api)
    calls = [
        ("server/discover", None, None),
        ("tools/list", None, None),
        ("tools/call", "semantic_concepts", {"mode": "LABEL", "value": "software system", "language": "en"}),
        ("tools/call", "semantic_search", {"composition": api.composition, "capability": "urn:test:absent"}),
        ("tools/call", "semantic_describe", {"kind": "OFFERING", "iri": "urn:fixture:factory:panel:Offer1"}),
    ]
    for method, tool, args in calls:
        values = []
        for label, fields in (("implicit", [DEFAULT]), ("weighted", [WEIGHTED])):
            status, result = send(api, (tool or method) + "-" + label, fields, token, method, tool, args)
            assert status == 200 and result["resultType"] == "complete"
            if tool:
                value = result["structuredContent"]
                assert not result.get("isError") and json.loads(result["content"][0]["text"]) == value
                if tool == "semantic_search":
                    value.pop("evaluatedAt")
            else:
                value = result
                if method == "server/discover":
                    assert set(result["capabilities"]) == {"tools"}
                if method == "tools/list":
                    assert {item["name"] for item in result["tools"]} == TOOLS
            values.append(value)
        assert values[0] == values[1], tool or method
    assert send(api, "ones", ["application/json;q=1, text/event-stream;q=1"], token)[0] == 200

    for label, value in (("nonnumeric", "q=abc"), ("negative", "q=-1"), ("too-large", "q=1.1"),
                         ("precision", "q=0.1234"), ("duplicate-weight", "q=1;q=0"),
                         ("duplicate-range", "q=1, application/json;q=0")):
        assert send(api, label, ["application/json;" + value], token)[0] == 406
    assert send(api, "malformed-type", ["application/ json"], token)[0] == 406
    assert send(api, "header-limit", ["x" * 20000], token)[0] == 431
    for label, value in (("positive", WEIGHTED), ("invalid", "application/json;q=oops")):
        assert send(api, "unauthenticated-" + label, [value], None)[0] == 401
    limited = api.token("limited", api.resource, "describe:read")
    status, error = send(api, "concealed-tool", [WEIGHTED], limited, "tools/call", "semantic_concepts",
                         {"mode": "LABEL", "value": "asset"})
    assert status == 400 and error["code"] == -32602
    status, error = send(api, "unknown-tool", [WEIGHTED], token, "tools/call", "test_missing_capability")
    assert status == 400 and error["code"] == -32602
    status, result = send(api, "invalid-args", [WEIGHTED], token, "tools/call", "semantic_concepts",
                          {"mode": "LABEL", "value": "term", "language": "bad_tag"})
    assert status == 200 and result["isError"]
    status, error = send(api, "unknown-method", [WEIGHTED], token, "resources/list")
    assert status == 404 and error["code"] == -32601
    assert send(api, "missing-method", [WEIGHTED], token, overrides={"Mcp-Method": None})[0] == 400
    assert send(api, "invalid-version", [WEIGHTED], token,
                overrides={"MCP-Protocol-Version": "2000-01-01"})[0] == 400
    assert send(api, "wrong-type", [WEIGHTED], token, overrides={"Content-Type": "text/plain"})[0] == 415


if __name__ == "__main__":
    if sys.argv[1:] == ["--worker"]:
        client.run("native", verification=matrix)
        client.run("insurance", verification=operations)
    else:
        # Forward the wire ledger only. Setup tools and the synthetic issuer have
        # their own diagnostics, outside the evidence contract of this check.
        worker = subprocess.run([sys.executable, "-I", "-B", __file__, "--worker"],
                                env=client.PROCESS_ENV, capture_output=True, timeout=600)
        for line in worker.stdout.decode(errors="replace").splitlines():
            if re.fullmatch(r"NEGOTIATION [A-Za-z0-9_/-]+ [0-9]{3} [a-zA-Z/;=0-9-]+ [0-9]+", line):
                print(line)
        sys.exit(worker.returncode)
