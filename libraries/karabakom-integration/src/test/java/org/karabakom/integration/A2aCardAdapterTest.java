// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonParser;
import java.net.URI;
import java.util.Set;
import java.util.UUID;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Pinned A2A 1.0 card semantics and private incompleteness across three sectors. */
class A2aCardAdapterTest {
    private static final A2aCardAdapter ADAPTER=new A2aCardAdapter();
    private static final String CARD="""
            {"name":"Sector Agent","description":"Metadata only","version":"2.4",
             "supportedInterfaces":[
               {"url":"https://agent.example/a2a","protocolBinding":"JSONRPC","protocolVersion":"1.0"},
               {"url":"https://agent.example/grpc","protocolBinding":"GRPC","protocolVersion":"1.0"}],
             "capabilities":{"streaming":false,"extendedAgentCard":true},
             "defaultInputModes":["text/plain"],"defaultOutputModes":["text/plain"],
             "securitySchemes":{"bearer":{"httpAuthSecurityScheme":{"scheme":"Bearer"}}},
             "securityRequirements":[{"schemes":{"bearer":{"list":[]}}},{"schemes":{}}],
             "skills":[{"id":"lookup","name":"Lookup","description":"Sector operation",
                        "tags":["lookup"],"outputModes":["application/json"]}]}
            """;

    @Test void preservesOrderModesSecurityAndSkillSelectorWithoutClaimingContract() {
        var result=ADAPTER.normalize(A2aCardAdapter.FORMAT,CARD);
        assertNotNull(result.candidate());
        var json=JsonParser.parseString(result.candidate().contractJson()).getAsJsonObject();
        assertEquals("2.4",json.get("agentVersion").getAsString());
        assertEquals("supportedInterfaces.0",json.getAsJsonArray("supportedInterfaces").get(0)
                .getAsJsonObject().get("selector").getAsString());
        assertEquals("GRPC",json.getAsJsonArray("supportedInterfaces").get(1)
                .getAsJsonObject().get("protocolBinding").getAsString());
        assertEquals(2,json.getAsJsonArray("securityRequirements").size());
        var skill=json.getAsJsonObject("operations").entrySet().iterator().next().getValue().getAsJsonObject();
        assertEquals("skills.0",skill.get("selector").getAsString());
        assertEquals("text/plain",skill.getAsJsonArray("effectiveInputModes").get(0).getAsString());
        assertEquals("application/json",skill.getAsJsonArray("effectiveOutputModes").get(0).getAsString());
        assertTrue(result.diagnostics().stream().anyMatch(d->d.code().equals("MISSING_STRUCTURED_CONTRACT")));
        assertTrue(result.candidate().operations().getFirst().key().startsWith("skill-"));
    }

    @Test void rejectsLegacyDuplicateMalformedAndDeepCards() {
        for (String card:List.of(CARD.replace("\"supportedInterfaces\"","\"url\":\"https://agent.example\",\"supportedInterfaces\""),
                CARD.replace("\"skills\":[","\"skills\":[{\"id\":\"lookup\",\"name\":\"Duplicate\",\"description\":\"x\",\"tags\":[]},"),
                CARD.replace("\"name\":\"Sector Agent\"","\"name\":42"),
                CARD.replace("\"version\":\"2.4\"","\"version\":\"2.4\",\"version\":\"3\""),
                CARD.replace("\"tags\":[\"lookup\"]","\"tags\":["+"[".repeat(40)+"1"+"]".repeat(40)+"]")))
            assertNull(ADAPTER.normalize(A2aCardAdapter.FORMAT,card).candidate());
    }

    @Test void threeSectorCardsStayIncomplete() {
        for (String sector:List.of("Banking account amount currency time basis",
                "Insurance policy status class restricted", "Manufacturing batch item repeated observation")) {
            var result=ADAPTER.normalize(A2aCardAdapter.FORMAT,CARD.replace("Sector operation",sector));
            assertNotNull(result.candidate());
            assertTrue(result.diagnostics().stream().anyMatch(d->d.code().equals("MISSING_STRUCTURED_CONTRACT")));
            assertEquals(result.candidate().contractJson(),ADAPTER.normalize(A2aCardAdapter.FORMAT,
                    CARD.replace("Sector operation",sector)).candidate().contractJson());
        }
    }

