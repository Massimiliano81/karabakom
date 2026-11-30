// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.validation;

import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.engine.validation.ValidationResult.Outcome.*;
import static org.karabakom.engine.validation.ValidationResult.Status.*;
import java.io.StringReader;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Exercises Jena through the public trusted-caller interface. Independent snapshots
 * separate shape syntax errors, provider decisions and operational budgets. Synthetic
 * fixtures intentionally use tiny graphs so a positive target cannot pass vacuously. */
class ShaclValidationEngineTest {
    private static final String PREFIX = """
            @prefix sh: <http://www.w3.org/ns/shacl#> .
            @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
            @prefix e: <https://example.org/> .
            """;
    private final ShaclValidationEngine engine = new ShaclValidationEngine();
    private final ValidationOptions defaults = ValidationOptions.defaults();

    private Model model(String ttl) {
        var m = ModelFactory.createDefaultModel();
        RDFDataMgr.read(m, new StringReader(PREFIX + ttl), null, Lang.TTL);
        return m;
    }

    private ShapeSet profile(String ttl) {
        var m = model(ttl);
        try { return ShapeSet.copyOf(1000, m); } finally { m.close(); }
    }

    private ValidationResult run(String data, String shapes) {
        var m = model(data);
        try { return engine.validate(m, profile(shapes), defaults); } finally { m.close(); }
    }

    @ParameterizedTest
    @CsvSource(delimiter=';', value={
            "sh:minCount 2; MinCount", "sh:maxCount 0; MaxCount", "sh:class e:T; Class",
            "sh:datatype xsd:integer; Datatype", "sh:minInclusive 0; MinInclusive",
            "sh:minLength 4; MinLength", "sh:maxLength 1; MaxLength",
            "sh:pattern '^z'; Pattern", "sh:nodeKind sh:IRI; NodeKind", "sh:in ('x'); In",
            "sh:hasValue 'x'; HasValue", "sh:node [sh:class e:T]; Node",
            "sh:and ([sh:class e:T] [sh:nodeKind sh:Literal]); And",
            "sh:or ([sh:class e:T] [sh:nodeKind sh:IRI]); Or", "sh:not [sh:nodeKind sh:Literal]; Not"})
    void coreFinding(String constraint, String component) {
        var result = run("e:n e:p 'abc'.", "e:s sh:targetNode e:n; sh:property [sh:path e:p; " + constraint + "].");
        assertEquals(NON_CONFORMANT, result.outcome(), result::toString);
        var finding = result.findings().getFirst();
        assertTrue(finding.constraintComponent().getURI().endsWith("#" + component + "ConstraintComponent"));
        assertEquals("https://example.org/n", finding.focus().getURI());
        assertTrue(finding.sourceShape().orElseThrow().isBlank());
        assertTrue(finding.path().orElseThrow().contains("https://example.org/p"));
    }

    @ParameterizedTest
    @ValueSource(strings={"sh:targetClass e:T", "sh:targetSubjectsOf e:p", "sh:targetObjectsOf e:q", "sh:targetNode e:n"})
    void closedShapeTargets(String target) {
        var r = run("e:n a e:T; e:p 7. e:x e:q e:n.", "e:s " + target + "; sh:closed true.");
        assertEquals(NON_CONFORMANT, r.outcome(), r::toString);
        assertTrue(r.findings().stream().allMatch(f -> f.focus().getURI().endsWith("/n") && f.value().isPresent()));
    }

    @Test void detachedStructuredReport() {
        var r = run("", "e:s sh:targetNode e:n; sh:property [sh:path (e:p [sh:inversePath e:q]); sh:minCount 1;"
                + " sh:message 'missing'@en, 'assente'@it; sh:severity sh:Warning].");
        assertEquals(NON_CONFORMANT, r.outcome(), r::toString);
        var f = r.findings().getFirst();
        assertTrue(f.path().orElseThrow().contains("^"));
        assertTrue(f.value().isEmpty());
        assertTrue(f.severity().getURI().endsWith("#Warning"));
        assertEquals(Set.of("en","it"), f.messages().stream().map(n -> n.getLiteralLanguage()).collect(java.util.stream.Collectors.toSet()));
    }

