// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.Triple;
import org.apache.jena.rdf.model.InfModel;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.karabakom.engine.graph.KnowledgeGraph;
import static org.karabakom.engine.reasoning.EntailmentResult.Origin.*;
import static org.karabakom.engine.reasoning.EntailmentResult.Status.*;

/**
 * Owns one detached asserted model and its prepared OWL Micro view. Operations and
 * disposal serialize on this session. Admission observes the parent graph's close flag;
 * an admitted operation may finish on its private model while parent close proceeds.
 * No operation acquires a dataset transaction or calls back into a locked parent.
 * Close releases only session resources. Metadata and detached results survive closure.
 *
 * <p>Claim checks use open-world positive entailment. Named equivalence can also be
 * established by subsumption in both directions. Provider failure poisons the session.
 * Time limits are observational after admission, and no consistency certification is made.
 */
public final class ReasoningSession implements AutoCloseable {
    /** An open returns READY. A failed provider is disposed before another request can enter. */
    public enum State { READY, FAILED, CLOSED }
    private KnowledgeGraph parent;
    private Model asserted;
    private InfModel inferred;
    private final ReasoningContext context;
    private final long inputSize;
    private final Duration copyTime;
    private final Duration prepareTime;
    private java.util.Set<Node> classes;
    private State state = State.READY;

    ReasoningSession(KnowledgeGraph parent, Model asserted, InfModel inferred, ReasoningContext context,
            Duration copyTime, Duration prepareTime, java.util.Set<Node> classes) {
        this.classes = classes;
        this.parent = parent;
        this.asserted = asserted;
        this.inferred = inferred;
        this.context = context;
        this.inputSize = asserted.size();
        this.copyTime = copyTime;
        this.prepareTime = prepareTime;
    }

    /** Returns the immutable scope, provider and options applied to every claim. */
    public ReasoningContext context() { return context; }
    /** Returns the distinct selected input count before inference. */
    public long assertedTriples() { return inputSize; }
    /** Elapsed input construction time including acquisition of the read transaction. */
    public Duration snapshotDuration() { return copyTime; }
    /** Elapsed binding and preparation time after the asserted snapshot was detached. */
    public Duration preparationDuration() { return prepareTime; }
    /** Returns the local resource state. Parent closure independently prevents admission. */
    public synchronized State state() { return state; }

    /**
     * Checks a named ground triple. User properties accept named resources and literals.
     * Malformed and pattern terms raise IllegalArgumentException. Anonymous expressions
     * and unqualified vocabulary forms return UNSUPPORTED, even if the triple is asserted.
     * A deadline overrun returns TIMEOUT after Jena yields control.
     */
    public synchronized EntailmentResult entails(Triple claim) {
        return entails(claim, context.options().operationBudget());
    }

    /**
     * Checks a claim with a caller's remaining observational budget. The immutable
     * session context records its configured ceiling. A shorter caller budget
     * limits this observation without modifying the session or subsequent calls.
     */
    public synchronized EntailmentResult entails(Triple claim, Duration remaining) {
        long budget = Math.min(remaining.toNanos(), context.options().operationBudget().toNanos());
        admit();
        long start = System.nanoTime();
        Objects.requireNonNull(claim);
        if (budget <= 0) return result(claim, TIMEOUT, NONE, start, "Operation deadline expired");
        var s = claim.getSubject();
        var p = claim.getPredicate();
        var o = claim.getObject();
        validate(s);
        validate(p);
        validate(o);
        if (!p.isURI() || s.isLiteral()) throw new IllegalArgumentException("Invalid ground subject or predicate");
        if (!s.isURI() || o.isBlank() || !supported(p, o))
            return result(claim, UNSUPPORTED, NONE, start, "Outside qualified named ground forms");
        try {
            var origin = NONE;
            if (asserted.getGraph().contains(claim)) origin = ASSERTED;
            else if (inferred.getGraph().contains(claim) || mutualSubsumption(s, p, o)) origin = INFERRED;
            if (System.nanoTime()-start >= budget)
                return result(claim, TIMEOUT, NONE, start, "Operation exceeded its observational deadline");
            return result(claim, origin == NONE ? NOT_ESTABLISHED : ENTAILED, origin, start, "");
        } catch (RuntimeException failure) {
            release(State.FAILED);
            return result(claim, EXECUTION_FAILURE, NONE, start, failure.getClass().getSimpleName());
        } catch (Error failure) {
            release(State.FAILED);
            throw failure;
        }
    }

