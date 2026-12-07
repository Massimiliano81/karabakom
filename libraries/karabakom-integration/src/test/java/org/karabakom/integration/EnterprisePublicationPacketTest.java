// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Checks exact enterprise citation serialization in the existing governed import converter. */
class EnterprisePublicationPacketTest {
    @Test void converterEmitsExactEnterprisePacketAndSnapshot() throws Exception {
        var fixture = Path.of("../../tests/governed-import-publication/banking");
        var oracle = JsonParser.parseString(Files.readString(fixture.resolve("oracle.json"))).getAsJsonObject();
        var ids = new TreeMap<String,String>();
        oracle.getAsJsonObject("assignments").entrySet().forEach(e -> ids.put(e.getKey(),e.getValue().getAsString()));
        var adapter = new OpenApiAdapter(true);
        var format = new IntegrationAdapter.Format("openapi","application/json","3.2.0");
        var source = new ImportWorkspace.Source(UUID.randomUUID(),"operation",format,adapter.identity());
        var normalized = adapter.normalize(format,Files.readString(fixture.resolve("openapi.json")));
        assertNotNull(normalized.candidate());
        var draft = new ImportWorkspace.Draft(source,"draft","content",adapter.identity(),"recorded",normalized);
        var selected = new ArrayList<SemanticMappingService.SelectedEntry>();
        var declarations = new EnumMap<Target,ImportPublication.Declaration>(Target.class);
        var json = new Gson();
        UUID snapshot = UUID.fromString("00000000-0000-0000-0000-000000000123");
        String graph = "urn:karabakom:enterprise:vocabulary:v-" + "0".repeat(64);
        String concept = "https://example.org/catalog/EnterpriseCapability";
        int index = 0;
        for (var item : oracle.getAsJsonArray("positions")) {
            var row = item.getAsJsonObject();
            var selector = json.fromJson(row.get("selector"),Selector.class);
            var entry = index++ == 0
                    ? new Entry(UUID.randomUUID(),selector,Meaning.DENOTES,concept,graph,snapshot)
                    : new Entry(UUID.randomUUID(),selector,Meaning.DENOTES,
                            row.get("concept").getAsString(),row.get("edition").getAsString());
            var choice = new SemanticMappingService.Selection(
                    new SemanticMappingService.Citation(UUID.randomUUID(),1,entry.id()),"0".repeat(64));
            selected.add(new SemanticMappingService.SelectedEntry(choice,entry));
            declarations.put(selector.target(),index == 1
                    ? new ImportPublication.Declaration("CAPABILITY",null,null)
                    : json.fromJson(row,ImportPublication.Declaration.class));
        }
        var contract = new ImportPublication.Contract("REQUEST_RESPONSE","READ","HTTP/1.1",true,
                oracle.getAsJsonObject("supplements").get("artifactLocation").getAsString(),
                "Application","1","lookup value","entity IRI");
        var packet = OpenApiPublicationPacket.convert(draft,oracle.get("operationKey").getAsString(),
                List.copyOf(selected),Map.copyOf(ids),contract,declarations);
        String bytes = new String(packet.bytes(),java.nio.charset.StandardCharsets.UTF_8);
        String subject = "<" + ids.get("capRef") + ">";
        assertTrue(bytes.lines().anyMatch(line -> line.startsWith(subject + " <https://karabakom.org/karabakom/ontology/core/referencedVocabularyGraphIRI>")
                && line.contains(graph)));
        assertTrue(bytes.lines().anyMatch(line -> line.startsWith(subject + " <https://karabakom.org/karabakom/ontology/core/referencedVocabularySnapshotIRI>")
                && line.contains("urn:karabakom:enterprise:snapshot:" + snapshot)));
        assertTrue(bytes.lines().anyMatch(line -> line.startsWith(subject + " <https://karabakom.org/karabakom/ontology/core/referencedTermKind>")
                && line.contains("/CAPABILITY>")));
        assertFalse(bytes.lines().anyMatch(line -> line.startsWith(subject + " <https://karabakom.org/karabakom/ontology/core/referencedOntologyIRI>")));
    }
}
