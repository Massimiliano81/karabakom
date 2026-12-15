# SPDX-License-Identifier: Apache-2.0
"""Focused Local Administrator ALL qualification over the production HTTPS listener."""
import copy
from contextlib import closing
from datetime import datetime, timedelta, timezone
import http.client
import json
import subprocess
import time

from qualify import HERE, JAVA, SEM, authority_packet, review_call


def qualify_administrator(installation, config, port, context, classpath, composition,
                          tokens, proposal, mapped, onboard, restart, secret):
    prefix = "urn:demo:first:"
    discovery = "/api/v1/discovery/"
    registry = "/api/v1/registry/registrations"
    admin = "/api/v1/admin/"
    web_origin = "https://admin.example"

    def request(method, path, status, token=None, body=None, headers=None):
        headers = dict(headers or {})
        if token:
            headers["Authorization"] = "Bearer " + token
        if isinstance(body, dict):
            body = json.dumps(body)
            headers.setdefault("Content-Type", "application/json")
        for attempt in range(24):
            with closing(http.client.HTTPSConnection("127.0.0.1", port, context=context, timeout=60)) as connection:
                connection.request(method, path, body=body, headers=headers)
                response = connection.getresponse()
                raw = response.read()
                if response.status == 429 and path.startswith(discovery):
                    time.sleep(3)
                    continue
                assert response.status == status, (method, path, status, response.status)
                result = json.loads(raw) if raw.startswith((b"{", b"[")) else None
                return result, response.headers
        raise AssertionError("Discovery budget did not reopen")

    def login(value):
        result, _ = request("POST", admin+"login", 200, body=value, headers={"Content-Type": "text/plain"})
        return result["session"]

    def app(operation, body, expected=200, token=None, headers=None):
        return request("POST", discovery+operation, expected, token, body, headers)[0]

    def search(query, token=None):
        result = app("search", query, token=session if token is None else token)
        document = json.dumps(result)
        for private in (secret, session, "admin-verifier.json", "urn:karabakom:storage:",
                        "urn:karabakom:authorization:", "urn:karabakom:human:", "urn:karabakom:audit:"):
            assert private not in document, "Private material in Discovery response"
        return result

    def submit(packet, key, actor="first"):
        headers = {"Content-Type": "application/n-quads", "Registration-Version": "1",
                   "Ontology-Composition": composition, "Idempotency-Key": key}
        receipt, _ = request("POST", "/api/v1/registrations", 202, tokens[actor], packet, headers)
        return receipt["registrationId"]

    def govern(receipt):
        path = registry+"/"+receipt
        plan, _ = request("POST", path+"/validate", 200, session)
        request("POST", path+"/approve", 409, session, headers={"Publication-Plan": "0"*64})
        applied, _ = request("POST", path+"/approve", 200, session, headers={"Publication-Plan": plan["plan"]})
        assert applied["state"] == "PUBLISHED", applied["state"]

    def review(action, fields, status=200, token=None):
        return review_call(port, context, session if token is None else token, action, fields, status)

    def issue_fields(exact, state, decision, key, target=None, expires=None):
        now = datetime.now(timezone.utc)
        scope = state["scope"]
        fields = {**exact, "snapshot": state["snapshot"], "context": scope["context"],
                  "policy": scope["policy"], "composition": composition, "digest": state["digest"],
                  "key": key, "decision": decision, "reason": "Disposable mapping qualification",
                  "evidence": "urn:demo:evidence:inspection", "from": (now-timedelta(seconds=5)).isoformat(),
                  "until": (expires or now+timedelta(days=1)).isoformat()}
        if target:
            fields["target"] = target
        return fields

    def publication(fields, decision):
        return {key: fields[key] for key in ("snapshot", "context", "policy", "composition", "digest",
                                              "key", "revision", "registration")} | {"review": decision["id"]}

    def decide(exact, state, decision, key, target=None, expires=None, issuer=None, publisher=None):
        fields = issue_fields(exact, state, decision, key, target, expires)
        record = review("issue", fields, token=issuer)["review"]
        if issuer is None:
            assert (record["issuer"], record["client"], record["subject"]) == (
                "urn:karabakom:installation", "local-administrator", "local-administrator")
        request_fields = publication(fields, record)
        outcome = review("publish", request_fields, token=publisher or tokens["publisher"])
        state = review("inspect", exact)
        assert state["snapshot"] == outcome["published"]
        assert any(row["review"] == record and row["published"] == state["snapshot"] for row in state["history"])
        print("ADMIN_REVIEW", key, decision, state["outcome"], record["id"], state["snapshot"], flush=True)
        return state, record

    def witnesses(query, approval=None):
        result = search(query)
        if approval is None:
            assert not result["compatible"], (result["snapshot"], "Unexpected compatible offer")
            return
        conditions = [row["contractAssessment"]["conditions"] for row in result["compatible"]]
        assert conditions, [(row.get("provider"), row.get("evidence"))
                            for row in result["conditional"]+result["rejected"]]
        for group in conditions:
            assert any("urn:karabakom:review:"+approval in json.dumps(condition["mapping"])
                       for condition in group if condition.get("mapping")), group

    session = login(secret)
    receipts = {actor: onboard(actor, session) for actor in ("first", "second")}
    listing, _ = request("GET", registry, 200, session)
    assert all(receipt in json.dumps(listing) for receipt in receipts.values())
    for actor, receipt in receipts.items():
        request("GET", registry+"/"+receipt, 200, session)

    direct = copy.deepcopy(mapped)
    for side, meaning in (("inputs", "requestedMeasure"), ("outputs", "offeredMeasure")):
        field = direct[side][0]
        field.update(meaning=SEM+meaning)
        del field["mappingRevision"], field["mappingContext"]
    result = search(direct)
    def outcomes(response):
        return [(group, row["provider"], row["offering"], row["governance"]["code"], row.get("bindingOutcome"),
                 row["contractAssessment"]["outcome"], [condition["code"] for condition in row["contractAssessment"]["conditions"]])
                for group in ("compatible", "conditional", "rejected") for row in response[group]]
    assert {row["provider"] for row in result["compatible"]} == {"first", "second"}, (
        outcomes(result), outcomes(search(direct, tokens["mapped"])))
    wrong_purpose = search({**direct, "purpose": SEM+"unrelatedPurpose"})
    assert not wrong_purpose["compatible"] and {row["provider"] for row in wrong_purpose["rejected"]
                                                if row["governance"]["code"] == "USAGE_PURPOSE_DIFFERS"} == {"first", "second"}
    witnesses(mapped)

    packet = proposal.read_bytes()
    exact = {"revision": prefix+"map1", "registration": submit(packet, "administrator-proposal")}
    govern(exact["registration"])
    state = review("inspect", exact)
    assert state["outcome"] == "UNREVIEWED" and not state["history"]
    assert state["scope"] == {"mapping": prefix+"map", "revision": prefix+"map1", "owner": "first",
                              "source": prefix+"left", "target": prefix+"right", "sourceRole": "absent",
                              "targetRole": "absent", "context": prefix+"context", "policy": prefix+"reviewPolicy",
                              "dependencies": []}, state["scope"]
    fields = issue_fields(exact, state, "APPROVED", "administrator-approval")
    review("issue", {**fields, "policy": prefix+"replacementPolicy"}, 409)
    assert review("inspect", exact, token=tokens["first"])["scope"] == state["scope"]
    review("issue", fields, 403, token=tokens["first"])
    review("issue", {**fields, "snapshot": "00000000-0000-0000-0000-000000000000"}, 409)
    witnesses(mapped)
    approval = review("issue", fields)["review"]
    assert (approval["issuer"], approval["client"], approval["subject"]) == (
        "urn:karabakom:installation", "local-administrator", "local-administrator")
    assert review("inspect", exact)["outcome"] == "UNREVIEWED"
    witnesses(mapped)
    publish = publication(fields, approval)
    review("publish", publish, 403, token=tokens["independent"])
    review("publish", publish, token=tokens["publisher"])
    approved = review("inspect", exact)
    assert approved["outcome"] == "APPROVED"
    assert any(row["review"] == approval and row["published"] == approved["snapshot"] for row in approved["history"])
    witnesses(mapped, approval["id"])
    print("ADMIN_APPROVAL", approval["id"], approved["snapshot"], "mapping witness present", flush=True)

    restart(config)
    app("search", mapped, 401, session)
    session = login(secret)
    assert review("inspect", exact) == approved
    witnesses(mapped, approval["id"])
    print("ADMIN_RESTART", approved["snapshot"], "approval and attribution retained, prior session rejected", flush=True)

    # Change only authoritative assignments. Keep the original retained decision and proposal.
    lines = config.splitlines(keepends=True)
    reviewer_names = ("independent", "first", "readOnly", "localRead")
    missing = "".join(line for line in lines if not any(
        line.startswith("        "+name+": ") and '"revisions"' in line for name in reviewer_names))
    missing = missing.replace("      reviewers:\n", "")
    conflict = next(line for line in lines if line.startswith("        independent: ") and '"revisions"' in line)
    conflict = conflict.replace("        independent:", "        outside:").replace(
        '"source": "'+prefix+'left"', '"source": "'+prefix+'wrong"')
    for altered in (missing, config.replace("      reviewers:\n", "      reviewers:\n"+conflict)):
        restart(altered)
        session = login(secret)
        review("inspect", exact, 403)
        review("issue", fields, 403)
        witnesses(mapped)
    restart(config)
    session = login(secret)
    assert review("inspect", exact) == approved
    witnesses(mapped, approval["id"])
    print("ADMIN_JURISDICTION", "missing and conflicting binding rejected at issuance and effective lookup", flush=True)

    state, _ = decide(exact, approved, "REVOKED", "administrator-revocation", approval["id"])
    assert state["outcome"] == "REVOKED"
    witnesses(mapped)
    state, _ = decide(exact, state, "REJECTED", "administrator-rejection")
    assert state["outcome"] == "REJECTED"
    witnesses(mapped)
    state, _ = decide(exact, state, "APPROVED", "independent-conflict", issuer=tokens["independent"], publisher=session)
    assert state["outcome"] == "CONFLICTING"
    witnesses(mapped)

    successor = packet.replace(b"<urn:demo:first:map1>", b"<urn:demo:first:map2>").replace(b'"1"', b'"2"')
    successor += (f"<{prefix}map2> <https://karabakom.org/karabakom/ontology/core/supersedesVersion> "
                  f"<{prefix}map1> <urn:registration:assertions> .\n").encode()
    newer = {"revision": prefix+"map2", "registration": submit(successor, "administrator-successor")}
    govern(newer["registration"])
    newer_state = review("inspect", newer)
    assert newer_state["outcome"] == "UNREVIEWED"
    review("issue", {**fields, "revision": newer["revision"]}, 403)
    query = copy.deepcopy(mapped)
    for field in query["inputs"]+query["outputs"]:
        field["mappingRevision"] = newer["revision"]
    witnesses(query)
    # Establish the positive before the real upper time bound passes.
    expires = datetime.now(timezone.utc)+timedelta(seconds=30)
    state, time_limited = decide(newer, newer_state, "APPROVED", "administrator-expiry", expires=expires)
    assert state["outcome"] == "APPROVED"
    witnesses(query, time_limited["id"])
    time.sleep(max(0, (expires-datetime.now(timezone.utc)).total_seconds()))
    assert review("inspect", newer)["outcome"] == "EXPIRED"
    witnesses(query)
    print("ADMIN_EXPIRY", state["snapshot"], "same proposal and request excluded after upper bound", flush=True)
    app("concepts", {"mode": "EXACT", "unexpected": "https://karabakom.org/karabakom/ontology/core/SemanticResource"}, 400, session)
    app("describe", {"kind": "CONTRACT", "iri": prefix+"contract1"}, 404, tokens["mapped"])

    restart(config)
    session = login(secret)
    assert review("inspect", exact)["outcome"] == "CONFLICTING"
    assert review("inspect", newer)["outcome"] == "EXPIRED"
    concept = "https://karabakom.org/karabakom/ontology/core/SemanticResource"
    assert concept in json.dumps(app("concepts", {"mode": "EXACT", "value": concept}, token=session))
    for actor in receipts:
        iri = "urn:demo:"+actor+":contract1"
        assert app("describe", {"kind": "CONTRACT", "iri": iri}, token=session)["iri"] == iri
    offering = app("describe", {"kind": "OFFERING", "iri": prefix+"offering1"}, token=session)
    assert offering["contract"] == prefix+"contract1"
    for private_iri in ("urn:karabakom:storage:human-users", "urn:karabakom:storage:steward-decisions"):
        assert private_iri not in json.dumps(app("concepts", {"mode": "EXACT", "value": private_iri}, token=session))
    for private_iri in ("urn:karabakom:storage:human-authorization-audit", "urn:karabakom:storage:registration-inbox"):
        app("describe", {"kind": "CONTRACT", "iri": private_iri}, 404, session)
    print("ADMIN_DISCOVERY", "search, concept lookup and descriptions for first and second", flush=True)

    web = {"Host": "admin.example", "Origin": web_origin}
    _, headers = request("POST", admin+"login", 204, body=secret, headers={**web, "Content-Type": "text/plain"})
    cookie = headers["Set-Cookie"].split(";", 1)[0]
    csrf = headers["X-CSRF-Token"]
    browser = {**web, "Cookie": cookie, "X-CSRF-Token": csrf}
    route = "/api/v1/registry/mapping-reviews/inspect"
    request("POST", route, 401, body=exact, headers={**browser, "Origin": "https://other.example"})
    request("POST", route, 401, body=exact, headers={**web, "Cookie": cookie})
    request("POST", route, 401, session, exact, web)
    request("POST", route, 401, body=exact, headers={**browser, "Cookie": cookie+"; "+cookie})
    assert request("POST", route, 200, body=exact, headers=browser)[0]["outcome"] == "CONFLICTING"
    request("GET", "/api/v1/registration-context", 401, session)
    request("GET", "/api/v1/registration-context", 403, tokens["first"])
    request("POST", admin+"logout", 204, session)
    request("GET", registry, 401, session)
    session = login(secret)
    request("POST", admin+"invalidate", 204, session)
    request("GET", registry, 401, session)
    request("POST", route, 401, body=exact, headers=browser)
    session = login(secret)
    request("POST", admin+"rotate", 204, session, {"currentSecret": secret})
    request("GET", registry, 401, session)
    request("POST", admin+"login", 401, body=secret, headers={"Content-Type": "text/plain"})
    secret = subprocess.check_output(
        [JAVA, "-cp", classpath, HERE/"AdministratorQualification.java", "take", installation], text=True).strip()
    session = login(secret)
    assert request("GET", registry, 200, session)[0]
    print("ADMIN_TRANSPORT", "Origin, CSRF, bearer, logout, invalidation, rotation and machine separation", flush=True)

    receipt = submit(authority_packet("first", SEM+"inspection"), "administrator-authority")
    govern(receipt)
    claim = {"assertion": prefix+"authority", "registration": receipt}
    def attest(action, fields, status=200, token=None):
        return review_call(port, context, token or session, action, fields, status, "authority-attestations")
    inspected = attest("inspect", claim)
    issue = {**claim, **{key: inspected[key] for key in ("snapshot", "digest", "composition")}, "key": "issue"}
    pending = attest("issue", issue)
    publication = {**issue, "attestation": pending["attestation"]["id"], "key": "publish"}
    attest("publish", publication, 403)
    published = attest("publish", publication, token=tokens["publisher"])
    current = attest("inspect", claim)
    invalidation = {**publication, "snapshot": current["snapshot"], "key": "invalidate"}
    invalidated = attest("invalidate", invalidation)
    assert published["publication"] and invalidated["invalidation"]
    assert attest("inspect", claim)["history"] == [invalidated]
    print("ADMIN_AUTHORITY", pending["attestation"]["id"], published["publication"], invalidated["invalidation"], flush=True)

    rejected_packet = packet.replace(b"<urn:demo:first:map1>", b"<urn:demo:first:map3>").replace(b'"1"', b'"3"')
    rejected_id = submit(rejected_packet, "administrator-registration-rejection")
    rejected, _ = request("POST", registry+"/"+rejected_id+"/reject", 200, session)
    assert rejected["state"] == "REJECTED"

    def withdrawal_headers(path, head):
        detail, _ = request("GET", path, 200, session)
        triples = detail["qualification"]["evidence"]["publication"]["triples"]
        members = sorted({line.split(" ", 1)[0].strip("<>") for line in triples.splitlines() if line})
        assert any(":published:meaning:" in member for member in members)
        return {"Withdrawal-Base": head, "Withdrawal-Reason": "Disposable qualification",
                "Withdrawal-Members": ",".join(members)}

    # The complete set for the second provider is still referenced by its separately
    # published usage declarations. A third provider has no outside dependencies.
    head = review("inspect", newer)["snapshot"]
    second_path = registry+"/"+receipts["second"]
    blocked, _ = request("POST", second_path+"/withdraw", 409, session, headers=withdrawal_headers(second_path, head))
    assert blocked["code"] == "REQUIRED_CURRENT_DEPENDENCY"
    assert review("inspect", newer)["snapshot"] == head
    third = onboard("third", session, usage=False)
    path = registry+"/"+third
    description = {"kind": "OFFERING", "iri": "urn:demo:third:offering1"}
    head = app("describe", description, token=session)["snapshot"]
    headers = withdrawal_headers(path, head)
    incomplete = {**headers, "Withdrawal-Members": headers["Withdrawal-Members"].rsplit(",", 1)[0]}
    rejected_withdrawal, _ = request("POST", path+"/withdraw", 409, session, headers=incomplete)
    assert rejected_withdrawal["code"] == "PLAN_MISMATCH"
    assert review("inspect", newer)["snapshot"] == head
    withdrawn, _ = request("POST", path+"/withdraw", 200, session, headers=headers)
    assert withdrawn["state"] == "WITHDRAWN"
    app("describe", description, 404, session)
    assert {row["provider"] for row in search(direct)["compatible"]} == {"first", "second"}
    print("ADMIN_REGISTRY", rejected_id, rejected["state"], third, withdrawn["state"], flush=True)
