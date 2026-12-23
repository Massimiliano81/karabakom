// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.*;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.graph.OntologyGraphView;
import org.karabakom.engine.matching.*;
import org.karabakom.integration.ContractSource;
import org.karabakom.integration.IntegrationAdapter;
import org.karabakom.integration.MatchingSelectorAdapter;
import org.karabakom.integration.NormalizedTechnicalContract;
import org.karabakom.integration.NormalizedTechnicalContract.*;
import org.karabakom.integration.TechnicalMetadata;
import org.karabakom.engine.matching.DeterministicMatching.Decision;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.registry.SemanticClassification.*;
import static org.karabakom.registry.SemanticCandidates.*;

/** Offline synthetic classifier and detached catalog checks. Never opens a network connection. */
class HybridMatchingTest {
    private static final Provider MODEL = new Provider(UUID.randomUUID(),2,"sim");
    private static final Policy B = new Policy(true,true,false,1,10,20,512,1);
    private static final Policy F = new Policy(true,true,true,2,10,20,512,1);
    private static final String MATCH = """
            [{"target":"t0","outcome":"MATCH","confidence":0.99,"candidate":"t0c0","explanation":"Identifier."}]""";

    private static Gap gap(String name, String description, boolean output) {
        var input = new MatchingInput(output ? MatchingInput.Category.OUTPUT : MatchingInput.Category.PARAMETER,
                List.of("operations","query",name),new TechnicalEvidence(name,"",description,"","record",
                "Parent record","","string","","",Map.of(),List.of(),false,false),output);
        return new Gap("binding",input,"Look up a collection record",List.of("status"),
                List.of(new Candidate("s42486","v1","item key","Identifier of one artifact"),
                        new Candidate("s38606","v1","collection key","Identifier of a collection")));
    }
    private static Reply reply(String json) { return new Reply("sim",json,true,50,10); }
    private static Gap field() { return gap("value","Catalogue status code",true); }

    @Test void allOriginsHoldTheSameCompetingDeclarationAcrossRevisions() {
        var model = ModelFactory.createDefaultModel();
        try {
            for (var label : List.of("credit entry","debit entry"))
                model.createResource("urn:test:"+label.replace(" ","-")).addProperty(RDF.type,OWL.DatatypeProperty)
                        .addProperty(RDFS.label,label,"en").addProperty(RDFS.range,XSD.decimal);
            var index = new InstalledConceptIndex(visitor -> {
                OntologyGraphView.visit("v1",model,(edition,graph) -> visitor.accept(edition,graph,null,x -> x));
                return new VocabularyAccess.Identity("test",null);
            },Long.MAX_VALUE);
            for (var origin : Origin.values()) {
                var source = new ContractSource(UUID.randomUUID(),"test",
                        new IntegrationAdapter.Format(origin.name(),"json","1"),new IntegrationAdapter.Identity("test","1"));
                var path = origin == Origin.OPENAPI ? List.of("operations","query","parameters","credit","schema")
                        : List.of("operations","query","inputSchema","properties","creditEntry");
                var position = new Position(Direction.INPUT,"creditEntry",true,"1","number","",path,"credit","","json",Map.of());
                var operation = new Operation("query","","query",Map.of(),
                        new DirectionEvidence(Completeness.COMPLETE,List.of(position)),
                        new DirectionEvidence(Completeness.EMPTY,List.of()));
                for (var description : List.of("Debit entry","Credit entry")) {
                    var schema = Map.of("type","number","description",description);
                    var node = origin == Origin.OPENAPI
                            ? Map.of("parameters",Map.of("credit",Map.of("name","creditEntry","schema",schema)))
                            : Map.of("inputSchema",Map.of("properties",Map.of("creditEntry",schema)));
                    var json = new com.google.gson.Gson().toJson(Map.of("operations",Map.of("query",node)));
                    var contract = new NormalizedTechnicalContract(origin,source,SemanticDigest.digest(json),
                            SemanticDigest.digest(json),new TechnicalMetadata("","",List.of(),json),
                            List.of(operation),List.of(),Completeness.COMPLETE);
                    var input = MatchingSelectorAdapter.inputs(contract).getLast();
                    var d = DeterministicMatching.match(index,input,Long.MAX_VALUE,null);
                    assertEquals(d,DeterministicMatching.match(index,input,Long.MAX_VALUE,null));
                    assertEquals(path,input.path());
                    if (description.equals("Debit entry")) {
                        assertEquals("CONTRADICTORY",TriageIssue.semantic("binding",d,contract).code());
                        assertFalse(eligible(d));
                    } else assertTrue(resolved(d),origin.name());
                }
            }
        } finally { model.close(); }
    }

