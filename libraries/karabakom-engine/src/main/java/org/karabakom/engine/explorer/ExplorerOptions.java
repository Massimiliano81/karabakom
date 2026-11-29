// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.karabakom.engine.query.QueryOptions;
import org.karabakom.engine.query.QueryScope;

/**
 * Immutable policy shared by every query in one exploration operation. The query
 * timeout is an overall cooperative deadline, including enrichment and traversal;
 * each query receives only the remaining time. Row and query budgets accumulate
 * across internal queries. No result is returned after budget exhaustion.
 * Independent operations have independent budgets and may run concurrently.
 * @param scope exact query visibility, including normal DATASET default semantics
 * @param languages preferred BCP 47 language tags in priority order
 * @param queryOptions native ARQ budgets, also used as the overall time budget
 * @param maxQueries maximum internal executions per operation
 * @param maxRows maximum cumulative SELECT rows per operation
 */
public record ExplorerOptions(QueryScope scope, List<String> languages, QueryOptions queryOptions,
        int maxQueries, int maxRows) {
    /** Validates finite budgets and language tags without changing their semantic range. */
    public ExplorerOptions {
        Objects.requireNonNull(scope);
        Objects.requireNonNull(queryOptions);
        languages = languages.stream().map(ExplorerOptions::language).distinct().toList();
        if (maxQueries < 1 || maxRows < 1) { throw new IllegalArgumentException("Exploration budgets must be positive"); }
    }
    /** Returns union scope, English preference, thirty seconds, 128 queries and 50,000 rows. */
    public static ExplorerOptions defaults() {
        return new ExplorerOptions(QueryScope.ontologyUnion(), List.of("en"), QueryOptions.defaults(), 128, 50_000);
    }
    /** Returns a copy with exact visibility changed and all budgets preserved. */
    public ExplorerOptions withScope(QueryScope scope) {
        return new ExplorerOptions(scope, languages, queryOptions, maxQueries, maxRows);
    }
    /** Returns a copy with a different presentation-language preference. */
    public ExplorerOptions withLanguages(List<String> languages) {
        return new ExplorerOptions(scope, languages, queryOptions, maxQueries, maxRows);
    }
    /** Validates tags as data; they are never interpolated as SPARQL syntax. */
    static String language(String value) {
        if (value == null || value.isBlank()) { throw new IllegalArgumentException("Language tag must be nonblank"); }
        try { new Locale.Builder().setLanguageTag(value).build(); }
        catch (java.util.IllformedLocaleException e) { throw new IllegalArgumentException("Invalid language tag", e); }
        return value.toLowerCase(Locale.ROOT);
    }
}
