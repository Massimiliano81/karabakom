// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.*;

/**
 * Summarizes historical gates without re-running qualification. A version-two
 * compiled publication is retained only after validateCompiled returns, including
 * candidate SHACL and reference checks. No independent schema report is retained.
 * Missing keys mean unknown, including for older fail-fast diagnostics.
 */
final class QualificationChecks {
    private QualificationChecks() {}

    static Map<String,String> compiled() {
        return Map.of("admission","PASSED","contract","PASSED","coverage","PASSED",
                "matching","PASSED","identity","PASSED","graph","PASSED","shacl","PASSED",
                "dependencies","PASSED","qualification","PASSED");
    }

    /** New failures retain the exact stopping point. A contract rejected before
     * the first assessment cannot have coverage or matching outcomes. */
    static Map<String,String> failed(String diagnostic, List<TriageIssue> issues, boolean firstContractMissing) {
        var checks = new LinkedHashMap<>(exception(diagnostic, issues.stream().map(TriageIssue::code).toList(),
                !issues.isEmpty()));
        if (firstContractMissing) {
            checks.put("coverage","NOT_EXECUTED");
            checks.put("matching","NOT_EXECUTED");
        }
        if ("NOT_EXECUTED".equals(checks.get("graph"))) checks.put("dependencies","NOT_EXECUTED");
        return checks;
    }

    static Map<String,String> exception(String diagnostic, List<String> codes, boolean detailed) {
        var checks = new LinkedHashMap<String,String>();
        checks.put("admission","PASSED");
        checks.put("qualification","FAILED");
        switch (diagnostic) {
            case "INCOMPLETE_TECHNICAL_CONTRACT" -> checks.put("contract","FAILED");
            case "INCOMPLETE_TARGET_COVERAGE" -> checks.put("coverage","FAILED");
            case "UNRESOLVED_SEMANTIC_TARGET", "CANONICAL_CAPABILITY_UNAVAILABLE" -> {
                if (detailed) {
                    checks.put("contract","PASSED");
                    checks.put("coverage","PASSED");
                }
                checks.put("matching","FAILED");
            }
            case "STEWARDSHIP_REQUIRED", "PUBLICATION_VALIDATION_FAILED" -> {
                checks.put("contract","PASSED");
                checks.put("coverage","PASSED");
                checks.put("matching","PASSED");
                boolean compiled = diagnostic.equals("PUBLICATION_VALIDATION_FAILED");
                checks.put("identity",compiled ? "PASSED" : "FAILED");
                if (compiled) checks.put("graph","FAILED");
            }
            default -> { /* No individual stage was recorded. */ }
        }
        // The primary diagnostic can mask additional bindings or secondary failures.
        for (String code : codes) {
            switch (code) {
                case "MISSING_OUTPUT_SCHEMA", "UNSUPPORTED_OUTPUT_SCHEMA",
                        "MISSING_STRUCTURED_CONTRACT", "INCOMPLETE_TECHNICAL_CONTRACT" ->
                    checks.put("contract","FAILED");
                case "AMBIGUOUS", "CONTRADICTORY", "UNMATCHED",
                        "UNRESOLVED_SEMANTIC_TARGET", "CANONICAL_CAPABILITY_UNAVAILABLE" ->
                    checks.put("matching","FAILED");
                default -> { }
            }
        }
        if (Set.of("INCOMPLETE_TECHNICAL_CONTRACT","UNRESOLVED_SEMANTIC_TARGET",
                "CANONICAL_CAPABILITY_UNAVAILABLE","INCOMPLETE_TARGET_COVERAGE",
                "TARGET_EXTRACTION_UNAVAILABLE").contains(diagnostic))
            checks.put("identity","NOT_EXECUTED");
        if ("NOT_EXECUTED".equals(checks.get("identity")) || "STEWARDSHIP_REQUIRED".equals(diagnostic)) {
            checks.put("graph","NOT_EXECUTED");
            checks.put("shacl","NOT_EXECUTED");
        }
        return checks;
    }
}
