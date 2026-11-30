// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.engine.reasoning.EntailmentResult.Status.*;
import static org.karabakom.engine.reasoning.EntailmentResult.Origin.*;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.*;
import java.util.*;
import org.karabakom.engine.explanation.*;
import org.karabakom.engine.validation.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.jena.graph.*;
import org.apache.jena.vocabulary.*;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.explorer.*;
import static org.karabakom.engine.explorer.SemanticEvidence.Kind.*;
import static org.karabakom.engine.reasoning.EnumerationResult.Operation.*;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.graph.*;
import org.karabakom.engine.ontology.*;
import org.karabakom.engine.query.QueryScope;

/**
 * Exercises the shipped catalog and production session entry point under a network guard.
 * Test-only scans capture the asserted named graphs before and after repeated sessions.
 * Ground probes never enumerate an inference view. Timings include lazy work in each
 * contains call. Whole-JVM heap readings have no per-session attribution or service SLA.
 */
class ReasoningIntegrationTest {
    private static final String F = "https://spec.edmcouncil.org/fibo/ontology/";
    private static final String C = "https://www.omg.org/spec/Commons/";
    private static final String B = "https://example.org/independent-banking/vocab/";
    private static final String LCC = "https://www.omg.org/spec/LCC/Countries/";
    private static final Node SUB = RDFS.subClassOf.asNode(), TYPE = RDF.type.asNode();
    private static Node iri(String value) { return NodeFactory.createURI(value); }
    private static Triple claim(String s, Node p, String o) { return Triple.create(iri(s),p,iri(o)); }
    private static final Triple PERSON = claim(F+"FND/AgentsAndPeople/People/Person",SUB,C+"PartiesAndSituations/Agent");

