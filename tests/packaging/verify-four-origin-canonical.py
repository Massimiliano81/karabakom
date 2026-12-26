"""Qualify four independently authenticated origins in one packaged installation."""
import os
import sys
import hashlib
import json
import copy
import shutil
import subprocess
import tempfile
import socket
import time
import uuid
from contextlib import nullcontext
from pathlib import Path
import xml.etree.ElementTree as ET
from reactor_artifacts import library_artifacts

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
artifacts = library_artifacts(ROOT)
artifacts.append(next((ROOT / "ontology/karabakom-ontology/target").glob("karabakom-ontology-*.jar")))
banking_module = os.getenv("R13B_BANKING_MODULE") == "1"
if banking_module:
    os.environ["R13B_COMBINED"] = "1"
sector_fixture = os.getenv("R13B_RETAINED_SECTOR")
combined = os.getenv("R13B_COMBINED") == "1"
if os.getenv("R13B_SECTORS") == "1" or sector_fixture or combined or banking_module:
    for distribution in ("insurance", "fibo", "iof", "saref", "ssn", "bfo", "omg"):
        target = ROOT / "ontology" / f"karabakom-ontology-{distribution}" / "target"
        artifacts.append(next(target.glob(f"karabakom-ontology-{distribution}-*.jar")))
if combined or banking_module:
    for distribution in ("bian","banking-alignments"):
        target = ROOT / "ontology" / f"karabakom-ontology-{distribution}" / "target"
        artifacts.append(next(target.glob(f"karabakom-ontology-{distribution}-*.jar")))
if sector_fixture or combined:
    sys.path.insert(0,str(HERE / "discovery"))
    from qualify import banking_fixture_distribution, duration_classpath, fixture_edition_transition
if sector_fixture:
    sector_fixture = Path(sector_fixture).resolve(strict=True)
    if sector_fixture.name not in ("insurance-published", "manufacturing-published"):
        raise ValueError("Expected the retained AR.7.2 published sector installation")
cp = os.pathsep.join(map(str, [*artifacts, *dependencies]))
gson = next(p for p in dependencies if p.name.startswith("gson-"))
sdk = next((ROOT / "libraries/karabakom-provider-sdk/target").glob("karabakom-provider-sdk-*.jar"))
duration = next((ROOT / "libraries/karabakom-duration/target").glob("karabakom-duration-*.jar"))

benchmark_dir = os.getenv("AR72_CP8_DIR") if os.getenv("AR72_BATCH") == "CP8AREMEDIATION" else None
industrial_dir = os.getenv("D40_INDUSTRIAL_DIR") if (os.getenv("D40_INDUSTRIAL_CHECK") == "1"
                                                   or os.getenv("D40_NATIVE_DEMO") == "1") else None
if industrial_dir and Path(industrial_dir).exists():
    raise RuntimeError("D40 disposable destination already exists")
