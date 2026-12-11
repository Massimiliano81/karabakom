"""Run one packaged Native registration, human confirmation and Discovery lifecycle."""
import os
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
sdk = next((ROOT / "libraries/karabakom-provider-sdk/target").glob("karabakom-provider-sdk-*.jar"))
duration = next((ROOT / "libraries/karabakom-duration/target").glob("karabakom-duration-*.jar"))
gson = next(p for p in dependencies if p.name.startswith("gson-"))


def run(source, *args):
    subprocess.run([JAVA, "-Xmx3g", "-cp", compiled_cp, source.stem, *map(str, args)], cwd=ROOT, check=True)


with tempfile.TemporaryDirectory(prefix="karabakom-native-confirm-") as temporary:
    directory = Path(temporary)
    classes = directory / "classes"
    classes.mkdir()
    subprocess.run([JAVA.with_name("javac"), "-cp", cp, "-d", classes,
                    HERE / "RegistrationCheck.java", HERE / "RegistryCheck.java",
                    HERE / "PackagedNativeCheck.java"], cwd=ROOT, check=True)
    compiled_cp = os.pathsep.join((str(classes), cp))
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
                      SDK_CHECK_TRUST=str(trust), SDK_CHECK_CP=os.pathsep.join(map(str, [sdk, duration, gson])))
    installation = directory / "native"
    driver = HERE / "RegistryCheck.java"
    run(driver, installation, "native-prepare")
    run(HERE / "RegistrationCheck.java", "--native-packaged", installation, "native")
    run(driver, installation, "native-pending")
    run(driver, installation, "native-confirm")
