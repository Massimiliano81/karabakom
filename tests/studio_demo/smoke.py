# SPDX-License-Identifier: Apache-2.0
"""Disposable CI runner only. Exercises offline setup, real HTTPS and rollback."""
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
    # Use a public test key only in the isolated CI environment.
    subprocess.run(["docker","run","--rm","-i","-v",VOL+":/data","--entrypoint","sh",img,
                    "-c","umask 077; cat > /data/public-keys.json"],
                   input=(fixture/"public-keys.json").read_bytes(),check=True)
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
        live.request("admin/logout",token,method="POST")
        print("DEMO_C_HTTPS_CONFIG_AND_ADMIN_PASS")
    finally:
        subprocess.run(["docker","logs","--tail","10",LIVE],check=True)
