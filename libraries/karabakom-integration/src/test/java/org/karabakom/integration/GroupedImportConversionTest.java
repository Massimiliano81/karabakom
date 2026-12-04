// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import org.apache.jena.rdf.model.*;
import org.junit.jupiter.api.Test;
import org.karabakom.registration.SubmissionPolicy;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Checks the revision and use-site witnesses independently of intake using two real normalized
 * operations sharing the same repeated schema. The field is optional within each observation. */
class GroupedImportConversionTest {
    private static final Path FIXTURE = Path.of("../../tests/governed-import-publication/banking");
    private static final String ROOT = "https://karabakom.org/karabakom/ontology/";
    private static final String SHARED = "root#/components/schemas/Rows";

    @Test void preservesSharedDefinitionAndDistinctBindingUseSites() throws Exception {
        JsonObject source = JsonParser.parseString(Files.readString(FIXTURE.resolve("openapi.json"))).getAsJsonObject();
        var paths = source.getAsJsonObject("paths");
        var first = paths.getAsJsonObject("/lookup");
        var media = first.getAsJsonObject("get").getAsJsonObject("responses").getAsJsonObject("200")
                .getAsJsonObject("content").getAsJsonObject("application/json");
        media.add("schema",JsonParser.parseString("{\"$ref\":\"#/components/schemas/Rows\"}"));
        var second = first.deepCopy();
        second.getAsJsonObject("get").addProperty("operationId","other");
        paths.add("/other",second);
        source.add("components",JsonParser.parseString("""
                {"schemas":{"Rows":{"type":"array","items":{"type":"object","properties":{"name":{"type":"string"}}}}}}
                """));
        var adapter = new OpenApiAdapter();
        var format = new IntegrationAdapter.Format("openapi","application/json","3.2.0");
        var result = adapter.normalize(format,source.toString());
        assertTrue(result.diagnostics().isEmpty(),result.diagnostics()::toString);
        var config = new ImportWorkspace.Source(UUID.randomUUID(),"test",format,adapter.identity());
        var draft = new ImportWorkspace.Draft(config,"draft","content",adapter.identity(),"time",result);
        JsonObject oracle = JsonParser.parseString(Files.readString(FIXTURE.resolve("oracle.json"))).getAsJsonObject();
        var seen = new HashSet<String>();
        for (var op : result.candidate().operations()) {
            var ids = new TreeMap<String,String>();
            oracle.getAsJsonObject("assignments").entrySet().forEach(e -> ids.put(e.getKey(),
                    e.getValue().getAsString()+op.key().substring(3,10)));
            for (String role : List.of("schema","schema1","element","schema1Ref","elementRef"))
                ids.put(role,"urn:fixture:shared:"+role);
            for (String role : List.of("container","schemaPin","elementPin")) ids.put(role,"urn:fixture:use:"+op.key()+":"+role);
            var choices = new ArrayList<SemanticMappingService.SelectedEntry>();
            var declarations = new EnumMap<Target,ImportPublication.Declaration>(Target.class);
            for (var position : oracle.getAsJsonArray("positions")) {
                var obj = position.getAsJsonObject();
                var selector = new Gson().fromJson(obj.get("selector"),Selector.class);
                var path = new ArrayList<>(selector.path());
                path.set(1,op.key());
                add(choices,declarations,obj,new Selector(selector.target(),path));
            }
            add(choices,declarations,oracle.getAsJsonArray("positions").get(0).getAsJsonObject(),
                    new Selector(Target.SCHEMA,List.of("schemas",SHARED,"items")));
            add(choices,declarations,oracle.getAsJsonArray("positions").get(1).getAsJsonObject(),
                    new Selector(Target.PROPERTY,List.of("schemas",SHARED,"items","properties","name")));
            var contract = new ImportPublication.Contract("REQUEST_RESPONSE","READ","HTTP/1.1",true,
                    "https://provider.example/openapi","Application","1","lookup value","observations",
                    new ImportPublication.Observation("urn:fixture:subject","urn:fixture:grain","urn:fixture:field"));
            var packet = OpenApiPublicationPacket.convert(draft,op.key(),choices,ids,contract,declarations);
            var model = ModelFactory.createDefaultModel();
            try {
                new SubmissionPolicy().parse(packet.bytes(),model);
                var binding = model.getResource(ids.get("binding1"));
                var container = model.getResource(ids.get("container"));
                assertTrue(binding.hasProperty(model.getProperty(ROOT+"interface/hasContainer"),container));
                assertTrue(model.getResource(ids.get("valueField")).hasProperty(model.getProperty(ROOT+"interface/withinContainer"),container));
                var element = model.getResource(ids.get("element"));
                assertTrue(model.getResource(ids.get("schema1")).hasProperty(model.getProperty(ROOT+"data/hasElement"),element));
                assertEquals(0,element.getRequiredProperty(model.getProperty(ROOT+"data/minimumOccurrences")).getInt());
                var rows = JsonParser.parseString(packet.evidence()).getAsJsonObject().getAsJsonArray("rows");
                var row = rows.asList().stream().map(JsonElement::getAsJsonObject)
                        .filter(r -> ids.get("element").equals(r.get("member").getAsString())).findFirst().orElseThrow();
                assertEquals(ids.get("schema1"),row.get("enclosing").getAsString());
                assertEquals(ids.get("valueField"),row.get("correspondence").getAsString());
                assertEquals(op.key(),row.getAsJsonArray("wirePath").get(1).getAsString());
                assertTrue(seen.add(row.getAsJsonArray("wirePath").toString()));
            } finally { model.close(); }
            choices.removeLast();
            assertThrows(IllegalArgumentException.class, () -> OpenApiPublicationPacket.convert(draft,op.key(),choices,ids,contract,declarations));
        }
        assertEquals(2,seen.size());
    }

    private static void add(List<SemanticMappingService.SelectedEntry> choices,Map<Target,ImportPublication.Declaration> declarations,
            JsonObject obj,Selector selector) {
        UUID id = UUID.randomUUID();
        var entry = new Entry(id,selector,Meaning.DENOTES,obj.get("concept").getAsString(),obj.get("edition").getAsString());
        choices.add(new SemanticMappingService.SelectedEntry(new SemanticMappingService.Selection(
                new SemanticMappingService.Citation(UUID.randomUUID(),1,id),"0".repeat(64)),entry));
        declarations.put(selector.target(),new ImportPublication.Declaration(obj.get("termKind").getAsString(),
                obj.get("ontology").getAsString(),obj.get("sourceDocumentDigest").getAsString()));
    }
}
