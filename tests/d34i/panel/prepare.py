# SPDX-License-Identifier: Apache-2.0
"""Generate test sources only in a fresh disposable copy of the checkout."""
from pathlib import Path
import sys, shutil
here=Path(__file__).resolve().parent
root=Path(sys.argv[1]).resolve()
assert (root/'pom.xml').is_file() and not (root/'.git').exists() and root not in here.parents
for name in ['prefixes.txt','business.psv','d34B.txt','d34C.txt','supplement.txt','declarations.tsv']:
    shutil.copy(here/name,root/name)
def module(name,kind='test'):
    return root/f'libraries/karabakom-{name}/src/{kind}/java/org/karabakom'
def put(path,text):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(text.rstrip()+'\n',encoding='utf8')
def asset(name):
    return (here/(name+'.java.txt')).read_text(encoding='utf8')
reg=module('registry')
def shadow(dest):
    file='engine/matching/InstalledConceptIndex.java'
    s=(module('engine','main')/file).read_text()
    s=s.replace('    public static final String RDFS',asset('Scope')+'    public static final String RDFS')
    s=s.replace('String reason = admission(lang, role, predicate, value, normalized, local, supplyChainTerm);',
        """String prior=admission(lang, role, predicate, value, normalized, local, supplyChainTerm);
                    String reason=policy(edition,lang,role,prior);
                    audit.merge(edition+" "+role+" "+(lang.isEmpty()?"_":lang)+" "+prior+" "+reason,1,Integer::sum);""")
    put(dest/file,s)
stock='--stock' in sys.argv
if not stock:shadow(reg)
if not stock:
    put(reg/'integration/Panel.java',asset('Panel'))
    put(reg/'engine/matching/Diagnostic.java',asset('Diagnostic'))
    put(reg/'registry/LanguageProbeTest.java',asset('LanguageProbeTest'))
    probe=asset('SupplementProbe') if '--all-policies' in sys.argv else asset('SupplementProbe').replace('"stock","tags","words","prose","declared"','"stock","declared"')
    probe=probe.replace('var scored=new','org.karabakom.engine.matching.Diagnostic.run(index,mode,cases);\n                var scored=new')
    put(reg/'registry/SupplementProbe.java',probe)
# Generate a small service-level test from the checkout's existing qualified fixtures.
server=module('server')
if not stock:shadow(server)
registry=server/'registry'
lines=(registry/'RegistryTest.java').read_text(encoding='utf8').splitlines(True)
def take(lo,hi):
    return ''.join(lines[lo-1:hi])
observer='registry/EnglishCatalogAssessment.java'
s=(module('registry','main')/observer).read_text(encoding='utf8')
mark='return new TechnicalAssessment(contract, index.vocabularySnapshot, decisions);'
assert s.count(mark)==1
if not stock:put(server/observer,s.replace(mark,'''
// Record only categories, outcomes and references. No payloads or principals.
        if(!completeScope) for(var d:decisions){
            var top=d.proposals().isEmpty()?null:d.proposals().getFirst();
            System.out.println("TARGET "+String.join("|",contract.origin().name(),d.selector().category().name(),
                d.selector().path().getLast(),d.outcome().name(),d.reason(),top==null?"-":top.concept(),
                top==null?"-":top.edition(),""+d.rejected().size()));
        }
        '''+mark))
