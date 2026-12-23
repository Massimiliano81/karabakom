# SPDX-License-Identifier: Apache-2.0
"""Exercise discovery at the assisted fixture's publication boundary in a disposable copy.
Run from the root after the server suite with JDK 27. No external inference.
"""
import os
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET

server = Path("libraries/karabakom-server")
report = next((server/"target/surefire-reports").glob("*AiProvidersTest.xml"))
cp = next(p.get("value") for p in ET.parse(report).iter("property") if p.get("name")=="java.class.path")
s = next((server/"src/test").rglob("RegistryTest.java")).read_text(encoding="utf8")
point = "UUID publishedHead = reopened.current().id();"
if s.count(point) != 1:
    raise ValueError("publication fixture changed")
start = s.index('void assistedRegistrationRestart(')
end = s.index('var startReview =',start)
fixture = s[start:end]
fixture = fixture.replace("'registry:read','registry:approve']", "'registry:read','registry:approve','registry:reject']")
fixture = fixture.replace('"registry:read registry:approve"', '"registry:read registry:approve registry:reject"')
s = s[:start]+fixture+"""
                    if (directory.getFileName().toString().startsWith("reject")) {
                        assertThrows(IllegalArgumentException.class, () -> registry.rejectQualification(
                                reviewer,id,q.id(),digest," ",UUID.randomUUID()));
                        UUID before = reopened.current().id();
                        registry.rejectQualification(reviewer,id,q.id(),digest,"Incorrect business meaning",UUID.randomUUID());
                        assertEquals(before,reopened.current().id());
                        assertEquals("REJECTED",reopened.latest(id).orElseThrow().state());
                        assertTrue(reopened.confirmation(id).isEmpty());
                        System.out.println("D34K rejected "+origin);
                        return;
                    }
                    """+s[end:]
query = """
                    List<String> previousIds = null;
                    var search = security.authenticate(issue(key,"search","discovery:read describe:read"),UUID.randomUUID());
                    try (var runtime = new org.karabakom.runtime.RuntimeRegistry(reopened,security,
                            installation.registrationAssignments(),
                            new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                        var discovery = new org.karabakom.discovery.DiscoveryService(reopened,security,runtime,
                                installation.registrationAssignments(),installation.discoveryPolicy().orElseThrow(),registry);
                        var query = new org.karabakom.discovery.DiscoveryService.Request(
                                composition,capability.iri(),16,List.of(),List.of(),Set.of(),true,null);
                        for (int lookupIndex=0;lookupIndex<5;lookupIndex++) {
                            var found = discovery.search(search,query,UUID.randomUUID());
                            var lookupRows = java.util.stream.Stream.concat(
                                    found.compatible().stream(),found.conditional().stream()).toList();
                            var ids = lookupRows.stream().map(row -> row.offering()).toList();
                            assertTrue(ids.contains(offering),origin+" count="+ids.size());
                            assertEquals(ids.size(),new HashSet<>(ids).size());
                            assertTrue(lookupRows.stream().allMatch(row -> row.capability().equals(capability.iri())));
                            if (previousIds != null) assertEquals(previousIds,ids);
                            previousIds = ids;
                            System.out.println("D34K "+origin+" "+lookupIndex+" compatible="+found.compatible().size());
                        }
                    }
"""
s = s.replace(point,point+query)
# The original search principal is deliberately restricted to Native resources.
line = next(line for line in s[s.index("private void nativeAndOpenApi("):].splitlines() if '+ "        search: {enabled:' in line and 'resources: [' in line)
offset = s.index(line,s.index("private void nativeAndOpenApi("))
stop = s.index("}",offset)
entry = s[offset:stop]
extra = entry.replace("search: {","assessment: {").replace("resources: [","resources: ['urn:fixture:openapi:source',")
s = s[:offset]+extra+'}\\n"\n'+s[offset:]
native = 'registry.confirmAssisted(reviewer,id,q.id(),digest,null,null,inspected,UUID.randomUUID());'
if s.count(native) != 1:
    raise ValueError("Native fixture changed")
s = s.replace(native, native+"""
                    String origin = nativeOrigin ? "NATIVE" : "REST";
                    String triples = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                            .getAsJsonObject("publication").get("triples").getAsString();
                    String offering = triples.lines().filter(line -> line.contains("capability/realizesCapability"))
                            .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
""" + query.replace("capability.iri()", "definition.iri()").replace('key,"search"', 'key,"assessment"'))
s = s[:s.rindex("}")]+"""
    static void main(String[] args) throws Exception {
        var internal = new RegistryTest();
        internal.directory = Files.createTempDirectory(Path.of(args[0]),"internal");
        internal.nativeAndOpenApiAssistedQualification();
        for (String protocol : List.of("MCP","A2A")) {
            var test = new RegistryTest();
            test.directory = Files.createTempDirectory(Path.of(args[0]),protocol);
            test.assistedRegistrationRestart(protocol);
            var refusal = new RegistryTest();
            refusal.directory = Files.createTempDirectory(Path.of(args[0]),"reject"+protocol);
            refusal.assistedRegistrationRestart(protocol);
        }
    }
}
"""
with tempfile.TemporaryDirectory() as work:
    p = Path(work)/'RegistryTest.java'
    p.write_text(s,encoding='utf8')
    subprocess.run(['javac','-cp',cp,'-d',work,p],check=True)
    subprocess.run(['java','-cp',work+os.pathsep+cp,'org.karabakom.registry.RegistryTest',work],check=True,cwd=server)
