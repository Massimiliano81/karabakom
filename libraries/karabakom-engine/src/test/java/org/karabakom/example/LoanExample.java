// SPDX-License-Identifier: Apache-2.0
package org.karabakom.example;

import java.util.List;
import java.util.Optional;
import org.apache.jena.graph.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.*;
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.explorer.*;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.engine.reasoning.*;
import org.karabakom.engine.validation.*;

/** Executable external-library example, compiled against the packaged JARs during
 * acceptance. The caller explicitly sequences schema matching, independent application
 * data validation and historical explanation. Its single prepared session and engine
 * close on every exit. The local identifier rule belongs to this synthetic example. */
public final class LoanExample {
    static final String F = "https://spec.edmcouncil.org/fibo/ontology/";
    static final Node LOAN = NodeFactory.createURI(F + "LOAN/LoansGeneral/Loans/Loan");
    static final Node CREDIT = NodeFactory.createURI(F + "FBC/DebtAndEquities/Debt/CreditAgreement");

    /** Bootstraps from local classpath resources and reuses one explicitly selected session. */
    public static void main(String[] args) {
        try (var engine = SemanticEngine.open(org.karabakom.engine.SemanticEngineConfiguration.banking());
             var session = engine.openSession(QueryScope.semanticUnion(), ReasoningOptions.defaults())) {
            demonstrate(engine, session);
        }
    }

    /** Runs the application example on an already open engine, borrowing its compatible session. */
    public static void demonstrate(SemanticEngine engine, ReasoningSession session) {
        var scope = session.context().scope();
        var discovery = ExplorerOptions.defaults().withScope(scope);
        for (var endpoint : List.of(LOAN, CREDIT))
            engine.concepts().findConcept(endpoint.getURI(), discovery).orElseThrow();
        var options = new SemanticMatchRequest.Options(SemanticMatchRequest.Strategy.REASONING_ON_DEMAND, discovery, 0, 3);
        var match = engine.match(new SemanticMatchRequest(LOAN, CREDIT, SemanticMatchRequest.Kind.CLASS,
                SemanticMatchRequest.Objective.BOTH, options), session);
        if (match.forward() != SemanticMatchResult.Assessment.ESTABLISHED || match.evidence().isEmpty())
            throw new IllegalStateException("Expected positive Loan to CreditAgreement evidence");
        var data = ModelFactory.createDefaultModel();
        var shapes = ModelFactory.createDefaultModel();
        try {
            String sh = "http://www.w3.org/ns/shacl#";
            var id = data.createProperty("https://example.org/localIdentifier");
            var subject = data.createResource("https://example.org/n");
            var type = Triple.create(subject.asNode(), RDF.type.asNode(), LOAN);
            data.getGraph().add(type);
            data.getGraph().add(Triple.create(LOAN, RDFS.subClassOf.asNode(), CREDIT));
            var property = shapes.createResource().addProperty(shapes.createProperty(sh + "path"), id)
                    .addProperty(shapes.createProperty(sh + "minCount"), shapes.createTypedLiteral("1",
                            "http://www.w3.org/2001/XMLSchema#integer"));
            shapes.createResource().addProperty(shapes.createProperty(sh + "targetClass"), shapes.asRDFNode(CREDIT))
                    .addProperty(shapes.createProperty(sh + "property"), property);
            var capture = ShapeSet.copyOf(16, shapes);
            var policy = ValidationOptions.defaults();
            var before = engine.validate(data, capture, policy);
            if (before.findings().stream().noneMatch(f -> f.focus().equals(subject.asNode())
                    && f.path().orElse("").contains(id.getURI()))) throw new IllegalStateException("Expected missing identifier");
            var explanations = engine.explanations();
            var original = explanations.explainCombined(match, before, LOAN, subject.asNode(), Optional.of(type));
            subject.addProperty(id, "L-1");
            var after = engine.validate(data, capture, policy);
            if (after.outcome() != ValidationResult.Outcome.CONFORMANT || before.outcome() != ValidationResult.Outcome.NON_CONFORMANT)
                throw new IllegalStateException("Unexpected historical validation outcomes");
            System.out.println(explanations.render(original).text());
            System.out.println(explanations.render(explanations.explainCombined(match, after, LOAN, subject.asNode(),
                    Optional.of(type))).text());
        } finally { data.close(); shapes.close(); }
    }
}
