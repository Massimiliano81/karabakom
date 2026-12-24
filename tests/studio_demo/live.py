# SPDX-License-Identifier: Apache-2.0
"""Isolated Windows Docker Desktop demo. Never mount fixture signing keys."""
import argparse
import getpass
import json
from pathlib import Path
import re
import subprocess
import time
import urllib.request
import uuid

from demo import BASE, NAME, VOL, copy_volume, docker, inspect_server, rehearse, local_opener, TLS

LIVE = NAME + "-manufacturing-d"
ISSUER = "https://localhost:19443/realms/karabakom-demo"
ROOT = "/var/lib/karabakom"
LABEL = "org.karabakom.demo.source"
JAVA = ["--entrypoint", "java"]


def configuration(source):
    lines = source.splitlines()
    auth = next(line for line in lines if line.startswith("    authentication:"))
    if ("issuer-uri: " + ISSUER + ",") not in auth or source.count("    authentication:") != 1:
        raise ValueError("Unexpected fixture issuer")
    human = lines.index("      human-operators:")
    consumers = lines.index("      consumers:")
    providers = lines.index("      providers:")
    if not human < consumers < providers:
        raise ValueError("Unexpected policy layout")
    reviewer, = [line for line in lines if line.startswith("        independent-reviewer:")]
    resources = json.loads(reviewer.split("resources: ", 1)[1].rsplit("}", 1)[0])
    if not resources or not all(isinstance(item, str) and item.startswith("urn:") for item in resources):
        raise ValueError("Expected exact reviewer resources")
    # Keep only application principals required for qualification. No legacy human grants.
    lines[human:providers] = []
    lines = [line for line in lines if not line.startswith(("        reviewer:", "        steward:"))]
    lines[lines.index(auth)] = ("    authentication: {type: oauth2-jwt, issuer-uri: " + ISSUER
        + ", audience: karabakom, principal-claim: client_id, jwks-file: public-keys.json, "
          "provider-display-name: Manufacturing Identity, web-public-client-id: karabakom-studio-web, "
          "desktop-public-client-id: karabakom-studio-desktop, required-scopes: [openid]}")
    # The REST rehearsal can add a disposable administrator after publication.
    for index, line in enumerate(lines):
        if line.startswith("  administration:"):
            end = index + 1
            while end < len(lines) and (not lines[end].strip() or lines[end].startswith("    ")):
                end += 1
            del lines[index:end]
            break
    lines.append("  administration: {version: 1, bootstrap: false, verifier-file: admin-verifier.json, "
                 "web-origin: https://localhost:8443}")
    return "\n".join(lines) + "\n", resources


def request(path, session=None, body=None, method=None):
    req = urllib.request.Request(BASE + "/api/v1/" + path,
            data=None if body is None else json.dumps(body).encode(), method=method)
    req.add_header("Content-Type", "application/json")
    if session:
        req.add_header("Authorization", "Bearer " + session)
    with local_opener().open(req, timeout=8) as reply:
        return json.loads(reply.read() or b"{}")


def check_live(original):
    live = json.loads(docker("inspect", "--type", "container", LIVE))[0]
    if (live["Config"]["Labels"].get(LABEL) != original["Id"] or live["Image"] != original["Image"]
            or not any(m.get("Name") == LIVE and m["Destination"] == ROOT for m in live["Mounts"])):
        raise ValueError("Unexpected demo identity")
    return live


def switch(original, target):
    live = check_live(original)
    if original["State"]["Running"] and live["State"]["Running"]:
        raise RuntimeError("Ambiguous active installation")
    previous = LIVE if target == NAME else NAME
    if (live if target == LIVE else original)["State"]["Running"]:
        return
    restart = (original if previous == NAME else live)["State"]["Running"]
    if restart:
        docker("stop", "-t", "60", previous)
    try:
        docker("start", target)
        for _ in range(30):
            try:
                auth = request("auth/configuration")
                if auth.get("bootstrap") is False and auth.get("issuer") == ISSUER:
                    print("Ready:", target, BASE + "/studio/")
                    return
            except OSError:
                pass
            time.sleep(2)
        raise RuntimeError("Readiness failed; inspect docker logs " + target)
    except BaseException:
        if json.loads(docker("inspect", target))[0]["State"]["Running"]:
            docker("stop", "-t", "60", target)
        if restart:
            docker("start", previous)
        raise