java=take(1,27)+'''/** Isolated registration to qualification through production services. */
class RoutesTest {
'''+take(41,69)+take(97,126)+take(2489,2500)+r'''
    private String schema(String[] row){
        var field=new TreeMap<String,Object>();
        field.put("title",row[2]);
        field.put("description",row[3]);
        field.put("type",row[1]);
        if(row[1].equals("object")){
            field.put("additionalProperties",false);
            var shape=switch(row[0]){
                case "accountBalance"->Map.of("amount","number","currencyCode","string","asOf","string");
                case "productionQuantity"->Map.of("magnitude","number","unitCode","string");
                case "interestRate"->Map.of("annualPercent","number","dayCountBasis","string");
                case "currency"->Map.of("isoCode","string","displayName","string");
                case "measurementUnit"->Map.of("unitCode","string","symbol","string");
                default->throw new IllegalArgumentException(row[0]);
            };
            var props=new TreeMap<String,Object>();
            shape.forEach((name,type)->props.put(name,Map.of("type",type)));
            field.put("properties",props);
            field.put("required",props.keySet());
        }
        return new com.google.gson.Gson().toJson(Map.of("type","object","properties",Map.of(row[0],field),
            "required",List.of(row[0]),"additionalProperties",false));
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings={"Control","Banking","Manufacturing","Loan","Quantity"})
    void route(String scenario) throws Exception {
        boolean control=scenario.equals("Control"),bank=scenario.equals("Banking");
        var rows=Files.readAllLines(Path.of("../../business.psv"));
        String[] in=rows.get(bank?2:8).split("\\|"),out=rows.get(bank?3:9).split("\\|");
        String label=bank?"Read account balance":"Read production quantity";
        if(scenario.equals("Loan")){
            in=rows.get(5).split("\\|");out=rows.get(6).split("\\|");label="Review loan terms";
        }else if(scenario.equals("Quantity")){
            in=rows.get(9).split("\\|");out=rows.get(10).split("\\|");label="Validate production quantity";
            in[4]="ValidateProductionQuantity";
            in[5]="Check the reported batch output and return the approved unit of measure.";
        }
        var policy=org.karabakom.engine.matching.InstalledConceptIndex.scopeReasons;
        policy.clear();
        for(String row:Files.readAllLines(Path.of("../../declarations.tsv")))policy.put(row.split("\\t")[0],"PACKAGE");
        org.karabakom.engine.matching.InstalledConceptIndex.mode=control?"stock":"declared";
'''+take(417,428)+'''
        if(control){
            label="Orchestrate internal work";
            in=new String[]{"minimumCardinality","integer","minimum cardinality"};
            out=new String[]{"workReceipt","object","work receipt"};
        }else{
            input=schema(in);
            output=schema(out);
            skill=in[4];
            description=in[5];
        }
'''+take(1143,1195)+r'''
        var sources=new TreeMap<String,ContractSource>();
        sources.put("OPENAPI",source);
        for(String kind:List.of("mcp","a2a")){
            boolean mcp=kind.equals("mcp");
            var external=new ContractSource(UUID.randomUUID(),"https://provider.example/"+kind,
                new IntegrationAdapter.Format(kind,"application/json",mcp?"2026-07-28":"1.0.1"),
                mcp?new org.karabakom.integration.McpCatalogAdapter().identity():new org.karabakom.integration.A2aCardAdapter().identity());
            var digest=org.karabakom.engine.matching.SemanticDigest.digest(new com.google.gson.Gson().toJson(external));
            String resource="'urn:fixture:openapi:"+kind+"'";
            configuration=configuration.replace("import-sources: {","import-sources: {"+resource+": '"+external.id()+"', ")
                .replace("import-configurations: {","import-configurations: {'"+external.id()+"': '"+digest+"', ")
                .replace("assignments: {","assignments: {"+resource+": api, ")
                .replace("'urn:fixture:openapi:source',","'urn:fixture:openapi:source',"+resource+",");
            sources.put(kind.toUpperCase(Locale.ROOT),external);
        }
        if(!control)configuration=configuration.replace("setup: {version: 1}",
            "setup: {version: 1, ontologies: {fibo: {}, iof: {}, saref: {}, ssn: {}}}");
'''+take(1196,1221).replace('"OrchestrateInternalWork"','skill').replace('"Orchestrate internal work"','label').replace('"Coordinate a governed internal work sequence."','description').replace('"Coordinate governed internal work."','description').replace('"Produce the requested coordinated outcome."','scenario.equals("Loan") ? "Return the settlement currency of the reviewed loan." : out[2]').replace('"Enterprise internal work context."','label').replace('"Distinct governed sequence of work."','"Separate business operation for "+label').replace('distinct internal work capability','distinct business capability')+'''
            if(control){
'''+take(1222,1229)+'''
            }
        }
'''+(take(1430,1454)+take(1456,1488)).replace('"minimum cardinality"','in[2]').replace('"work receipt"','out[2]').replace('"OrchestrateInternalWork"','skill').replace('"Coordinate a governed internal work sequence."','description').replace('"http://www.w3.org/2001/XMLSchema#integer"','"http://www.w3.org/2001/XMLSchema#"+in[1]')+'''
                .technicalSchema(prefix+"binding1",true,"json-schema-2020-12",input)
                .technicalSchema(prefix+"binding1",false,"json-schema-2020-12",output)
'''+take(1493,1494).replace('"/minimumCardinality"','"/"+in[0]').replace('"/workReceipt"','"/"+out[0]')+'''
        if(!in[1].equals("object"))builder.literal(g,prefix+"in","capability/valueDatatype",
            "http://www.w3.org/2001/XMLSchema#"+in[1],"anyURI");
        var bytes=builder.prepare(composition,"native-pending").payload();
        var states=new LinkedHashMap<UUID,String>();
        try(var service=RegistrationService.open(directory)){
            var correlation=UUID.randomUUID();
            var provider=service.authenticate(issue(key,"api","registration:submit registration:read integration:write integration:read"),correlation);
            var nat=service.authenticate(issue(key,"native","registration:submit registration:read"),correlation);
            var registry=(SemanticRegistry)service.attach(SemanticRegistry::new);
            System.out.println("ROUTE "+scenario+" NATIVE");
            var id=service.submit(nat,"1",composition,"native-pending",bytes,correlation).receipt().registrationId();
            states.put(id,registry.qualifyNative(nat,id,correlation));
            System.out.println("STATE "+states.get(id));
            for(var entry:sources.entrySet()){
                String origin=entry.getKey();
                System.out.println("ROUTE "+scenario+" "+origin);
                var format=entry.getValue().format();
'''+(take(429,429)+take(431,442)+take(444,444)+take(447,455).replace('Coordinate governed work','Process provider requests')).replace('"Orchestrate internal work"','"%s"').replace('formatted(skill,description);','formatted(skill,label,description);')+'''
                if(origin.equals("OPENAPI")){
                    revision="1";
                    document="""
                        {"openapi":"3.1.1","info":{"title":"%s","version":"1"},"servers":[{"url":"https://provider.example"}],
                        "paths":{"/query":{"post":{"operationId":"%s","summary":"%s","description":"%s",
                        "requestBody":{"required":true,"content":{"application/json":{"schema":%s}}},
                        "responses":{"200":{"description":"%s","content":{"application/json":{"schema":%s}}}}}}}}
                        """.formatted(label,skill,label,description,input,out[2],output);
                }
                var ext=service.submitTechnical(provider,entry.getValue(),UUID.randomUUID(),revision,origin+"-start",
                    document.getBytes(StandardCharsets.UTF_8),correlation).receipt().registrationId();
                if(origin.equals("A2A"))service.supplementA2a(provider,ext,skill,UUID.randomUUID(),
                    supplement.getBytes(StandardCharsets.UTF_8),correlation);
                states.put(ext,registry.qualifyTechnical(provider,ext,correlation));
                System.out.println("STATE "+states.get(ext));
            }
        }
        assertEquals(4,states.size());
        try(var reopened=Tdb2KnowledgeStore.openOwned(installation)){
            for(var entry:states.entrySet()){
                assertEquals(entry.getValue(),((RegistryJournal)reopened).qualification(entry.getKey()).orElseThrow().state());
                if(control)assertEquals("PENDING_CONFIRMATION",entry.getValue());
            }
        }
    }
}
'''



