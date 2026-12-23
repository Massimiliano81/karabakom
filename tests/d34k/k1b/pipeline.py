# SPDX-License-Identifier: Apache-2.0
"""Offline only. Extend the existing disposable discovery fixture from repository root."""
from pathlib import Path
import sys

base = Path('tests/d34k/discovery.py').read_text()
setup, launch = base.split('with tempfile.TemporaryDirectory() as work:')
exec(setup)
folder = Path(sys.argv[1]).resolve()
negative = sys.argv[2]=='negative'
capture = sys.argv[3]=='capture'
folder.mkdir(exist_ok=True)
if negative:
    s = s.replace('"ArrangeTasks"','"MeasureWorkHours"').replace('"Arrange tasks"','"Measure work hours"').replace('"Schedule work."','"Count hours of completed work."')
    s = s.replace('assertEquals("PENDING_CONFIRMATION",qualify.get());','assertEquals("EXCEPTION_TRIAGE",qualify.get());')
    start = s.index('awaitAssisted(jobs,id);')
    end = s.index('if (gateway != null)',start)
    s = s[:start]+s[start:end].replace('"PENDING_CONFIRMATION"','"EXCEPTION_TRIAGE"')+s[end:]
    for marker, action in [('awaitAssisted(jobs,id);','return'),('assertEquals("EXCEPTION_TRIAGE",qualify.get());','continue')]:
        pos = s.index('try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {',s.index(marker))
        pos = s.index('{',pos)+1
        s = s[:pos]+'''
                    if (negative) {
                        assertEquals("EXCEPTION_TRIAGE",reopened.qualification(id).orElseThrow().state());
                        assertTrue(reopened.confirmation(id).isEmpty());
                        assertFalse(reopened.latest(id).filter(d -> d.state().equals("PUBLISHED")).isPresent());
                        System.out.println("D34K triage "+counter);
                        '''+action+''';
                    }
        '''+s[pos:]
    s = s[:s.index('var refusal = new RegistryTest();')]+s[s.index('refusal.assistedRegistrationRestart(protocol);')+len('refusal.assistedRegistrationRestart(protocol);'):]
elif not capture:
    # The second MCP reply abstained. Observe its actual route before the rejection control.
    s = s.replace('long retry = System.nanoTime();','''
                        if (counter == 4) {
                            assertEquals("EXCEPTION_TRIAGE",registry.qualifyTechnical(provider,id,UUID.randomUUID()));
                        } else {
                        long retry = System.nanoTime();''',1)
    pos = s.index('assertEquals(1,jobs.metrics().calls());',s.index('long retry = System.nanoTime();'))
    s = s[:pos]+'}\n                        '+s[pos:]
    pos = s.index('if (gateway != null)',pos)
    s = s[:pos]+'''
                if (counter == 4) {
                    assertEquals("EXCEPTION_TRIAGE",q.state());
                    assertTrue(reopened.confirmation(id).isEmpty());
                    assertFalse(reopened.latest(id).filter(d -> d.state().equals("PUBLISHED")).isPresent());
                    System.out.println("D34K MCP abstention");
                    return;
                }
    '''+s[pos:]
    s = s.replace('refusal.assistedRegistrationRestart(protocol);','''refusal.assistedRegistrationRestart(protocol);
            if (protocol.equals("MCP")) {
                var second = new RegistryTest();
                second.directory = Files.createTempDirectory(Path.of(args[0]),"rejectAgain");
                counter = 2;
                second.assistedRegistrationRestart(protocol);
                counter = 4;
            }''')
a = s.index('var reply = new SemanticClassification.Reply("local"')
b = s.index('QualificationCrashTest.checkpoint("response")',a)
s = s[:a]+'''
                    SemanticClassification.Reply reply;
                    try {
                        var file = base.resolve(""+(++counter));
                        String body = request.system()+"\\u0000"+request.data();
                        if (capture) {
                            Files.writeString(file,body);
                            reply = new SemanticClassification.Reply("local",negative ?
                                "[{\\"target\\":\\"t0\\",\\"candidate\\":\\"\\",\\"outcome\\":\\"NO_MATCH\\",\\"explanation\\":\\"No fit.\\"}]" :
                                "[{\\"target\\":\\"t0\\",\\"candidate\\":\\"t0c0\\",\\"outcome\\":\\"MATCH\\",\\"explanation\\":\\"Schedules work.\\"}]",true,80,20);
                        } else {
                            assertEquals(Files.readString(file),body);
                            var result = Files.readAllLines(base.resolve(counter+".reply"));
                            explanation = com.google.gson.JsonParser.parseString(result.get(2)).getAsJsonArray()
                                    .get(0).getAsJsonObject().get("explanation").getAsString();
                            reply = new SemanticClassification.Reply("RadixArk/Qwen4-35B-A3B-NVFP4",
                                    result.get(2),true,Integer.parseInt(result.get(0)),Integer.parseInt(result.get(1)));
                        }
                    } catch (java.io.IOException error) { throw new IllegalStateException(error); }
                    '''+s[b:]
s = s.replace('static void main(String[] args)',f'''
    static Path base = Path.of("{folder.as_posix()}");
    static boolean negative = {str(negative).lower()}, capture = {str(capture).lower()};
    static volatile int counter;
    static volatile String explanation = "Schedules work.";
    static void main(String[] args)''')
s = s.replace('.contains("Schedules work.")','.contains(new com.google.gson.Gson().toJson(explanation))')
if not capture:
    s = s.replace('UUID.randomUUID(),1,"local"), request ->','UUID.randomUUID(),1,"qwen4",1,"RadixArk/Qwen4-35B-A3B-NVFP4"), request ->')
exec('with tempfile.TemporaryDirectory() as work:'+launch)