    @Test void qualifiesPackagedScopesAndMeasuresOwnedSessionsOffline() throws Exception {
        var original = ProxySelector.getDefault();
        var attempts = new AtomicInteger();
        ProxySelector.setDefault(new ProxySelector() {
            @Override public List<Proxy> select(URI uri) {
                attempts.incrementAndGet();
                throw new AssertionError("Network access during reasoning integration");
            }
            @Override public void connectFailed(URI uri, SocketAddress address, IOException error) {
                throw new AssertionError(error);
            }
        });
        try {
            long start = System.nanoTime();
            var resources = getClass().getClassLoader();
            var loader = new OntologyLoader(new OntologyResolver(new OntologyCatalogLoader(resources)
                    .load("catalog/catalog-v001.xml")), new OntologyResourceLoader(resources));
            try (var input = resources.getResourceAsStream("catalog/sources.json");
                    var graph = new KnowledgeGraphBuilder(loader,OntologySourceClassifier.fromSources(input))
                            .build("https://karabakom.org/karabakom/ontology/")) {
                long bootstrap = System.nanoTime()-start;
                long init = System.nanoTime();
                var engine = new ReasoningEngine();
                System.out.printf("REASON bootstrapNs=%d engineNs=%d java=%s cpus=%d maxHeap=%d%n", bootstrap,
                        System.nanoTime()-init,Runtime.version(),Runtime.getRuntime().availableProcessors(),Runtime.getRuntime().maxMemory());
                var before = asserted(graph);
                var assertions = before.get("urn:bian:available-1:assertions");
                var diagnostics = before.get("urn:bian:available-1:diagnostics");
                var described = assertions.stream().filter(t -> t.getPredicate().hasURI(B+"describesDomain")).toList();
                assertEquals(17, described.size());
                var domains = assertions.stream().filter(t -> t.getPredicate().equals(TYPE)
                        && t.getObject().hasURI(B+"ServiceDomain")).map(Triple::getSubject).toList();
                assertEquals(17, domains.size());
                var issues = diagnostics.stream().filter(t -> t.getPredicate().hasURI(B+"issueCode")
                        && t.getObject().getLiteralLexicalForm().equals("unverified-operation-mapping"))
                        .map(Triple::getSubject).collect(java.util.stream.Collectors.toSet());
                assertEquals(18, issues.size());
                var operations = diagnostics.stream().filter(t -> issues.contains(t.getSubject())
                        && t.getPredicate().hasURI(B+"affectedResource")).map(Triple::getObject).distinct().toList();
                assertEquals(18, operations.size());
                var targets = new HashSet<Node>();
                assertions.forEach(t -> {
                    if (t.getSubject().isURI()) targets.add(t.getSubject());
                    if (t.getObject().isURI()) targets.add(t.getObject());
                });
                assertTrue(targets.size() <= 512);
                System.out.printf("REASON mappingProbes=%d%n",operations.size()*targets.size());
                for (int pass = 1; pass <= 2; pass++) {
                    for (var scope : List.of(QueryScope.ontologyUnion(),QueryScope.semanticUnion())) {
                        boolean semantic = scope.kind() == QueryScope.Kind.SEMANTIC_UNION;
                        long heapBefore = heap();
                        long open = System.nanoTime();
                        long close;
                        try (var session = engine.open(graph,scope,ReasoningOptions.defaults())) {
                            long opened = System.nanoTime()-open;
                            assertEquals(semantic ? 155796 : 155250, session.assertedTriples());
                            if (pass == 1) {
                                if (!semantic) qualifyMatcher(graph, session);
                                integrated(graph, session, domains, semantic);
                                explorePackaged(session, domains, semantic);
                            }
                            long cold = timedPerson(session);
                            long[] warm = new long[9];
                            for (int i=0;i<warm.length;i++) warm[i] = timedPerson(session);
                            Arrays.sort(warm);
                            realClaims(session);
                            for (var domain : domains)
                                checkScopedConsequence(session, Triple.create(domain,TYPE,iri(B+"ArchitecturalElement")), semantic);
                            for (var link : described)
                                checkScopedConsequence(session, Triple.create(link.getSubject(),
                                        iri(B+"describesElement"),link.getObject()), semantic);
                            if (semantic && pass == 1) {
                                for (var operation : operations)
                                    for (var target : targets)
                                        assertEquals(NOT_ESTABLISHED,session.entails(Triple.create(operation,
                                                iri(B+"representsServiceOperation"),target)).status());
                            }
                            System.out.printf("REASON pass=%d scope=%s size=%d openNs=%d copyNs=%d prepareNs=%d coldNs=%d warmMedianNs=%d heapBefore=%d heapOpen=%d%n",
                                    pass,scope.kind(),session.assertedTriples(),opened,session.snapshotDuration().toNanos(),
                                    session.preparationDuration().toNanos(),cold,warm[4],heapBefore,heap());
                            close = System.nanoTime();
                        }
                        long disposed = System.nanoTime()-close;
                        System.gc();
                        System.out.printf("REASON disposeNs=%d heapAfterGcRequest=%d%n", disposed,heap());
                    }
                }
                try (var pool = Executors.newFixedThreadPool(2)) {
                    var barrier = new CyclicBarrier(2);
                    var tasks = List.of(QueryScope.ontologyUnion(), QueryScope.semanticUnion()).stream().map(scope ->
                        pool.submit(() -> {
                            try (var session = engine.open(graph,scope,ReasoningOptions.defaults())) {
                                barrier.await(30,TimeUnit.SECONDS);
                                for (int i=0;i<8;i++) {
                                    timedPerson(session);
                                    assertEquals(EnumerationResult.Status.COMPLETE,
                                            session.getSuperClasses(PERSON.getSubject(), EnumerationOptions.defaults()).status());
                                }
                            }
                            return true;
                        })).toList();
                    for (var task : tasks) assertTrue(task.get(60,TimeUnit.SECONDS));
                }
                assertEquals(before, asserted(graph));
                assertEquals(0, attempts.get());
            }
        } finally { ProxySelector.setDefault(original); }
    }

    private static void checkScopedConsequence(ReasoningSession session, Triple claim, boolean semantic) {
        var result = session.entails(claim);
        assertEquals(semantic ? ENTAILED : NOT_ESTABLISHED, result.status());
        assertEquals(semantic ? INFERRED : NONE, result.origin());
    }

