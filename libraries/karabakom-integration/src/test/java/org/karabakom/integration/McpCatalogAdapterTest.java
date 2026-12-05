// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import org.apache.jena.rdf.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.registration.SubmissionPolicy;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Fixed modern JSON catalog and a reviewed scalar tool contract. */
class McpCatalogAdapterTest {
    private static final McpCatalogAdapter ADAPTER = new McpCatalogAdapter();
    private static final String DISCOVER = """
            {"jsonrpc":"2.0","id":1,"result":{"supportedVersions":["2026-07-28"],
             "capabilities":{"tools":{}},"ttlMs":0,"cacheScope":"private","resultType":"complete"}}
            """;
    private static final String TOOL = """
            {"name":"lookupAccount","description":"Look up a bank account",
             "inputSchema":{"type":"object","properties":{"accountId":{"type":"string"}},"required":["accountId"]},
             "outputSchema":{"type":"object","properties":{"accountName":{"type":"string"}},"required":["accountName"]},
             "annotations":{"readOnlyHint":true}}
            """;
    private static String page(String tools,String cursor) {
        return "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"tools\":["+tools+"],\"ttlMs\":0,\"cacheScope\":\"private\""
                +(cursor==null?"":",\"nextCursor\":\""+cursor+"\"")+"}}";
    }

