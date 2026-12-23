# SPDX-License-Identifier: Apache-2.0
"""Exercise all AI administration routes on the isolated packaged HTTPS listener."""
from contextlib import closing
import http.client
import json


def qualify_ai(port, context, tokens, secret):
    base = "/api/v1/admin/ai-providers"
    host = {"Host": "admin.example"}
    web = dict(host, Origin="https://admin.example")

    def request(method, path, headers, expected, body=None):
        with closing(http.client.HTTPSConnection("127.0.0.1", port, context=context, timeout=30)) as conn:
            conn.request(method, path, body=body, headers=headers)
            response = conn.getresponse()
            data = response.read()
            assert response.status == expected, (method, path, expected, response.status)
            if path.startswith(base):
                assert "no-store" in response.headers["Cache-Control"]
            return json.loads(data) if data else {}, response.headers

    login = "/api/v1/admin/login"
    result, _ = request("POST", login, {**host, "Content-Type": "text/plain"}, 200, secret)
    desktop = dict(host, Authorization="Bearer " + result["session"])
    _, headers = request("POST", login, {**web, "Content-Type": "text/plain"}, 204, secret)
    cookie = dict(web, Cookie=headers["Set-Cookie"].split(";")[0])
    browser = {**cookie, "X-CSRF-Token": headers["X-CSRF-Token"]}
    usage, original = request("GET", base + "/usage", desktop, 200)
    assert not usage["effective"] and not usage["usage"]["authorized"] and not usage["usage"]["enabled"]
    limits = dict(usage["usage"], enabled=True, queueCapacity=8)
    update = {**browser, "Content-Type": "application/json", "If-Match": original["ETag"]}
    request("PUT", base + "/usage", {k: v for k, v in update.items() if k != "X-CSRF-Token"},
            401, json.dumps(limits))
    for invalid in (dict(limits, queueCapacity=0), dict(limits, strategy="F"),
                    dict(limits, enabled="true"), dict(limits, adaptive=True)):
        request("PUT", base + "/usage", update, 400, json.dumps(invalid))
    request("PUT", base + "/usage", update, 409, json.dumps(dict(limits, authorized=True, scope="semantic-v2")))
    saved_usage, initial = request("PUT", base + "/usage", update, 200, json.dumps(limits))
    assert saved_usage["usage"] == limits and not saved_usage["effective"]
    request("PUT", base + "/usage", update, 412, json.dumps(limits))
    reread, current = request("GET", base + "/usage", desktop, 200)
    assert reread == saved_usage and current["ETag"] == initial["ETag"]
    audit, _ = request("GET", base + "/audit?limit=100", desktop, 200)
    changes = [e for e in audit["items"] if e["operation"] == "usage-update"]
    assert sum(e["outcome"] == "SHARING_OFF" and e["version"] == reread["revision"] for e in changes) == 1
    assert any(e["outcome"] == "STALE" for e in changes)
    settings = json.dumps(dict(name="Lab", preset="custom", endpoint="https://lab.example/v1",
                               model="small", zone="private"))
    create = {"Content-Type": "application/json", "If-Match": initial["ETag"]}
    request("POST", base, {**cookie, **create}, 401, settings)
    created, saved = request("POST", base, {**browser, **create}, 201, settings)
    item = "/" + created["item"]["id"]
    reads = ["/usage", "", "/presets", "/capabilities", "/presets/custom/fields", "/audit", item]
    writes = [("PUT", "/usage"), ("POST", ""), ("PATCH", item), ("DELETE", item), ("PUT", "/activation"),
              ("PUT", item + "/credential"), ("DELETE", item + "/credential")]
    writes.extend(("POST", item + "/" + s) for s in (
        "duplicate", "credential-intent", "connection", "models", "inference"))
    for actor in ("anonymous", "reviewer", "steward", "unassigned-sso", "first", "consumer", "desktop", "browser"):
        auth = {"anonymous": host, "desktop": desktop, "browser": browser}.get(actor)
        if auth is None:
            auth = dict(host, Authorization="Bearer " + tokens[actor])
        allowed = actor in ("desktop", "browser")
        for path in reads:
            request("GET", base + path, auth, 200 if allowed else 401)
        # Missing precondition proves successful authentication and routing without any dispatch.
        for method, path in writes:
            request(method, base + path, auth, 428 if allowed else 401)
        print("AI_AUTH_PASS", actor, len(reads), len(writes), flush=True)
    request("DELETE", base + item, {**desktop, "If-Match": saved["ETag"]}, 204)