    private static void qualifyMatcher(KnowledgeGraph graph, ReasoningSession session) {
        var matcher = new SemanticMatcher(graph);
        var options = ExplorerOptions.defaults().withScope(session.context().scope());
        String person = PERSON.getSubject().getURI();
        String party = C+"PartiesAndSituations/Party", agent = PERSON.getObject().getURI();
        var classes = SemanticMatchRequest.Kind.CLASS;
        var properties = SemanticMatchRequest.Kind.OBJECT_PROPERTY;
        var asserted = SemanticMatchRequest.Strategy.ASSERTED_ONLY;
        var demand = SemanticMatchRequest.Strategy.REASONING_ON_DEMAND;
        var always = SemanticMatchRequest.Strategy.REASONING_ALWAYS;
        var positive = SemanticMatchResult.Relation.OFFERED_SUBSUMED_BY_REQUIRED;
        var equivalent = SemanticMatchResult.Relation.EQUIVALENT;
        var directional = SemanticMatchRequest.Objective.DIRECTIONAL;
        var both = SemanticMatchRequest.Objective.BOTH;
        record Probe(String name, String a, String b, SemanticMatchRequest.Kind kind, SemanticMatchRequest.Strategy strategy,
                int depth, SemanticMatchRequest.Objective objective, SemanticMatchResult.Relation expected) {}
        for (var p : List.of(
                new Probe("identity",person,person,classes,demand,0,both,SemanticMatchResult.Relation.EXACT_IDENTITY),
                new Probe("direct",person,party,classes,asserted,8,directional,positive),
                new Probe("directDemand",person,party,classes,demand,8,directional,positive),
                new Probe("directAlways",person,party,classes,always,8,directional,positive),
                new Probe("path",person,agent,classes,asserted,8,directional,positive),
                new Probe("pathDemand",person,agent,classes,demand,8,directional,positive),
                new Probe("ground",person,agent,classes,demand,0,directional,positive),
                new Probe("loan",F+"LOAN/LoansGeneral/Loans/Loan",F+"FBC/DebtAndEquities/Debt/CreditAgreement",classes,demand,0,both,positive),
                new Probe("instrument",F+"FBC/FinancialInstruments/FinancialInstruments/FinancialInstrument",F+"FND/Agreements/Agreements/Agreement",classes,demand,0,both,positive),
                new Probe("authorization",C+"BusinessAuthorizations/Authorization",F+"BE/OwnershipAndControl/Executives/Authorization",classes,demand,0,both,equivalent),
                new Probe("evaluates",F+"FND/Relations/Relations/evaluates",C+"ContextualDesignators/appliesTo",properties,demand,0,both,positive),
                new Probe("designation",F+"FND/Relations/Relations/hasDesignation",C+"RolesAndCompositions/hasRole",properties,demand,0,both,equivalent),
                new Probe("http",B+"HTTPOperation",B+"APIOperation",classes,demand,0,both,positive),
                new Probe("technical",B+"HTTPOperation",B+"TechnicalElement",classes,demand,0,both,positive),
                new Probe("domain",B+"ServiceDomain",B+"ArchitecturalElement",classes,demand,0,both,positive),
                new Probe("describes",B+"describesDomain",B+"describesElement",properties,demand,0,both,positive),
                new Probe("cross",person,B+"ServiceDomain",classes,demand,0,both,SemanticMatchResult.Relation.UNKNOWN))) {
            var request = new SemanticMatchRequest(iri(p.a()),iri(p.b()),p.kind(),p.objective(),
                    new SemanticMatchRequest.Options(p.strategy(),options,p.depth(),3));
            long[] times = new long[5];
            var first = matcher.match(request,session);
            var explanations = new SemanticExplanationEngine();
            var account = explanations.explain(first).observations().getFirst();
            var comparison = (SemanticExplanation.Match) account.summary();
            assertEquals(first.forward(), comparison.forward());
            assertEquals(first.reverse(), comparison.reverse());
            assertEquals(first.relationships(), Set.copyOf(comparison.relationships()));
            assertEquals(first.request(), comparison.request());
            for (var w : first.evidence()) {
                assertTrue(account.evidence().stream().anyMatch(e -> e instanceof SemanticExplanation.Claim c
                        && c.triple().equals(w.claim()) && c.kinds().contains(w.kind())
                        && (w.path().isEmpty() || c.edges().equals(w.path()))));
            }
            if (p.name().equals("loan")) verifyLoanScenario(first, explanations);
            assertEquals(SemanticMatchResult.Completion.COMPLETE,first.completion(),first::toString);
            assertTrue(first.relationships().contains(p.expected()),first::toString);
            for (int i=0; i<times.length; i++) {
                var warm = matcher.match(request,session);
                assertEquals(first.relationships(),warm.relationships());
                assertEquals(first.completion(),warm.completion());
                times[i] = warm.duration().toNanos();
            }
            Arrays.sort(times);
            System.out.printf("MATCH %s firstNs=%d medianNs=%d queries=%d rows=%d calls=%d completion=%s forward=%s reverse=%s heap=%d%n",
                    p.name(),first.duration().toNanos(),times[2],first.assertedQueries(),first.assertedRows(),first.checks().size(),
                    first.completion(),first.forward(),first.reverse(),heap());
        }
    }
    private static void verifyLoanScenario(SemanticMatchResult match, SemanticExplanationEngine explanations) {
        var loan = match.request().offered();
        var credit = match.request().required();
        var data = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
        var shapes = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
        try {
            String sh = "http://www.w3.org/ns/shacl#";
            var id = data.createProperty("https://example.org/localIdentifier");
            var subject = data.createResource("https://example.org/n");
            var type = Triple.create(subject.asNode(), TYPE, loan);
            data.getGraph().add(type);
            data.getGraph().add(Triple.create(loan, SUB, credit));
            var property = shapes.createResource().addProperty(shapes.createProperty(sh + "path"), id)
                    .addProperty(shapes.createProperty(sh + "minCount"), shapes.createTypedLiteral("1",
                            "http://www.w3.org/2001/XMLSchema#integer"));
            shapes.createResource().addProperty(shapes.createProperty(sh + "targetClass"), shapes.asRDFNode(credit))
                    .addProperty(shapes.createProperty(sh + "property"), property);
            var capture = ShapeSet.copyOf(10, shapes);
            var validator = new ShaclValidationEngine();
            var missing = validator.validate(data, capture, ValidationOptions.defaults());
            var first = explanations.explainCombined(match, missing, loan, subject.asNode(), Optional.of(type));
            assertTrue(first.association().orElseThrow().observedFocus());
            var finding = (SemanticExplanation.Finding) first.observations().getLast().evidence().getFirst();
            assertTrue(finding.entry().path().orElseThrow().contains(id.getURI()));
            subject.addProperty(id, "L-1");
            var updated = validator.validate(data, capture, ValidationOptions.defaults());
            var next = explanations.explainCombined(match, updated, loan, subject.asNode(), Optional.of(type));
            assertEquals(ValidationResult.Outcome.CONFORMANT, ((SemanticExplanation.Validation) next.observations().getLast().summary()).outcome());
            assertFalse(next.association().orElseThrow().observedFocus());
            assertEquals(ValidationResult.Outcome.NON_CONFORMANT, ((SemanticExplanation.Validation) first.observations().getLast().summary()).outcome());
        } finally { data.close(); shapes.close(); }
    }