    @Test void competingLabelsBlockResolutionAndAssistedReentry() {
        var model = ModelFactory.createDefaultModel();
        try {
            var accepted = model.createResource("urn:test:accepted").addProperty(RDF.type,OWL.DatatypeProperty)
                    .addProperty(RDFS.label,"accepted units","en").addProperty(RDFS.range,XSD.xstring);
            var rejected = model.createResource("urn:test:rejected").addProperty(RDF.type,OWL.DatatypeProperty)
                    .addProperty(RDFS.label,"discarded units","en").addProperty(RDFS.range,XSD.xstring);
            java.util.function.Supplier<InstalledConceptIndex> build = () -> new InstalledConceptIndex(visitor -> {
                OntologyGraphView.visit("v1",model,(edition,graph) -> visitor.accept(edition,graph,null,x -> x));
                return new VocabularyAccess.Identity("test",null);
            },Long.MAX_VALUE);
            var index = build.get();
            var input = gap(LexicalNormalization.normalize("accepted units"),LexicalNormalization.normalize("discarded units"),true).input();
            var conflict = DeterministicMatching.match(index,input,Long.MAX_VALUE,null);
            assertEquals(DeterministicMatching.COMPETING_LABELS,conflict.reason());
            assertFalse(resolved(conflict));
            assertFalse(eligible(conflict));
            var pool = retrieve("binding",conflict,List.of(conflict),index,10,Long.MAX_VALUE);
            var proof = classify(List.of(pool),B,MODEL,r -> reply(MATCH),Long.MAX_VALUE).getFirst();
            assertEquals(Outcome.MATCH,proof.outcome());
            assertThrows(IllegalStateException.class,() -> validate(index,conflict,proof));
            var operationOnly = new InstalledConceptIndex.Term("urn:test:report","v1",List.of("CAPABILITY"),
                    List.of(),List.of(),List.of(),List.of(),List.of(),List.of());
            assertFalse(compatible(input,operationOnly));
            var array = new MatchingInput(MatchingInput.Category.PARAMETER,List.of("input","units"),
                    new TechnicalEvidence("accepted unit","","discarded unit","","","","","array","","",
                            Map.of(),List.of(),false,false));
            assertFalse(compatible(array,index.lookup("accepted unit").getFirst()));
            assertNotEquals(DeterministicMatching.COMPETING_LABELS,
                    DeterministicMatching.match(index,array,Long.MAX_VALUE,null).reason());
            var negative = gap("value","not accepted unit",true).input();
            var negated = DeterministicMatching.match(index,negative,Long.MAX_VALUE,null);
            var proposed = new Candidate(accepted.getURI(),"v1","accepted units","");
            var answer = new Evidence("binding",negative.category(),negative.path(),proposed,List.of(proposed),
                    MODEL,"sim","test",1,Outcome.MATCH,"Synthetic selection",null,null);
            assertThrows(IllegalStateException.class,() -> validate(index,negated,answer));
            for (var description : List.of("","accepted units","accepted units excluding discarded units",
                    "not discarded units","units after inspection")) {
                var control = gap("accepted unit",LexicalNormalization.normalize(description),false).input();
                assertNotEquals(DeterministicMatching.COMPETING_LABELS,
                        DeterministicMatching.match(index,control,Long.MAX_VALUE,null).reason());
            }
            // A source reference and compatible range cannot settle conflicting declarations.
            for (var description : List.of("accepted unit","discarded unit")) {
                var nested = new MatchingInput(MatchingInput.Category.PARAMETER,
                        List.of("operations","query","inputSchema","properties","line","properties","quantity"),
                        new TechnicalEvidence("accepted unit","",description,"","","","","string","","",
                                Map.of(),List.of(SemanticDigest.digest(accepted.getURI())),true,false));
                var decision = DeterministicMatching.match(index,nested,Long.MAX_VALUE,null);
                assertEquals(description.equals("accepted unit"),resolved(decision));
            }
            rejected.addProperty(OWL.equivalentProperty,accepted);
            assertNotEquals(DeterministicMatching.COMPETING_LABELS,
                    DeterministicMatching.match(build.get(),input,Long.MAX_VALUE,null).reason());
            rejected.removeAll(OWL.equivalentProperty);
            accepted.addProperty(model.createProperty(InstalledConceptIndex.SKOS+"altLabel"),"discarded units","en");
            assertNotEquals(DeterministicMatching.COMPETING_LABELS,
                    DeterministicMatching.match(build.get(),input,Long.MAX_VALUE,null).reason());
            accepted.removeAll(model.createProperty(InstalledConceptIndex.SKOS+"altLabel"));
            for (int i=0;i<129;i++) {
                model.createResource("urn:test:other"+i).addProperty(RDF.type,OWL.DatatypeProperty)
                        .addProperty(RDFS.label,"discarded units","en");
                if (i==0 || i==128) {
                    var ambiguous = DeterministicMatching.match(build.get(),input,Long.MAX_VALUE,null);
                    assertNotEquals(DeterministicMatching.COMPETING_LABELS,ambiguous.reason());
                    assertFalse(resolved(ambiguous));
                }
            }
        } finally { model.close(); }
    }

