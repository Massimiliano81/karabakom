// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/**
 * Immutable configurable annotation roles and presentation precedence. Standard
 * RDF vocabularies are supplied by defaults; application vocabularies can extend
 * roles without introducing family-specific Java logic. Predicates remain exact
 * IRIs and values retain native RDF terms. Declared owl:AnnotationProperty values
 * are also included in descriptor metadata even without a configured role.
 * Predicate order breaks ties after language preference, never rewrites RDF.
 * @param predicates ordered predicate IRIs per presentation/search role
 * @param defaultLanguage fallback language after caller preferences
 */
public record AnnotationVocabulary(Map<Role, List<String>> predicates, String defaultLanguage) {
    /** Presentation roles, not new semantic predicates or inferred assertions. */
    public enum Role { LABEL, ALTERNATIVE_LABEL, DEFINITION, DESCRIPTION, COMMENT, DEFINED_BY, SEE_ALSO, DEPRECATED, REPLACEMENT }
    /** Copies all levels and validates configured IRIs and fallback language. */
    public AnnotationVocabulary {
        var copy = new EnumMap<Role, List<String>>(Role.class);
        predicates.forEach((role, values) -> copy.put(role, values.stream().peek(ExplorerTerms::iri).distinct().toList()));
        for (var role : Role.values()) { copy.putIfAbsent(role, List.of()); }
        predicates = Map.copyOf(copy);
        defaultLanguage = ExplorerOptions.language(defaultLanguage);
    }
    /** Returns standard RDF/SKOS/Dublin Core roles without vendor-specific predicates. */
    public static AnnotationVocabulary defaults() {
        return new AnnotationVocabulary(Map.of(
                Role.LABEL, List.of(ExplorerTerms.SKOS + "prefLabel", ExplorerTerms.RDFS + "label", ExplorerTerms.DCT + "title"),
                Role.ALTERNATIVE_LABEL, List.of(ExplorerTerms.SKOS + "altLabel", ExplorerTerms.SKOS + "hiddenLabel"),
                Role.DEFINITION, List.of(ExplorerTerms.SKOS + "definition"),
                Role.DESCRIPTION, List.of(ExplorerTerms.DCT + "description", ExplorerTerms.DCT + "abstract"),
                Role.COMMENT, List.of(ExplorerTerms.RDFS + "comment"),
                Role.DEFINED_BY, List.of(ExplorerTerms.RDFS + "isDefinedBy"),
                Role.SEE_ALSO, List.of(ExplorerTerms.RDFS + "seeAlso"),
                Role.DEPRECATED, List.of(ExplorerTerms.OWL + "deprecated"),
                Role.REPLACEMENT, List.of(ExplorerTerms.DCT + "isReplacedBy")), "en");
    }
    /** Returns a new vocabulary with one role replaced; other roles are preserved. */
    public AnnotationVocabulary with(Role role, List<String> iris) {
        var copy = new EnumMap<Role, List<String>>(Role.class);
        copy.putAll(predicates);
        copy.put(role, iris);
        return new AnnotationVocabulary(copy, defaultLanguage);
    }

    /** Shared preferred-language rank for Explorer and authorized presentations.
     * The caller orders preferred tags; compatible regional tags follow each exact tag. */
    public int languageRank(String language,List<String> preferences) {
        String lang = language.toLowerCase(Locale.ROOT);
        for (int i = 0; i < preferences.size(); i++) {
            if (lang.equals(preferences.get(i))) return i * 2;
            if (lang.startsWith(preferences.get(i) + "-") || preferences.get(i).startsWith(lang + "-"))
                return i * 2 + 1;
        }
        int fallback = preferences.size() * 2;
        if (lang.equals(defaultLanguage) || lang.startsWith(defaultLanguage + "-")) return fallback;
        return lang.isEmpty() ? fallback + 1 : fallback + 2;
    }
}
