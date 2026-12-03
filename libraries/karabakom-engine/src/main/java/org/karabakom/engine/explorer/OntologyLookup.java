// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.time.Duration;
import java.util.*;
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.query.QueryOptions;
import org.karabakom.engine.query.QueryScope;

/**
 * Bounded lexical lookup and one-edge inspection of the configured ontology closure.
 * Exact graph selection requires an installed ontology family descriptor. The default
 * view uses the ontology role alone. Neither path composes enterprise assertions or
 * opens a reasoner. Application callers must authorize the operation before entry.
 * Each page executes a single budgeted explorer operation against the borrowed engine.
 */
public final class OntologyLookup {
    private OntologyLookup() {}

    /** Supported one-page operations. Relationships are asserted in the selected ontology. */
    public enum Mode { LABEL, EXACT, SUPERCLASSES, SUBCLASSES, EQUIVALENT_CLASSES }

    /** The value is label text for LABEL and an absolute IRI for the other modes. */
    public record Request(Mode mode, String value, String module, ConceptType type, String language, int limit, int offset) {
        public Request {
            Objects.requireNonNull(mode);
            if (value == null || value.isBlank() || value.length() > 1024 || limit < 1 || limit > 32
                    || offset < 0 || offset > 4096 || mode == Mode.EXACT && offset != 0
                    || mode != Mode.LABEL && language != null || mode != Mode.LABEL && type != null)
                throw new IllegalArgumentException("INVALID_REQUIREMENT");
            if (language != null) language = ExplorerOptions.language(language);
            if (mode != Mode.LABEL) ExplorerTerms.iri(value);
            if (module != null) ExplorerTerms.iri(module);
        }
    }

    /** Original lexical annotation and language as asserted. */
    public record Annotation(String role, String value, String language) {}
    /** Deterministically ordered asserted categories and literal annotations. */
    public record Concept(String iri, List<String> types, List<Annotation> annotations) {}
    /** A relationship page returns exact neighboring identifiers. */
    public record Result(String composition, List<Concept> concepts, List<String> related, boolean hasMore) {}

    /** Select a role-checked graph before executing any lexical or relationship query. */
    public static Result read(SemanticEngine engine, String composition, Request request, Duration budget) {
        var scope = QueryScope.ontologyUnion();
        if (request.module() != null) {
            if (!engine.hasOntologyGraph(request.module()))
                return new Result(composition, List.of(), List.of(), false);
            scope = QueryScope.namedGraph(request.module());
        }
        var options = new ExplorerOptions(scope, List.of(), new QueryOptions(budget, 4096, 4096, 65536), 16, 8192);
        var explorer = engine.concepts();
        var page = new PageRequest(request.limit(), request.offset());
        String value = request.value();
        return switch (request.mode()) {
            case LABEL -> {
                var search = new ConceptSearchOptions(Set.of(ConceptSearchOptions.Field.LABEL),
                        request.type() == null ? Set.of() : Set.of(request.type()), true, page);
                var result = explorer.search(value, search, options, Optional.ofNullable(request.language()));
                yield new Result(composition, result.items().stream().map(OntologyLookup::project).toList(), List.of(), result.hasMore());
            }
            case EXACT -> new Result(composition, explorer.findConcept(value, options).stream()
                    .map(OntologyLookup::project).toList(), List.of(), false);
            case SUPERCLASSES, SUBCLASSES -> {
                var result = request.mode() == Mode.SUPERCLASSES ? explorer.getSuperClasses(value, page, options)
                        : explorer.getSubClasses(value, page, options);
                yield new Result(composition, List.of(), result.items(), result.hasMore());
            }
            case EQUIVALENT_CLASSES -> {
                var result = explorer.getEquivalentClasses(value, page, options);
                yield new Result(composition, List.of(), result.items(), result.hasMore());
            }
        };
    }

    private static Concept project(ConceptDescriptor concept) {
        var annotations = new ArrayList<Annotation>();
        for (var role : List.of(AnnotationVocabulary.Role.LABEL, AnnotationVocabulary.Role.ALTERNATIVE_LABEL,
                AnnotationVocabulary.Role.DEFINITION, AnnotationVocabulary.Role.COMMENT, AnnotationVocabulary.Role.DESCRIPTION)) {
            concept.values(role).stream().filter(n -> n.isLiteral()).forEach(n -> annotations.add(
                    new Annotation(role.name(), n.getLiteralLexicalForm(), n.getLiteralLanguage())));
        }
        return new Concept(concept.iri(), concept.classifications().stream().map(Enum::name).sorted().toList(), List.copyOf(annotations));
    }
}
