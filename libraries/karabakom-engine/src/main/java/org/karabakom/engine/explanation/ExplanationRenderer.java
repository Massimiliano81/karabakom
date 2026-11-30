// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explanation;

import java.util.*;
import org.apache.jena.graph.*;
import org.apache.jena.riot.out.NodeFmtLib;
import org.karabakom.engine.reasoning.ReasoningContext;
import static org.karabakom.engine.explanation.SemanticExplanation.*;

/** Deterministic English plain-text projection of the detached record. Status and
 * primary conclusions precede detail. RDF terms use Jena's term formatter, and line
 * breaks and control characters in supplied text remain literal data. Instances
 * are private to a render call. Character truncation has its own explicit flag.
 * The character cap bounds output, independently of source and evidence limits. */
public final class ExplanationRenderer {
    private static final String MARKER = "\n[Text truncated]";
    private final StringBuilder text = new StringBuilder();
    private final int limit;
    private boolean clipped;

    private ExplanationRenderer(int limit) { this.limit = limit; }

    /** Plain text with an independent indication of character truncation. */
    public record Rendered(String text, boolean truncated) {}

    static Rendered render(SemanticExplanation explanation, int limit) {
        var writer = new ExplanationRenderer(limit);
        for (var o : explanation.observations()) writer.headline(o);
        for (var o : explanation.observations()) {
            for (var note : o.limitations()) writer.line("Limitation", note);
            writer.source(o.summary());
        }
        explanation.association().ifPresent(a -> {
            writer.line("Caller-associated subject", term(a.subject()));
            a.callerType().ifPresent(t -> writer.line("Caller-supplied type", SemanticExplanationEngine.terms(t)));
            writer.line("Returned finding names this subject", a.observedFocus());
            writer.line("Validation decision applies to", "the entire supplied graph");
            if (!a.observedFocus()) writer.line("Association scope", "the caller's scenario; the report supplies no confirming focus entry");
        });
        for (var o : explanation.observations()) {
            for (var item : o.evidence()) {
                if (writer.clipped) break;
                writer.evidence(item);
            }
        }
        if (writer.clipped) {
            int end = Math.min(writer.text.length(), limit - MARKER.length());
            if (end > 0 && Character.isHighSurrogate(writer.text.charAt(end - 1))) end--;
            writer.text.setLength(end);
            writer.text.append(MARKER);
        }
        return new Rendered(writer.text.toString(), writer.clipped);
    }

    private static String term(Node node) { return NodeFmtLib.strNT(node); }

    private void headline(Observation observation) {
        switch (observation.summary()) {
            case Ground g -> line("Ground claim", g.status() + " (" + g.result().origin() + ")");
            case Inventory i -> line("Inventory " + i.operation(), i.status() + ", source complete " + i.sourceComplete());
            case Match m -> line("Match " + m.status(), "offered to required " + m.forward() + ", required to offered " + m.reverse());
            case Validation v -> {
                String detail = v.outcome() == org.karabakom.engine.validation.ValidationResult.Outcome.UNDETERMINED
                        ? ", no completed report" : ", provider findings returned " + v.returnedFindings() + " of " + v.totalFindings();
                line("SHACL " + v.status(), v.outcome() + detail);
            }
            case Relationship r -> line("Asserted explorer row", r.row().direction());
        }
        if (observation.truncated())
            line("Explanation evidence limited", observation.evidence().size() + " of " + observation.availableEvidence() + " items retained");
    }

