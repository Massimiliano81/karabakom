# SPDX-License-Identifier: Apache-2.0
"""Exercise the same read sequence as Studio with a short-lived interactive grant."""
from http.client import HTTPSConnection
import json
import ssl
from urllib.parse import urlsplit


def verify(origin, ca, token, pins, *, active):
    target = urlsplit(origin)
    if target.scheme != "https" or target.hostname != "127.0.0.1":
        raise ValueError("Expected disposable loopback server")
    context = ssl.create_default_context(cafile=str(ca))

    def read(path, body=None, revision=None):
        headers = {"Authorization": "Bearer " + token}
        if revision:
            headers["If-Match"] = revision
        if body is not None:
            headers["Content-Type"] = "application/json"
        elif path.endswith("/summary-light"):
            headers["Provider-Visibility"] = "CURRENT"
        client = HTTPSConnection(target.hostname, target.port, context=context, timeout=12)
        try:
            client.request("GET" if body is None else "POST", "/api/v1/" + path,
                           None if body is None else json.dumps(body), headers)
            response = client.getresponse()
            if response.status != 200:
                raise AssertionError((path, response.status, response.getheader("X-Request-Id")))
            tag = response.getheader("ETag")
            if revision and tag != revision:
                raise AssertionError("Mismatched revision on " + path)
            return json.load(response), tag
        finally:
            client.close()

    session, _ = read("auth/session")
    if session["state"] != "ACTIVE" or not {"registry:read", "discovery:read"}.issubset(session["effectivePermissions"]):
        raise AssertionError("Missing Studio permissions")
    root = "registry/providers/"
    page = {"visibility": "CURRENT", "pageSize": 16}
    inventory, revision = read(root + "search-light", page)
    expected = pins["providers"]
    if not revision or sorted(row["providerId"] for row in inventory["items"]) != sorted(expected):
        raise AssertionError("Unexpected provider list")
    for provider, rows in expected.items():
        path = root + provider + "/"
        summary, _ = read(path + "summary-light", revision=revision)
        publications, _ = read(path + "publications-light/search", {"pageSize": 16}, revision)
        capabilities, _ = read(path + "capabilities-light/search", dict(page, language="en"), revision)
        if (any(result["providerId"] != provider for result in (summary, publications, capabilities))
                or summary["publicationState"] != "CURRENT" or not summary["publicationSelector"]
                or not publications["items"] or capabilities.get("nextCursor")
                or sorted(c["capabilityIri"] for c in capabilities["items"]) != sorted(r["capability"] for r in rows)):
            raise AssertionError("Wrong provider detail for " + provider)
        for row in capabilities["items"]:
            pin = row["offeringRevisionIri"]
            detail, _ = read(path + "capabilities-light/describe",
                             dict(visibility="CURRENT", language="en", offeringRevisionIri=pin), revision)
            for key in ("capabilityIri", "offeringIri", "offeringRevisionIri", "assetRevisionIri"):
                if key in row and detail.get(key) != row[key]:
                    raise AssertionError((provider, "Wrong capability detail", key))
        print("SHOWCASE_DETAIL", provider, len(rows), flush=True)

    choices, _ = read("discovery/choices", {})
    if not active:
        if choices["inputs"] or choices["outputs"]:
            raise AssertionError("Offline services exposed to an active-only consumer")
        print("SHOWCASE_OFFLINE details=4 choices=0 PASS", flush=True)
        return
    print("SHOWCASE_CHOICES", len(choices["inputs"]), len(choices["outputs"]), flush=True)
    meaning = "urn:fixture:work:EquipmentName"
    identifier = "urn:fixture:work:EquipmentIdentifier"
    if identifier not in choices["inputs"] or meaning not in choices["outputs"]:
        raise AssertionError("Missing equipment choice")
    print("SHOWCASE_EXAMPLE", choices["inputs"][identifier], choices["outputs"][meaning], flush=True)

    def equipment(item):
        return (item["provider"] == "industrial-asset-service"
                and item["capability"] == "urn:fixture:work:GetEquipmentDetails"
                and item["availability"] == "ACTIVE")

    request = dict(composition=choices["composition"], outputs=[{"meaning": meaning}],
                   maxResults=choices["maxResults"])
    incomplete, _ = read("discovery/search", request)
    if not any(equipment(row) and any(c["code"] == "INPUT_MISSING"
                                     for c in row["contractAssessment"]["conditions"])
               for row in incomplete["rejected"]):
        raise AssertionError("Expected the required equipment identifier")
    result, _ = read("discovery/search", dict(request, inputs=[{"meaning": identifier}]))
    if (result["snapshot"] != choices["snapshot"] or result["composition"] != pins["composition"]
            or not any(equipment(row) for row in result["compatible"] + result["conditional"])):
        raise AssertionError("Discovery Lab did not find equipment details")
    print("SHOWCASE_STUDIO providers=4 capabilities=8 discovery=PASS", flush=True)