    @ParameterizedTest
    @ValueSource(strings={"SERVICE <https://example.org/> { ?s ?p ?o }",
            "FILTER(<https://example.org/function>($this))", "FILTER EXISTS { SERVICE ?endpoint { ?s ?p ?o } }"})
    void rejectsUnqualifiedQueries(String pattern) {
        var r = run("", "e:s sh:targetNode e:n; sh:sparql [sh:select 'SELECT $this WHERE { "+pattern+" }'].");
        assertEquals(UNSUPPORTED, r.status(), r::toString);
        assertEquals(UNDETERMINED, r.outcome());
    }

    @Test void shapeAdmission() {
        assertEquals(INVALID_SHAPES, run("", "").status());
        assertEquals(INVALID_SHAPES, run("", "e:s sh:targetNode e:n; sh:minCount -2.").status());
        assertEquals(UNSUPPORTED, run("", "e:s sh:targetNode e:n; sh:js e:x.").status());
        assertEquals(UNSUPPORTED, run("", "e:s sh:targetNode e:n; sh:node e:s.").status());
        assertThrows(RuntimeException.class, () -> ShapeSet.load(10, "missing/shapes.ttl"));
        assertThrows(RuntimeException.class, () -> ShapeSet.load(10, "rdf/invalid.ttl"));
    }

    @Test void financialCompleteness() {
        String loan = "<https://spec.edmcouncil.org/fibo/ontology/LOAN/LoansGeneral/Loans/Loan>";
        String credit = "<https://spec.edmcouncil.org/fibo/ontology/FBC/DebtAndEquities/Debt/CreditAgreement>";
        String schema = loan + " <http://www.w3.org/2000/01/rdf-schema#subClassOf> " + credit + ". e:n a " + loan + ".";
        String shape = "e:s sh:targetClass " + credit + "; sh:property [sh:path e:localIdentifier; sh:minCount 1].";
        assertEquals(NON_CONFORMANT, run(schema, shape).outcome());
        assertEquals(CONFORMANT, run(schema + " e:n e:localIdentifier 'L-1'.", shape).outcome());
        assertEquals(CONFORMANT, run(schema, "e:s sh:targetNode e:n; sh:class " + credit + ".").outcome());
    }

    @Test void budgetsAndConcurrentSnapshots() throws Exception {
        var shapes = profile("e:s sh:targetNode e:n,e:m; sh:property [sh:path e:p; sh:minCount 1].");
        var data = model("e:n e:p [].");
        try (var tasks = Executors.newFixedThreadPool(2)) {
            var first = tasks.submit(() -> engine.validate(data, shapes, defaults));
            var second = tasks.submit(() -> engine.validate(data, shapes, defaults));
            assertEquals(first.get().findings(), second.get().findings());
            var budget = Duration.ofSeconds(20);
            assertEquals(INPUT_LIMIT, engine.validate(data, shapes, new ValidationOptions(0,100,1,budget,budget)).status());
            assertEquals(INPUT_LIMIT, engine.validate(data, shapes, new ValidationOptions(10,0,1,budget,budget)).status());
            assertEquals(TIMEOUT, engine.validate(data, shapes, new ValidationOptions(10,100,1,budget,Duration.ZERO)).status());
            assertEquals(TIMEOUT, engine.validate(data, shapes, new ValidationOptions(10,100,1,Duration.ZERO,budget)).status());
            var limited = engine.validate(data, shapes, new ValidationOptions(10,100,0,budget,budget));
            assertEquals(RESULT_LIMIT, limited.status());
            assertEquals(NON_CONFORMANT, limited.outcome());
            assertEquals(1, limited.totalFindings());
            assertTrue(limited.findings().isEmpty());
            assertEquals(1, data.size());
        } finally { data.close(); }
    }