    @Test void reusableProjectionRejectsRestrictedTextAndDuplicateIdentities() {
        var standard = new Candidate("urn:local","urn:karabakom:graph:ontology:core","item key","Item identifier");
        var safe = field();
        var detached = new Gap("binding",safe.input(),safe.purpose(),List.of(),List.of(standard));
        assertFalse(permitted(detached));
        assertFalse(permitted(detached.withOrigin("OTHER")));
        for (String origin : List.of("NATIVE","OPENAPI","MCP","A2A"))
            assertTrue(permitted(detached.withOrigin(origin)));
        for (String text : List.of("SSN 123-45-6789","internal only","Basic abc123","token xyz",
                "do not share","4111 1111 1111 1111","a".repeat(513),"customer@example.org",
                "https://internal.example","{example: true}","password hidden")) {
            var input = gap("value",text,true).input();
            assertFalse(permitted(new Gap("binding",input,safe.purpose(),List.of(),List.of(standard),"MCP")));
            assertFalse(permitted(new Gap("binding",safe.input(),text,List.of(),List.of(standard),"MCP")));
            var candidate = new Candidate(standard.iri(),standard.edition(),standard.label(),text);
            assertFalse(permitted(new Gap("binding",safe.input(),safe.purpose(),List.of(),List.of(candidate),"MCP")));
        }
        var privateTerm = new Candidate(standard.iri(),"urn:karabakom:enterprise:vocabulary:v-1",
                standard.label(),standard.definition());
        assertTrue(permitted(new Gap("binding",safe.input(),safe.purpose(),List.of(),List.of(privateTerm),"MCP")));
        assertFalse(permitted(new Gap("binding",safe.input(),safe.purpose(),List.of(),List.of(standard,privateTerm),"MCP")));
    }

    @Test void revokedDuringRetrievalFencesWaitingAndSubsequentJobs() throws Exception {
        var live = new AtomicBoolean(true);
        var retrieving = new CountDownLatch(1);
        var resume = new CountDownLatch(1);
        var rejected = new CountDownLatch(3);
        var deliveries = new AtomicInteger();
        var applied = new AtomicInteger();
        try (var jobs = new SemanticJobs(B,MODEL,request -> {
            deliveries.incrementAndGet();
            return reply(MATCH);
        },() -> live.get() ? Optional.of(MODEL) : Optional.empty())) {
            assertTrue(jobs.submit(UUID.randomUUID(),() -> true,deadline -> {
                retrieving.countDown();
                try { resume.await(); }
                catch (InterruptedException stopped) { throw new CancellationException(); }
                return List.of(List.of(field()));
            },answers -> applied.incrementAndGet(),rejected::countDown));
            assertTrue(retrieving.await(20,TimeUnit.SECONDS));
            for (int i = 0; i < 2; i++) {
                if (i == 1) live.set(false);
                assertTrue(jobs.submit(UUID.randomUUID(),() -> true,d -> List.of(List.of(field())),
                        answers -> applied.incrementAndGet(),rejected::countDown));
            }
            resume.countDown();
            assertTrue(rejected.await(20,TimeUnit.SECONDS));
            assertEquals(0,deliveries.get());
            assertEquals(0,applied.get());
        }
    }

    @Test void blind4ValidPlausibleSelectionsRemainPrivate() {
        var blind = gap("collectionId","Identifier of the individual item, never the collection",false);
        var malformed = classify(List.of(blind),B,MODEL,
                r -> reply(MATCH.replace("0.99","null")),Long.MAX_VALUE).getFirst();
        assertEquals(Outcome.INVALID,malformed.outcome());
        assertEquals("CONFIDENCE_UNAVAILABLE",malformed.explanation());
        assertNull(malformed.selected());
        var operation = new Gap("binding",new MatchingInput(MatchingInput.Category.CAPABILITY,
                List.of("operations","query"),new TechnicalEvidence("fetch","","Look up a collection record",
                "","","","","operation","","",Map.of(),List.of(),false,false)),blind.purpose(),List.of(),
                List.of(new Candidate("s22779","v1","collection deposit","Add a collection entry"),
                        new Candidate("s30114","v1","collection query","Read an existing collection entry")));
        var output = new Gap("binding",field().input(),blind.purpose(),List.of(),
                List.of(new Candidate("s92627","v1","owner code","Identifier of custodian"),
                        new Candidate("s45267","v1","record state","Code of catalogue entry status")));
        for (var policy : List.of(B,F)) for (String id : List.of("t1c0","t1c1")) {
            var calls = new AtomicInteger();
            var values = classify(List.of(operation,blind,output),policy,MODEL,r -> {
                calls.incrementAndGet();
                return reply("""
                        [{"target":"t0","outcome":"MATCH","confidence":0.99,"candidate":"t0c1","explanation":"Lookup."},
                         {"target":"t1","outcome":"MATCH","confidence":0.99,"candidate":"%s","explanation":"Identifier."},
                         {"target":"t2","outcome":"MATCH","confidence":0.99,"candidate":"t2c1","explanation":"Status code."}]
                        """.formatted(id));
            },Long.MAX_VALUE);
            assertEquals("s30114",values.getFirst().selected().iri());
            assertEquals(Outcome.CONFLICT,values.get(1).outcome());
            assertNotNull(values.get(1).selected());
            assertEquals("s45267",values.getLast().selected().iri());
            assertEquals(1,calls.get());
        }
    }

