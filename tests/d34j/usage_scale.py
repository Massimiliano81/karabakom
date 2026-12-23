# SPDX-License-Identifier: Apache-2.0
"""Run the isolated TLS scale probe from the repository root after reactor tests."""
from pathlib import Path
import os
import sys
import subprocess
import tempfile
import xml.etree.ElementTree as ET

server = Path("libraries/karabakom-server")
report = next((server/"target/surefire-reports").glob("*RegistryTest.xml"))
cp = next(p.get("value") for p in ET.parse(report).iter("property") if p.get("name") == "java.class.path")
source = (server/"src/test/java/org/karabakom/registration/AiTlsTest.java").read_text(encoding="utf-8")


def replace(start, end, value):
    global source
    i = source.index(start)
    source = source[:i] + value + source[source.index(end, i):]


replace("final class AiTlsTest {", "private record Configured", """
import org.karabakom.registry.UsageScale;
final class AiTlsTest {
    public static void main(String[] args) throws Exception {
        new AiTlsTest().privateGateway(Path.of(args[0]));
    }
    """)
replace('assertEquals("TLS", new AiTransport()', 'try (var fixture = new AiFixture(temp))', '')
replace("classifications.incrementAndGet();", "reply = new com.google.gson.Gson()", """
                    UsageScale.record(body);
                    String choice = new com.google.gson.Gson().toJson(List.of(
                        Map.of("target","t0","candidate","t0c0","outcome","MATCH","explanation","Schedules work."),
                        Map.of("target","t1","candidate","t1c0","outcome","MATCH","explanation","Measures duration.")));
                    """)
replace("var original = configure", "timeout.countDown();\n            resume", """
                    configure(providers,base,pin,admin);
                    var b = providers.binding().orElseThrow();
                    UsageScale.run(b.policy(),b.target(),b.inference(),
                            () -> providers.semanticTarget(b.policy(),b.fence()),b.capacity(),b.revision(),b.fence(),
                            () -> providers.execute("usage","",-1,new JsonObject(),admin));
                }
            }
        } finally {
            """)
source = source.replace("import static org.karabakom.registry.SyntheticProjection.request;","").replace('"seconds",10','"seconds",120')
if sys.argv[1:] == ["--memory"]:
    source = source.replace("b.inference()", "UsageScale::simulate").replace(
        "() -> providers.semanticTarget(b.policy(),b.fence())",
        "() -> { b.fence().run(); return Optional.of(b.target()); }")
with tempfile.TemporaryDirectory() as work:
    root = Path(work)
    java = root/"AiTlsTest.java"
    java.write_text(source, encoding="utf-8")
    args = root/"classpath"
    args.write_text('-cp "' + (work + os.pathsep + cp).replace("\\","/") + '"', encoding="utf-8")
    subprocess.run(["javac", "@"+str(args), "-d", work, str(java), "tests/d34j/UsageScale.java"], check=True)
    subprocess.run(["java", "-Xmx768m", "-DshortTls="+str(sys.argv[1:] == ["--short-tls"]), "@"+str(args), "org.karabakom.registration.AiTlsTest", work], check=True)
