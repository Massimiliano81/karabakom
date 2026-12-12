"""Qualify four independently authenticated origins in one packaged installation."""
import os
import sys
import hashlib
import json
import copy
import subprocess
import tempfile
from pathlib import Path
import xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
JAVA = Path(os.environ["JAVA_HOME"]) / "bin" / "java"
version = subprocess.check_output([JAVA, "-version"], stderr=subprocess.STDOUT, text=True)
if not version.startswith('openjdk version "27.') or "Temurin-27" not in version:
    raise RuntimeError("Temurin Java 27 must be selected through JAVA_HOME")
server = ROOT / "libraries/karabakom-server"
report = next((server / "target/surefire-reports").glob("TEST-*.xml"))
tested = ET.parse(report).find(".//property[@name='java.class.path']").get("value")
dependencies = [Path(p) for p in tested.split(os.pathsep)
                if Path(p).suffix == ".jar" and not Path(p).name.startswith("karabakom-")]
artifacts = [next((module / "target").glob(module.name + "-*.jar"))
             for module in (ROOT / "libraries").glob("karabakom-*")
             if module.name not in {"karabakom-discovery", "karabakom-registration", "karabakom-runtime"}
             and (module / "target").exists() and list((module / "target").glob(module.name + "-*.jar"))]
artifacts.append(next((ROOT / "ontology/karabakom-ontology/target").glob("karabakom-ontology-*.jar")))
cp = os.pathsep.join(map(str, [*artifacts, *dependencies]))
gson = next(p for p in dependencies if p.name.startswith("gson-"))
sdk = next((ROOT / "libraries/karabakom-provider-sdk/target").glob("karabakom-provider-sdk-*.jar"))
duration = next((ROOT / "libraries/karabakom-duration/target").glob("karabakom-duration-*.jar"))