    private static void realClaims(ReasoningSession session) {
        String agreement = F+"FND/Agreements/Agreements/Agreement";
        String instruments = F+"FBC/FinancialInstruments/FinancialInstruments/";
        for (var t : List.of(claim(instruments+"SpotContract",SUB,agreement),claim(instruments+"FinancialInstrument",SUB,agreement),
                claim(F+"LOAN/LoansGeneral/Loans/Loan",SUB,F+"FBC/DebtAndEquities/Debt/CreditAgreement"),
                claim(C+"BusinessAuthorizations/Authorization",SUB,F+"BE/OwnershipAndControl/Executives/Authorization"),
                claim(LCC+"ISO3166-1-CountryCodes/Italy",TYPE,LCC+"CountryRepresentation/GeographicRegion"),
                claim(B+"HTTPOperation",SUB,B+"TechnicalElement"),
                claim("https://rdf.gleif.org/L1/L-097900BFDY0000023584",iri(C+"RolesAndCompositions/playsRole"),
                        F+"FBC/FunctionalEntities/MarketsIndividuals/ServiceProvider-L-097900BFDY0000023584"))) {
            assertEquals(INFERRED, session.entails(t).origin(),t.toString());
        }
        assertEquals(ASSERTED,session.entails(claim(F+"FND/AgentsAndPeople/People/Person",SUB,C+"PartiesAndSituations/Party")).origin());
    }

    private static long timedPerson(ReasoningSession session) {
        long start = System.nanoTime();
        var result = session.entails(PERSON);
        long elapsed = System.nanoTime()-start;
        assertEquals(INFERRED,result.origin());
        return elapsed;
    }


