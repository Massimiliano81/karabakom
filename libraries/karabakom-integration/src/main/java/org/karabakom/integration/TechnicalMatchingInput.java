// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.*;
import org.karabakom.engine.matching.MatchingInput;
import org.karabakom.engine.matching.TechnicalEvidence;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Resolves protocol JSON into a detached, immutable matching observation. */
final class TechnicalMatchingInput {
    private TechnicalMatchingInput() {}
    private static final Set<String> COMPOSITION=Set.of("$ref","oneOf","anyOf","allOf","not","if","then","else");
    static MatchingInput extract(JsonElement contract,JsonObject node,Selector selector) {
            var path=selector.path();
            String key=path.getLast();
            var root=contract.getAsJsonObject().getAsJsonObject(path.getFirst()).getAsJsonObject(path.get(1));
            JsonObject parameter = path.size()==5 && path.get(2).equals("parameters")
                    && path.getLast().equals("schema") && root.has("parameters")
                    && root.getAsJsonObject("parameters").has(path.get(3))
                    ? root.getAsJsonObject("parameters").getAsJsonObject(path.get(3)) : null;
            String schemaName=path.get(1);
            int start=schemaName.indexOf("#/components/schemas/");
            if (start>=0) schemaName=schemaName.substring(start+"#/components/schemas/".length());
            String name=org.karabakom.engine.matching.LexicalNormalization.normalize(switch(selector.target()) {
                case PROPERTY -> key;
                case SCHEMA -> path.size()==2?schemaName:field(node,"title");
                case CAPABILITY -> node.has("name") ? field(node,"name") : field(node,"operationId");
                case PARAMETER -> parameter != null ? field(parameter,"name")
                        : node.has("name") ? field(node,"name") : key;
                case OUTPUT -> node.has("title") ? field(node,"title") : key;
                default -> field(node,"title");
            });
            String title=org.karabakom.engine.matching.LexicalNormalization.normalize(field(node,"title"));
            String description=org.karabakom.engine.matching.LexicalNormalization.normalize(
                    field(node,"description").isBlank() && parameter != null
                            ? field(parameter,"description") : field(node,"description"));
            String summary=org.karabakom.engine.matching.LexicalNormalization.normalize(field(node,"summary"));
            String parentName=path.size()==4 && path.getFirst().equals("schemas") && path.get(2).equals("properties")
                    ?org.karabakom.engine.matching.LexicalNormalization.normalize(schemaName):"";
            String parentDescription=path.size()==2?"":org.karabakom.engine.matching.LexicalNormalization.normalize(field(root,"description")+" "+field(root,"summary"));
            var surrounding=new ArrayList<String>();
            if (path.size()>2) {
                surrounding.add(path.getFirst().equals("schemas")?schemaName:
                        root.has("name") ? field(root,"name") : field(root,"operationId"));
                surrounding.add(parentDescription);
                if (path.getFirst().equals("operations")) {
                    if (path.contains("responses") || path.contains("outputSchema")) surrounding.add("output");
                    if (path.contains("requestBody")) surrounding.add("input");
                    if (path.contains("inputSchema")) surrounding.add("input");
                    if (root.has("tags") && root.get("tags").isJsonArray()) {
                        var tags=root.getAsJsonArray("tags");
                        for (int i=0;i<Math.min(tags.size(),8);i++) {
                            var tag=tags.get(i);
                            if (tag.isJsonPrimitive() && tag.getAsJsonPrimitive().isString() && tag.getAsString().length()<=64)
                                surrounding.add(tag.getAsString());
                        }
                    }
                }
            }
            String parentContext=org.karabakom.engine.matching.LexicalNormalization.normalize(String.join(" ",surrounding));
            var shape=node.has("schema") && node.get("schema").isJsonObject()?node.getAsJsonObject("schema"):node;
            String type=field(shape,"type"); String format=field(shape,"format");
            boolean unsupported=COMPOSITION.stream().anyMatch(shape::has) || shape.has("type") && type.isBlank();
            String shapePath=shape==node?"":"schema/";
            var properties=new LinkedHashMap<String,String>();
            if (shape.has("properties") && shape.get("properties").isJsonObject())
                shape.getAsJsonObject("properties").keySet().stream().limit(32)
                        .forEach(keyName->properties.putIfAbsent(org.karabakom.engine.matching.LexicalNormalization.normalize(keyName),keyName));
            var refs=new ArrayList<String>();
            boolean hasReferences=node.has("annotationDigests");
            if (hasReferences && node.get("annotationDigests").isJsonArray()) node.getAsJsonArray("annotationDigests")
                    .forEach(r -> { if (r.isJsonPrimitive() && r.getAsJsonPrimitive().isString()) refs.add(r.getAsString()); });
            List<String> references=List.copyOf(refs);
            boolean scalarOutputProperty=selector.target()==Target.OUTPUT && path.size()>=5
                    && path.get(path.size()-2).equals("properties")
                    && (path.contains("outputSchema") || path.contains("responses"))
                    && !type.isBlank() && !type.equals("object") && !type.equals("array");
            return new MatchingInput(MatchingInput.Category.valueOf(selector.target().name()),path,
                    new TechnicalEvidence(name,title,description,summary,parentName,parentDescription,
                            parentContext,type,format,shapePath,properties,references,hasReferences,unsupported),
                    scalarOutputProperty);
        }

    private static String field(JsonObject node,String key) {
        var value=node.get(key);
        if (value==null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) return "";
        String text=value.getAsString();
        return text.length()>512?"":text;
    }
}