    /** Enumerates named superclasses of the request within the admitted session scope. */
    public EnumerationResult getSuperClasses(Node resource, EnumerationOptions options) {
        return explore(EnumerationResult.Operation.SUPER_CLASSES, resource, options);
    }

    /** Enumerates named subclasses below the request within the admitted session scope. */
    public EnumerationResult getSubClasses(Node resource, EnumerationOptions options) {
        return explore(EnumerationResult.Operation.SUB_CLASSES, resource, options);
    }

    /** Enumerates observed named equivalents in the requested direction within the admitted session scope. */
    public EnumerationResult getEquivalentClasses(Node resource, EnumerationOptions options) {
        return explore(EnumerationResult.Operation.EQUIVALENT_CLASSES, resource, options);
    }

    /** Enumerates established named types of the requested individual within the admitted session scope. */
    public EnumerationResult getTypes(Node resource, EnumerationOptions options) {
        return explore(EnumerationResult.Operation.TYPES, resource, options);
    }

    private void admit() {
        if (state != State.READY) throw new IllegalStateException("Reasoning session is " + state);
        if (parent.isClosed()) throw new IllegalStateException("Knowledge graph is closed");
    }

    private synchronized EnumerationResult explore(EnumerationResult.Operation operation, Node resource, EnumerationOptions options) {
        admit();
        Objects.requireNonNull(options);
        validate(resource);
        var request = new NamedExploration(operation, resource, options, context);
        try {
            return request.run(asserted.getGraph(), inferred, classes);
        } catch (RuntimeException failure) {
            release(State.FAILED);
            return request.failure(failure);
        } catch (Error failure) {
            release(State.FAILED);
            throw failure;
        }
    }

    private static void validate(Node term) {
        if (term.isURI()) {
            absolute(term.getURI());
        } else if (term.isLiteral()) {
            absolute(term.getLiteralDatatypeURI());
            if (!term.getLiteralDatatype().isValid(term.getLiteralLexicalForm()))
                throw new IllegalArgumentException("Invalid typed literal");
            if (!term.getLiteralLanguage().isEmpty()) {
                try { new Locale.Builder().setLanguageTag(term.getLiteralLanguage()); }
                catch (java.util.IllformedLocaleException e) { throw new IllegalArgumentException("Invalid language tag", e); }
            }
        } else if (!term.isBlank()) {
            throw new IllegalArgumentException("Expected concrete RDF terms");
        }
    }

    private static void absolute(String iri) {
        if (iri == null || !URI.create(iri).isAbsolute()) throw new IllegalArgumentException("Expected absolute RDF IRI");
    }

    private static boolean supported(Node predicate, Node object) {
        if (predicate.equals(RDF.type.asNode()) || predicate.equals(RDFS.subClassOf.asNode())
                || predicate.equals(RDFS.subPropertyOf.asNode()) || predicate.equals(OWL.equivalentClass.asNode())
                || predicate.equals(OWL.equivalentProperty.asNode())) return object.isURI();
        String iri = predicate.getURI();
        return !iri.startsWith(OWL.NS) && !iri.startsWith(RDF.uri) && !iri.startsWith(RDFS.uri)
                && !iri.startsWith("http://www.w3.org/ns/shacl#");
    }

    private boolean mutualSubsumption(Node s, Node p, Node o) {
        Node relation;
        if (p.equals(OWL.equivalentClass.asNode())) relation = RDFS.subClassOf.asNode();
        else if (p.equals(OWL.equivalentProperty.asNode())) relation = RDFS.subPropertyOf.asNode();
        else return false;
        return inferred.getGraph().contains(s, relation, o) && inferred.getGraph().contains(o, relation, s);
    }

    private EntailmentResult result(Triple claim, EntailmentResult.Status status, EntailmentResult.Origin origin,
            long start, String detail) {
        return new EntailmentResult(claim, status, origin, context, Duration.ofNanos(System.nanoTime()-start), detail);
    }

    /** Waits for any admitted operation and releases the detached models once. */
    @Override public synchronized void close() {
        if (state == State.READY) release(State.CLOSED);
        else state = State.CLOSED;
    }

    private void release(State terminal) {
        state = terminal;
        try { inferred.close(); }
        finally {
            try { asserted.close(); }
            finally { inferred = null; asserted = null; parent = null; classes = null; }
        }
    }
}
