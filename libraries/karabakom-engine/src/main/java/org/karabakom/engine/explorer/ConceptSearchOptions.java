// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.util.Set;
import java.util.Objects;

/**
 * Immutable lexical selection, independent of semantic similarity. Categories
 * match disjunctively; an empty category set includes every described named
 * subject. Language preferences rank presentation labels, without dropping
 * annotations or excluding resources lacking that language. Search deduplicates
 * IRIs before pagination and orders equal lexical ranks by exact resource IRI.
 * @param fields text locations to search
 * @param types optional classifications, matched as alternatives
 * @param includeDeprecated whether explicitly deprecated resources may appear
 * @param page finite page request
 */
public record ConceptSearchOptions(Set<Field> fields, Set<ConceptType> types,
        boolean includeDeprecated, PageRequest page) {
    /** Lexical fields; user text is always an RDF literal, never a regular expression. */
    public enum Field { IRI, LOCAL_NAME, LABEL, ALTERNATIVE_LABEL, DEFINITION, DESCRIPTION }
    /** Copies selections and rejects an empty field set. */
    public ConceptSearchOptions {
        fields = Set.copyOf(fields);
        types = Set.copyOf(types);
        Objects.requireNonNull(page);
        if (fields.isEmpty()) { throw new IllegalArgumentException("At least one search field is required"); }
    }
    /** Returns all fields and categories, including deprecated resources, on the default page. */
    public static ConceptSearchOptions defaults() {
        return new ConceptSearchOptions(Set.of(Field.values()), Set.of(), true, PageRequest.defaults());
    }
}
