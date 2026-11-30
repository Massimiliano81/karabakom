// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explanation;

import java.util.*;
import java.util.function.IntFunction;
import org.apache.jena.graph.*;
import org.apache.jena.riot.out.NodeFmtLib;
import org.apache.jena.vocabulary.*;
import org.karabakom.engine.explorer.*;
import org.karabakom.engine.reasoning.*;
import org.karabakom.engine.validation.*;
import static org.karabakom.engine.explanation.SemanticExplanation.*;
import static org.karabakom.engine.explorer.SemanticEvidence.Kind.*;

/**
 * Projects already detached observations into explanation records. No graph lookup,
 * entailment, traversal or validation takes place here. Native result fields supply
 * direction, context, coverage and completion. Limits reduce supplementary evidence
 * independently of source status. A caller can reuse an engine concurrently and after
 * releasing every upstream resource. RDF terms and immutable paths are shared.
 */
public final class SemanticExplanationEngine {
    /** Per-observation item cap, per-finding one-hop definition cap and rendered UTF-16 character cap. */
    public record Options(int maxEvidence, int maxDefinitionTriples, int maxCharacters, int maxLookupTriples) {
        /** Inspects captures or report exports of at most 50,000 triples for one-hop enrichment. */
        public Options(int maxEvidence, int maxDefinitionTriples, int maxCharacters) {
            this(maxEvidence, maxDefinitionTriples, maxCharacters, 50_000);
        }
        /** Zero disables supplementary evidence or definition expansion. */
        public Options {
            if (maxEvidence < 0 || maxDefinitionTriples < 0 || maxCharacters < 128 || maxLookupTriples < 0)
                throw new IllegalArgumentException("Nonnegative evidence limits and at least 128 characters required");
        }
    }
    private static final String PROOF = "The reasoning profile supplies positive observations without a complete derivation trace.";
    private static final String OPEN = "An unestablished claim leaves its negation unresolved.";
    private final Options options;

    /** Uses up to 128 evidence items per observation, 16 definition triples per finding and 8192 characters. */
    public SemanticExplanationEngine() { this(new Options(128, 16, 8192)); }
    /** Uses immutable limits for each independent request. */
    public SemanticExplanationEngine(Options options) { this.options = Objects.requireNonNull(options); }

    private Observation observation(Summary summary, int count, IntFunction<Evidence> item, List<String> notes) {
        var evidence = new ArrayList<Evidence>();
        for (int i = 0; i < Math.min(count, options.maxEvidence()); i++) evidence.add(item.apply(i));
        return new Observation(summary, evidence, count, notes);
    }

    private SemanticExplanation single(Observation obs) { return new SemanticExplanation(List.of(obs), Optional.empty()); }

    /** Explains the oriented ground check, including failed and unestablished observations. */
    public SemanticExplanation explain(EntailmentResult result) {
        return single(observation(new Ground(result), result.status() == EntailmentResult.Status.ENTAILED ? 1 : 0,
                i -> logical(result.claim(), result.origin(), List.of()), List.of(PROOF, OPEN)));
    }

    /** Explains a single asserted RDF row, preserving its optional exact named-graph membership. */
    public SemanticExplanation explain(ConceptRelationship row) {
        var t = Triple.create(row.subject(), row.predicate(), row.object());
        return single(observation(new Relationship(row), 1, i -> new Claim(t, List.of(ASSERTED_EDGE),
                Optional.of(EntailmentResult.Origin.ASSERTED), List.of(t)), List.of("The row carries no build UUID or document attribution.")));
    }

    /** Explains the positive entries in their original inventory and preserves local coverage and work limits. */
    public SemanticExplanation explain(EnumerationResult result) { return inventory(result, Optional.empty()); }

    /** Explains enumeration and asserted enrichment as separately completed phases. */
    public SemanticExplanation explain(SemanticExplorationResult result) { return inventory(result.enumeration(), Optional.of(result)); }