    @Test void oneWeakAnswerLeavesTheOtherSelectionIntact() {
        for (String weak : List.of("0.9499","null","\"95%\"")) {
            var answers = classify(List.of(field(),gap("key","Lookup key",false)),B,MODEL,
                    r -> reply(MATCH.substring(0,MATCH.length()-1).replace("0.99",weak)
                            + "," + MATCH.substring(1).replace("t0","t1")),Long.MAX_VALUE);
            assertEquals(2,answers.size());
            assertFalse(answers.getFirst().ready());
            assertNotNull(answers.getFirst().selected());
            assertTrue(answers.getLast().ready());
            assertEquals("0.95",answers.getLast().threshold().toString());
        }
    }

    @Test void confidenceIsIndividualExactAndNeverCoerced() {
        for (String value : List.of("1.00","0.99","0.95","0.9499","0.94999999999999999999","0.90","0.00",
                "null","-1","1.01","\"95%\"","\"NaN\"","\"Infinity\"","\"1\"","false","{}","[]")) {
            var proof = classify(List.of(field()),B,MODEL,r -> reply(MATCH.replace("0.99",value)),
                    Long.MAX_VALUE).getFirst();
            assertEquals(Set.of("1.00","0.99","0.95").contains(value),proof.ready(),value);
        }
        assertFalse(classify(List.of(field()),B,MODEL,r -> reply(MATCH.replace("\"confidence\":0.99,","")),
                Long.MAX_VALUE).getFirst().ready());
        var strict = new Policy(true,true,false,1,10,30,512,1,java.math.BigDecimal.ONE);
        assertFalse(classify(List.of(field()),strict,MODEL,r -> reply(MATCH),Long.MAX_VALUE).getFirst().ready());
        for (String limit : List.of("-0.01","0","0.9499","0.94999999999999999999","1.01"))
            assertThrows(IllegalArgumentException.class,() -> new Policy(true,true,false,1,10,30,512,1,
                    new java.math.BigDecimal(limit)));
    }

    @Test void malformedInventedDuplicateTruncatedOrMisboundResponsesFailClosed() {
        for (String bad : List.of("[]","[",MATCH+"{}",MATCH.replace("t0c0","s42486"),
                MATCH.replace("t0c0","t1c0"),MATCH.replace("MATCH","YES"),
                MATCH.replace("Identifier.",""),MATCH.replace("{","{\"target\":\"t0\","),
                MATCH.replace("{","{\"confidence\":1,"),MATCH.replace("MATCH","NO_MATCH")))
            assertThrows(RuntimeException.class,() -> classify(List.of(field()),B,MODEL,r -> reply(bad),Long.MAX_VALUE));
        for (var bad : List.of(new Reply("sim",MATCH,false,1,1),new Reply("other",MATCH,true,1,1)))
            assertThrows(RuntimeException.class,() -> classify(List.of(field()),B,MODEL,r -> bad,Long.MAX_VALUE));
    }

    @Test void isolatedFailuresPreserveOnlyIndependentEvidence() {
        var gaps = List.of(field(),gap("key","Lookup key",false));
        String first = MATCH.substring(0,MATCH.length()-1) + ",";
        String last = MATCH.substring(1).replace("t0","t1");
        String abstain = last.replace("MATCH","NO_MATCH").replace("t1c0","");
        var cases = Map.of("UNLISTED_CANDIDATE",last.replace("t1c0","t0c0"),
                "EMPTY_EXPLANATION",last.replace("Identifier."," "),
                "LONG_EXPLANATION",last.replace("Identifier.","a".repeat(241)),
                "CONTROL_IN_EXPLANATION",last.replace("Identifier.","x\\ny"),
                "ABSTENTION_CANDIDATE",last.replace("MATCH","AMBIGUOUS"),
                "ABSTENTION_CONFIDENCE",abstain,
                "UNKNOWN_OUTCOME",last.replace("MATCH","INVALID"));
        cases.forEach((code,bad) -> {
            var calls = new AtomicInteger();
            var answers = classify(gaps,B,MODEL,r -> {
                calls.incrementAndGet();
                return reply(first+bad);
            },Long.MAX_VALUE);
            assertEquals(1,calls.get());
            assertEquals(2,answers.size());
            assertEquals(Outcome.MATCH,answers.getFirst().outcome());
            var invalid = answers.getLast();
            assertEquals(Outcome.INVALID,invalid.outcome());
            assertEquals(code,invalid.explanation());
            assertNull(invalid.selected());
            assertFalse(invalid.ready());
        });
        for (String invalid : List.of(first+MATCH.substring(1),first+last.replace("t1","t9"),MATCH,
                MATCH.replace("t0","t1").substring(0,MATCH.length()-1)+","+MATCH.substring(1)))
            assertThrows(Rejected.class,() -> classify(gaps,B,MODEL,r -> reply(invalid),Long.MAX_VALUE));
    }