with tempfile.TemporaryDirectory(prefix="karabakom-four-origin-") as temporary:
    directory = Path(temporary)
    classes = directory / "classes"
    classes.mkdir()
    providers = directory / "providers"
    providers.mkdir()
    subprocess.run([JAVA.with_name("javac"), "-cp", cp, "-d", classes,
                    *[HERE / name for name in ("RegistrationCheck.java", "RegistryCheck.java",
                        "PackagedNativeCheck.java", "PackagedOpenApiCheck.java",
                        "PackagedMcpCheck.java", "PackagedA2aCheck.java",
                        "PackagedFourOriginCheck.java")]], cwd=ROOT, check=True)
    subprocess.run([JAVA.with_name("javac"), "-cp", str(gson), "-d", providers,
                    *[HERE / name for name in ("PackagedOpenApiProvider.java",
                        "PackagedMcpProvider.java", "PackagedA2aProvider.java")]], cwd=ROOT, check=True)
    compiled = os.pathsep.join((str(classes), cp))
    provider_cp = os.pathsep.join((str(providers), str(gson)))
    os.environ.update(OPENAPI_PROVIDER_CP=provider_cp, MCP_PROVIDER_CP=provider_cp,
                      A2A_PROVIDER_CP=provider_cp,
                      SDK_CHECK_CP=os.pathsep.join(map(str, [sdk, duration, gson])))
    password = directory / "tls-password"
    password.write_text(os.urandom(24).hex())
    listener = directory / "listener.p12"
    trust = directory / "trust.jks"
    cert = directory / "listener.cer"
    keytool = JAVA.with_name("keytool")
    for args, target in [
        (["-genkeypair", "-keyalg", "RSA", "-dname", "CN=localhost",
          "-ext", "SAN=ip:127.0.0.1", "-validity", "2"], listener),
        (["-exportcert", "-file", str(cert)], listener),
        (["-importcert", "-noprompt", "-file", str(cert)], trust),
    ]:
        subprocess.run([keytool, *args, "-alias", "listener", "-keystore", target,
                        "-storetype", "JKS" if target == trust else "PKCS12",
                        "-storepass:file", password], check=True)
    os.environ.update(KARABAKOM_TLS_KEYSTORE=str(listener), KARABAKOM_TLS_PASSWORD_FILE=str(password),
                      SDK_CHECK_TRUST=str(trust), OPENAPI_TRUST_STORE=str(trust),
                      MCP_TRUST_STORE=str(trust), A2A_TRUST_STORE=str(trust))
    installation = directory / "shared"

    def run(main, *args):
        subprocess.run([JAVA, "-Xmx3g", "-cp", compiled, main, *map(str, args)], cwd=ROOT, check=True)

    run("PackagedFourOriginCheck", "prepare", installation)
    if os.getenv("AR72_BATCH") == "L":
        run("RegistrationCheck", "--native-packaged", installation, "native")
        run("PackagedFourOriginCheck", "pending", installation, "NATIVE", 0)
        run("PackagedFourOriginCheck", "confirm", installation, "NATIVE", 0)
        run("PackagedFourOriginCheck", "batch-l", installation)
        sys.exit(0)
    if os.getenv("AR72_BATCH") in ("J", "K"):
        origin = "MCP" if os.getenv("AR72_BATCH") == "J" else "A2A"
        run("RegistrationCheck", "--native-packaged", installation, "native")
        run("PackagedFourOriginCheck", "pending", installation, "NATIVE", 0)
        run("PackagedFourOriginCheck", "confirm", installation, "NATIVE", 0)
        document = installation / (origin.lower() + ".json")
        card = json.loads(document.read_text(encoding="utf-8"))
        if origin == "MCP":
            page = json.loads(card["page0"])
            sibling = copy.deepcopy(page["result"]["tools"][0])
            sibling["name"] = "OrchestrateInternalWorkSecondary"
            page["result"]["tools"].append(sibling)
            card["page0"] = json.dumps(page)
        else:
            sibling = copy.deepcopy(card["skills"][0])
            sibling["id"] = "OrchestrateInternalWorkSecondary"
            card["skills"].append(sibling)
            supplement = json.loads((installation / "a2a-supplement.json").read_text(encoding="utf-8"))
            supplement["skillId"] = sibling["id"]
            (installation / "a2a-supplement-2.json").write_text(json.dumps(supplement), encoding="utf-8")
        document.write_text(json.dumps(card), encoding="utf-8")
        run("PackagedMcpCheck" if origin == "MCP" else "PackagedA2aCheck", "submit", installation)
        run("PackagedFourOriginCheck", "batch-aggregate", installation, origin)
        sys.exit(0)
    if os.getenv("AR72_BATCH") == "I":
        run("RegistrationCheck", "--native-packaged", installation, "native")
        run("PackagedFourOriginCheck", "batch-g-confirm", installation)
        run("PackagedOpenApiCheck", "submit", installation)
        run("PackagedFourOriginCheck", "batch-g-confirm-openapi", installation)
        run("PackagedFourOriginCheck", "batch-g", installation)
        run("PackagedFourOriginCheck", "batch-h", installation, "NATIVE")
        sys.exit(0)
    if os.getenv("AR72_BATCH") == "H":
        run("RegistrationCheck", "--native-packaged", installation, "native")
        run("PackagedFourOriginCheck", "pending", installation, "NATIVE", 0)
        run("PackagedFourOriginCheck", "confirm", installation, "NATIVE", 0)
        for count, (origin, provider) in enumerate((("OPENAPI", "PackagedOpenApiCheck"),
                                                    ("MCP", "PackagedMcpCheck"),
                                                    ("A2A", "PackagedA2aCheck")), start=1):
            run(provider, "submit", installation)
            run("PackagedFourOriginCheck", "pending", installation, origin, count)
            run("PackagedFourOriginCheck", "confirm", installation, origin, count)
        run("PackagedFourOriginCheck", "batch-a", installation)
        run("PackagedFourOriginCheck", "batch-c", installation)
        run("PackagedFourOriginCheck", "batch-h", installation, "NATIVE")
        for origin in ("OPENAPI", "MCP", "A2A"):
            run("PackagedFourOriginCheck", "batch-e-one", installation, origin)
            run("PackagedFourOriginCheck", "batch-h", installation, origin)
        sys.exit(0)
    if os.getenv("AR72_BATCH") == "G":
        run("RegistrationCheck", "--native-packaged", installation, "native")
        run("PackagedFourOriginCheck", "batch-g-confirm", installation)
        run("PackagedOpenApiCheck", "submit", installation)
        run("PackagedFourOriginCheck", "batch-g-confirm-openapi", installation)
        run("PackagedFourOriginCheck", "batch-g", installation)
        sys.exit(0)
    if os.getenv("AR72_BATCH") == "F":
        run("RegistrationCheck", "--native-packaged", installation, "native")
        run("PackagedFourOriginCheck", "pending", installation, "NATIVE", 0)
        run("PackagedFourOriginCheck", "confirm", installation, "NATIVE", 0)
        document = installation / "openapi.json"
        card = json.loads(document.read_text(encoding="utf-8"))
        sibling = copy.deepcopy(card["paths"]["/work"]["post"])
        sibling["operationId"] = "orchestrateInternalWork"
        card["paths"]["/archive"] = {"post": sibling}
        document.write_text(json.dumps(card), encoding="utf-8")
        run("PackagedOpenApiCheck", "submit", installation)
        run("PackagedFourOriginCheck", "batch-f", installation)
        sys.exit(0)
    policy_digest = hashlib.sha256((installation / "karabakom.yaml").read_bytes()).hexdigest()
    run("RegistrationCheck", "--native-packaged", installation, "native")
    if hashlib.sha256((installation / "karabakom.yaml").read_bytes()).hexdigest() != policy_digest:
        raise AssertionError("Native registration changed authorization configuration")
    run("PackagedFourOriginCheck", "pending", installation, "NATIVE", 0)
    run("PackagedFourOriginCheck", "confirm", installation, "NATIVE", 0)
    for count, (origin, provider) in enumerate((("OPENAPI", "PackagedOpenApiCheck"),
                                                ("MCP", "PackagedMcpCheck"),
                                                ("A2A", "PackagedA2aCheck")), start=1):
        run(provider, "submit", installation)
        if hashlib.sha256((installation / "karabakom.yaml").read_bytes()).hexdigest() != policy_digest:
            raise AssertionError(f"{origin} registration changed authorization configuration")
        run("PackagedFourOriginCheck", "pending", installation, origin, count)
        run("PackagedFourOriginCheck", "confirm", installation, origin, count)
    if hashlib.sha256((installation / "karabakom.yaml").read_bytes()).hexdigest() != policy_digest:
        raise AssertionError("Governed lifecycle changed authorization configuration")
    if os.getenv("AR72_BATCH") == "CP5A":
        run("PackagedFourOriginCheck", "cp5-policy", installation)
        sys.exit(0)
    if os.getenv("AR72_BATCH") == "CP5B":
        run("PackagedFourOriginCheck", "cp5-technical", installation)
        sys.exit(0)
    if os.getenv("AR72_BATCH") == "CP5C":
        run("PackagedFourOriginCheck", "verify", installation)
        run("PackagedFourOriginCheck", "cp5-isolation", installation)
        sys.exit(0)
    if os.getenv("AR72_BATCH") == "CP5D":
        run("PackagedFourOriginCheck", "cp5-index-audit", installation)
        sys.exit(0)
    if os.getenv("AR72_BATCH") in ("A", "B", "C", "E"):
        run("PackagedFourOriginCheck", "batch-a", installation)
        if os.getenv("AR72_BATCH") == "B":
            run("PackagedFourOriginCheck", "batch-b", installation)
        if os.getenv("AR72_BATCH") == "C":
            run("PackagedFourOriginCheck", "batch-c", installation)
        if os.getenv("AR72_BATCH") == "E":
            run("PackagedFourOriginCheck", "batch-e", installation)
        sys.exit(0)
    if os.getenv("AR72_BATCH") == "N":
        run("PackagedFourOriginCheck", "native-successors", installation)
        sys.exit(0)
    if os.getenv("AR72_BATCH") == "D":
        run("PackagedFourOriginCheck", "batch-d", installation)
        sys.exit(0)
    run("PackagedFourOriginCheck", "verify", installation)
    run("PackagedFourOriginCheck", "unchanged", installation)
    run("PackagedFourOriginCheck", "availability", installation)
    run("PackagedFourOriginCheck", "negative", installation)