    private SemanticExplanation inventory(EnumerationResult r, Optional<SemanticExplorationResult> enriched) {
        var header = new Inventory(r.operation(), r.resource(), r.options(), r.context(), r.status(), r.detail(),
                r.entities().size(), enriched.map(SemanticExplorationResult::options), enriched.flatMap(SemanticExplorationResult::descriptor),
                enriched.map(SemanticExplorationResult::paths), enriched.map(SemanticExplorationResult::metadata),
                enriched.map(SemanticExplorationResult::deadlineExceeded).orElse(false),
                enriched.map(SemanticExplorationResult::complete).orElse(r.status() == EnumerationResult.Status.COMPLETE), r.consistency());
        var notes = new ArrayList<>(List.of(PROOF, OPEN));
        if (r.operation() == EnumerationResult.Operation.TYPES && r.options().typeCoverage() == EnumerationOptions.TypeCoverage.LOCAL_PREMISES)
            notes.add("Local premise coverage can omit other positive types.");
        if (enriched.isPresent()) {
            var items = enriched.get().evidence();
            return single(observation(header, items.size(), i -> {
                var item = items.get(i);
                return logical(item.claim(), item.origin(), item.path());
            }, notes));
        }
        return single(observation(header, r.entities().size(), i -> {
            var entry = r.entities().get(i);
            var n = entry.entity();
            var t = switch (r.operation()) {
                case SUPER_CLASSES -> Triple.create(r.resource(), RDFS.subClassOf.asNode(), n);
                case SUB_CLASSES -> Triple.create(n, RDFS.subClassOf.asNode(), r.resource());
                case EQUIVALENT_CLASSES -> Triple.create(r.resource(), OWL.equivalentClass.asNode(), n);
                case TYPES -> Triple.create(r.resource(), RDF.type.asNode(), n);
            };
            return logical(t, entry.origin(), List.of());
        }, notes));
    }

    private static Claim logical(Triple t, EntailmentResult.Origin origin, List<Triple> path) {
        var support = new SemanticEvidence(t, origin, path);
        var edges = path.isEmpty() && origin == EntailmentResult.Origin.ASSERTED ? List.of(t) : path;
        return new Claim(t, support.kinds().stream().sorted().toList(), Optional.of(origin), edges);
    }

    /** Explains availability, both directional assessments and observed support without new comparisons. */
    public SemanticExplanation explain(SemanticMatchResult r) { return single(match(r)); }

    private Observation match(SemanticMatchResult r) {
        var request = r.request();
        var predicate = request.kind() == SemanticMatchRequest.Kind.CLASS ? RDFS.subClassOf.asNode() : RDFS.subPropertyOf.asNode();
        var forward = Triple.create(request.offered(), predicate, request.required());
        var reverse = Triple.create(request.required(), predicate, request.offered());
        boolean mutual = !forward.equals(reverse) && r.evidence().stream().anyMatch(w -> w.claim().equals(forward))
                && r.evidence().stream().anyMatch(w -> w.claim().equals(reverse));
        var summary = new Match(r.request(), r.snapshotId(), r.graphs(), r.context(), r.relationships().stream().sorted().toList(),
                r.forward(), r.reverse(), r.offeredAvailability(), r.requiredAvailability(), r.completion(), r.checks(), r.consistency(), mutual);
        var items = new ArrayList<Evidence>();
        if (r.relationships().contains(SemanticMatchResult.Relation.EXACT_IDENTITY)) items.add(new Identity(r.request().offered()));
        // A direct assertion and a ground observation may concern exactly the same oriented triple.
        var grouped = new LinkedHashMap<Triple,List<SemanticMatchResult.Witness>>();
        for (var w : r.evidence()) grouped.computeIfAbsent(w.claim(), ignored -> new ArrayList<>()).add(w);
        for (var group : grouped.entrySet()) {
            var t = group.getKey();
            var kinds = EnumSet.noneOf(SemanticEvidence.Kind.class);
            List<Triple> path = List.of();
            for (var w : group.getValue()) {
                kinds.add(w.kind());
                if (!w.path().isEmpty()) path = w.path();
            }
            var origin = r.checks().stream().filter(c -> c.claim().equals(t) && c.status() == EntailmentResult.Status.ENTAILED)
                    .map(EntailmentResult::origin).findFirst();
            if (kinds.contains(ASSERTED_EDGE)) origin = Optional.of(EntailmentResult.Origin.ASSERTED);
            items.add(new Claim(t, List.copyOf(kinds), origin, path));
        }
        var notes = new ArrayList<>(r.limitations());
        if (!r.checks().isEmpty()) notes.add(PROOF);
        notes.add("Unestablished reverse support leaves strict subsumption unresolved.");
        return observation(summary, items.size(), items::get, notes);
    }

