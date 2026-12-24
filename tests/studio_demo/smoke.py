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
    user = jwt.encode(dict(iss=ISSUER,aud="karabakom",sub=subject,client_id="karabakom-studio-web",
        azp="karabakom-studio-web",gty="authorization_code",scope="openid registry:read registry:approve",
        iat=now,exp=now+600),key,algorithm="RS256",headers={"typ":"at+jwt","kid":"studio-ci"})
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
            assert live.request("auth/session",user)["state"]=="ACTIVE"
            counts = []
            for queue in ("pending","triage"):
                rows = live.request("registry/registrations/"+queue,user,{})["items"]
                counts.append(len(rows))
                assert len(rows)==1 and rows[0]["provider"]=="maintenance-management-api", queue
                if queue=="pending":
                    assert rows[0].get("offeringSelector")
                else:
                    assert rows[0]["triageCount"]==1
            print("DEMO_D_QUEUES",attempt,counts,flush=True)
            assert counts == [1,1]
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
        endpoint = "registry/registrations/" + rows[0]["registration"] + "/triage"
        page = live.request(endpoint,user,{"action":"LIST","offset":"0"})
        item, = [row for row in page["items"] if row["outcome"]=="TRIAGE"]
        pin = dict(offset="0",generation=page["generation"],offering=item["offeringId"],revision=item["revisionId"])
        if item.get("assessmentId"):
            pin["assessment"]=item["assessmentId"]
        detail = live.request(endpoint,user,dict(pin,action="TARGETS"))
        capability, = [row for row in detail["targets"] if row["category"]=="CAPABILITY"]
        matches = live.request(endpoint,user,dict(pin,action="SEARCH",selector=capability["selector"],
                                                 query="Get maintenance work order"))
        assert any(row["concept"]=="urn:fixture:work:GetMaintenanceWorkOrder" and row["edition"]
                   for row in matches["items"]), "Missing compatible Manufacturing capability"
        print("UX_SEARCH_AND_ROLE_ONLY_PASS",flush=True)
        live.request("admin/logout",token,method="POST")
        print("UX_PREVIEW_PASS",len(providers),flush=True)
        for rollback in (True,False,True):
            live.ux_switch(server,rollback)
            assert live.request("auth/session",user)["state"]=="ACTIVE"
            for queue in ("pending","triage"):
                assert len(live.request("registry/registrations/"+queue,user,{})["items"]) == 1
        print("UX_COPY_ROLLBACK_PASS",flush=True)
    finally:
        subprocess.run(["docker","logs","--tail","10",LIVE],check=True)
