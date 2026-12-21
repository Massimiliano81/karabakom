// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Bounded, deterministic projection of a public A2A 1.0 Agent Card into private evidence.
 * Skill IDs are card-local advertisements, never executable operation identifiers. */
public final class A2aCardAdapter implements IntegrationAdapter {
    static final Format FORMAT = new Format("a2a", "application/json", "1.0.1");
    private static final Identity ID = new Identity("a2a", "1");
    private static final Set<String> TRANSPORTS = Set.of("JSONRPC", "GRPC", "HTTP+JSON");
    private static final Set<String> CARD_FIELDS = Set.of("name","description","supportedInterfaces","provider",
            "version","documentationUrl","capabilities","securitySchemes","securityRequirements",
            "defaultInputModes","defaultOutputModes","skills","signatures","iconUrl");

    @Override public Identity identity() { return ID; }
    @Override public Set<Format> formats() { return Set.of(FORMAT); }

    /** Parse one already bounded card without network access or semantic inference. */
    @Override public Result normalize(Format format, String document) {
        return OpenApiAdapter.bounded(() -> parse(format,document), 2000);
    }

    private Result parse(Format format,String document) {
        if (!FORMAT.equals(format)) return reject("UNSUPPORTED_FORMAT");
        if (document == null) return reject("INVALID_CARD");
        try {
            JsonObject card=new Gson().toJsonTree(new OpenApiInput().read("application/json",document)).getAsJsonObject();
            if (card.has("protocolVersion") || card.has("url") || card.has("preferredTransport")
                    || card.has("additionalInterfaces")) return reject("LEGACY_OR_MIXED_CARD");
            String name=required(card,"name"), description=required(card,"description");
            String version=required(card,"version");
            if (name.isBlank() || version.isBlank() || description.length()>512) return reject("INVALID_CARD");
            JsonObject capabilities=object(card,"capabilities");
            JsonArray interfaces=array(card,"supportedInterfaces"), skills=array(card,"skills");
            JsonArray inputs=array(card,"defaultInputModes"), outputs=array(card,"defaultOutputModes");
            if (interfaces.isEmpty() || interfaces.size()>16 || skills.size()>128 || inputs.size()>32 || outputs.size()>32)
                return reject("CARD_LIMIT");
            var findings=new ArrayList<Diagnostic>();
            for (String field:card.keySet()) if (!CARD_FIELDS.contains(field))
                findings.add(diagnostic(Severity.UNSUPPORTED,"UNSUPPORTED_CARD_FIELD","card"));
            var normalized=new JsonObject();
            normalized.addProperty("dialectVersion","1.0.1");
            normalized.addProperty("name",name);
            normalized.addProperty("description",description);
            normalized.addProperty("agentVersion",version);
            if (card.has("provider")) {
                JsonObject provider=object(card,"provider");
                required(provider,"organization"); required(provider,"url");
                normalized.add("provider",provider.deepCopy());
            }
            normalized.add("capabilities",capabilities.deepCopy());
            normalized.add("defaultInputModes",modes(inputs));
            normalized.add("defaultOutputModes",modes(outputs));
            if (card.has("securitySchemes")) normalized.add("securitySchemes",object(card,"securitySchemes").deepCopy());
            if (card.has("securityRequirements")) {
                validateSecurity(card,array(card,"securityRequirements"),"securityRequirements",findings);
                normalized.add("securityRequirements",array(card,"securityRequirements").deepCopy());
            }
            if (card.has("signatures")) {
                array(card,"signatures");
                normalized.addProperty("signatureStatus","UNVERIFIED");
            } else normalized.addProperty("signatureStatus","ABSENT");
            if (capabilities.has("extendedAgentCard") && capabilities.get("extendedAgentCard").getAsBoolean())
                findings.add(diagnostic(Severity.UNSUPPORTED,"RESTRICTED_CARD_NOT_ACQUIRED","capabilities.extendedAgentCard"));
            if (capabilities.has("extensions")) {
                var extensions=array(capabilities,"extensions");
                if (extensions.size()>32) return reject("CARD_LIMIT");
                for (int i=0;i<extensions.size();i++) {
                    JsonObject extension=extensions.get(i).getAsJsonObject();
                    if (extension.has("required") && extension.get("required").getAsBoolean())
                        findings.add(diagnostic(Severity.UNSUPPORTED,"REQUIRED_EXTENSION","capabilities.extensions."+i));
                }
            }
            var listedInterfaces=new JsonArray();
            for (int i=0;i<interfaces.size();i++) {
                JsonObject item=interfaces.get(i).getAsJsonObject();
                String url=required(item,"url"), binding=required(item,"protocolBinding");
                String protocol=required(item,"protocolVersion");
                var copy=item.deepCopy(); copy.addProperty("selector","supportedInterfaces."+i);
                listedInterfaces.add(copy);
                if (!"1.0".equals(protocol) || !"JSONRPC".equals(binding)
                        || !url.startsWith("https://") || item.has("tenant"))
                    findings.add(diagnostic(Severity.UNSUPPORTED,"UNSUPPORTED_INTERFACE","supportedInterfaces."+i));
                if (!TRANSPORTS.contains(binding))
                    findings.add(diagnostic(Severity.UNSUPPORTED,"UNSUPPORTED_TRANSPORT","supportedInterfaces."+i));
            }
            normalized.add("supportedInterfaces",listedInterfaces);
            var operations=new JsonObject();
            var technical=new ArrayList<TechnicalMetadata.Operation>();
            var seen=new HashSet<String>();
            for (int i=0;i<skills.size();i++) {
                JsonObject skill=skills.get(i).getAsJsonObject();
                String id=required(skill,"id"), label=required(skill,"name"), detail=required(skill,"description");
                if (id.isBlank() || !seen.add(id) || label.isBlank()) return reject("DUPLICATE_OR_INVALID_SKILL");
                var tags=array(skill,"tags");
                if (tags.size()>32) return reject("CARD_LIMIT");
                modes(tags);
                if (skill.has("securityRequirements"))
                    validateSecurity(card,array(skill,"securityRequirements"),"skills."+i+".securityRequirements",findings);
                JsonArray effectiveInput=skill.has("inputModes") ? modes(array(skill,"inputModes")) : modes(inputs);
                JsonArray effectiveOutput=skill.has("outputModes") ? modes(array(skill,"outputModes")) : modes(outputs);
                String key="skill-"+OpenApiAdapter.fingerprint(id.getBytes(StandardCharsets.UTF_8));
                // Only an authenticated companion can introduce normalized schema evidence.
                if (skill.has("supplementDigest") || skill.has("schemaDialect")
                        || skill.has("inputSchema") || skill.has("outputSchema"))
                    return reject("UNSUPPORTED_SKILL_SCHEMA");
                JsonObject selection=skill.deepCopy();
                selection.addProperty("selector","skills."+i);
                selection.addProperty("advertisedSkillId",id);
                selection.add("effectiveInputModes",effectiveInput);
                selection.add("effectiveOutputModes",effectiveOutput);
                operations.add(key,selection);
                technical.add(new TechnicalMetadata.Operation(key,detail.length()>512 ? detail.substring(0,512) : detail,
                        List.of(),List.of(),List.of("A2A"),List.of(),List.of()));
            }
            normalized.add("operations",operations);
            return new Result(new TechnicalMetadata(description,name,technical,normalized.toString()),findings);
        } catch (RuntimeException invalid) { return reject("INVALID_CARD"); }
    }

