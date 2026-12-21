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
        assertFalse(result.diagnostics().stream().anyMatch(d -> d.code().equals("MISSING_STRUCTURED_CONTRACT")));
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

    @Test void threeSectorCardsNeedNoCompanion() {
        for (String sector:List.of("Banking account amount currency time basis",
                "Insurance policy status class restricted", "Manufacturing batch item repeated observation")) {
            var result=ADAPTER.normalize(A2aCardAdapter.FORMAT,CARD.replace("Sector operation",sector));
            assertNotNull(result.candidate());
            assertFalse(result.diagnostics().stream().anyMatch(d -> d.code().equals("MISSING_STRUCTURED_CONTRACT")));
            assertEquals(result.candidate().contractJson(),ADAPTER.normalize(A2aCardAdapter.FORMAT,
                    CARD.replace("Sector operation",sector)).candidate().contractJson());
        }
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
        var source=new ContractSource(UUID.randomUUID(),"a2a",A2aCardAdapter.FORMAT,ADAPTER.identity());
        var grant=AcquisitionGrant.a2aWellKnown(source,URI.create("https://fixture.test"),
                Set.of(AcquisitionTest.fixtureAddress()),null);
        assertEquals("/.well-known/agent-card.json",grant.destination.uri.getRawPath());
        assertThrows(IllegalArgumentException.class,()->AcquisitionGrant.a2aWellKnown(source,
                URI.create("https://fixture.test/?redirect=1"),Set.of(AcquisitionTest.fixtureAddress()),null));
    }
}