with (nullcontext(benchmark_dir or industrial_dir) if benchmark_dir or industrial_dir else
      tempfile.TemporaryDirectory(prefix="karabakom-four-origin-")) as temporary:
    directory = Path(temporary)
    directory.mkdir(parents=True, exist_ok=True)
    if combined or sector_fixture and sector_fixture.name == "insurance-published":
        cp += os.pathsep + str(banking_fixture_distribution(directory,"sector-insurance"))
    showcase = "--showcase" in sys.argv
    classes = directory / "classes"
    classes.mkdir(exist_ok=True)
    providers = directory / "providers"
    providers.mkdir(exist_ok=True)
    subprocess.run([JAVA.with_name("javac"), "-cp", cp, "-d", classes,
                    *([HERE / "ShowcaseRuntime.java"] if showcase else []),
                    *[HERE / name for name in ("RegistrationCheck.java", "RegistryCheck.java",
                        "PackagedNativeCheck.java", "PackagedOpenApiCheck.java",
                        "PackagedMcpCheck.java", "PackagedA2aCheck.java",
                        "PackagedFourOriginCheck.java", "PackagedLeaseRecovery.java", "PackagedDiscoveryBounds.java",
                        "PackagedAcquisitionEvidenceCheck.java",
                        "PackagedAcquisitionFailureCheck.java", "PackagedGrantPinCheck.java",
                        "D40ContractSourceCheck.java", "D40IndustrialCatalog.java",
                        "D40IndustrialFixture.java", "D40NativeFixture.java", "D40RuntimeControl.java")]], cwd=ROOT, check=True)
    subprocess.run([JAVA.with_name("javac"), "-cp", str(gson), "-d", providers,
                    *[HERE / name for name in ("PackagedOpenApiProvider.java",
                        "PackagedMcpProvider.java", "PackagedA2aProvider.java",
                        "PackagedProtocolSource.java")]], cwd=ROOT, check=True)
    compiled = os.pathsep.join((str(classes), cp))
    provider_cp = os.pathsep.join((str(providers), str(gson)))
    os.environ.update(OPENAPI_PROVIDER_CP=provider_cp, MCP_PROVIDER_CP=provider_cp,
                      A2A_PROVIDER_CP=provider_cp,
                      SDK_CHECK_CP=os.pathsep.join(map(str, [sdk, duration, gson])))
    password = directory / "tls-password"
    if not password.exists():
        password.write_text(os.urandom(24).hex())
    listener = directory / "listener.p12"
    trust = directory / "trust.jks"
    cert = directory / "listener.cer"
    keytool = JAVA.with_name("keytool")
    for args, target, output in [
        (["-genkeypair", "-keyalg", "RSA", "-dname", "CN=localhost",
          "-ext", "SAN=ip:127.0.0.1", "-validity", "2"], listener, listener),
        (["-exportcert", "-file", str(cert)], listener, cert),
        (["-importcert", "-noprompt", "-file", str(cert)], trust, trust),
    ]:
        if not output.exists():
            subprocess.run([keytool, *args, "-alias", "listener", "-keystore", target,
                            "-storetype", "JKS" if target == trust else "PKCS12",
                            "-storepass:file", password], check=True)
    os.environ.update(KARABAKOM_TLS_KEYSTORE=str(listener), KARABAKOM_TLS_PASSWORD_FILE=str(password),
                      SDK_CHECK_TRUST=str(trust), OPENAPI_TRUST_STORE=str(trust),
                      MCP_TRUST_STORE=str(trust), A2A_TRUST_STORE=str(trust))
    installation = directory / "shared"

    showcase_options = []

    def run(main, *args):
        phase_start = time.perf_counter() if os.getenv("AR72_CP8_TIMINGS") else None
        probe = ["-Dkarabakom.discovery.probe=true"] if os.getenv("AR72_CP8_PROBE") and args and args[0] == "cp8-measure" else []
        if os.getenv("AR72_CP8_PROBE_SUMMARY") and args and args[0] == "cp8-measure":
            probe.append("-Dkarabakom.discovery.probe.summary=true")
        if os.getenv("AR72_CP8_ONESHOT") and args and args[0] == "cp8-measure":
            probe.append("-Dkarabakom.cp8.once=true")
        command = [JAVA, "-Xmx3g", *showcase_options, *probe, "-cp", compiled, main, *map(str, args)]
        if os.getenv("AR72_BATCH") in ("CP8A", "CP8A10", "CP8A50", "CP8AREMEDIATION") and args and args[0] == "cp8-measure":
            import psutil
            child = subprocess.Popen(command, cwd=ROOT)
            process = psutil.Process(child.pid)
            peak = 0
            while child.poll() is None:
                try:
                    peak = max(peak, process.memory_info().rss)
                except psutil.NoSuchProcess:
                    break
                time.sleep(0.005)
            if child.wait() != 0:
                raise subprocess.CalledProcessError(child.returncode, command)
            print(f"CP8_A size={args[2]} processRssPeakBytes={peak} psutil={psutil.__version__}", flush=True)
        else:
            subprocess.run(command, cwd=ROOT, check=True)
        if phase_start is not None:
            print(f"CP8_PHASE main={main} action={args[0] if args else ''} "
                  f"origin={args[2] if len(args) > 2 else ''} "
                  f"wallMs={(time.perf_counter() - phase_start) * 1000:.3f}", flush=True)

    if os.getenv("D46_WITNESS_TAMPER_SOURCE"):
        source = Path(os.environ["D46_WITNESS_TAMPER_SOURCE"]).resolve(strict=True)
        archive = source.parent / "d40-industrial.nq"
        original = archive.read_text(encoding="utf-8").splitlines(keepends=True)
        fields = ("effectSubject", "effectSubjectDigest", "effectProvider", "effectCompiledDigest",
                  "effectCompiledOnly", "effectGraphOnly", "effectPublicationPins",
                  "effectPublicationPinsDigest")
        transfer = ROOT / "tools/storage/org/karabakom/tools/StoreTransfer.java"
        for mode, predicate in (("missing-pins", "effectPublicationPinsDigest"),
                                ("altered-pins", "effectPublicationPinsDigest"),
                                ("missing-compiled", "effectCompiledOnly"),
                                ("missing-provider", "effectProvider"), ("old-store", None)):
            rows = original.copy()
            if predicate:
                victim = next(i for i, line in enumerate(rows)
                              if f"<urn:karabakom:storage:{predicate}>" in line)
                if mode == "altered-pins":
                    quote = rows[victim].index('"') + 1
                    rows[victim] = (rows[victim][:quote]
                                    + ("0" if rows[victim][quote] != "0" else "1")
                                    + rows[victim][quote + 1:])
                else:
                    rows.pop(victim)
            else:
                rows = [line for line in rows if not (
                    any(f"<urn:karabakom:storage:{field}>" in line for field in fields)
                    or "registration-inbox:effect-witness-v3>" in line)]
            destination = directory / mode
            shutil.copytree(source, destination, ignore=shutil.ignore_patterns("db"))
            changed = directory / f"{mode}.nq"
            changed.write_text("".join(rows), encoding="utf-8")
            digest = hashlib.sha256(changed.read_bytes()).hexdigest()
            subprocess.run([JAVA, "-Xmx3g", "-cp", compiled, transfer, "restore",
                            destination / "db", changed, digest], cwd=ROOT, check=True)
            result = subprocess.run([JAVA, "-Xmx3g", "-cp", compiled, "D40IndustrialFixture",
                                     "backfill-effects", destination], cwd=ROOT,
                                    capture_output=True, text=True)
            if mode == "old-store":
                if result.returncode or "D46_EFFECT_SUBJECT_BACKFILL" not in result.stdout:
                    raise AssertionError("Old store witness reconstruction failed: "
                                         + result.stdout + result.stderr)
            elif result.returncode == 0 or not any(marker in result.stderr for marker in (
                    "JOURNAL_EFFECT_INCONSISTENT", "Invalid stored effect")):
                raise AssertionError(f"Witness tamper {mode} did not fail closed: "
                                     + result.stdout + result.stderr)
            print(f"D46_WITNESS_RESTORE mode={mode} result="
                  f"{'REBUILT' if mode == 'old-store' else 'FAIL_CLOSED'}", flush=True)
        sys.exit(0)

    if os.getenv("D40_SOURCE_CHECK") == "1":
        run("D40ContractSourceCheck", HERE / "d40-industrial")
        sys.exit(0)
    if os.getenv("D40_MEASURE_INSTALLATION"):
        action = os.getenv("D40_MEASURE_ACTION", "measure-collection")
        if action in ("providers-rest", "d46-successor-rest", "cp8-providers"):
            os.environ["AR72_BATCH"] = "R13B"
            if action == "providers-rest":
                os.environ["D40_INDUSTRIAL_REST"] = "1"
            run("PackagedFourOriginCheck",action,os.environ["D40_MEASURE_INSTALLATION"])
            sys.exit(0)
        args = (action, os.environ["D40_MEASURE_INSTALLATION"])
        if action == "publish-successor":
            args += (HERE / "d40-industrial",)
        run("D40RuntimeControl" if action.startswith("runtime-") else "D40IndustrialFixture", *args)
        sys.exit(0)
    if os.getenv("D40_CATALOG_CHECK") == "1":
        run("PackagedNativeCheck", "prepare", installation)
        run("D40IndustrialCatalog", installation)
        sys.exit(0)
    if os.getenv("D40_NATIVE_DEMO") == "1":
        run("PackagedNativeCheck", "prepare", installation)
        run("D40IndustrialCatalog", installation)
        run("D40IndustrialFixture", "prepare", installation, HERE / "d40-industrial")
        run("D40NativeFixture", "publish", installation)
        os.environ["AR72_BATCH"] = "R13B"
        run("PackagedFourOriginCheck", "providers-rest", installation)
        run("D40IndustrialFixture", "prepare-runtime-demo", installation)
        print("D40_NATIVE_WEB_DEMO publishedProviders=1", flush=True)
        sys.exit(0)
    if os.getenv("D40_INDUSTRIAL_CHECK") == "1":
        run("PackagedNativeCheck", "prepare", installation)
        if showcase and (os.getenv("D40_INDUSTRIAL_SKIP_SUCCESSOR") != "1"
                         or os.getenv("STUDIO_DEMO_QUEUES") == "1"):
            raise ValueError("Showcase cannot use historical revisions or test queues")
        sources = ROOT / "demo/manufacturing" if showcase else HERE / "d40-industrial"
        overrides = [sources] if showcase else []
        run("D40IndustrialCatalog", installation, *overrides)
        if showcase:
            showcase_options.append("-Dkarabakom.showcase.reviewer=" + str(uuid.uuid4()))
        run("D40IndustrialFixture", "prepare-showcase" if showcase else "prepare", installation, sources)
        run("D40NativeFixture", "publish", installation, *overrides)
        run("D40IndustrialFixture", "publish-imported", installation, sources)
        os.environ["AR72_BATCH"] = "R13B"
        os.environ["D40_INDUSTRIAL_REST"] = "showcase" if showcase else "1"
        run("PackagedFourOriginCheck", "providers-rest", installation)
        run("D40IndustrialFixture", "verify-field-owner-denial", installation)
        run("D40IndustrialFixture", "verify-discovery-before", installation)
        if os.getenv("D40_INDUSTRIAL_SKIP_SUCCESSOR") == "1":
            if os.getenv("AR1012_SCALE") == "1":
                run("D40IndustrialFixture", "measure-collection", installation)
                run("PackagedDiscoveryBounds", installation, "industrial")
            if showcase:
                os.environ["KARABAKOM_TLS_BIND"] = "127.0.0.1"
                run("ShowcaseRuntime", installation, sys.executable)
                run("D40IndustrialFixture", "showcase-queues", installation, sources)
                # The synthetic interactive account must never enter a retained showcase.
                with tempfile.TemporaryDirectory(prefix="studio-read-") as isolated:
                    clone = shutil.copytree(installation, Path(isolated) / "shared")
                    for name in ("listener.cer", "showcase-pins.json"):
                        shutil.copyfile(directory / name, Path(isolated) / name)
                    os.environ["KARABAKOM_DEMO_PROFILE"] = "showcase"
                    sys.path.insert(0, str(ROOT / "tests/studio_demo"))
                    from live import configuration
                    config = clone / "karabakom.yaml"
                    config.write_text(configuration(config.read_text(encoding="utf-8")), encoding="utf-8")
                    run("ShowcaseRuntime", clone, sys.executable, "studio")
            if os.getenv("STUDIO_DEMO_QUEUES") == "1":
                run("D40IndustrialFixture", "studio-queues", installation, HERE / "d40-industrial")
            print("D40_INDUSTRIAL_CAPTURE_FIXTURE publishedOrigins=4 successor=deferred", flush=True)
            sys.exit(0)
        run("D40IndustrialFixture", "publish-successor", installation, HERE / "d40-industrial")
        run("D40IndustrialFixture", "verify-discovery-after", installation)
        collection_probe = subprocess.run([JAVA, "-Xmx3g", "-cp", compiled,
                                      "D40IndustrialFixture", "measure-collection", installation],
                                     cwd=ROOT, capture_output=True, text=True)
        if collection_probe.returncode != 0 or "D40_COLLECTION_MEASURE rows=4" not in collection_probe.stdout:
            raise AssertionError("Successor collection failed: "
                                 + collection_probe.stdout + collection_probe.stderr)
        print(next(line for line in collection_probe.stdout.splitlines()
                   if line.startswith("D40_COLLECTION_MEASURE rows=")), flush=True)
        detail_env = dict(os.environ, D46_SUMMARY="true")
        detail_probe = subprocess.run([JAVA, "-Xmx3g", "-cp", compiled,
                                       "D40IndustrialFixture", "measure-detail", installation],
                                      cwd=ROOT, env=detail_env, capture_output=True, text=True)
        if detail_probe.returncode != 0 or "D40_COLLECTION_MEASURE rows=1 detail=true" not in detail_probe.stdout:
            raise AssertionError("Successor detail header failed: "
                                 + detail_probe.stdout + detail_probe.stderr)
        print(next(line for line in detail_probe.stdout.splitlines()
                   if line.startswith("D40_COLLECTION_MEASURE rows=")), flush=True)
        run("D40IndustrialFixture", "measure-history", installation)
        run("D40IndustrialFixture", "measure-mapping", installation)
        for section in ("capabilities", "contracts", "contracts-functional", "instances"):
            run("D40IndustrialFixture", "measure-core-section", installation, section)
        run("PackagedFourOriginCheck", "d46-successor-rest", installation)
        evidence_command = [JAVA, "-Xmx3g", "-cp", compiled,
                            "D40IndustrialFixture", "verify-evidence"]
        def evidence_lines(path):
            output = subprocess.check_output([*evidence_command, path], cwd=ROOT, text=True)
            return sorted(line for line in output.splitlines() if line.startswith("D40_EVIDENCE_INTEGRITY"))
        if os.getenv("R14_APPROVALS_DEMO") == "1":
            run("D40IndustrialFixture", "approvals-demo", installation, HERE / "d40-industrial")
        before = evidence_lines(installation)
        transfer = [JAVA, "-Xmx3g", "-cp", compiled,
                    ROOT / "tools/storage/org/karabakom/tools/StoreTransfer.java"]
        archive = directory / "d40-industrial.nq"
        digest = subprocess.check_output([*transfer, "export", installation / "db", archive],
                                         cwd=ROOT, text=True).strip()
        encoded_rows = [line for line in archive.read_text(encoding="utf-8").splitlines()
                        if "gzip+base64:v1:" in line]
        if len(encoded_rows) < 3 or any(len(row) > 132000 for row in encoded_rows):
            raise AssertionError("Expected bounded compressed qualification records for imported origins")
        print(f"D40_EVIDENCE_STORAGE compressedRows={len(encoded_rows)} "
              f"largestRowChars={max(map(len, encoded_rows))}", flush=True)
        subprocess.run([*transfer, "verify", installation / "db", archive, digest], cwd=ROOT, check=True)
        restored = directory / "d40-restored"
        shutil.copytree(installation, restored, ignore=shutil.ignore_patterns("db"))
        subprocess.run([*transfer, "restore", restored / "db", archive, digest], cwd=ROOT, check=True)
        subprocess.run([*transfer, "verify", restored / "db", archive, digest], cwd=ROOT, check=True)
        after = evidence_lines(restored)
        if before != after or len(before) != 5:
            raise AssertionError("Industrial qualification evidence changed across cold restore")
        print("\n".join(before), flush=True)
        print("D40_EVIDENCE_RESTORE revisions=5 exactText=PASS dataset=PASS", flush=True)
        if os.getenv("R14_APPROVALS_DEMO") == "1":
            run("D40IndustrialFixture", "verify-approvals", restored)
        sys.exit(0)

    if sector_fixture:
        shutil.copytree(sector_fixture,installation)
        sector = sector_fixture.name.split("-")[0]
        run("PackagedFourOriginCheck","retained-sector-rest",installation,sector)
        if os.getenv("R13B_EDITION") == "1":
            transfer = ROOT / "tools/storage/org/karabakom/tools/StoreTransfer.java"
            archive = directory / "original.nq"
            digest = subprocess.check_output([JAVA,"-cp",compiled,transfer,"export",
                                              installation / "db",archive],text=True).strip()
            upgraded = directory / "upgraded"
            shutil.copytree(sector_fixture,upgraded,ignore=shutil.ignore_patterns("db","karabakom.lock.json"))
            config = upgraded / "karabakom.yaml"
            config.write_text(config.read_text().replace('vocabulary-version: "0.1','vocabulary-version: "0.2'))
            compiled = duration_classpath(compiled)
            setup = [JAVA,"-cp",compiled,"org.karabakom.setup.Setup"]
            subprocess.run([*setup,"apply","--config-dir",upgraded],check=True)
            old_identity = json.loads((installation / "karabakom.lock.json").read_bytes())["compositionIdentity"]
            new_identity = subprocess.check_output([*setup,"verify","--config-dir",upgraded],text=True).strip()
            transition = fixture_edition_transition(directory,old_identity,new_identity)
            subprocess.run([JAVA,"-cp",str(transition)+os.pathsep+compiled,
                            transfer.with_name("DurationEditionTransfer.java"),upgraded,archive,digest],check=True)
            after = directory / "upgraded.nq"
            subprocess.run([JAVA,"-cp",compiled,transfer,"export",upgraded / "db",after],check=True)
            subprocess.run([JAVA,"-cp",compiled,HERE / "DurationEditionCheck.java",archive,after],check=True)
            print(f"R13B_EDITION original={old_identity} installed={new_identity} archiveSha256={digest}",flush=True)
            run("PackagedFourOriginCheck","retained-sector-rest",upgraded,sector+"-historical")
        sys.exit(0)
    if combined or banking_module:
        installation.mkdir()
        sectors = ("banking",) if banking_module else ("insurance",)
        intent = (ROOT / "config/banking.yaml").read_text()
        intent = intent.replace("    alignments:", """      insurance: {entry: iro-core, release: "0.1.0"}
      sector-insurance-fixture: {}
    alignments:""")
        grants = ["urn:karabakom:catalog:standard-read"] + [
            "urn:karabakom:catalog:namespace:" + hashlib.sha256(f"urn:fixture:{s}:qualification:".encode()).hexdigest()
            for s in sectors]
        security = (ROOT / "config/security.example.yaml").read_text().split("  security:",1)[1]
        header, provider = security.split("        native:",1)
        provider = provider.split("      # Human grants",1)[0].replace('"registration:context:read"',
                                                                      '"registration:context:read", "runtime:register"')
        config = installation / "karabakom.yaml"
        config.write_text(intent + "  persistence: {version: 1, type: tdb2, directory: db}\n"
            + "  security:" + header.replace("      providers:",
                "      operators:\n        steward: {permissions: ['registry:read','registry:declaration'], resources: "
                + json.dumps(grants) + "}\n      providers:")
            + "".join("        " + s + ":" + provider.replace("native",s) for s in sectors))
        store = HERE / "discovery/QualificationStore.java"
        run(store,installation)
        credential = subprocess.check_output([JAVA,"-Dqualification.issuer=https://identity.example.org/machines",
            "-Dqualification.audience=karabakom","-cp",compiled,HERE / "discovery/ProofCredentials.java",
            installation / "public-keys.json","steward","registry:read registry:declaration"],text=True)
        for sector in sectors:
            subprocess.run([JAVA,"-Xmx3g","-cp",compiled,store,installation,"sector-catalog:"+sector],
                           input=credential,text=True,check=True)
        run("RegistrationCheck","--sector-contracts",installation,*sectors)
        run("RegistryCheck",installation,"sector-publish",*sectors)
        with config.open("a") as out:
            out.write("\n  runtime: {version: 1, enabled: true}\n")
        run("org.karabakom.setup.Setup","apply","--config-dir",installation)
        os.environ["AR72_BATCH"] = "R13B"
        run("PackagedFourOriginCheck","retained-sector-rest",installation,
            "banking-module" if banking_module else "combined")
        sys.exit(0)
    if not benchmark_dir or not (installation / "karabakom.yaml").exists():
        run("PackagedFourOriginCheck", "prepare", installation)
    if os.getenv("AR72_BATCH") == "R13B":
        if os.getenv("R13B_RESPONSE_SIZE") == "1":
            run("PackagedFourOriginCheck", "prepare-response-size", installation)
            run("RegistrationCheck", "--native-packaged", installation, "native")
            run("PackagedFourOriginCheck", "confirm", installation, "NATIVE", 0)
            run("PackagedFourOriginCheck", "publish-response-size", installation)
            run("PackagedFourOriginCheck", "providers-rest", installation)
            sys.exit(0)
        if os.getenv("R13B_SECTORS") == "1":
            run("PackagedFourOriginCheck", "providers-rest", installation)
            sys.exit(0)
        run("RegistrationCheck", "--native-packaged", installation, "native")
        for count, (origin, provider) in enumerate((("NATIVE", None), ("OPENAPI", "PackagedOpenApiCheck"),
                                                   ("MCP", "PackagedMcpCheck"), ("A2A", "PackagedA2aCheck"))):
            if provider:
                run(provider, "submit", installation)
            run("PackagedFourOriginCheck", "pending", installation, origin, count)
            run("PackagedFourOriginCheck", "confirm", installation, origin, count)
        if os.getenv("D40_SUPERSESSION_ONLY"):
            if os.getenv("D40_SUPERSESSION_ONLY") == "native":
                run("PackagedFourOriginCheck", "native-successors", installation)
            else:
                run("PackagedFourOriginCheck", "batch-b", installation)
            sys.exit(0)
        digest_only = os.getenv("D36B_DIGEST_ONLY") == "1"
        retained_run = os.getenv("R13B_RETAINED") == "1" or digest_only
        fanout_run = os.getenv("R13B_FANOUT") == "1"
        if retained_run or fanout_run:
            transfer = [JAVA, "-Xmx3g", "-cp", compiled,
                        ROOT / "tools/storage/org/karabakom/tools/StoreTransfer.java"]
            archive = directory / "with-effects.nq"
            subprocess.run([*transfer, "export", installation / "db", archive], check=True)
            private_effect_predicates = {
                f"<urn:karabakom:storage:{name}>".encode("ascii")
                for name in ("effectComplete", "effectGeneration", "effectBookmark", "effectSnapshot",
                             "effectGraph", "effectRevision", "effectOfferingRevision", "effectSource")
            }
            retained = directory / "fixture-restore.nq"
            rows = archive.read_bytes().splitlines(keepends=True)
            if retained_run:
                rows = [line for line in rows if line.split(b" ", 2)[1] not in private_effect_predicates]
            if digest_only:
                rows = [line for line in rows
                        if line.split(b" ", 2)[1] != b"<urn:karabakom:storage:originalEvidence>"]
            if fanout_run:
                # Exercise the actual indexed iterator at the hard work bound without
                # running an unrelated mass registration and semantic-matching campaign.
                a2a = next(line.split(b" ", 1)[0] for line in rows
                           if b" <urn:karabakom:storage:effectSource> <urn:fixture:a2a:source> " in line)
                rows.extend(a2a + f" <urn:karabakom:storage:effectOfferingRevision> <urn:fanout:offering:{n}> "
                            f"<urn:karabakom:storage:registration-inbox> .\n".encode("ascii")
                            for n in range(10_001))
            retained.write_bytes(b"".join(rows))
            digest = hashlib.sha256(retained.read_bytes()).hexdigest()
            restored = directory / "restored"
            shutil.copytree(installation, restored, ignore=shutil.ignore_patterns("db"))
            subprocess.run([*transfer, "restore", restored / "db", retained, digest], check=True)
            subprocess.run([*transfer, "verify", restored / "db", retained, digest], check=True)
            installation = restored
        run("PackagedFourOriginCheck", "providers-rest", installation)
        if os.getenv("D40_RACE_CHECK") == "1":
            run("PackagedFourOriginCheck", "d40-projection-revocation", installation)
            run("PackagedFourOriginCheck", "d40-projection-publication-change", installation)
        if os.getenv("D36B_KEEP_DIR"):
            retained = Path(os.environ["D36B_KEEP_DIR"]).resolve()
            if retained.exists():
                raise RuntimeError("D36B qualification destination already exists")
            retained.parent.mkdir(parents=True, exist_ok=True)
            shutil.copytree(directory, retained)
            print(f"D36B_RETAINED_FIXTURE {retained}", flush=True)
        sys.exit(0)
    if os.getenv("AR72_BATCH") in ("CP6B", "CP6C", "CP6D", "CP6E", "CP7AC"):
        mcp_document = installation / "mcp.json"
        mcp_catalog = json.loads(mcp_document.read_text(encoding="utf-8"))
        listing = json.loads(mcp_catalog["page0"])
        first_page = copy.deepcopy(listing)
        first_page["result"]["tools"] = []
        first_page["result"]["nextCursor"] = "next"
        mcp_catalog["page0"] = json.dumps(first_page)
        mcp_catalog["page1"] = json.dumps(listing)
        mcp_document.write_text(json.dumps(mcp_catalog), encoding="utf-8")
        addresses = socket.gethostbyname_ex(socket.gethostname())[2]
        private = next((address for address in addresses if address.startswith("192.168.")),
                       next((address for address in addresses if address.startswith("172.")), None))
        if private is None:
            raise RuntimeError("Private fixture address required for pinned acquisition")
        with socket.socket() as reserve:
            reserve.bind((private, 0))
            source_port = reserve.getsockname()[1]
        source_password = installation / "source-password"
        source_password.write_text(os.urandom(24).hex())
        source_store = installation / "source.p12"
        source_cert = installation / "source.cer"
        subprocess.run([keytool, "-genkeypair", "-alias", "source", "-keyalg", "RSA",
                        "-dname", "CN=protocol.fixture", "-ext", "SAN=ip:" + private,
                        "-validity", "2", "-keystore", source_store, "-storetype", "PKCS12",
                        "-storepass:file", source_password], check=True)
        subprocess.run([keytool, "-exportcert", "-alias", "source", "-file", source_cert,
                        "-keystore", source_store, "-storepass:file", source_password], check=True)
        os.environ["CP6_SOURCE_TOKEN"] = os.urandom(24).hex()
        grants = []
        for origin, path in (("openapi", "/openapi"), ("mcp", "/mcp"),
                             ("a2a", "/.well-known/agent-card.json")):
            source_file = installation / (origin + "-source.json")
            original_source = source_file.read_bytes()
            source = json.loads(original_source)
            destination = f"https://{private}:{source_port}{path}"
            credential = "CP6_SOURCE_TOKEN" if origin == "openapi" else ""
            policy = "\n".join((destination, private, hashlib.sha256(source_cert.read_bytes()).hexdigest(),
                                credential))
            source["acquisitionPolicyDigest"] = hashlib.sha256(policy.encode("utf-8")).hexdigest()
            revised_source = json.dumps(source, separators=(",", ":")).encode("utf-8")
            source_file.write_bytes(revised_source)
            yaml_path = installation / "karabakom.yaml"
            yaml = yaml_path.read_text(encoding="utf-8")
            old_pin = hashlib.sha256(original_source).hexdigest()
            if yaml.count(old_pin) != 1:
                raise AssertionError("Expected one installed source pin")
            yaml_path.write_text(yaml.replace(old_pin, hashlib.sha256(revised_source).hexdigest()), encoding="utf-8")
            entry = {"source": source,
                     "destination": destination,
                     "peers": [private], "trustCertificate": str(source_cert)}
            if origin == "openapi":
                entry["credentialEnvironment"] = "CP6_SOURCE_TOKEN"
            grants.append(entry)
        (installation / "acquisition-sources.json").write_text(json.dumps({"sources": grants}))
        source_process = subprocess.Popen([JAVA, "-cp", provider_cp, "PackagedProtocolSource",
                                           str(installation), private, str(source_port)], cwd=ROOT)
        try:
            for attempt in range(100):
                try:
                    with socket.create_connection((private, source_port), timeout=0.2):
                        break
                except OSError:
                    if source_process.poll() is not None:
                        raise RuntimeError("Protocol source exited before readiness")
                    time.sleep(0.1)
            else:
                raise RuntimeError("Protocol source unavailable")
            run("RegistrationCheck", "--native-packaged", installation, "native")
            run("PackagedFourOriginCheck", "pending", installation, "NATIVE", 0)
            run("PackagedFourOriginCheck", "confirm", installation, "NATIVE", 0)
            origins = ("OPENAPI", "MCP", "A2A")
            limit = {"CP6B": 1, "CP6C": 2, "CP6D": 3, "CP6E": 3, "CP7AC": 3}[os.getenv("AR72_BATCH")]
            for count, origin in enumerate(origins[:limit], start=1):
                run({"OPENAPI": "PackagedOpenApiCheck", "MCP": "PackagedMcpCheck",
                     "A2A": "PackagedA2aCheck"}[origin], "acquire", installation)
                run("PackagedAcquisitionEvidenceCheck", installation, origin)
                run("PackagedFourOriginCheck", "pending", installation, origin, count)
                run("PackagedFourOriginCheck", "confirm", installation, origin, count)
            if os.getenv("AR72_BATCH") in ("CP6C", "CP6E", "CP7AC"):
                document = installation / "mcp.json"
                catalog = json.loads(document.read_text(encoding="utf-8"))
                page = json.loads(catalog["page1"])
                tool = page["result"]["tools"][0]
                supplement = {"skillId": tool["name"], "schemaDialect": "json-schema-2020-12",
                              "inputSchema": tool["inputSchema"], "outputSchema": tool.pop("outputSchema")}
                (installation / "mcp-supplement.json").write_text(json.dumps(supplement), encoding="utf-8")
                catalog["page1"] = json.dumps(page)
                document.write_text(json.dumps(catalog), encoding="utf-8")
                run("PackagedMcpCheck", "acquire-incomplete", installation)
                run("PackagedAcquisitionEvidenceCheck", installation, "MCP", "incomplete")
                if os.getenv("AR72_BATCH") == "CP7AC":
                    run("PackagedMcpCheck", "acquire-triage", installation)
                    run("PackagedAcquisitionEvidenceCheck", installation, "MCP", "triage")
            if limit == 3:
                run("PackagedFourOriginCheck", "verify", installation)
            if os.getenv("AR72_BATCH") == "CP7AC":
                # Each run above opens the same store in a fresh JVM after its predecessor exits.
                run("PackagedFourOriginCheck", "cp5-index-audit", installation)
                run("PackagedFourOriginCheck", "cp7-pending", installation)
                run("PackagedFourOriginCheck", "cp7-state-capture", installation)
                run("PackagedFourOriginCheck", "cp7-lease-start", installation)
                run("PackagedFourOriginCheck", "cp7-lease-restart", installation)
                run("PackagedFourOriginCheck", "cp7-state-verify", installation)
                run("PackagedFourOriginCheck", "cp7-index", installation)
                for origin in ("OPENAPI", "MCP", "A2A"):
                    run("PackagedAcquisitionEvidenceCheck", installation, origin)
                run("PackagedAcquisitionEvidenceCheck", installation, "MCP", "incomplete")
                run("PackagedAcquisitionEvidenceCheck", installation, "MCP", "triage")
                transfer = [JAVA, "-Xmx3g", "-cp", compiled,
                            ROOT / "tools/storage/org/karabakom/tools/StoreTransfer.java"]
                archive = directory / "four-origin.nq"
                source_db = installation / "db"
                digest = subprocess.check_output([*transfer, "export", source_db, archive], text=True).strip()
                subprocess.run([*transfer, "verify", source_db, archive, digest], check=True)
                def restore_copy(target, selected_archive=archive, selected_digest=digest):
                    shutil.copytree(installation, target, ignore=shutil.ignore_patterns("db"))
                    grants_file = target / "acquisition-sources.json"
                    grant_config = json.loads(grants_file.read_text(encoding="utf-8"))
                    for grant in grant_config["sources"]:
                        grant["trustCertificate"] = str(target / "source.cer")
                    grants_file.write_text(json.dumps(grant_config), encoding="utf-8")
                    subprocess.run([*transfer, "restore", target / "db", selected_archive, selected_digest], check=True)
                    subprocess.run([*transfer, "verify", target / "db", selected_archive, selected_digest], check=True)

                restored = directory / "restored"
                restore_copy(restored)
                run("PackagedFourOriginCheck", "verify", restored)
                run("PackagedFourOriginCheck", "cp7-state-verify", restored)
                run("PackagedFourOriginCheck", "cp7-lease-restart", restored)
                run("PackagedFourOriginCheck", "cp7-index", restored)
                for origin in ("OPENAPI", "MCP", "A2A"):
                    run("PackagedAcquisitionEvidenceCheck", restored, origin)
                run("PackagedAcquisitionEvidenceCheck", restored, "MCP", "incomplete")
                run("PackagedAcquisitionEvidenceCheck", restored, "MCP", "triage")
                run("PackagedFourOriginCheck", "cp7-complete", restored)
                if os.getenv("AR72_CP9_PREINDEX"):
                    marker = b"<urn:karabakom:storage:registration-inbox:published-source:"
                    lines = archive.read_bytes().splitlines(keepends=True)
                    source_rows = {line.split(b">", 1)[0] for line in lines if line.startswith(marker)}
                    expected_rows = {marker + str(uuid.UUID(bytes=hashlib.md5(
                        source.encode("utf-8")).digest(), version=3)).encode("ascii")
                        for source in ("urn:fixture:openapi:source", "urn:fixture:mcp:source",
                                       "urn:fixture:a2a:source")}
                    if source_rows != expected_rows:
                        raise AssertionError("Expected the three exact technical source-index subjects")
                    prior = [line for line in lines if not line.startswith(marker)]
                    if len(lines) - len(prior) < 3:
                        raise AssertionError("Expected published-source index rows in current archive")
                    preindex_archive = directory / "four-origin-preindex.nq"
                    preindex_archive.write_bytes(b"".join(prior))
                    preindex_digest = hashlib.sha256(preindex_archive.read_bytes()).hexdigest()
                    preindex = directory / "preindex"
                    restore_copy(preindex, preindex_archive, preindex_digest)
                    run("PackagedFourOriginCheck", "verify", preindex)
                    run("PackagedFourOriginCheck", "cp7-index", preindex)
                    run("PackagedFourOriginCheck", "cp7-complete", preindex)
                    run("PackagedFourOriginCheck", "cp7-index", preindex)
                    after = directory / "four-origin-backfilled.nq"
                    subprocess.check_output([*transfer, "export", preindex / "db", after], text=True)
                    backfilled = {line.split(b">", 1)[0] for line in after.read_bytes().splitlines()
                                  if line.startswith(marker)}
                    if backfilled != {marker + str(uuid.UUID(bytes=hashlib.md5(
                            b"urn:fixture:openapi:source").digest(), version=3)).encode("ascii")}:
                        raise AssertionError("OpenAPI publication did not backfill only its source index")
                    print("CP9 PREINDEX fallback and publication backfill verified", flush=True)
                interrupted = directory / "interrupted"
                restore_copy(interrupted)
                run("PackagedFourOriginCheck", "cp7-state-verify", interrupted)
                run("PackagedFourOriginCheck", "cp7-interrupt", interrupted)
                run("PackagedFourOriginCheck", "cp7-reconcile", interrupted)
                print("CP7 AC cold restore verified in separate installation", flush=True)
            if os.getenv("AR72_BATCH") == "CP6E":
                source_process.terminate()
                source_process.wait(timeout=15)
                run("PackagedAcquisitionFailureCheck", installation)
                run("PackagedFourOriginCheck", "verify", installation)
                grant_file = installation / "acquisition-sources.json"
                approved_grants = grant_file.read_bytes()
                changed = json.loads(approved_grants)
                changed["sources"][0]["destination"] = changed["sources"][0]["destination"] + "-changed"
                grant_file.write_text(json.dumps(changed), encoding="utf-8")
                try:
                    run("PackagedGrantPinCheck", installation)
                finally:
                    grant_file.write_bytes(approved_grants)
                run("PackagedFourOriginCheck", "verify", installation)
        finally:
            source_process.terminate()
            try:
                source_process.wait(timeout=15)
            except subprocess.TimeoutExpired:
                source_process.kill()
                source_process.wait()
        sys.exit(0)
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
    size_file = installation / "cp8-populated-size"
    if not benchmark_dir or not size_file.exists():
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
        if benchmark_dir:
            size_file.write_text("4", encoding="ascii")
    if hashlib.sha256((installation / "karabakom.yaml").read_bytes()).hexdigest() != policy_digest:
        raise AssertionError("Governed lifecycle changed authorization configuration")
    if os.getenv("D40_SUPERSESSION_ONLY"):
        if os.getenv("D40_SUPERSESSION_ONLY") == "native":
            run("PackagedFourOriginCheck", "native-successors", installation)
        else:
            run("PackagedFourOriginCheck", "batch-b", installation)
        sys.exit(0)
    if benchmark_dir and os.getenv("AR72_CP8_RACE"):
        run("PackagedFourOriginCheck", "cp8-race", installation)
        sys.exit(0)
    if benchmark_dir and os.getenv("AR72_CP8_PROVIDER_ONLY"):
        run("PackagedFourOriginCheck", "cp8-providers", installation)
        sys.exit(0)
    if os.getenv("AR72_BATCH") in ("CP8A", "CP8A10", "CP8A50", "CP8AREMEDIATION"):
        previous = int(size_file.read_text(encoding="ascii")) if benchmark_dir else 4
        measured_file = installation / "cp8-measured-size"
        measured = int(measured_file.read_text(encoding="ascii")) if benchmark_dir and measured_file.exists() else 0
        sizes = ((10,) if os.getenv("AR72_BATCH") == "CP8A10" else
                 (10, 50, 100, 250) if os.getenv("AR72_BATCH") == "CP8AREMEDIATION" else (10, 50))
        if os.getenv("D46_CP8_SIZES"):
            sizes = tuple(int(value) for value in os.environ["D46_CP8_SIZES"].split(","))
        for size in sizes:
            if size < previous:
                continue
            if size > previous:
                run("PackagedFourOriginCheck", "cp8-populate", installation, previous, size)
                if benchmark_dir:
                    size_file.write_text(str(size), encoding="ascii")
            if size == 10 and os.getenv("AR72_CP8_SKIP_SMALL"):
                previous = size
                continue
            if size <= measured and os.getenv("AR72_CP8_SKIP_MEASURED"):
                previous = size
                continue
            if os.getenv("D46_CP8_PROVIDER_CHARACTERIZE"):
                run("PackagedFourOriginCheck", "cp8-providers", installation)
            if not os.getenv("D46_CP8_SKIP_DISCOVERY"):
                run("PackagedFourOriginCheck", "cp8-measure", installation, size)
            if benchmark_dir and not os.getenv("AR72_CP8_ONESHOT"):
                measured_file.write_text(str(size), encoding="ascii")
            if os.getenv("AR72_CP8_STOP_AFTER") == str(size):
                sys.exit(0)
            previous = size
        sys.exit(0)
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
    if os.getenv("AR72_BATCH") is None:
        run("PackagedFourOriginCheck", "exact-replay", installation)
    run("PackagedFourOriginCheck", "unchanged", installation)

    def run_listener(isolated, stages):
        with socket.socket() as rest, socket.socket() as mcp:
            rest.bind(("127.0.0.1", 0))
            mcp.bind(("127.0.0.1", 0))
            port, mcp_port = rest.getsockname()[1], mcp.getsockname()[1]
        resource = f"https://127.0.0.1:{mcp_port}/catalog/mcp"
        config = isolated / "karabakom.yaml"
        config.write_text(config.read_text(encoding="utf-8")
                          + f'\n  mcp: {{version: 1, enabled: true, port: {mcp_port}, endpoint: /catalog/mcp, '
                            f'resource-uri: "{resource}"}}\n', encoding="utf-8")
        os.environ["KARABAKOM_TLS_BIND"] = "127.0.0.1"
        for stage in stages:
            run("PackagedLeaseRecovery", isolated, port, resource, stage)

    if os.getenv("AR1012_SCALE") == "1":
        scaled = directory / "discovery-scale"
        shutil.copytree(installation, scaled)
        config = scaled / "karabakom.yaml"
        source = config.read_text(encoding="utf-8").replace(", deadline-millis: 2000", "")
        config.write_text(source, encoding="utf-8")
        run("PackagedDiscoveryBounds", scaled, "join")
        run("PackagedFourOriginCheck", "cp8-populate", scaled, 4, 33)
        run("PackagedDiscoveryBounds", scaled, "page")
        run_listener(scaled, ("scale",))
        config.write_text(source.replace("discovery: {version: 1, enabled: true}",
                                         "discovery: {version: 1, enabled: true, max-candidates: 3}"), encoding="utf-8")
        run_listener(scaled, ("limit",))

    run("PackagedFourOriginCheck", "availability", installation)
    run("PackagedFourOriginCheck", "negative", installation)
    if os.getenv("AR1012_RECOVERY") == "1":
        isolated = directory / "lease-recovery"
        shutil.copytree(installation, isolated)
        config = isolated / "karabakom.yaml"
        runtime = "  runtime: {version: 1, enabled: true,"
        source = config.read_text(encoding="utf-8")
        source = "\n".join(line.replace('resources: [', 'resources: ["urn:fixture:work:ArchiveInternalWork",')
                           if line.startswith("        search: {") else line for line in source.splitlines())
        if source.count(runtime) != 1:
            raise AssertionError("Missing runtime configuration")
        config.write_text(source.replace(runtime, runtime + " lease-seconds: 7, heartbeat-seconds: 2,"), encoding="utf-8")
        run_listener(isolated, ("expiry", "restart", "withdrawn"))