    @Test void ownerDeclarationRequiresExactRevisionInterfaceAndMessagePointers() {
        String card=CARD.replace("\"securityRequirements\":[{\"schemes\":{\"bearer\":{\"list\":[]}}},{\"schemes\":{}}],","")
                .replace("\"extendedAgentCard\":true","\"extendedAgentCard\":false");
        var source=new ImportWorkspace.Source(UUID.randomUUID(),"a2a",A2aCardAdapter.FORMAT,ADAPTER.identity());
        var result=ADAPTER.normalize(A2aCardAdapter.FORMAT,card);
        var draft=new ImportWorkspace.Draft(source,"revision","content",ADAPTER.identity(),"recorded",result);
        String skill=result.candidate().operations().getFirst().key();
        String declaration="""
                {"interfaceSelector":"supportedInterfaces.0",
                 "inputSchema":{"type":"object","properties":{"query":{"type":"string"}},"required":["query"]},
                 "outputSchema":{"type":"object","properties":{"entity":{"type":"string"}},"required":["entity"]},
                 "requestSelector":"/params/message/parts/0/data/query",
                 "responseSelector":"/result/message/parts/0/data/entity"}
                """;
        var supplement=new SemanticMappingService.OutputSupplement(UUID.randomUUID(),source.id(),"revision","content",
                "composition",skill,declaration);
        var effective=SemanticMappingService.effectiveContract(draft,"composition",supplement,null,null);
        assertEquals("supportedInterfaces.0",effective.getAsJsonObject("operations").getAsJsonObject(skill)
                .get("selectedInterface").getAsString());
        assertEquals("/params/message/parts/0/data/query",effective.getAsJsonObject("operations")
                .getAsJsonObject(skill).get("requestSelector").getAsString());
        assertFalse(result.candidate().contractJson().contains("inputSchema"));
        for (String invalid:List.of(declaration.replace("/data/query","/data/other"),
                declaration.replace("supportedInterfaces.0","supportedInterfaces.1")))
            assertThrows(IllegalArgumentException.class,()->SemanticMappingService.effectiveContract(draft,"composition",
                    new SemanticMappingService.OutputSupplement(UUID.randomUUID(),source.id(),"revision","content",
                            "composition",skill,invalid),null,null));
        assertThrows(IllegalArgumentException.class,()->SemanticMappingService.effectiveContract(draft,"composition",
                new SemanticMappingService.OutputSupplement(UUID.randomUUID(),source.id(),"other","content",
                        "composition",skill,declaration),null,null));
    }

    @Test void directMessagePublicationRequiresJsonModesAndRepresentableSecurity() {
        String base=CARD.replace("\"securityRequirements\":[{\"schemes\":{\"bearer\":{\"list\":[]}}},{\"schemes\":{}}],","")
                .replace("\"defaultInputModes\":[\"text/plain\"]","\"defaultInputModes\":[\"application/json\"]");
        String secured=base.replace("\"securitySchemes\"",
                "\"securityRequirements\":[{\"schemes\":{\"bearer\":{\"list\":[]}}}],\"securitySchemes\"");
        for (String card:List.of(base,secured,
                base.replace("\"defaultInputModes\":[\"application/json\"]",
                        "\"defaultInputModes\":[\"text/plain\"]"),
                base.replace("\"outputModes\":[\"application/json\"]",
                        "\"outputModes\":[\"text/plain\"]"),
                secured.replace("\"scheme\":\"Bearer\"","\"scheme\":\"Basic\""))) {
            var normalized=JsonParser.parseString(ADAPTER.normalize(A2aCardAdapter.FORMAT,card)
                    .candidate().contractJson()).getAsJsonObject();
            var skill=normalized.getAsJsonObject("operations").entrySet().iterator().next().getValue().getAsJsonObject();
            assertEquals(card.equals(base) || card.equals(secured),
                    OpenApiPublicationPacket.supportedDirectMessageProfile(normalized,skill));
            if (card.equals(secured)) assertNotNull(OpenApiPublicationPacket.securityDeclaration(normalized,skill));
        }
    }