# The follow-up runs in a separate clean tree with no class shadowing.
if stock:
    assert not (server/observer).exists() and not (server/'engine/matching/InstalledConceptIndex.java').exists()
    java=java.replace('"Control","Banking","Manufacturing","Loan","Quantity"','"Bond"')
    java=java[:java.index('        var policy=')]+r"""
        in=rows.get(17).split("\\|");
        out=in;
        label="Check bond terms";
"""+java[java.index('        String input ='):]
    java=java.replace('field.put("title",row[2]);','').replace('field.put("description",row[3]);','')
    java=java.replace('fibo: {}, iof: {}, saref: {}, ssn: {}','fibo: {}')
    java=java.replace('if(control)assertEquals("PENDING_CONFIRMATION",entry.getValue());','''
                var q=((RegistryJournal)reopened).qualification(entry.getKey()).orElseThrow();
                assertEquals("PENDING_CONFIRMATION",entry.getValue());
                String expected="https://spec.edmcouncil.org/fibo/ontology/SEC/Debt/DebtInstruments/isCallable";
                var targets=com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                    .getAsJsonObject("identity").getAsJsonArray("targets");
                var kinds=new HashSet<String>();
                for(var node:targets){
                    var target=node.getAsJsonObject();
                    var kind=target.get("category").getAsString();
                    assertTrue(kinds.add(kind));
                    String canonical=target.get("canonical").getAsString();
                    String graph=target.get("edition").getAsString();
                    if(kind.equals("CAPABILITY")){
                        assertEquals("urn:fixture:work:CheckBondTerms",canonical);
                        assertTrue(graph.startsWith("urn:karabakom:enterprise:vocabulary:v-"));
                    }else{
                        assertEquals(expected,canonical);
                        assertEquals("urn:karabakom:graph:ontology:fibo",graph);
                    }
                    System.out.println("PIN "+kind+"|"+canonical+"|"+graph);
                }
                assertEquals(Set.of("CAPABILITY","PARAMETER","OUTPUT"),kinds);
                System.out.println("VERIFIED Bond");''')
put(registry/'RoutesTest.java',java)