    /** Explains the original provider decision and returned findings without consulting any shapes. */
    public SemanticExplanation explain(ValidationResult result) { return single(validation(result, Optional.empty())); }

    /** Resolves direct source-shape triples only after both capture identifiers match. */
    public SemanticExplanation explain(ValidationResult result, ShapeSet capture) {
        return single(validation(result, Optional.of(capture)));
    }

    private Observation validation(ValidationResult r, Optional<ShapeSet> capture) {
        capture.ifPresent(s -> {
            if (!s.id().equals(r.shapeSetId()) || !s.digest().equals(r.shapeDigest()))
                throw new IllegalArgumentException("Shape capture UUID or digest mismatch");
        });
        var header = new Validation(r.status(), r.outcome(), r.scope(), r.snapshotId(), r.graphs(), r.shapeSetId(),
                r.shapeDigest(), r.shapePaths(), r.provider(), r.totalFindings(), r.findings().size(),
                r.dataTriples(), r.shapeTriples(), r.reportTriples().isPresent());
        var notes = new ArrayList<>(r.limitation().stream().toList());
        if (capture.isEmpty() && !r.findings().isEmpty())
            notes.add("Source-shape definitions require the original capture.");
        if (capture.map(ShapeSet::size).orElse(0) > options.maxLookupTriples() ||
                r.reportTriples().map(List::size).orElse(0) > options.maxLookupTriples())
            notes.add("The optional RDF lookup exceeds the configured triple budget.");
        return observation(header, r.findings().size(), i -> {
            var f = r.findings().get(i);
            var definition = outgoing(capture.map(ShapeSet::triples), f.sourceShape());
            var detail = outgoing(r.reportTriples(), f.detail());
            return new Finding(f, definition.triples(), definition.limited(), detail.triples(), detail.limited());
        }, notes);
    }

    private record Statements(List<Triple> triples, boolean limited) {}

    private Statements outgoing(Optional<List<Triple>> graph, Optional<Node> subject) {
        if (graph.isEmpty() || subject.isEmpty()) return new Statements(List.of(), false);
        if (graph.get().size() > options.maxLookupTriples()) return new Statements(List.of(), true);
        var order = Comparator.comparing(SemanticExplanationEngine::terms);
        var matches = new PriorityQueue<Triple>(order.reversed());
        int available = 0;
        for (var t : graph.get()) {
            if (t.getSubject().equals(subject.get())) {
                available++;
                matches.add(t);
                if (matches.size() > options.maxDefinitionTriples()) matches.remove();
            }
        }
        return new Statements(matches.stream().sorted(order).toList(), available > matches.size());
    }

    static String terms(Triple t) {
        return NodeFmtLib.strNT(t.getSubject()) + " " + NodeFmtLib.strNT(t.getPredicate()) + " " + NodeFmtLib.strNT(t.getObject());
    }

    /** Associates a named candidate with a named validation subject. A distinct subject
     * requires an independently supplied, exactly oriented rdf:type statement for the
     * offered class. The caller attests its provenance. A report focus is verified only
     * against returned entries. A graph-level decision is never promoted to an individual one. */
    public SemanticExplanation explainCombined(SemanticMatchResult comparison, ValidationResult report, Node candidate,
            Node subject, Optional<Triple> callerType) {
        if (!candidate.equals(comparison.request().offered()) || !subject.isURI())
            throw new IllegalArgumentException("Expected offered candidate and a named validation subject");
        if (callerType.isPresent()) {
            if (comparison.request().kind() != SemanticMatchRequest.Kind.CLASS ||
                    !callerType.get().equals(Triple.create(subject, RDF.type.asNode(), candidate)))
                throw new IllegalArgumentException("Type statement must link the subject to the offered class");
        } else if (!candidate.equals(subject)) throw new IllegalArgumentException("Missing evidence for distinct subject");
        boolean focus = report.findings().stream().anyMatch(f -> f.focus().equals(subject));
        return new SemanticExplanation(List.of(match(comparison), validation(report, Optional.empty())),
                Optional.of(new Association(candidate, subject, callerType, focus)));
    }

    /** Renders only structured explanation fields, under this engine's character budget. */
    public ExplanationRenderer.Rendered render(SemanticExplanation explanation) {
        return ExplanationRenderer.render(explanation, options.maxCharacters());
    }
}
