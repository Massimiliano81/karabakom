// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.*;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.karabakom.engine.graph.OntologyGraphView;
import static org.karabakom.engine.matching.InstalledConceptIndex.*;

/** One private candidate superimposed on a caller-scoped vocabulary. No active catalog writes. */
public final class CustomerVocabulary {
    /** Only this source adapter can mark a graph as a reviewed customer edition. */
    static final class Scope implements VocabularyAccess.Scope {
        private final boolean confirmed;
        private Scope(boolean confirmed) { this.confirmed = confirmed; }
        @Override public Set<String> select(Set<String> candidates) { return candidates; }

        String admit(String language,String predicate) {
            if (!language.isEmpty())
                return eligible(language.toLowerCase(Locale.ROOT),"LABEL","","") ? "ENGLISH_TAG" : null;
            return confirmed && Set.of(RDFS+"label",SKOS+"prefLabel",SKOS+"altLabel",SKOS+"hiddenLabel")
                    .contains(predicate) ? "ADMIN_CONFIRMED_ENGLISH" : null;
        }
    }

    /** The store issues these edition IDs only after revalidating the administrator's receipt. */
    public static VocabularyAccess.Scope installedScope(String edition) {
        return edition.startsWith("urn:karabakom:customer:") ? new Scope(true) : candidates -> candidates;
    }

    /** Evidence keys retain the exact source identity even across successor editions. */
    public record Evidence(String concept,List<String> types,Lexeme word,boolean reviewRequired) {}

    private final InstalledConceptIndex index;
    private final String edition;
    private final List<Evidence> evidence;
    private final int concepts;

    /** Build the same English-3 index used for active matching, with a separate composition identity. */
    public CustomerVocabulary(VocabularyAccess active, Model customer, String pin, boolean confirmed,long end) {
        if (!pin.matches("[a-f0-9]{64}")) throw new IllegalArgumentException();
        check(end);
        checkClaims(customer);
        edition = "urn:karabakom:customer:"+pin;
        index = new InstalledConceptIndex(visitor -> {
            var current = active.visit(visitor);
            var scope = new Scope(confirmed);
            OntologyGraphView.visit(edition, customer, (id,graph) -> visitor.accept(id,graph,null,scope));
            return new VocabularyAccess.Identity(SemanticDigest.digest(current.composition()+"|"+edition),current.snapshot());
        },end);
        var terms = index.uniqueTerms().filter(t -> t.edition().equals(edition))
                .sorted(Comparator.comparing(Term::concept)).toList();
        concepts = terms.size();
        var rows = new ArrayList<Evidence>();
        for (var term : terms) {
            check(end);
            for (var word : term.words()) {
                if (word.predicate().isEmpty() || word.role().equals("DERIVED_INITIALS")) continue;
                // A shared spelling is a review signal only. Never assign another IRI from a label.
                boolean shared = shared(index,term.concept(),word);
                rows.add(new Evidence(term.concept(),term.types(),word,shared));
            }
        }
        evidence = List.copyOf(rows);
        check(end);
    }

    /** Never treat assertions in the source as an independent canonical decision. */
    public static void checkClaims(Model customer) {
        for (String predicate : List.of(OWL+"equivalentClass",OWL+"equivalentProperty",OWL+"sameAs",SKOS+"exactMatch"))
            if (customer.getGraph().contains(Node.ANY,NodeFactory.createURI(predicate),Node.ANY))
                throw new IllegalStateException("CANONICAL_REVIEW_REQUIRED");
    }

    private static boolean shared(InstalledConceptIndex index,String concept,Lexeme word) {
        return lexical(word) && (index.incomplete(word.phrase()) || index.lookup(word.phrase()).stream()
                        .anyMatch(other -> !other.concept().equals(concept) && other.words().stream()
                                .anyMatch(w -> w.phrase().equals(word.phrase()) && lexical(w))));
    }

    /** Unresolved homonyms in an intended composition require review before activation. */
    public static void checkLabels(InstalledConceptIndex index,long end) {
        index.uniqueTerms().filter(term -> term.edition().startsWith("urn:karabakom:customer:")).forEach(term -> {
            check(end);
            if (term.words().stream().anyMatch(word -> shared(index,term.concept(),word)))
                throw new IllegalStateException("CANONICAL_REVIEW_REQUIRED");
        });
    }

    static boolean lexical(Lexeme word) {
        return Set.of("LABEL","ALTERNATIVE","SYNONYM").contains(word.role());
    }

    public String edition() { return edition; }
    public String composition() { return index.composition; }
    public int concepts() { return concepts; }
    public List<Evidence> evidence() { return evidence; }

    /** Private evaluation only. Never construct a registration, canonical decision or publication. */
    public DeterministicMatching.Evaluation evaluate(List<MatchingInput> inputs,long end) {
        return DeterministicMatching.evaluate(index,inputs,end);
    }
}