    private void source(Summary summary) {
        switch (summary) {
            case Ground g -> {
                line("Requested claim", SemanticExplanationEngine.terms(g.result().claim()));
                line("Consistency", g.result().consistency());
                line("Source detail", g.result().detail());
                context(g.result().context());
            }
            case Inventory i -> {
                line("Resource", term(i.resource()));
                line("Entries", i.entries());
                i.descriptor().flatMap(d -> d.preferredLabel()).ifPresent(n -> line("Recorded label", term(n)));
                line("Enumeration mode", i.options().mode());
                if (i.operation() == org.karabakom.engine.reasoning.EnumerationResult.Operation.TYPES)
                    line("Type coverage", i.options().typeCoverage());
                line("Consistency", i.consistency());
                line("Source detail", i.detail());
                i.paths().ifPresent(p -> line("Path phase", p.status() + " " + p.detail()));
                i.metadata().ifPresent(p -> line("Metadata phase", p.status() + " " + p.detail()));
                if (i.deadlineExceeded()) line("Exploration deadline", "exceeded");
                context(i.context());
            }
            case Match m -> {
                line("Offered", term(m.request().offered()) + " (" + m.offeredAvailability() + ")");
                line("Required", term(m.request().required()) + " (" + m.requiredAvailability() + ")");
                line("Strategy", m.request().options().strategy());
                line("Observed relationships", m.relationships());
                if (m.witnessedMutualSubsumption()) line("Equivalence support", "subsumption witnesses in both directions");
                line("Consistency", m.consistency());
                line("Selected scope", m.request().options().explorer().scope());
                line("Snapshot", m.snapshotId());
                m.context().ifPresent(this::context);
                for (var c : m.checks()) line("Ground check " + c.status() + " (" + c.origin() + ")",
                        SemanticExplanationEngine.terms(c.claim()) + " " + c.detail());
            }
            case Validation v -> {
                line("Data", v.scope().map(Object::toString).orElse("independent caller model"));
                v.snapshotId().ifPresent(id -> line("Snapshot", id));
                line("Validator", v.provider());
                line("Shape capture", v.shapeSetId() + " SHA-256 " + v.digest());
                for (String path : v.shapePaths()) line("Shape resource", path);
            }
            case Relationship r -> {
                line("Asserted statement", SemanticExplanationEngine.terms(Triple.create(r.row().subject(), r.row().predicate(), r.row().object())));
                r.row().graphIri().ifPresent(iri -> line("Statement membership", iri));
            }
        }
    }

    private void context(ReasoningContext c) {
        line("Reasoning", c.profile() + " (" + c.provider() + " " + c.version() + ")");
        line("Reasoning input", c.scope() + " in snapshot " + c.snapshotId());
    }

    private void evidence(Evidence item) {
        switch (item) {
            case Identity i -> line("Exact RDF identity", term(i.term()));
            case Claim c -> {
                line("Support " + c.kinds(), SemanticExplanationEngine.terms(c.triple()));
                c.origin().ifPresent(o -> line("Observed origin", o));
                if (c.kinds().contains(org.karabakom.engine.explorer.SemanticEvidence.Kind.ASSERTED_PATH))
                    line("Edges in the recorded shortest path", c.edges().size());
                if (c.edges().size() > 1 || !c.edges().isEmpty() && !c.edges().getFirst().equals(c.triple()))
                    for (var edge : c.edges()) {
                        if (clipped) break;
                        line("Asserted edge", SemanticExplanationEngine.terms(edge));
                    }
            }
            case Finding f -> {
                var e = f.entry();
                line("Finding focus", term(e.focus()));
                e.path().ifPresent(p -> line("Result path", p));
                e.value().ifPresent(n -> line("Value", term(n)));
                e.sourceShape().ifPresent(n -> line("Source shape", term(n)));
                e.sourceConstraint().ifPresent(n -> line("Source constraint", term(n)));
                line("Constraint component", term(e.constraintComponent()));
                line("Severity", term(e.severity()));
                for (var message : e.messages()) {
                    if (clipped) break;
                    line("Provider message", term(message));
                }
                e.detail().ifPresent(n -> line("Provider detail reference", term(n)));
                for (var t : f.definition()) line("Captured shape statement", SemanticExplanationEngine.terms(t));
                if (f.definitionTruncated()) line("Shape definition", "lookup or inventory limited");
                for (var t : f.detailStatements()) line("Report detail statement", SemanticExplanationEngine.terms(t));
                if (f.detailTruncated()) line("Report detail", "lookup or inventory limited");
            }
        }
    }

    private void line(String label, Object value) {
        if (clipped) return;
        if (!text.isEmpty()) append("\n");
        append(label);
        append(": ");
        String s = value.toString();
        for (int i = 0; i < s.length() && !clipped; i++) {
            char c = s.charAt(i);
            if (Character.isISOControl(c) || Character.getType(c) == Character.FORMAT || c == '\u2028' || c == '\u2029')
                append("\\u" + HexFormat.of().toHexDigits(c));
            else if (text.length() < limit) text.append(c);
            else clipped = true;
        }
    }

    private void append(String value) {
        int take = Math.min(value.length(), limit - text.length());
        text.append(value, 0, take);
        if (take < value.length()) clipped = true;
    }
}
