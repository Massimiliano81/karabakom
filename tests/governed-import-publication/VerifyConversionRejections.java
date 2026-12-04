// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import org.karabakom.integration.SemanticMappingManifest.*;

/** Replays the Banking wire contract against the packaged converter and changes one
 * source distinction or selected row at a time. Review and storage are exercised separately. */
public final class VerifyConversionRejections {
    private static byte[] convert(JsonObject source, JsonObject oracle, String change) {
        var adapter = new OpenApiAdapter();
        var format = new IntegrationAdapter.Format("openapi","application/json","3.2.0");
        var result = adapter.normalize(format,source.toString());
        var setup = new ImportWorkspace.Source(UUID.fromString(oracle.get("source").getAsString()),"oracle",format,adapter.identity());
        var draft = new ImportWorkspace.Draft(setup,"revision","content",adapter.identity(),"time",result);
        var declarations = new EnumMap<Target,ImportPublication.Declaration>(Target.class);
        var choices = new ArrayList<SemanticMappingService.SelectedEntry>();
        var ids = new TreeMap<String,String>();
        oracle.getAsJsonObject("assignments").entrySet().forEach(e -> ids.put(e.getKey(),e.getValue().getAsString()));
        var gson = new Gson();
        for (var value : oracle.getAsJsonArray("positions")) {
            var row = value.getAsJsonObject();
            var selector = gson.fromJson(row.get("selector"),Selector.class);
            if (change.equals("foreign-operation") && selector.target() == Target.OUTPUT) {
                var path = new ArrayList<>(selector.path());
                path.set(1,"different-operation");
                selector = new Selector(selector.target(),path);
            }
            if (change.equals("wrong-status") && selector.target() == Target.OUTPUT) {
                var path = new ArrayList<>(selector.path());
                path.set(path.size()-1,"201");
                selector = new Selector(selector.target(),path);
            }
            var entry = new Entry(UUID.randomUUID(),selector,Meaning.DENOTES,row.get("concept").getAsString(),row.get("edition").getAsString());
            choices.add(new SemanticMappingService.SelectedEntry(new SemanticMappingService.Selection(
                    new SemanticMappingService.Citation(UUID.randomUUID(),1,entry.id()),"0".repeat(64)),entry));
            declarations.put(selector.target(),gson.fromJson(row,ImportPublication.Declaration.class));
        }
        if (change.equals("duplicate-primary")) choices.set(choices.size()-1,choices.getFirst());
        var contract = new ImportPublication.Contract("REQUEST_RESPONSE","READ","HTTP/1.1",true,
                oracle.getAsJsonObject("supplements").get("artifactLocation").getAsString(),"Application","1","lookup value","entity IRI");
        return OpenApiPublicationPacket.convert(draft,oracle.get("operationKey").getAsString(),choices,ids,contract,declarations).bytes();
    }

    /** Supply the Banking oracle directory. The positive control must match its exact packet. */
    public static void main(String[] args) throws Exception {
        Path fixture = Path.of(args[0]);
        var oracle = JsonParser.parseString(Files.readString(fixture.resolve("oracle.json"))).getAsJsonObject();
        var source = JsonParser.parseString(Files.readString(fixture.resolve("openapi.json"))).getAsJsonObject();
        if (!Arrays.equals(Files.readAllBytes(fixture.resolve("packet.nq")),convert(source,oracle,"original")))
            throw new AssertionError("positive control packet");
        for (String change : List.of("same-name-header","additional-status","additional-media","foreign-operation","wrong-status","duplicate-primary")) {
            var input = source.deepCopy();
            var operation = input.getAsJsonObject("paths").getAsJsonObject("/lookup").getAsJsonObject("get");
            var responses = operation.getAsJsonObject("responses");
            var content = responses.getAsJsonObject("200").getAsJsonObject("content");
            switch (change) {
                case "same-name-header" -> operation.getAsJsonArray("parameters").get(0).getAsJsonObject().addProperty("in","header");
                case "additional-status" -> responses.add("201",responses.get("200").deepCopy());
                case "additional-media" -> content.add("text/plain",content.get("application/json").deepCopy());
            }
            try {
                convert(input,oracle,change);
                throw new AssertionError("accepted " + change);
            } catch (IllegalArgumentException rejection) {
                if (!"UNSUPPORTED_IMPORT_CONTRACT".equals(rejection.getMessage())) throw rejection;
                System.out.println("Rejected " + change);
            }
        }
    }
}