    private static void explorePackaged(ReasoningSession session, List<Node> domains, boolean semantic) {
        var all = EnumerationOptions.defaults();
        var direct = new EnumerationOptions(all.maxResults(), all.maxCandidates(), all.maxComparisons(),
                all.budget(), EnumerationOptions.Mode.DIRECT, false, false, false);
        var person = PERSON.getSubject();
        var local = new EnumerationOptions(128, 4096, 16384, all.budget(), all.mode(), false, false, false,
                EnumerationOptions.TypeCoverage.LOCAL_PREMISES);
        var instrument = iri(F+"FBC/FinancialInstruments/FinancialInstruments/FinancialInstrument");
        measure(session, "PersonSuper", () -> session.getSuperClasses(person, all), PERSON.getObject());
        measure(session, "PersonSub", () -> session.getSubClasses(person, all), null);
        measure(session, "PersonDirect", () -> session.getSuperClasses(person, direct), null);
        measure(session, "Loan", () -> session.getSuperClasses(iri(F+"LOAN/LoansGeneral/Loans/Loan"), all),
                iri(F+"FBC/DebtAndEquities/Debt/CreditAgreement"));
        measure(session, "FinancialInstrument", () -> session.getSubClasses(instrument, all), null);
        var larger = new EnumerationOptions(1024, 4096, 16384, all.budget(), all.mode(), false, false, false);
        measure(session, "FinancialInstrumentFull", () -> session.getSubClasses(instrument, larger), null);
        var limited = session.getSubClasses(instrument, direct);
        assertEquals(EnumerationResult.Status.COMPARISON_LIMIT, limited.status());
        assertTrue(limited.entities().isEmpty());
        System.out.printf("EXPLORE %s InstrumentDirect %s count=0 candidates=%d comparisons=%d firstNs=%d%n",
                session.context().scope().kind(), limited.status(), limited.examinedCandidates(), limited.comparisons(),
                limited.duration().toNanos());
        measure(session, "Authorization", () -> session.getEquivalentClasses(iri(C+"BusinessAuthorizations/Authorization"), all),
                iri(F+"BE/OwnershipAndControl/Executives/Authorization"));
        measure(session, "Italy", () -> session.getTypes(iri(LCC+"ISO3166-1-CountryCodes/Italy"), local),
                iri(LCC+"CountryRepresentation/GeographicRegion"));
        measure(session, "ServiceDomain", () -> session.getSuperClasses(iri(B+"ServiceDomain"), all), iri(B+"ArchitecturalElement"));
        measure(session, "ArchitecturalElement", () -> session.getSubClasses(iri(B+"ArchitecturalElement"), all), iri(B+"ServiceDomain"));
        measure(session, "HTTPOperation", () -> session.getSuperClasses(iri(B+"HTTPOperation"), all), iri(B+"TechnicalElement"));
        for (var domain : domains) {
            var result = session.getTypes(domain, local);
            if (semantic) {
                assertEquals(EnumerationResult.Status.COMPLETE, result.status());
                System.out.printf("EXPLORE domain=%s count=%d candidates=%d%n", domain, result.entities().size(),
                        result.examinedCandidates());
                assertTrue(result.entities().contains(new EnumerationResult.Entry(iri(B+"ServiceDomain"), ASSERTED)));
                assertTrue(result.entities().contains(new EnumerationResult.Entry(iri(B+"ArchitecturalElement"), INFERRED)));
            } else {
                assertEquals(EnumerationResult.Status.UNKNOWN_RESOURCE, result.status());
            }
        }
    }