    @Test void reportExportAndProviderFailureCleanup() {
        var shapes = profile("e:s sh:targetNode e:n; sh:property [sh:path (e:p e:q); sh:minCount 1].");
        var data = model("");
        var budget = Duration.ofSeconds(5);
        try {
            var result = engine.validate(data, shapes, new ValidationOptions(1,100,2,budget,budget,100));
            assertEquals(COMPLETE, result.status());
            assertTrue(result.reportTriples().orElseThrow().stream().anyMatch(t -> t.getPredicate().getURI().endsWith("#resultPath")));
            result = engine.validate(data, shapes, new ValidationOptions(1,100,2,budget,budget,1));
            assertEquals(RESULT_LIMIT, result.status());
            assertEquals(NON_CONFORMANT, result.outcome());
            assertTrue(result.reportTriples().isEmpty());

            var captured = new java.util.ArrayList<org.apache.jena.graph.Graph>();
            var failing = new ShaclValidationEngine((parsed, graph) -> {
                captured.add(parsed.getGraph());
                captured.add(graph);
                throw new IllegalStateException("provider failed");
            });
            result = failing.validate(data, shapes, defaults);
            assertEquals(EXECUTION_FAILURE, result.status());
            assertEquals(UNDETERMINED, result.outcome());
            assertTrue(captured.stream().allMatch(org.apache.jena.graph.Graph::isClosed));
            assertFalse(data.isClosed());
        } finally { data.close(); }
    }

    @Test void combinedShapesAndAnonymousData() {
        var target = model("e:s sh:targetClass <https://www.omg.org/spec/Commons/BusinessAuthorizations/Authorization>.");
        var rule = model("e:s sh:property [sh:path (e:issuer e:id); sh:minCount 1].");
        var data = model("e:a a <https://www.omg.org/spec/Commons/BusinessAuthorizations/Authorization>; e:issuer [e:id '123'].");
        try {
            var combined = ShapeSet.copyOf(100, target, rule);
            assertEquals(combined.digest(), ShapeSet.copyOf(100, rule, target).digest());
            assertEquals(combined.size(), combined.triples().size());
            assertEquals(1, target.size());
            rule.removeAll();
            assertEquals(CONFORMANT, engine.validate(data, combined, defaults).outcome());
            data.removeAll(null, data.createProperty("https://example.org/id"), null);
            assertEquals(NON_CONFORMANT, engine.validate(data, combined, defaults).outcome());
        } finally { target.close(); rule.close(); data.close(); }
    }

    @Test void sampleSmallValidations() throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (String scenario : List.of("positive", "negative", "limited", "concurrent")) {
                for (int sample = 0; sample < 4; sample++) {
                    Callable<ValidationResult> task = () -> {
                        var data = model(scenario.equals("positive") ? "e:n e:p 1. e:m e:p 2." : "");
                        try {
                            var shapes = profile("e:s sh:targetNode e:n,e:m; sh:property [sh:path e:p; sh:minCount 1].");
                            var options = scenario.equals("limited") ? new ValidationOptions(10,10,1,
                                    defaults.preparationBudget(), defaults.validationBudget()) : defaults;
                            return engine.validate(data, shapes, options);
                        } finally { data.close(); }
                    };
                    long start = System.nanoTime();
                    ValidationResult result;
                    if (scenario.equals("concurrent")) {
                        var pair = pool.invokeAll(List.of(task, task));
                        result = pair.getFirst().get();
                        assertEquals(result.outcome(), pair.getLast().get().outcome());
                    } else { result = task.call(); }
                    long micros = (System.nanoTime()-start)/1000;
                    assertEquals(scenario.equals("positive") ? CONFORMANT : NON_CONFORMANT, result.outcome());
                    System.out.printf("SHACL %s sample=%d us=%d data=%d shapes=%d total=%d returned=%d%n",
                            scenario, sample, micros, result.dataTriples(), result.shapeTriples(),
                            result.totalFindings(), result.findings().size());
                }
            }
        }
    }
}
