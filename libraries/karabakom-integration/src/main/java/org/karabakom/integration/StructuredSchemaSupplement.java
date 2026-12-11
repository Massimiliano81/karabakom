// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Internal deterministic normalization of separately retained owner schema evidence.
 * It accepts the same direction schema representation for A2A and MCP and never grants
 * ownership, stores bytes or changes the original acquisition receipt. */
public final class StructuredSchemaSupplement {
    private StructuredSchemaSupplement() {}

    /** Validate one bounded supplement against an already verified card or catalog revision. */
    public static NormalizedTechnicalContract normalize(ContractSource source, String revision,
            byte[] original, String skill, byte[] supplement) {
        if (supplement.length > 131072 || supplement.length == 0)
            throw new IllegalArgumentException("SUPPLEMENT_LIMIT");
        String text;
        try { text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(supplement)).toString(); }
        catch (java.nio.charset.CharacterCodingException invalid) {
            throw new IllegalArgumentException("INVALID_SUPPLEMENT", invalid);
        }
        JsonObject payload;
        try { payload = JsonParser.parseString(text).getAsJsonObject(); }
        catch (RuntimeException invalid) { throw new IllegalArgumentException("INVALID_SUPPLEMENT", invalid); }
        if (!payload.keySet().equals(Set.of("skillId", "schemaDialect", "inputSchema", "outputSchema"))
                || !payload.has("skillId") || !skill.equals(payload.get("skillId").getAsString())
                || !"json-schema-2020-12".equals(payload.get("schemaDialect").getAsString())
                || !payload.get("inputSchema").isJsonObject() || !payload.get("outputSchema").isJsonObject())
            throw new IllegalArgumentException("INVALID_SUPPLEMENT");
        IntegrationAdapter adapter = switch (source.format().sourceType()) {
            case "a2a" -> new A2aCardAdapter();
            case "mcp" -> new McpCatalogAdapter();
            default -> throw new IllegalArgumentException("UNSUPPORTED_ORIGIN");
        };
        var originalContract = adapter.normalizeContract(source, revision, original);
        var metadata = originalContract.technical();
        var document = JsonParser.parseString(metadata.contractJson()).getAsJsonObject();
        var operations = document.getAsJsonObject("operations");
        String target = null;
        for (var entry : operations.entrySet()) {
            var operation = entry.getValue().getAsJsonObject();
            String actual = source.format().sourceType().equals("a2a")
                    ? operation.get("advertisedSkillId").getAsString() : operation.get("name").getAsString();
            if (skill.equals(actual)) {
                if (target != null) throw new IllegalArgumentException("AMBIGUOUS_SKILL");
                target = entry.getKey();
            }
        }
        if (target == null) throw new IllegalArgumentException("SKILL_MISMATCH");
        var selected = operations.getAsJsonObject(target);
        if ("mcp".equals(source.format().sourceType()) && (selected.has("outputSchema")
                || originalContract.diagnostics().stream().noneMatch(f -> f.code().equals("MISSING_OUTPUT_SCHEMA")
                        && f.pointer().equals(skill))))
            throw new IllegalArgumentException("OUTPUT_SCHEMA_NOT_MISSING");
        if (selected.has("inputSchema") && !selected.get("inputSchema").equals(payload.get("inputSchema"))
                || selected.has("outputSchema") && !selected.get("outputSchema").equals(payload.get("outputSchema")))
            throw new IllegalArgumentException("STRUCTURED_CONTRACT_CONFLICT");
        if (!selected.has("inputSchema")) selected.add("inputSchema", payload.get("inputSchema").deepCopy());
        if (!selected.has("outputSchema")) selected.add("outputSchema", payload.get("outputSchema").deepCopy());
        selected.addProperty("schemaDialect", "json-schema-2020-12");
        selected.addProperty("supplementDigest", NormalizedTechnicalContract.sha256(supplement));
        List<IntegrationAdapter.Diagnostic> findings = new ArrayList<>();
        for (var finding : originalContract.diagnostics())
            if (!(finding.code().equals("MISSING_STRUCTURED_CONTRACT")
                    && finding.pointer().equals("operations." + target))
                    && !(finding.code().equals("MISSING_OUTPUT_SCHEMA") && finding.pointer().equals(skill)))
                findings.add(finding);
        var combined = new TechnicalMetadata(metadata.description(), metadata.providerDescription(),
                metadata.operations(), document.toString());
        var projected = NormalizedTechnicalContract.from(new ContractRevision(source, revision,
                originalContract.documentDigest(), source.adapter(), "",
                new IntegrationAdapter.Result(combined, findings)), original);
        String selectedKey = target;
        var targetOperation = projected.operations().stream().filter(op -> op.identity().equals(selectedKey))
                .findFirst().orElseThrow();
        if (!Set.of(NormalizedTechnicalContract.Completeness.COMPLETE,
                NormalizedTechnicalContract.Completeness.EMPTY).contains(targetOperation.input().completeness())
                || !Set.of(NormalizedTechnicalContract.Completeness.COMPLETE,
                NormalizedTechnicalContract.Completeness.EMPTY).contains(targetOperation.output().completeness()))
            throw new IllegalArgumentException("INCOMPLETE_SUPPLEMENT");
        return projected;
    }

    /** Reconstruct the aggregate card from independently validated skill evidence. */
    public static NormalizedTechnicalContract normalizeAll(ContractSource source, String revision,
            byte[] original, Map<String, byte[]> supplements) {
        IntegrationAdapter adapter = "mcp".equals(source.format().sourceType())
                ? new McpCatalogAdapter() : new A2aCardAdapter();
        var base = adapter.normalizeContract(source, revision, original);
        var document = JsonParser.parseString(base.technical().contractJson()).getAsJsonObject();
        var operations = document.getAsJsonObject("operations");
        var findings = new ArrayList<>(base.diagnostics());
        for (var entry : new java.util.TreeMap<>(supplements).entrySet()) {
            var individual = normalize(source, revision, original, entry.getKey(), entry.getValue());
            var individualOperations = JsonParser.parseString(individual.technical().contractJson())
                    .getAsJsonObject().getAsJsonObject("operations");
            for (var row : individualOperations.entrySet()) {
                if (!row.getValue().getAsJsonObject().has("supplementDigest")) continue;
                operations.add(row.getKey(), row.getValue().deepCopy());
                findings.removeIf(f -> f.code().equals("MISSING_STRUCTURED_CONTRACT")
                        && f.pointer().equals("operations." + row.getKey())
                        || f.code().equals("MISSING_OUTPUT_SCHEMA")
                        && f.pointer().equals(entry.getKey()));
            }
        }
        var metadata = base.technical();
        return NormalizedTechnicalContract.from(new ContractRevision(source, revision,
                NormalizedTechnicalContract.sha256(original), source.adapter(), "",
                new IntegrationAdapter.Result(new TechnicalMetadata(metadata.description(),
                        metadata.providerDescription(), metadata.operations(), document.toString()), findings)), original);
    }
}