    private static void measure(ReasoningSession session, String label,
            java.util.function.Supplier<EnumerationResult> query, Node expected) {
        var first = query.get();
        assertTrue(first.status() == EnumerationResult.Status.COMPLETE || first.status() == EnumerationResult.Status.RESULT_LIMIT,
                () -> label + " " + first);
        if (expected != null) assertTrue(first.entities().stream().anyMatch(e -> e.entity().equals(expected)), label);
        assertFalse(first.entities().isEmpty(), label);
        for (var entry : first.entities()) {
            var predicate = switch (first.operation()) {
                case TYPES -> TYPE;
                case EQUIVALENT_CLASSES -> OWL.equivalentClass.asNode();
                default -> SUB;
            };
            var oriented = first.operation() == EnumerationResult.Operation.SUB_CLASSES
                    ? Triple.create(entry.entity(), predicate, first.resource())
                    : Triple.create(first.resource(), predicate, entry.entity());
            assertEquals(entry.origin(), session.entails(oriented).origin(), oriented.toString());
        }
        long[] warm = new long[5];
        for (int i = 0; i < warm.length; i++) {
            var repeated = query.get();
            assertEquals(first.entities(), repeated.entities());
            warm[i] = repeated.duration().toNanos();
        }
        Arrays.sort(warm);
        System.out.printf("EXPLORE %s %s %s count=%d candidates=%d comparisons=%d firstNs=%d medianNs=%d%n",
                session.context().scope().kind(), label, first.status(), first.entities().size(), first.examinedCandidates(),
                first.comparisons(), first.duration().toNanos(), warm[2]);
    }


    private static void integrated(KnowledgeGraph graph, ReasoningSession session, List<Node> domains, boolean semantic) {
        var explorer = new ReasoningAwareExplorer(graph, session);
        var policy = SemanticExplorationOptions.defaults();
        var agent = PERSON.getObject();
        var person = PERSON.getSubject();
        var observed = evidenceProbe(explorer, SUPER_CLASSES, person, policy);
        var party = iri(C+"PartiesAndSituations/Party");
        assertTrue(observed.evidence().stream().anyMatch(e -> e.claim().getObject().equals(party) && e.kinds().contains(ASSERTED_EDGE)));
        assertTrue(observed.evidence().stream().anyMatch(e -> e.claim().getObject().equals(agent) && e.kinds().contains(ASSERTED_PATH)));
        var loan = evidenceProbe(explorer, SUPER_CLASSES, iri(F+"LOAN/LoansGeneral/Loans/Loan"), policy);
        assertTrue(loan.evidence().stream().anyMatch(e -> e.claim().getObject().hasURI(F+"FBC/DebtAndEquities/Debt/CreditAgreement")));
        evidenceProbe(explorer, SUB_CLASSES, iri(F+"FBC/FinancialInstruments/FinancialInstruments/FinancialInstrument"), policy);
        evidenceProbe(explorer, EQUIVALENT_CLASSES, iri(C+"BusinessAuthorizations/Authorization"), policy);
        evidenceProbe(explorer, TYPES, iri(LCC+"ISO3166-1-CountryCodes/Italy"), policy);
        evidenceProbe(explorer, SUPER_CLASSES, iri(B+"ServiceDomain"), policy);
        evidenceProbe(explorer, SUPER_CLASSES, iri(B+"HTTPOperation"), policy);
        evidenceProbe(explorer, SUB_CLASSES, iri(B+"ArchitecturalElement"), policy);
        for (var domain : domains) {
            var r = explorer.explore(TYPES, domain, policy);
            var explanation = new SemanticExplanationEngine().explain(r).observations().getFirst();
            assertEquals(r.enumeration().status().name(), explanation.summary().status());
            assertEquals(r.evidence().size(), explanation.evidence().size());
            if (semantic) {
                assertTrue(r.complete());
                assertTrue(explanation.evidence().stream().anyMatch(e -> e instanceof SemanticExplanation.Claim c
                        && c.triple().equals(Triple.create(domain,TYPE,iri(B+"ServiceDomain")))
                        && c.origin().equals(Optional.of(ASSERTED))));
                assertTrue(explanation.evidence().stream().anyMatch(e -> e instanceof SemanticExplanation.Claim c
                        && c.triple().equals(Triple.create(domain,TYPE,iri(B+"ArchitecturalElement")))
                        && c.origin().equals(Optional.of(INFERRED))));
                assertTrue(r.evidence().stream().anyMatch(e -> e.claim().getObject().hasURI(B+"ServiceDomain") && e.kinds().contains(ASSERTED_EDGE)));
                assertTrue(r.evidence().stream().anyMatch(e -> e.claim().getObject().hasURI(B+"ArchitecturalElement") && e.kinds().equals(Set.of(LOGICAL_ENTAILMENT))));
            } else {
                assertEquals(EnumerationResult.Status.UNKNOWN_RESOURCE, r.enumeration().status());
                assertTrue(r.evidence().isEmpty());
            }
        }
    }