    private static String required(JsonObject object,String field) {
        JsonElement value=object.get(field);
        if (value==null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new IllegalArgumentException("INVALID_CARD");
        String s=value.getAsString();
        if (s.length()>512 || s.chars().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("INVALID_CARD");
        return s;
    }
    private static JsonObject object(JsonObject parent,String field) {
        JsonElement value=parent.get(field);
        if (value==null || !value.isJsonObject()) throw new IllegalArgumentException("INVALID_CARD");
        return value.getAsJsonObject();
    }
    private static JsonArray array(JsonObject parent,String field) {
        JsonElement value=parent.get(field);
        if (value==null || !value.isJsonArray()) throw new IllegalArgumentException("INVALID_CARD");
        return value.getAsJsonArray();
    }
    private static JsonArray modes(JsonArray source) {
        var result=new JsonArray();
        for (var item:source) {
            if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()
                    || item.getAsString().isBlank() || item.getAsString().length()>128)
                throw new IllegalArgumentException("INVALID_CARD");
            result.add(item.getAsString());
        }
        return result;
    }
    private static Diagnostic diagnostic(Severity level,String code,String pointer) {
        return new Diagnostic(level,code,pointer,false);
    }
    private static void validateSecurity(JsonObject card,JsonArray alternatives,String pointer,List<Diagnostic> findings) {
        if (alternatives.size()>16) throw new IllegalArgumentException("CARD_LIMIT");
        JsonObject schemes=card.has("securitySchemes") ? object(card,"securitySchemes") : new JsonObject();
        for (var alternative:alternatives) {
            if (!alternative.isJsonObject()) throw new IllegalArgumentException("INVALID_CARD");
            var requirement=alternative.getAsJsonObject();
            if (!requirement.keySet().stream().allMatch("schemes"::equals))
                throw new IllegalArgumentException("INVALID_CARD");
            var entries=requirement.has("schemes") ? object(requirement,"schemes") : new JsonObject();
            for (var item:entries.entrySet()) {
                if (!item.getValue().isJsonObject()) throw new IllegalArgumentException("INVALID_CARD");
                var scopes=item.getValue().getAsJsonObject();
                if (!scopes.keySet().stream().allMatch("list"::equals)) throw new IllegalArgumentException("INVALID_CARD");
                if (scopes.has("list")) modes(array(scopes,"list"));
                if (!schemes.has(item.getKey()))
                    findings.add(diagnostic(Severity.UNSUPPORTED,"UNRESOLVED_SECURITY_SCHEME",pointer));
            }
        }
    }
    private static Result reject(String code) { return new Result(null,List.of(diagnostic(Severity.INVALID,code,"card"))); }
}
