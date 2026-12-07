# SPDX-License-Identifier: Apache-2.0
"""Run the official MCP Java SDK against the packaged native HTTPS fixture."""
import importlib.util
import json
from pathlib import Path
import re
import subprocess
import time
from jsonschema import Draft202012Validator

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("packaged", HERE.parent / "verify-mcp.py")
packaged = importlib.util.module_from_spec(spec)
spec.loader.exec_module(packaged)


def run_sdk(resource, certificate, token, classpath, work, requests):
    work = Path(work)
    request_file = work / "sdk-requests.json"
    result_file = work / "sdk-results.json"
    request_file.write_text(json.dumps(requests), encoding="utf-8")
    started = time.perf_counter()
    result = subprocess.run(
        [packaged.JAVA, "-cp", classpath, HERE / "McpSdkProbe.java",
         resource, certificate, request_file, result_file],
        input=token, text=True, capture_output=True, timeout=90,
        env=packaged.PROCESS_ENV)
    if result.returncode:
        status = re.search(r"\b(?:401|403)\b", result.stderr)
        raise RuntimeError(status.group() if status else result.stderr[:700].replace(token, "[token]"))
    output = json.loads(result_file.read_text(encoding="utf-8"))
    catalog = {tool["name"]: tool for tool in output["tools"]}
    for request, response in zip(requests, output["results"], strict=True):
        tool = catalog[request["name"]]
        Draft202012Validator.check_schema(tool["inputSchema"])
        Draft202012Validator.check_schema(tool["outputSchema"])
        if not response.get("isError"):
            Draft202012Validator(tool["inputSchema"]).validate(request["arguments"])
            Draft202012Validator(tool["outputSchema"]).validate(response["structuredContent"])
    print("SDK_RUN", round((time.perf_counter() - started) * 1000, 3),
          output["versions"], [tool["name"] for tool in output["tools"]], flush=True)
    return output


def verify(api):
    ns = "urn:fixture:factory:"
    query = {"composition": api.composition, "capability": ns + "temperature", "includeUnavailable": True}
    requests = [
        {"name": "semantic_search", "arguments": query},
        {"name": "semantic_concepts", "arguments": {"mode": "EXACT", "value": "https://karabakom.org/karabakom/ontology/asset/SoftwareSystem"}},
        {"name": "semantic_describe", "arguments": {"kind": "BINDING", "iri": ns + "panel:Binding1"}},
        {"name": "semantic_search", "arguments": {"composition": "0" * 64, "capability": ns + "temperature"}},
    ]
    output = run_sdk(api.resource, api.work / "cert.pem",
                     api.token("catalog", api.resource, "discovery:read concepts:read describe:read"),
                     packaged.CP, api.work, requests)
    assert "2026-07-28" in output["versions"]
    assert {tool["name"] for tool in output["tools"]} == {request["name"] for request in requests}
    for tool in output["tools"]:
        assert tool["inputSchema"] and tool["outputSchema"]
    for result in output["results"][:3]:
        assert not result.get("isError") and isinstance(result.get("structuredContent"), dict), result
    error = output["results"][3]
    assert error.get("isError") and error["content"][0]["text"] == "COMPOSITION_MISMATCH", error
    rows = output["results"][0]["structuredContent"]
    assert len(rows["conditional"]) == 4
    rest_token = api.token("catalog", scope="discovery:read")
    status, _, raw = packaged.request(api.tls, api.rest + "discovery/search", "POST",
                                      {"Authorization": "Bearer " + rest_token, "Content-Type": "application/json"}, json.dumps(query))
    assert status == 200
    rest = json.loads(raw)
    assert {key: value for key, value in rows.items() if key != "evaluatedAt"} == {
        key: value for key, value in rest.items() if key != "evaluatedAt"}
    print("SDK_NATIVE_PARITY", rows["snapshot"], len(rows["conditional"]), flush=True)
    for label, bearer, calls, expected in (
            ("invalid-auth", "invalid", requests[:1], "401"),
            ("insufficient-grant", api.token("limited", api.resource, "discovery:read"),
             requests[2:3], "isn't listed")):
        try:
            run_sdk(api.resource, api.work / "cert.pem", bearer, packaged.CP, api.work, calls)
        except RuntimeError as failure:
            assert expected in str(failure), (label, str(failure)[-500:])
            print("SDK_REJECTED", label, expected, flush=True)
        else:
            raise AssertionError(label + " was accepted")


if __name__ == "__main__":
    packaged.run("native", verification=verify)