def install(original, fixture):
    image = original["Image"]
    config, resources = configuration((fixture / "karabakom.yaml").read_text(encoding="utf-8"))
    db = fixture / "db"
    if not db.is_dir() or any(p.is_symlink() for p in fixture.rglob("*")):
        raise ValueError("Invalid fixture")
    docker("volume", "inspect", TLS)
    if LIVE in docker("volume", "ls", "-q").splitlines() or LIVE in docker("ps", "-a", "--format", "{{.Names}}").splitlines():
        raise ValueError("Existing demo preserved. Use resume.")
    docker("volume", "create", LIVE)
    mount = ["-v", LIVE + ":" + ROOT]
    # Only import the closed TDB2 store. Read the trusted keys and verifier locally in Docker.
    script = """set -eu
umask 077
cd /var/lib/karabakom
test -z "$(ls -A)"
grep -Fq 'https://localhost:19443/realms/karabakom-demo' /old/karabakom.yaml
cp /old/public-keys.json /old/admin-verifier.json .
cp -R /seed db
cat > karabakom.yaml
chown -R 10001:10001 .
chmod 700 .
chmod 600 *.json karabakom.yaml"""
    subprocess.run(["docker","run","--rm","-i","--network","none","--user","0",*mount,
                    "-v",VOL+":/old:ro","--mount","type=bind,src="+str(db)+",dst=/seed,readonly",
                    "--entrypoint","sh",image,"-c",script],input=config.encode(),check=True)
    for task in ("plan","apply","verify"):
        docker("run","--rm","--network","none",*mount,*JAVA,image,"-cp","/opt/karabakom/lib/*",
               "org.karabakom.setup.Setup",task,"--config-dir",ROOT)
    docker("create","--name",LIVE,"--label",LABEL+"="+original["Id"],"--init","--read-only",
           "--cap-drop","ALL","--security-opt","no-new-privileges:true","--memory","4g",
           "--tmpfs","/tmp:rw,noexec,nosuid,size=64m","-p","127.0.0.1:8443:8443",*mount,
           "-v",TLS+":/run/karabakom-tls:ro","-e","KARABAKOM_TLS_BIND=0.0.0.0",
           "-e","KARABAKOM_TLS_KEYSTORE=/run/karabakom-tls/server.p12",
           "-e","KARABAKOM_TLS_PASSWORD_FILE=/run/karabakom-tls/password",
           "-e","KARABAKOM_STUDIO_ASSETS=/opt/karabakom/studio",image)
    print("Prepared", LIVE, "with",len(resources),"available resource identifiers")


def grant(original, subject):
    if not check_live(original)["State"]["Running"] or original["State"]["Running"]:
        raise RuntimeError("Start the Manufacturing demo first")
    if not subject or str(uuid.UUID(subject)) != subject:
        raise ValueError("Use the exact Keycloak subject UUID")
    line, = [line for line in docker("exec",LIVE,"cat",ROOT+"/karabakom.yaml").splitlines()
             if line.startswith("        application-assessor:")]
    resources = json.loads(line.split("resources: ",1)[1].rsplit("}",1)[0])
    token = request("admin/login", body={"secret":getpass.getpass("Demo administrator secret: ")})["session"]
    try:
        users = request("admin/users?state=PENDING&limit=100", token)["users"]
        user, = [u for u in users if u.get("issuer")==ISSUER and u.get("subject")==subject]
        path = "admin/users/" + str(uuid.UUID(user["id"]))
        current = request(path,token)
        if current["state"]!="PENDING" or current["roles"] or current["directCompatibilityPermissions"]:
            raise ValueError("Expected an unassigned pending user")
        result = request(path,token,{"version":current["version"],"roles":["REGISTRY_OPERATOR"],
                                     "registryResources":resources},"PATCH")
        saved = request(path,token)
        if (saved["state"]!="ACTIVE" or saved["roles"]!=["REGISTRY_OPERATOR"]
                or set(saved["registryResources"])!=set(resources)):
            raise RuntimeError("Unexpected saved assignment; inspect Users & Roles")
        print(result["state"], result["roles"], "Registry resources:",len(resources))
    finally:
        request("admin/logout",token,method="POST")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("action",choices=["prepare","resume","original","grant","checkpoint"])
    parser.add_argument("--subject")
    args = parser.parse_args()
    original = inspect_server()
    if args.action == "prepare":
        if not original["State"]["Running"] or request("auth/configuration").get("bootstrap") is not False:
            raise RuntimeError("Start the original configured server first")
        fixture = rehearse(True, queues=True)
        install(original,fixture)
    elif args.action == "grant":
        grant(original,args.subject)
    elif args.action == "checkpoint":
        live = check_live(original)
        if not live["State"]["Running"]:
            raise RuntimeError("Start the demo first")
        docker("stop","-t","60",LIVE)
        try:
            copy_volume(check_live(original), LIVE, LIVE+"-snapshot-"+uuid.uuid4().hex)
        finally:
            docker("start",LIVE)
    else:
        switch(original,LIVE if args.action=="resume" else NAME)


if __name__ == "__main__":
    main()