    @Test void selectiveSecondPassAndHonestAbstention() {
        assertFalse(Policy.OFF.enabled());
        assertFalse(Policy.OFF.adaptive());
        assertThrows(SecurityException.class,() -> classify(List.of(field()),Policy.OFF,MODEL,r -> fail(),Long.MAX_VALUE));
        assertThrows(SecurityException.class,() -> classify(List.of(field()),
                new Policy(true,false,false,1,10,10,512,1),MODEL,r -> fail(),Long.MAX_VALUE));
        String abstain = MATCH.replace("MATCH","AMBIGUOUS").replace("t0c0","").replace("0.99","null");
        assertEquals(Outcome.AMBIGUOUS,classify(List.of(field()),B,MODEL,r -> reply(abstain),Long.MAX_VALUE)
                .getFirst().outcome());
        var calls = new AtomicInteger();
        var result = classify(List.of(field(),gap("key","Lookup key",false)),F,MODEL,r -> {
            assertFalse(r.data().contains("s42486"));
            if (calls.incrementAndGet() == 1) {
                assertTrue(r.data().contains("\"scalarOutput\":true"));
                return reply(MATCH.substring(0,MATCH.length()-1)+","+abstain.substring(1).replace("t0","t1"));
            }
            assertFalse(r.data().contains("t0"));
            assertTrue(r.data().contains("siblings"));
            return reply(MATCH.replace("t0","t1"));
        },Long.MAX_VALUE);
        assertEquals(List.of(1,2),result.stream().map(Evidence::pass).toList());
        assertEquals(2,calls.get());
    }

    @Test void exactEditionAndStructuralChecksWithoutLexicalVeto() {
        var model = ModelFactory.createDefaultModel();
        try {
            for (int i=0;i<15;i++) model.createResource("urn:test:key"+i).addProperty(RDF.type,OWL.DatatypeProperty)
                    .addProperty(RDFS.label,"Catalogue status code "+i,"en")
                    .addProperty(RDFS.range,i == 0 ? XSD.xboolean : XSD.xstring);
            var index = new InstalledConceptIndex(visitor -> {
                OntologyGraphView.visit("v1",model,(edition,graph) -> visitor.accept(edition,graph,null,x -> x));
                return new VocabularyAccess.Identity("test",UUID.randomUUID());
            },Long.MAX_VALUE);
            var d = new Decision(field().input(),DeterministicMatching.Outcome.UNMATCHED,"gap",List.of());
            long start = System.nanoTime();
            var gap = retrieve("binding",d,List.of(d),index,10,Long.MAX_VALUE);
            System.out.println("D34J synthetic 15 terms retrieval ns "+(System.nanoTime()-start));
            assertEquals(10,gap.pool().size());
            assertFalse(gap.pool().stream().anyMatch(c -> c.iri().equals("urn:test:key0")));
            var answer = classify(List.of(gap),B,MODEL,r -> reply(MATCH),Long.MAX_VALUE).getFirst();
            validate(index,d,answer);
            var other = new Candidate(answer.selected().iri(),"v2","other","other");
            var stalePool = new Gap("binding",d.selector(),"",List.of(),List.of(answer.selected(),
                    new Candidate(gap.pool().getLast().iri(),"v2","other","other")));
            assertThrows(IllegalStateException.class,() -> validate(index,d,
                    classify(List.of(stalePool),B,MODEL,r -> reply(MATCH),Long.MAX_VALUE).getFirst()));
            var changed = new Gap("binding",d.selector(),"",List.of(),List.of(other));
            assertThrows(IllegalStateException.class,() -> validate(index,d,
                    classify(List.of(changed),B,MODEL,r -> reply(MATCH),Long.MAX_VALUE).getFirst()));
        } finally { model.close(); }
    }