    @Test void multiPropertySupplementPreservesTypesRequirementsAndExplicitPointers() {
        String card=CARD.replace("\"extendedAgentCard\":true","\"extendedAgentCard\":false");
        var source=new ImportWorkspace.Source(UUID.randomUUID(),"a2a",A2aCardAdapter.FORMAT,ADAPTER.identity());
        var result=ADAPTER.normalize(A2aCardAdapter.FORMAT,card);
        var draft=new ImportWorkspace.Draft(source,"revision","content",ADAPTER.identity(),"recorded",result);
        String skill=result.candidate().operations().getFirst().key();
        String declaration="""
                {"interfaceSelector":"supportedInterfaces.0",
                 "inputSchema":{"type":"object","properties":{"loanId":{"type":"string"},"referenceDate":{"type":"string","format":"date"}},"required":["loanId"]},
                 "outputSchema":{"type":"object","properties":{"balance":{"type":"number"},"currency":{"type":"string"}},"required":["balance"]},
                 "requestSelectors":{"loanId":"/params/message/parts/0/data/loanId","referenceDate":"/params/message/parts/0/data/referenceDate"},
                 "responseSelectors":{"balance":"/result/message/parts/0/data/balance","currency":"/result/message/parts/0/data/currency"}}
                """;
        var supplement=new SemanticMappingService.OutputSupplement(UUID.randomUUID(),source.id(),"revision","content",
                "composition",skill,declaration);
        var effective=SemanticMappingService.effectiveContract(draft,"composition",supplement,null,null);
        var operation=effective.getAsJsonObject("operations").getAsJsonObject(skill);
        var input=OpenApiPublicationPacket.structuredFields(operation.getAsJsonObject("inputSchema"));
        var output=OpenApiPublicationPacket.structuredFields(operation.getAsJsonObject("outputSchema"));
        assertEquals(2,input.size());
        assertFalse(input.get("referenceDate").required());
        assertFalse(output.get("currency").required());
        assertEquals("http://www.w3.org/2001/XMLSchema#date",input.get("referenceDate").datatype());
        assertEquals("http://www.w3.org/2001/XMLSchema#decimal",output.get("balance").datatype());
        var other=OpenApiPublicationPacket.structuredFields(JsonParser.parseString("""
                {"type":"object","properties":{"count":{"type":"integer"},"active":{"type":"boolean"},
                "recordedAt":{"type":"string","format":"date-time"}}}
                """).getAsJsonObject());
        assertEquals("http://www.w3.org/2001/XMLSchema#integer",other.get("count").datatype());
        assertEquals("http://www.w3.org/2001/XMLSchema#boolean",other.get("active").datatype());
        assertEquals("http://www.w3.org/2001/XMLSchema#dateTime",other.get("recordedAt").datatype());
        assertThrows(IllegalArgumentException.class,()->SemanticMappingService.effectiveContract(draft,"composition",
                new SemanticMappingService.OutputSupplement(UUID.randomUUID(),source.id(),"revision","content",
                        "composition",skill,declaration.replace("/data/currency","/data/balance")),null,null));
        assertThrows(IllegalArgumentException.class,()->SemanticMappingService.effectiveContract(draft,"composition",
                new SemanticMappingService.OutputSupplement(UUID.randomUUID(),source.id(),"revision","content",
                        "composition",skill,declaration.replace("\"type\":\"number\"", "\"type\":\"number\",\"minimum\":0")),null,null));
    }

    @Test void historicalAcquisitionWithoutSourceUrlRemainsReadable() {
        var historical=new com.google.gson.Gson().fromJson("""
                {"operation":"METADATA_GET","recorded":"2026-01-01T00:00:00Z"}
                """,SecureAcquisition.Acquisition.class);
        assertNull(historical.sourceUrl());
    }

    @Test void recordsUnsupportedInterfaceTenantAndRequiredExtension() {
        String limited=CARD.replace("\"protocolVersion\":\"1.0\"","\"protocolVersion\":\"0.3\",\"tenant\":\"unit\"")
                .replace("\"extendedAgentCard\":true","\"extendedAgentCard\":true,\"extensions\":[{\"uri\":\"urn:fixture:extension\",\"required\":true}]");
        var result=ADAPTER.normalize(A2aCardAdapter.FORMAT,limited);
        assertNotNull(result.candidate());
        assertTrue(result.diagnostics().stream().anyMatch(d->d.code().equals("UNSUPPORTED_INTERFACE")));
        assertTrue(result.diagnostics().stream().anyMatch(d->d.code().equals("REQUIRED_EXTENSION")));
        var empty=JsonParser.parseString(CARD).getAsJsonObject();
        empty.add("supportedInterfaces",new com.google.gson.JsonArray());
        assertNull(ADAPTER.normalize(A2aCardAdapter.FORMAT,empty.toString()).candidate());
    }

    @Test void wellKnownGrantUsesOnlyApprovedOriginAndRejectsAmbiguousOrigin() {
        var source=new ImportWorkspace.Source(UUID.randomUUID(),"a2a",A2aCardAdapter.FORMAT,ADAPTER.identity());
        var grant=AcquisitionGrant.a2aWellKnown(source,URI.create("https://fixture.test"),
                Set.of(AcquisitionTest.fixtureAddress()),null);
        assertEquals("/.well-known/agent-card.json",grant.destination.uri.getRawPath());
        assertThrows(IllegalArgumentException.class,()->AcquisitionGrant.a2aWellKnown(source,
                URI.create("https://fixture.test/?redirect=1"),Set.of(AcquisitionTest.fixtureAddress()),null));
    }
}