    private static SemanticExplorationResult evidenceProbe(ReasoningAwareExplorer explorer, EnumerationResult.Operation operation,
            Node resource, SemanticExplorationOptions policy) {
        var withMetadata = new SemanticExplorationOptions(policy.enumeration(), policy.maxQueries(), policy.maxRows(), policy.pathDepth(), true);
        var first = explorer.explore(operation, resource, withMetadata);
        var explanation = new SemanticExplanationEngine().explain(first).observations().getFirst();
        assertEquals(first.enumeration().options(), ((SemanticExplanation.Inventory) explanation.summary()).options());
        for (int i = 0; i < first.evidence().size(); i++) {
            var witness = first.evidence().get(i);
            var claim = (SemanticExplanation.Claim) explanation.evidence().get(i);
            assertEquals(witness.claim(), claim.triple());
            assertEquals(witness.origin(), claim.origin().orElseThrow());
            assertEquals(witness.kinds(), Set.copyOf(claim.kinds()));
            if (!witness.path().isEmpty()) assertEquals(witness.path(), claim.edges());
            if (resource.getURI().endsWith("/Loan") && claim.triple().getObject().getURI().endsWith("/CreditAgreement")) {
                assertFalse(claim.edges().isEmpty());
                System.out.println("EXPLAIN packaged loan path " + claim.edges());
            }
        }
        assertTrue(first.enumeration().status() == EnumerationResult.Status.COMPLETE || first.enumeration().status() == EnumerationResult.Status.RESULT_LIMIT);
        assertFalse(first.evidence().isEmpty());
        assertTrue(first.descriptor().isPresent());
        long[] warm = new long[3];
        for (int i=0; i<warm.length; i++) {
            var next = explorer.explore(operation, resource, withMetadata);
            assertEquals(first.evidence(), next.evidence());
            warm[i] = next.duration().toNanos();
        }
        Arrays.sort(warm);
        long ground = 0;
        for (var entry : first.evidence()) {
            long start = System.nanoTime();
            var check = explorer.check(entry.claim());
            ground += System.nanoTime()-start;
            assertEquals(entry.origin(), check.entailment().origin());
            for (var edge : entry.path()) assertEquals(ASSERTED, explorer.check(edge).entailment().origin());
        }
        String name = resource.getURI().substring(resource.getURI().lastIndexOf('/')+1);
        if (first.enumeration().context().scope().equals(QueryScope.semanticUnion()) && first.evidence().size() < 12)
            first.evidence().forEach(e -> System.out.printf("WITNESS %s %s %s %s%n",name,e.claim().getObject(),e.kinds(),e.path()));
        System.out.printf("INTEGRATED %s %s %s %s count=%d edges=%d paths=%d queries=%d rows=%d candidates=%d comparisons=%d first=%d warm=%d enum=%d asserted=%d combine=%d groundSum=%d heap=%d%n",
                first.enumeration().context().scope().kind(), name, first.enumeration().status(), first.paths().status(),
                first.evidence().size(), first.evidence().stream().filter(e -> e.kinds().contains(ASSERTED_EDGE)).count(),
                first.evidence().stream().filter(e -> e.kinds().contains(ASSERTED_PATH)).count(), first.queries(),first.rows(),
                first.enumeration().examinedCandidates(), first.enumeration().comparisons(), first.duration().toNanos(),warm[1],
                first.enumeration().duration().toNanos(),first.assertedDuration().toNanos(),first.combinationDuration().toNanos(),ground,heap());
        System.out.printf("PHASE %s %s traversal=%d witness=%d%n", first.enumeration().context().scope().kind(),
                name, first.traversalDuration().toNanos(), first.witnessDuration().toNanos());
        return first;
    }

    private static long heap() { return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(); }

    private static Map<String,Set<Triple>> asserted(KnowledgeGraph graph) {
        var sets = new HashMap<String,Set<Triple>>();
        for (var descriptor : graph.graphs()) {
            sets.put(descriptor.graphIri(), graph.readGraph(descriptor.graphIri(), view -> {
                var triples = new HashSet<Triple>();
                view.forEach(Node.ANY,Node.ANY,Node.ANY,triples::add);
                return triples;
            }));
        }
        return sets;
    }
}