    @Test void invalidBatchCannotCommitAnEarlierCertainSelection() throws Exception {
        // A valid first operation cannot stand in for the missing or untrusted second one.
        var first = MATCH.replace("0.99","1.00");
        var second = gap("second","Second item identifier",false);
        var pair = List.of(List.of(field()),List.of(second));
        for (var fault : List.of(reply("[]"),reply(first.substring(0,first.length()-1)),
                reply(first.replace("t0c0","t0c9")),reply(first.replace("MATCH","NO_MATCH")),
                reply(first.replace("Identifier.","")),new Reply("sim",first,false,5,5),
                new Reply("other",first,true,5,5),new Reply("sim",first,true,5,B.tokens()+1))) {
            var calls = new AtomicInteger();
            var settled = new AtomicBoolean();
            var done = new CountDownLatch(1);
            try (var jobs = new SemanticJobs(B,MODEL,request -> calls.incrementAndGet() == 1 ? reply(first) : fault,
                    () -> Optional.of(MODEL),4,1,() -> {})) {
                assertTrue(jobs.submit(UUID.randomUUID(),() -> true,d -> pair,
                        answers -> { settled.set(true); done.countDown(); },done::countDown));
                assertTrue(done.await(10,TimeUnit.SECONDS));
                assertFalse(settled.get());
                assertEquals(1,jobs.metrics().failures());
                assertEquals(2,calls.get());
            }
        }
    }

    @Test void conflictingAndAbstainingNeighborsCannotBorrowCertainty() {
        var gaps = List.of(field(),gap("second","Item identifier excluding collection key",false),
                gap("third","Unresolved field",false));
        var certain = MATCH.replace("0.99","1.00");
        String pair = certain.substring(0,certain.length()-1) + ","
                + certain.substring(1,certain.length()-1).replace("t0","t1") + ",";
        for (String outcome : List.of("NO_MATCH","AMBIGUOUS","INSUFFICIENT_EVIDENCE")) {
            String last = MATCH.substring(1).replace("MATCH",outcome).replace("t0c0","")
                    .replace("t0","t2").replace("0.99","null");
            var result = classify(gaps,B,MODEL,r -> reply(pair+last),Long.MAX_VALUE);
            assertEquals(3,result.size());
            assertTrue(result.getFirst().ready());
            assertEquals(Outcome.CONFLICT,result.get(1).outcome());
            assertEquals(outcome,result.getLast().outcome().name());
            assertNull(result.getLast().selected());
            for (var unresolved : result.subList(1,3)) {
                assertFalse(unresolved.ready());
                assertNull(unresolved.confidence());
            }
        }
    }

    @Test void activationChangeDuringInferenceDiscardsReply() throws Exception {
        var current = new AtomicReference<>(MODEL);
        var rejected = new CountDownLatch(1);
        try (var jobs = new SemanticJobs(B,MODEL,request -> {
            current.set(new Provider(MODEL.id(),MODEL.revision(),MODEL.model(),2,MODEL.responseModel()));
            return reply(MATCH);
        },() -> Optional.of(current.get()))) {
            assertTrue(jobs.submit(UUID.randomUUID(),() -> true,d -> List.of(List.of(field())),
                    answers -> fail(),rejected::countDown));
            assertTrue(rejected.await(5,TimeUnit.SECONDS));
            assertEquals(1,jobs.metrics().failures());
        }
    }

    @Test void infrastructureFailureRecoveryAndCancellation() throws Exception {
        var count = new AtomicInteger();
        var applied = new CountDownLatch(1);
        var blocked = new CountDownLatch(1);
        var interrupted = new CountDownLatch(1);
        try (var jobs = new SemanticJobs(B,MODEL,r -> {
            switch (count.incrementAndGet()) {
                case 1 -> throw new IllegalStateException("UNAVAILABLE");
                case 2 -> { return reply(MATCH); }
                default -> {
                    blocked.countDown();
                    try { Thread.sleep(5000); }
                    catch (InterruptedException stopped) { interrupted.countDown(); }
                    throw new CancellationException();
                }
            }
        })) {
            var id = UUID.randomUUID();
            assertTrue(jobs.submit(id,() -> true,d -> List.of(List.of(field())),v -> fail()));
            long end = System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
            while (jobs.active(id) && System.nanoTime()<end) Thread.sleep(5);
            assertEquals(1,jobs.metrics().failures());
            assertTrue(jobs.submit(id,() -> true,d -> List.of(List.of(field())),v -> applied.countDown()));
            assertTrue(applied.await(5,TimeUnit.SECONDS));
            var other = UUID.randomUUID();
            assertTrue(jobs.submit(other,() -> true,d -> List.of(List.of(field())),v -> fail()));
            assertTrue(blocked.await(5,TimeUnit.SECONDS));
            jobs.cancel(other);
            assertTrue(interrupted.await(5,TimeUnit.SECONDS));
            assertEquals(50,jobs.metrics().inputTokens());
            assertEquals(10,jobs.metrics().outputTokens());
        }
    }

