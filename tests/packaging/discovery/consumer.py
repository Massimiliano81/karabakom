# SPDX-License-Identifier: Apache-2.0
"""Independent GET/query/JSON demonstration client. Configuration names only the
discovery installation, role-specific TLS roots, credentials and semantic request.
The provider certificate authenticates the synthetic invocation realm. Requests use
one connection per call, a literal loopback origin and no redirect handler.
"""
import hashlib
import http.client
import json
import os
import re
import ssl
import sys
import time
from pathlib import Path
from urllib.parse import quote, urlencode, urlsplit

SEM = "urn:demo:sem:"
INTERFACE = "https://karabakom.org/karabakom/ontology/interface/"


def trusted_destination(origin):
    target = urlsplit(origin)
    if (target.scheme != "https" or target.hostname != "127.0.0.1" or target.port is None
            or target.username is not None or target.password is not None or target.query or target.fragment or target.path not in ("", "/")):
        raise ValueError("Untrusted destination")
    return target


def exchange(origin, path, trust, token=None, body=None):
    target = trusted_destination(origin)
    context = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
    context.load_verify_locations(cafile=trust)
    with_connection = http.client.HTTPSConnection(target.hostname, target.port, context=context, timeout=10)
    try:
        headers = {"Authorization": "Bearer " + token} if token else {}
        if body is not None:
            headers["Content-Type"] = "application/json"
        with_connection.request("POST" if body is not None else "GET", path, body=body, headers=headers)
        response = with_connection.getresponse()
        data = response.read(65537)
        if len(data) > 65536:
            raise ValueError("Response exceeds client budget")
        return response.status, data
    finally:
        with_connection.close()


def invoke(row, request):
    binding = row["technical"]
    if (row["outcome"] != "ESTABLISHED" or row["availability"] != "ACTIVE" or binding["method"] != "GET"
            or binding["protocol"] != INTERFACE + "REST" or binding["outputMediaType"] != "application/json"
            or not re.fullmatch(r"/[A-Za-z0-9_-]+(?:/[A-Za-z0-9_-]+)*", binding["routeTemplate"])):
        raise ValueError("Unsupported REST operation")
    access = row["governance"]["providerAccess"]
    if len(access) != 1 or access[0]["scheme"] != SEM+"bearer" or access[0]["permission"] != SEM+"read":
        raise ValueError("Unsupported invocation authorization")
    parameters = {}
    output = None
    for condition in row["contractAssessment"]["conditions"]:
        fields = [f for f in binding["fields"] if f["slot"] == condition["slot"]]
        if len(fields) != 1:
            raise ValueError("Ambiguous technical correspondence")
        field = fields[0]
        selector = field["selector"]
        pointer = field["notation"] == "JSON Pointer" and re.fullmatch(r"/[a-zA-Z0-9_]+", selector)
        if field["grouped"] or not (re.fullmatch(r"[a-zA-Z0-9_]+", selector) or pointer):
            raise ValueError("Unsupported selector")
        if (condition["code"] == "INPUT_ATTRIBUTES_MATCH" and field["location"] == INTERFACE+"QUERY"
                and field["notation"] == "UTF-8 percent-encoded query parameter"):
            parameters[selector] = "SYNTHETIC-001"
        elif (condition["code"] == "INPUT_ATTRIBUTES_MATCH" and field["location"] == INTERFACE+"ARGUMENT"
              and pointer and request["inputs"][condition["requestIndex"]]["datatype"] == "http://www.w3.org/2001/XMLSchema#integer"):
            parameters[selector[1:]] = "1"
        elif (condition["code"] == "OUTPUT_ATTRIBUTES_MATCH" and field["location"] == INTERFACE+"RESULT"
              and (field["notation"] == "field name" or pointer)):
            output = selector[1:] if pointer else selector
        else:
            raise ValueError("Unsupported field encoding")
    if len(parameters) != 1 or output is None:
        raise ValueError("Incomplete contract")
    path = binding["routeTemplate"] + "?" + urlencode(parameters, encoding="utf-8", quote_via=quote)
    # This realm has its own certificate and bearer. The discovery credential is
    # never passed into this function or sent to the discovered service.
    trust = os.environ["INVOCATION_CA"]
    if exchange(binding["endpoint"], path, trust)[0] != 401:
        raise AssertionError("Provider failed to enforce invocation authorization")
    status, data = exchange(binding["endpoint"], path, trust, os.environ["INVOCATION_TOKEN"])
    expected = {"completed":True} if request.get("capability") == "urn:fixture:work:OrchestrateInternalWork" else 120.5
    if status != 200 or json.loads(data)[output] != expected:
        raise AssertionError("Provider did not return the discovered representation")


def main():
    body = Path(sys.argv[2]).read_bytes()
    started = time.perf_counter_ns()
    status, data = exchange(sys.argv[1], "/api/v1/discovery/search", os.environ["DISCOVERY_CA"],
                            os.environ["DISCOVERY_TOKEN"], body)
    elapsed = time.perf_counter_ns() - started
    if status != 200:
        raise RuntimeError(f"Discovery status {status}: {data[:150]!r}")
    response = json.loads(data)
    if response["truncated"] or response["conditional"] or response["rejected"]:
        raise AssertionError(response)
    print(f"GOVERNED_HTTPS compatible={len(response['compatible'])} latencyNs={elapsed}", file=sys.stderr)
    for row in response["compatible"]:
        invoke(row, json.loads(body))
    print(json.dumps({"snapshot": response["snapshot"], "rows": response["compatible"],
                      "requestDigest": hashlib.sha256(body).hexdigest()}))


if __name__ == "__main__":
    main()