    @Test void rejectsPaginationAndAggregateCatalogLimits() {
        var repeated=Map.of("discover",DISCOVER,"page0",page("","same"),"page1",page("","same"));
        assertNull(ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",repeated).candidate());
        var ninePages=new TreeMap<String,String>();
        ninePages.put("discover",DISCOVER);
        for (int i=0;i<9;i++) ninePages.put("page"+i,page("",i==8?null:"cursor"+i));
        assertNull(ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",ninePages).candidate());
        var manyTools=new ArrayList<String>();
        for (int i=0;i<65;i++) manyTools.add(TOOL.replace("lookupAccount","lookup"+i));
        assertEquals("CATALOG_LIMIT",ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",
                Map.of("discover",DISCOVER,"page0",page(String.join(",",manyTools),null)))
                .diagnostics().getFirst().code());
        var large=TOOL.replace("Look up a bank account","x".repeat(50000));
        var pages=Map.of("discover",DISCOVER,"page0",page(large,"next"),
                "page1",page(large.replace("lookupAccount","lookupAnother"),"more"),
                "page2",page(large.replace("lookupAccount","lookupThird"),null));
        assertNull(ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",pages).candidate());
    }

    @Test void normalizesCompleteCatalogAndExactSelectors() {
        var result=ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",
                Map.of("discover",DISCOVER,"page0",page(TOOL,null)));
        assertTrue(result.diagnostics().isEmpty(),result.diagnostics()::toString);
        assertEquals("lookupAccount",result.candidate().operations().getFirst().key());
        var contract=JsonParser.parseString(result.candidate().contractJson());
        assertEquals(Target.CAPABILITY,MappingTarget.category(List.of("operations","lookupAccount")));
        assertEquals(Target.PARAMETER,MappingTarget.category(List.of("operations","lookupAccount","inputSchema","properties","accountId")));
        assertEquals(Target.OUTPUT,MappingTarget.category(List.of("operations","lookupAccount","outputSchema","properties","accountName")));
        assertEquals("string",MappingTarget.resolve(contract,new Selector(Target.OUTPUT,
                List.of("operations","lookupAccount","outputSchema","properties","accountName")))
                .getAsJsonObject().get("type").getAsString());
    }

    @Test void rejectsPartialDuplicateAndUnsupportedContracts() {
        assertNull(ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",
                Map.of("discover",DISCOVER,"page0",page(TOOL,"later"))).candidate());
        assertNull(ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",
                Map.of("discover",DISCOVER,"page0",page(TOOL+","+TOOL,null))).candidate());
        var incompleteTool=JsonParser.parseString(TOOL).getAsJsonObject();
        incompleteTool.remove("outputSchema");
        var result=ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",
                Map.of("discover",DISCOVER,"page0",page(incompleteTool.toString(),null)));
        assertEquals("MISSING_OUTPUT_SCHEMA",result.diagnostics().getFirst().code());
        incompleteTool.addProperty("outputSchema","invalid");
        var unsupported=ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",
                Map.of("discover",DISCOVER,"page0",page(incompleteTool.toString(),null)));
        assertNotNull(unsupported.candidate());
        assertEquals("UNSUPPORTED_OUTPUT_SCHEMA",unsupported.diagnostics().getFirst().code());
        assertThrows(IllegalArgumentException.class,()->McpCatalogAdapter.result(
                "{\"jsonrpc\":\"2.0\",\"id\":1,\"id\":1,\"result\":{}}"));
        assertThrows(IllegalArgumentException.class,()->McpCatalogAdapter.result(
                "{\"jsonrpc\":\"2.0\",\"id\":\"1\",\"result\":{}}"));
        assertNull(ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",
                Map.of("discover",DISCOVER,"page0",page(TOOL.replace("\"lookupAccount\"","42"),null))).candidate());
        assertNull(ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",
                Map.of("discover",DISCOVER,"page0",page(TOOL,null).replace("\"ttlMs\":0","\"ttlMs\":\"0\""))).candidate());
        assertNull(ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",
                Map.of("discover",DISCOVER.replace("2026-07-28","2025-11-25"),
                        "page0",page(TOOL,null))).candidate());
        assertNull(ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",
                Map.of("discover",DISCOVER.replace("\"tools\":{}","\"tools\":true"),
                        "page0",page(TOOL,null))).candidate());
    }

    @ParameterizedTest @ValueSource(strings={"banking","insurance","manufacturing"})
    void convertsReviewedBindingWithoutExecutingTool(String sector) throws Exception {
        var result=ADAPTER.normalize(McpCatalogAdapter.FORMAT,"discover",
                Map.of("discover",DISCOVER,"page0",page(TOOL,null)));
        var source=new ImportWorkspace.Source(UUID.randomUUID(),"test",McpCatalogAdapter.FORMAT,ADAPTER.identity());
        var draft=new ImportWorkspace.Draft(source,"draft","content",ADAPTER.identity(),"time",result);
        var oracle=JsonParser.parseString(Files.readString(Path.of("../../tests/governed-import-publication",sector,"oracle.json")))
                .getAsJsonObject();
        var ids=new TreeMap<String,String>();
        oracle.getAsJsonObject("assignments").entrySet().forEach(e->ids.put(e.getKey(),e.getValue().getAsString()));
        var choices=new ArrayList<SemanticMappingService.SelectedEntry>();
        var declarations=new EnumMap<Target,ImportPublication.Declaration>(Target.class);
        var selectors=List.of(new Selector(Target.CAPABILITY,List.of("operations","lookupAccount")),
                new Selector(Target.PARAMETER,List.of("operations","lookupAccount","inputSchema","properties","accountId")),
                new Selector(Target.OUTPUT,List.of("operations","lookupAccount","outputSchema","properties","accountName")));
        for (int i=0;i<3;i++) {
            var position=oracle.getAsJsonArray("positions").get(i).getAsJsonObject();
            var selector=selectors.get(i);
            var entry=new Entry(UUID.randomUUID(),selector,Meaning.DENOTES,position.get("concept").getAsString(),
                    position.get("edition").getAsString());
            choices.add(new SemanticMappingService.SelectedEntry(new SemanticMappingService.Selection(
                    new SemanticMappingService.Citation(UUID.randomUUID(),1,entry.id()),"0".repeat(64)),entry));
            declarations.put(selector.target(),new ImportPublication.Declaration(position.get("termKind").getAsString(),
                    position.get("ontology").getAsString(),position.get("sourceDocumentDigest").getAsString()));
        }
        var contract=new ImportPublication.Contract("REQUEST_RESPONSE","READ","2026-07-28",true,
                "https://provider.example/mcp","Application","1","Account ID","Account name");
        var packet=OpenApiPublicationPacket.convertMcp(draft,oracle.get("composition").getAsString(),"lookupAccount",choices,ids,contract,declarations);
        var model=ModelFactory.createDefaultModel();
        try {
            new SubmissionPolicy().parse(packet.bytes(),model);
            var read=model.getResource(ids.get("read"));
            String root="https://karabakom.org/karabakom/ontology/interface/";
            assertTrue(read.hasProperty(model.getProperty(root+"protocol"),model.getResource(root+"MCP")));
            assertEquals("lookupAccount",read.getRequiredProperty(model.getProperty(root+"operationIdentifier")).getString());
            assertEquals("/structuredContent/accountName",model.getResource(ids.get("valueField"))
                    .getRequiredProperty(model.getProperty(root+"selector")).getString());
        } finally { model.close(); }
    }
}