    @Test void invalidAdaptiveReplyDoesNotEraseFirstPassOrForceSelection() {
        var count = new AtomicInteger();
        for (String outcome : List.of("NO_MATCH","AMBIGUOUS","INSUFFICIENT_EVIDENCE")) {
            String second = MATCH.replace("MATCH",outcome).replace("t0c0","").replace("0.99","null").replace("t0","t1");
            var result = classify(List.of(field(),gap("key","Lookup key",false)),F,MODEL,r ->
                    reply(count.incrementAndGet()%2 == 1
                            ? MATCH.substring(0,MATCH.length()-1)+","+second.substring(1) : "[]"),Long.MAX_VALUE);
            assertEquals(Outcome.MATCH,result.getFirst().outcome());
            assertEquals(outcome,result.getLast().outcome().name());
            assertNull(result.getLast().selected());
        }
        assertEquals(6,count.get());
    }

    @Test void boundedQueueStaleResultAndDuplicateSuppression() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var current = new AtomicBoolean(true);
        var applied = new AtomicInteger();
        try (var jobs = new SemanticJobs(B,MODEL,r -> {
            entered.countDown();
            try { release.await(5,TimeUnit.SECONDS); }
            catch (InterruptedException stopped) { throw new CancellationException(); }
            return reply(MATCH);
        })) {
            var id = UUID.randomUUID();
            assertTrue(jobs.submit(id,current::get,d -> List.of(List.of(field())),v -> applied.incrementAndGet()));
            assertTrue(entered.await(5,TimeUnit.SECONDS));
            assertFalse(jobs.submit(id,current::get,d -> fail(),v -> fail()));
            for (int i=0;i<4;i++) assertTrue(jobs.submit(UUID.randomUUID(),current::get,d -> fail(),v -> fail()));
            assertFalse(jobs.submit(UUID.randomUUID(),current::get,d -> fail(),v -> fail()));
            assertEquals(4,jobs.metrics().queued());
            current.set(false);
            release.countDown();
            long end = System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
            while (jobs.metrics().failures()<5 && System.nanoTime()<end) Thread.sleep(5);
            assertEquals(5,jobs.metrics().failures());
            assertEquals(1,jobs.metrics().calls());
            assertEquals(0,applied.get());
        }
    }

    @Test void queuedCancellationImmediatelyRestoresCapacity() throws Exception {
        var gate = new CountDownLatch(1);
        var started = new CountDownLatch(1);
        var applied = new CountDownLatch(2);
        try (var jobs = new SemanticJobs(B,MODEL,request -> {
            started.countDown();
            try { gate.await(); }
            catch (InterruptedException stopped) { throw new CancellationException(); }
            return reply(MATCH);
        },() -> Optional.of(MODEL),1,0,() -> {})) {
            assertTrue(jobs.submit(UUID.randomUUID(),() -> true,d -> List.of(List.of(field())),v -> applied.countDown()));
            assertTrue(started.await(5,TimeUnit.SECONDS));
            var obsolete = UUID.randomUUID();
            assertTrue(jobs.submit(obsolete,() -> true,d -> fail(),v -> fail()));
            assertFalse(jobs.submit(UUID.randomUUID(),() -> true,d -> fail(),v -> fail()));
            jobs.cancel(obsolete);
            assertFalse(jobs.active(obsolete));
            assertEquals(0,jobs.metrics().queued());
            assertTrue(jobs.submit(UUID.randomUUID(),() -> true,d -> List.of(List.of(field())),v -> applied.countDown()));
            gate.countDown();
            assertTrue(applied.await(5,TimeUnit.SECONDS));
            assertEquals(2,jobs.metrics().calls());
        }
    }

    @Test void obsoleteHeadReclaimsFiftyWaitingSlotsAndFencesLateReplies() throws Exception {
        var original = UUID.randomUUID();
        var head = new AtomicReference<>(original);
        var started = new CountDownLatch(2);
        var interrupted = new CountDownLatch(2);
        var release = new CountDownLatch(1);
        var settled = new AtomicInteger();
        var recovered = new CountDownLatch(1);
        var policy = new Policy(true,true,false,1,10,30,512,2);
        var requests = new AtomicInteger();
        try (var jobs = new SemanticJobs(policy,MODEL,request -> {
            if (requests.incrementAndGet() <= 2) {
                started.countDown();
                try { release.await(); }
                catch (InterruptedException stopped) {
                    interrupted.countDown();
                    // Model an adapter that swallows interruption and eventually returns a valid reply.
                    try { release.await(10,TimeUnit.SECONDS); }
                    catch (InterruptedException shutdown) { throw new CancellationException(); }
                }
            }
            return reply(MATCH);
        },() -> Optional.of(MODEL),50,0,() -> {})) {
            jobs.watch(head::get);
            try {
                for (int i=0;i<52;i++)
                    assertTrue(jobs.submit(UUID.randomUUID(),original,() -> true,d -> List.of(List.of(field())),
                            v -> settled.incrementAndGet(),() -> {}));
                assertTrue(started.await(5,TimeUnit.SECONDS));
                assertEquals(50,jobs.metrics().queued());
                assertFalse(jobs.submit(UUID.randomUUID(),() -> true,d -> fail(),v -> fail()));
                head.set(UUID.randomUUID());
                assertTrue(interrupted.await(5,TimeUnit.SECONDS));
                long until = System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
                while (jobs.metrics().queued() > 0 && System.nanoTime()<until) Thread.sleep(5);
                assertEquals(0,jobs.metrics().queued());
                assertTrue(jobs.submit(UUID.randomUUID(),head.get(),() -> true,d -> List.of(List.of(field())),
                        v -> recovered.countDown(),() -> {}));
            } finally { release.countDown(); }
            assertTrue(recovered.await(5,TimeUnit.SECONDS));
        }
        assertEquals(0,settled.get());
        assertEquals(3,requests.get());
    }

    // Bulk synthetic observations only. No timing percentile is a pass criterion.
    @Test void inferenceLoad(@org.junit.jupiter.api.io.TempDir java.nio.file.Path directory) throws Exception {
        var db = org.apache.jena.tdb2.TDB2Factory.connectDataset(directory.toString());
        try {
            for (int n : List.of(1,2,5,10)) measure(db,n);
        } finally {
            var graph = db.asDatasetGraph();
            db.close();
            org.apache.jena.tdb2.sys.TDBInternal.expel(graph);
        }
    }

    private static void measure(org.apache.jena.query.Dataset db, int n) throws Exception {
        var policy = new Policy(true,true,false,1,10,30,512,n);
        var tx = new AtomicInteger();
        var peak = new AtomicInteger();
        var count = new CountDownLatch(50);
        var latency = new long[50];
        var queue = new long[50];
        var os = (com.sun.management.OperatingSystemMXBean)java.lang.management.ManagementFactory.getOperatingSystemMXBean();
        var threads = (com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();
        var runtime = Runtime.getRuntime();
        System.gc();
        long heap = runtime.totalMemory()-runtime.freeMemory();
        long allocated = threads.getTotalThreadAllocatedBytes();
        long cpu = os.getProcessCpuTime();
        long start = System.nanoTime();
        try (var jobs = new SemanticJobs(policy,MODEL,request -> {
            assertFalse(db.isInTransaction());
            try { Thread.sleep(50); }
            catch (InterruptedException stopped) { throw new CancellationException(); }
            return reply(MATCH);
        },() -> Optional.of(MODEL),50,0,() -> {})) {
            for (int i=0;i<50;i++) {
                int slot = i;
                long arrived = System.nanoTime();
                assertTrue(jobs.submit(UUID.randomUUID(),() -> true,d -> {
                    queue[slot] = System.nanoTime()-arrived;
                    db.executeRead(() -> {
                        peak.accumulateAndGet(tx.incrementAndGet(),Math::max);
                        try { db.getDefaultModel().size(); }
                        finally { tx.decrementAndGet(); }
                    });
                    return List.of(List.of(field()));
                },answers -> {
                    db.executeWrite(() -> {
                        peak.accumulateAndGet(tx.incrementAndGet(),Math::max);
                        try {
                            var m = db.getDefaultModel();
                            m.createResource("urn:load:"+n+":"+slot).addProperty(RDFS.label,"classified");
                        } finally { tx.decrementAndGet(); }
                    });
                    latency[slot] = System.nanoTime()-arrived;
                    count.countDown();
                }));
            }
            assertTrue(count.await(35,TimeUnit.SECONDS));
            assertEquals(50,jobs.metrics().calls());
            assertEquals(0,jobs.metrics().failures());
            assertEquals(0,jobs.metrics().queued());
        }
        double seconds = (System.nanoTime()-start)/1e9;
        cpu = os.getProcessCpuTime()-cpu;
        allocated = threads.getTotalThreadAllocatedBytes()-allocated;
        System.gc();
        long retained = runtime.totalMemory()-runtime.freeMemory()-heap;
        Arrays.sort(latency);
        System.out.printf(Locale.ROOT,"LOAD n=%d rate=%.2f avg=%.2f median=%.2f p95=%.2f max=%.2f wait=%.2f cpuMs=%.1f allocated=%d retained=%d tx=%d%n",
                n,50/seconds,Arrays.stream(latency).average().orElseThrow()/1e6,(latency[24]+latency[25])/2e6,
                latency[47]/1e6,latency[49]/1e6,Arrays.stream(queue).average().orElseThrow()/1e6,
                cpu/1e6,allocated,retained,peak.get());
    }
}
