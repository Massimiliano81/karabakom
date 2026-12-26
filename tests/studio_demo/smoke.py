# SPDX-License-Identifier: Apache-2.0
"""Disposable CI runner only. Exercises offline setup, real HTTPS and queue visibility after restart."""
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

import live
from live import docker, VOL, TLS, NAME, ROOT, LIVE, ISSUER

if live.SHOWCASE:
    raise RuntimeError("Run historical queue tests without the showcase profile")
if os.getenv("GITHUB_ACTIONS") != "true" or os.getenv("RUNNER_ENVIRONMENT") != "github-hosted":
    raise RuntimeError("Only on a disposable GitHub runner")
if docker("ps","-aq") or docker("volume","ls","-q"):
    raise RuntimeError("Expected an empty Docker daemon")

fixture = Path(sys.argv[1]).resolve()
img = "karabakom:ar-10-10"
with tempfile.TemporaryDirectory() as work:
    root = Path(work)
    lib = root / "lib"
    lib.mkdir()
    for module in Path("libraries").glob("*/target/karabakom-*.jar"):
        shutil.copy(module,lib)
    for folder in ("libraries/karabakom-server/target/lib","ontology/karabakom-ontology/target"):
        for jar in Path(folder).glob("*.jar"):
            shutil.copy(jar,lib)
    shutil.copytree(Path(os.environ["JAVA_HOME"]),root / "java")
    shutil.copytree("frontend/build/web",root/"studio")
    shutil.copy("infrastructure/docker/entrypoint.sh",root)
    (root/"Dockerfile").write_text("""FROM ubuntu:24.04
COPY java /java
ENV PATH=/java/bin:$PATH
COPY lib /opt/karabakom/lib
COPY --chmod=755 entrypoint.sh /entrypoint.sh
COPY studio /opt/karabakom/studio
USER 10001:10001
ENTRYPOINT ["/entrypoint.sh"]
CMD ["/var/lib/karabakom","8443","https"]
""")
    docker("build","-t",img,work)
    for vol in (VOL,TLS):
        docker("volume","create",vol)
    docker("run","--rm","--user","0","-v",VOL+":/data","-v",TLS+":/tls","--entrypoint","sh",img,"-ec",
           "chown 10001:10001 /data /tls; chmod 700 /data /tls")
    config = """karabakom:
  setup: {version: 1}
  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json}
"""
    subprocess.run(["docker","run","--rm","-i","-v",VOL+":/data","--entrypoint","sh",img,
                    "-c","umask 077; cat > /data/karabakom.yaml"],input=config.encode(),check=True)
    for action in ("plan","apply","initialize-admin"):
        docker("run","--rm","-v",VOL+":/data","--entrypoint","java",img,"-cp","/opt/karabakom/lib/*",
               "org.karabakom.setup.Setup",action,"--config-dir","/data")
    secret = docker("run","--rm","-v",VOL+":/data","--entrypoint","java",img,"-cp","/opt/karabakom/lib/*",
                    "org.karabakom.setup.Setup","take-admin-secret","--config-dir","/data")
    docker("run","--rm","-v",VOL+":/data","-v",TLS+":/tls",
           "--entrypoint","sh",img,"-ec",
           "umask 077; echo '# "+ISSUER+"' >> /data/karabakom.yaml; cd /tls; "
           "echo disposable > password; keytool -genkeypair -alias server -keyalg RSA -dname CN=localhost "
           "-ext SAN=dns:localhost -validity 1 -keystore server.p12 -storetype PKCS12 -storepass:file password; "
           "keytool -exportcert -rfc -alias server -keystore server.p12 -storepass:file password > cert.pem")
    cert = docker("run","--rm","-v",TLS+":/tls:ro","--entrypoint","cat",img,"/tls/cert.pem")
    (root/"cert.pem").write_text(cert+"\n")
    os.environ["SSL_CERT_FILE"] = str(root/"cert.pem")
    # Disposable test identity, independent of all provider fixture keys.
    import jwt, json, time, uuid
    from cryptography.hazmat.primitives.asymmetric import rsa
    key = rsa.generate_private_key(public_exponent=65537,key_size=2048)
    public = json.loads(jwt.algorithms.RSAAlgorithm.to_jwk(key.public_key()))
    public.update(kid="studio-ci",alg="RS256",use="sig")
    subject = str(uuid.uuid4())
    now = int(time.time())
    walkthrough = os.getenv("AR1012_WALKTHROUGH") == "1"

    def session(client):
        return jwt.encode(dict(iss=ISSUER,aud="karabakom",sub=subject,client_id=client,
            azp=client,gty="authorization_code",scope="openid registry:read registry:approve",
            iat=now,exp=now+600),key,algorithm="RS256",headers={"typ":"at+jwt","kid":"studio-ci"})

    user = session("karabakom-studio-web")
    desktop = session("karabakom-studio-desktop")

    def queues(identity):
        assert live.request("auth/session",identity)["state"]=="ACTIVE"
        pending = []
        fields = {"pageSize":8}
        while True:
            result = live.request("registry/registrations/pending",identity,fields)
            for row in result["items"]:
                assert row["provider"]=="maintenance-management-api" and row.get("offeringSelector")
                pending.append(row["registration"])
            if not result["more"]:
                break
            assert len(result["items"])==8 and len(pending)<100
            fields.update(head=result["head"],after=pending[-1])
        assert len(set(pending))==len(pending)==(97 if walkthrough else 1), len(pending)
        triage = live.request("registry/registrations/triage",identity,{"head":result["head"]})
        row, = triage["items"]
        assert not triage["more"] and row["provider"]=="maintenance-management-api"
        assert row["triageCount"]==(3 if walkthrough else 1) and row["acceptanceCount"]==len(pending)
        return result["head"],pending,row["registration"]

    subprocess.run(["docker","run","--rm","-i","-v",VOL+":/data","--entrypoint","sh",img,
                    "-c","umask 077; cat > /data/public-keys.json"],
                   input=json.dumps({"keys":[public]}).encode(),check=True)
    docker("create","--name",NAME,"-v",VOL+":"+ROOT,img)
    server = live.inspect_server()
    live.install(server,fixture)
    try:
        live.switch(server,LIVE)
        assert live.request("auth/configuration")["issuer"] == ISSUER
        import urllib.request
        with urllib.request.urlopen(live.BASE+"/studio/",timeout=10) as response:
            assert response.status == 200 and b"flutter" in response.read().lower()
        token = live.request("admin/login",body={"secret":secret})["session"]
        assert live.request("admin/users",token)["total"] >= 1
        identity = live.request("auth/session",user)
        print("DEMO_D_ACCOUNT",identity.get("state"))
        assert identity["state"] == "PENDING"
        live.request("admin/logout",token,method="POST")
        from unittest.mock import patch
        with patch.object(live.getpass,"getpass",return_value=secret):
            live.grant(server,subject)
        for attempt in range(2):
            if attempt:
                docker("stop","-t","60",LIVE)
                live.switch(server,LIVE)
            observed = queues(user)
            if walkthrough:
                assert queues(desktop)==observed
            if attempt:
                assert observed==before
            before = observed
            print("DEMO_D_QUEUES",attempt,len(observed[1]),"paired",walkthrough,flush=True)
        docker("tag",img,live.UX_IMAGE)
        live.ux_switch(server)
        assert live.request("auth/session",user)["state"]=="ACTIVE"
        token = live.request("admin/login",body={"secret":secret})["session"]
        providers = live.request("registry/providers/search-light",token,{})["items"]
        assert len(providers)==4
        for provider in providers:
            route = "registry/providers/"+provider["providerId"]+"/capabilities-light/"
            items = live.request(route+"search",token,{})["items"]
            assert items
            fields = {"resourcePreview":"registration","offeringRevisionIri":items[0]["offeringRevisionIri"]}
            preview = live.request(route+"describe",token,fields)
            assert preview["registryResources"] and preview["offeringRevisionIri"] == fields["offeringRevisionIri"]
            try:
                live.request(route+"describe",user,fields)
            except urllib.error.HTTPError as denied:
                assert denied.code in (400,403)
            else:
                raise AssertionError("Unexpected ordinary scope preview")
        # Disposable CI account only. The operator's Windows grants are never edited.
        registered, = [u for u in live.request("admin/users",token)["users"] if u.get("subject")==subject]
        path = "admin/users/" + registered["id"]
        current = live.request(path,token)
        assert not current["registryResources"]
        assert len(live.request("registry/providers/search-light",user,{})["items"]) == 4
        live.request(path,token,{"version":current["version"],"roles":["REGISTRY_OPERATOR","SEMANTIC_STEWARD"]},"PATCH")
        endpoint = "registry/registrations/" + before[2] + "/triage"

        def exceptions(identity):
            fields = {"action":"LIST","offset":"0"}
            found = []
            seen = set()
            while True:
                page = live.request(endpoint,identity,fields)
                assert page["total"]==(100 if walkthrough else 2)
                if "generation" in fields:
                    assert fields["generation"]==page["generation"]
                for item in page["items"]:
                    assert item["offeringId"] not in seen
                    seen.add(item["offeringId"])
                    if item["outcome"]=="TRIAGE":
                        pin = dict(offset=fields["offset"],generation=page["generation"],
                                   offering=item["offeringId"],revision=item["revisionId"])
                        if item.get("assessmentId"):
                            pin["assessment"]=item["assessmentId"]
                        found.append(pin)
                if page.get("nextOffset") is None:
                    break
                assert len(seen)==page["nextOffset"] and page["items"]
                fields.update(offset=str(page["nextOffset"]),generation=page["generation"])
            assert len(seen)==page["total"] and len(found)==(3 if walkthrough else 1)
            return found

        pins = exceptions(user)
        if walkthrough:
            assert exceptions(desktop)==pins
        pin = pins[0]
        detail = live.request(endpoint,user,dict(pin,action="TARGETS"))
        capability, = [row for row in detail["targets"] if row["category"]=="CAPABILITY"]
        matches = live.request(endpoint,user,dict(pin,action="SEARCH",selector=capability["selector"],
                                                 query="Get maintenance work order"))
        assert any(row["concept"]=="urn:fixture:work:GetMaintenanceWorkOrder" and row["edition"]
                   for row in matches["items"]), "Missing compatible Manufacturing capability"
        if walkthrough:
            request = dict(pin,action="SEARCH",selector=capability["selector"],query="Get maintenance work order")
            assert live.request(endpoint,desktop,request)==matches
            current = live.request(path,token)
            live.request(path,token,{"version":current["version"],"roles":["REGISTRY_OPERATOR"]},"PATCH")
            for identity in (user,desktop):
                try:
                    live.request(endpoint,identity,request)
                except urllib.error.HTTPError as denied:
                    assert denied.code==403, denied.code
                else:
                    raise AssertionError("Search still available after steward revocation")
            print("G_PAIRED_HTTPS pending=97 triage=3 revoked=2",flush=True)
        print("UX_SEARCH_AND_ROLE_ONLY_PASS",flush=True)
        live.request("admin/logout",token,method="POST")
        print("UX_PREVIEW_PASS",len(providers),flush=True)
        for rollback in (True,False,True):
            live.ux_switch(server,rollback)
            assert live.request("auth/session",user)["state"]=="ACTIVE"
            assert queues(user)==before
        print("UX_COPY_ROLLBACK_PASS",flush=True)
        if walkthrough:
            # Mutate only the disposable runner installation after all copy checks.
            token = live.request("admin/login",body={"secret":secret})["session"]
            current = live.request(path,token)
            live.request(path,token,{"version":current["version"],"roles":["REGISTRY_OPERATOR","SEMANTIC_STEWARD"]},"PATCH")
            live.request("admin/logout",token,method="POST")
            pending = "registry/registrations/pending"
            first = live.request(pending,user,{"pageSize":8})
            candidate = first["items"][0]
            pins = {k:candidate[k] for k in ("qualificationRevision","associationDigest")}
            registration = candidate["registration"]
            detail = live.request(pending,user,dict(pins,head=first["head"],registration=registration,section="proposal",offset="0",pageSize=8))
            print("G_FIRST",detail["canApprove"],detail["effect"],detail["more"],flush=True)
            assert first["more"] and detail["canApprove"] and registration==before[1][0]
            effect = live.request("registry/registrations/"+registration+"/confirm",user,pins)
            assert effect["registration"]==registration and effect["state"]=="PUBLISHED"
            updated = live.request(pending,desktop,{"pageSize":8})
            assert updated["head"]!=first["head"] and updated["items"][0]["registration"]==before[1][1]
            print("G_CONFIRMATION_PUBLISHED",flush=True)
    finally:
        subprocess.run(["docker","logs","--tail","10",LIVE],check=True)
