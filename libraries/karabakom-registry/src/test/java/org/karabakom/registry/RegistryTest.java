// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.time.Instant;
import com.nimbusds.jwt.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.registration.*;
import org.karabakom.persistence.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Drives the public registration and registry assembly with fresh credentials. A second
 * equivalent intake exercises stale approval and no-op publication under separate decisions. */
class RegistryTest {
    @TempDir Path directory;
    private static final String ROOT = "https://karabakom.org/karabakom/ontology/";
    private static final String ASSET = "urn:fixture:native:asset", REV = ASSET+":v1";
    private static final String GRAPH = "<urn:registration:assertions> .\n";
    private static final String TYPE = "<http://www.w3.org/1999/02/22-rdf-syntax-ns#type>";
    private static String quad(String s, String p, String o) { return "<"+s+"> "+p+" "+o+" "+GRAPH; }
    private static final String BODY = quad(ASSET, TYPE, "<"+ROOT+"asset/Application>")
            + quad(REV, TYPE, "<"+ROOT+"core/ResourceVersion>")
            + quad(REV, "<"+ROOT+"core/isVersionOf>", "<"+ASSET+">")
            + quad(REV, "<"+ROOT+"core/versionIdentifier>", "\"1\"");
    private static final String YAML = """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  security:
                    version: 1
                    authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json}
                    authorization:
                      operators:
                        reviewer: {permissions: ['registry:read','registry:approve','registry:validate','registry:publish','registry:reject'], resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']}
                      providers:
                        native: {principal: native, enabled: true, permissions: ['registration:submit','registration:read','registration:context:read'], allowed-resource-namespaces: ['urn:fixture:native:']}
                        other: {principal: other, enabled: true, permissions: ['registration:read'], allowed-resource-namespaces: ['urn:fixture:other:']}
                  registration:
                    version: 1
                    assignments: {'urn:fixture:native:asset': native, 'urn:fixture:native:asset:v1': native, 'urn:fixture:native:asset:v2': native, 'urn:fixture:other:asset': other, 'urn:fixture:nativeX:new': native}
                """;
    private String issue(RSAKey key, String client, String scope) throws Exception {
        return issue(key, client, scope, "https://issuer.example","test",Instant.now());
    }

    private String issue(RSAKey key, String client, String scope, String issuer, String audience, Instant now) throws Exception {
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID(key.getKeyID()).build(), new JWTClaimsSet.Builder().issuer(issuer)
                .audience(audience).subject(client).claim("client_id",client).claim("gty","client_credentials")
                .claim("scope",scope).issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }


    @Test void reviewIntervalIncludesOnlyItsLowerBoundary() {
        var start = Instant.parse("2026-01-01T00:00:00Z");
        var end = start.plusSeconds(5);
        assertFalse(MappingReviews.within(start.toString(),end.toString(),start.minusNanos(1)));
        assertTrue(MappingReviews.within(start.toString(),end.toString(),start));
        assertTrue(MappingReviews.within(start.toString(),end.toString(),end.minusNanos(1)));
        assertFalse(MappingReviews.within(start.toString(),end.toString(),end));
    }

    @Test void governedPublicationAndRecovery() throws Exception {
        run(false,false);
    }

    @Test void explicitlyEnabledAutomaticApplication() throws Exception {
        run(true,true);
    }

    @Test void explicitlyDisabledRuleRequiresManualApproval() throws Exception {
        run(false,true);
    }

    @Test void independentHumanApprovalCanPrecedeApplicationPublication() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        String configuration = YAML.replace("      providers:",
                "        application-publisher: {permissions: ['registry:publish'], resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']}\n"
                        + "      providers:");
        Files.writeString(directory.resolve("karabakom.yaml"),configuration);
        var installation = new Installation(directory);
        installation.apply();
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            composition = store.current().metadata().composition();
        }
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit"),correlation);
            var reviewer = service.authenticate(issue(key,"reviewer","registry:validate registry:approve"),correlation);
            var application = service.authenticate(issue(key,"application-publisher","registry:publish"),correlation);
            var registry = service.attach(SemanticRegistry::new);
            var id = service.submit(provider,"1",composition,"automatic-candidate",BODY.getBytes(StandardCharsets.UTF_8),
                    correlation).receipt().registrationId();
            var validation = (RegistryJournal.Decision)registry.execute(reviewer,Operation.VALIDATE,id,null,correlation);
            assertThrows(SecurityException.class, () -> registry.execute(application,Operation.APPROVE,id,
                    validation.plan(),correlation));
            assertThrows(IllegalStateException.class, () -> registry.execute(application,Operation.PUBLISH,id,
                    validation.plan(),correlation));
            registry.execute(reviewer,Operation.APPROVE,id,validation.plan(),correlation);
            var published = (RegistryJournal.Decision)registry.execute(application,Operation.PUBLISH,id,
                    validation.plan(),correlation);
            assertEquals("PUBLISHED",published.state());
            assertEquals(published,registry.execute(application,Operation.PUBLISH,id,validation.plan(),correlation));
        }
    }

    @Test void providerFreeCatalogAuthoringUsesNamespaceGrantAndImmutableSnapshots() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        String namespace = "https://example.org/enterprise/";
        String otherNamespace = "https://example.org/insurance/";
        String namespaceGrant = EnterpriseSemanticCatalog.namespaceGrant(namespace);
        String otherGrant = EnterpriseSemanticCatalog.namespaceGrant(otherNamespace);
        String standardRead = "urn:karabakom:catalog:standard-read";
        String configuration = YAML.replace("      operators:\n", "      operators:\n"
                + "        steward: {permissions: ['registry:read','registry:declaration'], resources: ['"
                + namespaceGrant + "','" + standardRead + "']}\n"
                + "        other-steward: {permissions: ['registry:read','registry:declaration'], resources: ['"
                + otherGrant + "']}\n");
        var yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml,configuration);
        var installation = new Installation(directory);
        installation.apply();
        var security = ResourceServer.open(yaml);
        var correlation = UUID.randomUUID();
        var steward = security.authenticate(issue(key,"steward","registry:read registry:declaration"),correlation);
        var other = security.authenticate(issue(key,"other-steward","registry:read registry:declaration"),correlation);
        UUID active;
        org.karabakom.engine.explorer.ConceptDescriptor installedBefore;
        String concept = namespace + "EnterpriseApplication";
        String capability = namespace + "RetrievePrincipal";
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var catalog = new EnterpriseSemanticCatalog(store,security);
            var base = store.current();
            installedBefore = catalog.findInstalled(steward,base.id(),ROOT + "asset/Application",
                    correlation).orElseThrow().description();
            var privateStore = (ImportStorage) store;
            var privateSource = UUID.randomUUID();
            privateStore.createSource(() -> "private-owner",privateSource,"private-config");
            var privateRevision = "a".repeat(64);
            var privateIri = namespace + "PrivateProposal";
            privateStore.recordAttempt(() -> "private-owner",privateSource,"private-config",null,
                    privateRevision,"<" + privateIri + "> a <http://www.w3.org/2002/07/owl#Class> .",
                    UUID.randomUUID(),"private-receipt");
            assertEquals(privateRevision,privateStore.sourceState(() -> "private-owner",privateSource).head());
            assertTrue(catalog.find(steward,base.id(),privateIri,correlation).isEmpty());
            var definition = new EnterpriseSemanticCatalog.Definition(namespace,"EnterpriseApplication",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Enterprise Application",
                    "An internal application class.",EnterpriseSemanticCatalog.Relation.SUBCLASS,
                    ROOT + "asset/Application");
            assertThrows(SecurityException.class, () -> catalog.author(other,base.id(),definition,correlation));
            var first = catalog.author(steward,base.id(),definition,correlation).snapshot();
            assertEquals(concept,catalog.find(steward,first.id(),concept,correlation).orElseThrow().iri());
            assertEquals(installedBefore,catalog.findInstalled(steward,first.id(),
                    ROOT + "asset/Application",correlation).orElseThrow().description());
            assertEquals(EnterpriseSemanticCatalog.Kind.OWL_CLASS,
                    catalog.findInstalled(steward,first.id(),ROOT + "asset/Application",correlation).orElseThrow().kind());
            assertThrows(SecurityException.class, () -> catalog.find(other,first.id(),concept,correlation));
            try (var view = store.view(first.id(),false)) {
                assertTrue(view.sparql().graphs().stream().anyMatch(g -> g.role()
                        == org.karabakom.engine.graph.GraphRole.VOCABULARY));
                assertTrue(view.concepts().findConcept(concept, org.karabakom.engine.explorer.ExplorerOptions.defaults()
                        .withScope(org.karabakom.engine.query.QueryScope.semanticUnion())).isPresent());
                assertTrue(view.concepts().findConcept(privateIri,
                        org.karabakom.engine.explorer.ExplorerOptions.defaults()
                                .withScope(org.karabakom.engine.query.QueryScope.semanticUnion())).isEmpty());
                try (var reasoning = view.openSession(org.karabakom.engine.query.QueryScope.semanticUnion(),
                        org.karabakom.engine.reasoning.ReasoningOptions.defaults())) {
                    var claim = org.apache.jena.graph.Triple.create(
                            org.apache.jena.graph.NodeFactory.createURI(concept),
                            org.apache.jena.vocabulary.RDFS.subClassOf.asNode(),
                            org.apache.jena.graph.NodeFactory.createURI(ROOT + "asset/SoftwareSystem"));
                    assertEquals(org.karabakom.engine.reasoning.EntailmentResult.Status.ENTAILED,
                            reasoning.entails(claim).status());
                }
            }
            assertThrows(IllegalStateException.class, () -> catalog.author(steward,base.id(),
                    new EnterpriseSemanticCatalog.Definition(namespace,"OldHead",
                            EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Old Head","Should not commit.",null,null),
                    correlation));
            active = catalog.author(steward,first.id(),new EnterpriseSemanticCatalog.Definition(namespace,
                    "RetrievePrincipal",EnterpriseSemanticCatalog.Kind.CAPABILITY,"Retrieve Principal",
                    "Retrieve a principal balance without a provider.",null,null),correlation).snapshot().id();
            assertEquals(EnterpriseSemanticCatalog.Kind.CAPABILITY,
                    catalog.find(steward,active,capability,correlation).orElseThrow().kind());
            var capabilityHead = active;
            assertThrows(IllegalArgumentException.class, () -> catalog.author(steward,capabilityHead,definition,correlation));
            var skos = catalog.author(steward,active,new EnterpriseSemanticCatalog.Definition(namespace,
                    "CustomerCategory",EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,"Customer Category",
                    "A local customer category.",null,null),correlation).snapshot();
            assertThrows(IllegalArgumentException.class, () -> catalog.author(steward,skos.id(),
                    new EnterpriseSemanticCatalog.Definition(namespace,"WrongSubclass",
                            EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Wrong Subclass",
                            "A class with an invalid SKOS parent.",EnterpriseSemanticCatalog.Relation.SUBCLASS,
                            namespace + "CustomerCategory"),correlation));
            active = catalog.author(steward,skos.id(),new EnterpriseSemanticCatalog.Definition(namespace,
                    "PremiumCategory",EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,"Premium Category",
                    "A narrower local customer category.",EnterpriseSemanticCatalog.Relation.SKOS_BROADER,
                    namespace + "CustomerCategory"),correlation).snapshot().id();
            assertEquals(EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,
                    catalog.find(steward,active,namespace + "PremiumCategory",correlation).orElseThrow().kind());
        }
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            var catalog = new EnterpriseSemanticCatalog(reopened,security);
            assertEquals(active,reopened.current().id());
            assertTrue(catalog.find(steward,active,concept,correlation).isPresent());
            assertTrue(catalog.find(steward,active,capability,correlation).isPresent());
            var retired = catalog.retire(steward,active,concept,correlation).snapshot();
            assertTrue(catalog.find(steward,active,concept,correlation).isPresent());
            assertTrue(catalog.find(steward,retired.id(),concept,correlation).isEmpty());
            assertFalse(retired.references().isEmpty());
            assertThrows(IllegalArgumentException.class,
                    () -> catalog.author(steward,retired.id(),new EnterpriseSemanticCatalog.Definition(
                            namespace,"EnterpriseApplication",EnterpriseSemanticCatalog.Kind.OWL_CLASS,
                            "Different label","A prohibited historical identity reuse.",null,null),correlation));
            assertEquals(EnterpriseSemanticCatalog.Kind.OWL_CLASS,
                    catalog.findInstalled(steward,retired.id(),ROOT + "asset/Application",correlation)
                            .orElseThrow().kind());
            assertEquals(installedBefore,
                    catalog.findInstalled(steward,retired.id(),ROOT + "asset/Application",correlation)
                            .orElseThrow().description());
            var otherIri = otherNamespace + "PolicyCategory";
            var separated = catalog.author(other,retired.id(),new EnterpriseSemanticCatalog.Definition(
                    otherNamespace,"PolicyCategory",EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,
                    "Policy Category","An insurance specific category.",null,null),correlation).snapshot();
            assertTrue(catalog.find(other,separated.id(),otherIri,correlation).isPresent());
            assertThrows(SecurityException.class,
                    () -> catalog.find(steward,separated.id(),otherIri,correlation));
        }
    }

    @Test void governedCanonicalRevisionsKeepOneIdentityAndHistoricalEditions() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"), new JWKSet(key.toPublicJWK()).toString());
        String namespace = "https://example.org/catalog/";
        String grant = EnterpriseSemanticCatalog.namespaceGrant(namespace);
        Files.writeString(directory.resolve("karabakom.yaml"), YAML.replace("      operators:\n",
                "      operators:\n        steward: {permissions: ['registry:read','registry:declaration'], resources: ['"
                        + grant + "','urn:karabakom:catalog:standard-read']}\n"
                        + "        local-steward: {permissions: ['registry:read','registry:declaration'], resources: ['"
                        + grant + "']}\n"));
        var installation = new Installation(directory);
        installation.apply();
        var security = ResourceServer.open(directory.resolve("karabakom.yaml"));
        var correlation = UUID.randomUUID();
        var steward = security.authenticate(issue(key,"steward","registry:read registry:declaration"),correlation);
        var localSteward = security.authenticate(issue(key,"local-steward",
                "registry:read registry:declaration"),correlation);
        var other = security.authenticate(issue(key,"reviewer","registry:read registry:declaration"),correlation);
        String iri = namespace + "Application";
        var original = new EnterpriseSemanticCatalog.Definition(namespace,"Application",
                EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Application","Enterprise application.",
                EnterpriseSemanticCatalog.Relation.SUBCLASS,ROOT + "asset/Application");
        UUID firstId;
        String firstGraph;
        UUID finalId;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var catalog = new EnterpriseSemanticCatalog(store,security);
            var first = catalog.author(steward,store.current().id(),original,correlation).snapshot();
            firstId = first.id();
            firstGraph = catalog.find(steward,firstId,iri,correlation).orElseThrow().graph();
            var synonym = new EnterpriseSemanticCatalog.Definition(namespace,"Application",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Application","Enterprise application.",
                    EnterpriseSemanticCatalog.Relation.SUBCLASS,ROOT + "asset/Application",
                    Set.of(),Set.of("Business application"),Set.of());
            assertThrows(SecurityException.class, () -> catalog.revise(other,firstId,firstGraph,synonym,correlation));
            var second = catalog.revise(steward,firstId,firstGraph,synonym,correlation).snapshot();
            var secondGraph = catalog.find(steward,second.id(),iri,correlation).orElseThrow().graph();
            assertNotEquals(firstGraph,secondGraph);
            assertEquals(Set.of(secondGraph),second.active());
            assertTrue(second.references().contains(firstGraph));
            assertEquals(second.id(),catalog.revise(steward,second.id(),secondGraph,synonym,correlation).snapshot().id());
            assertThrows(IllegalArgumentException.class,
                    () -> catalog.revise(steward,second.id(),firstGraph,synonym,correlation));
            var enriched = new EnterpriseSemanticCatalog.Definition(namespace,"Application",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Application","Clarified enterprise application.",
                    EnterpriseSemanticCatalog.Relation.SUBCLASS,ROOT + "asset/Application",
                    Set.of("Internal application"),Set.of("Business application"),
                    Set.of(new EnterpriseSemanticCatalog.Relationship(
                            EnterpriseSemanticCatalog.Relation.SUBCLASS,ROOT + "asset/SoftwareSystem")));
            var third = catalog.revise(steward,second.id(),secondGraph,enriched,correlation).snapshot();
            assertEquals(1,third.active().size());
            assertTrue(third.references().containsAll(Set.of(firstGraph,secondGraph)));
            assertEquals(iri,catalog.find(steward,third.id(),iri,correlation).orElseThrow().iri());
            assertThrows(IllegalStateException.class,
                    () -> catalog.revise(steward,second.id(),secondGraph,enriched,correlation));
            var thirdGraph = catalog.find(steward,third.id(),iri,correlation).orElseThrow().graph();
            var concurrentA = new EnterpriseSemanticCatalog.Definition(namespace,"Application",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Application","Concurrent clarification A.",
                    EnterpriseSemanticCatalog.Relation.SUBCLASS,ROOT + "asset/Application",
                    Set.of("Internal application"),Set.of("Business application"),
                    enriched.relationships());
            var concurrentB = new EnterpriseSemanticCatalog.Definition(namespace,"Application",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Application","Concurrent clarification B.",
                    EnterpriseSemanticCatalog.Relation.SUBCLASS,ROOT + "asset/Application",
                    Set.of("Internal application"),Set.of("Business application"),
                    enriched.relationships());
            UUID concurrentHead;
            try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
                var a = pool.submit(() -> {
                    try { return catalog.revise(steward,third.id(),thirdGraph,concurrentA,correlation).snapshot().id(); }
                    catch (IllegalStateException stale) { return null; }
                });
                var b = pool.submit(() -> {
                    try { return catalog.revise(steward,third.id(),thirdGraph,concurrentB,correlation).snapshot().id(); }
                    catch (IllegalStateException stale) { return null; }
                });
                var outcomes = List.of(a.get() == null ? "stale" : "committed",
                        b.get() == null ? "stale" : "committed");
                assertEquals(1,Collections.frequency(outcomes,"committed"));
                concurrentHead = store.current().id();
            }
            try (var oldView = store.view(firstId,false); var newView = store.view(third.id(),false)) {
                assertTrue(oldView.sparql().graphs().stream().anyMatch(g -> g.graphIri().equals(firstGraph)));
                assertFalse(newView.sparql().graphs().stream().anyMatch(g -> g.graphIri().equals(firstGraph)));
                assertEquals(1,newView.sparql().graphs().stream().filter(g -> g.role()
                        == org.karabakom.engine.graph.GraphRole.VOCABULARY).count());
            }
            var oldPacket = store.definition(firstGraph);
            try { assertFalse(oldPacket.contains(oldPacket.createResource(iri),
                    oldPacket.createProperty("http://www.w3.org/2004/02/skos/core#hiddenLabel"))); }
            finally { oldPacket.close(); }
            var parent = catalog.author(localSteward,concurrentHead,new EnterpriseSemanticCatalog.Definition(
                    namespace,"Category",EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,"Category",
                    "Parent category.",null,null),correlation).snapshot();
            var category = new EnterpriseSemanticCatalog.Definition(namespace,"Subcategory",
                    EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,"Subcategory","A subcategory.",
                    EnterpriseSemanticCatalog.Relation.SKOS_BROADER,namespace + "Category");
            var child = catalog.author(localSteward,parent.id(),category,correlation).snapshot();
            String childGraph = catalog.find(steward,child.id(),namespace + "Subcategory",correlation)
                    .orElseThrow().graph();
            var skosRevision = new EnterpriseSemanticCatalog.Definition(namespace,"Subcategory",
                    EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,"Subcategory","A clarified subcategory.",
                    EnterpriseSemanticCatalog.Relation.SKOS_BROADER,namespace + "Category",
                    Set.of("Related category"),Set.of(),Set.of());
            var skosHead = catalog.revise(localSteward,child.id(),childGraph,skosRevision,correlation).snapshot();
            assertEquals(namespace + "Subcategory",catalog.find(steward,skosHead.id(),
                    namespace + "Subcategory",correlation).orElseThrow().iri());
            var capability = new EnterpriseSemanticCatalog.Definition(namespace,"Service",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"Service","Abstract service.",null,null);
            var capHead = catalog.author(steward,skosHead.id(),capability,correlation).snapshot();
            String capGraph = catalog.find(steward,capHead.id(),namespace + "Service",correlation)
                    .orElseThrow().graph();
            var capRevision = new EnterpriseSemanticCatalog.Definition(namespace,"Service",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"Service","Clarified abstract service.",null,null,
                    Set.of(),Set.of("Independent service"),Set.of());
            var revisedCap = catalog.revise(steward,capHead.id(),capGraph,capRevision,correlation).snapshot();
            var citation = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            try {
                String core = ROOT + "core/";
                citation.createResource(namespace + "Reference").addProperty(org.apache.jena.vocabulary.RDF.type,
                        citation.createResource(core + "SemanticReference"))
                        .addProperty(citation.createProperty(core + "referencedTermKind"),
                                citation.createResource(core + "CLASS"))
                        .addLiteral(citation.createProperty(core + "referencedTermIRI"),
                                citation.createTypedLiteral(iri,org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                String referenceGraph = "urn:karabakom:enterprise:assertions:catalog-reference";
                var activeWithReference = new TreeSet<>(revisedCap.active());
                activeWithReference.add(referenceGraph);
                var cited = store.commit(revisedCap.id(),Map.of(referenceGraph,citation),
                        activeWithReference,revisedCap.references()).snapshot();
                var currentGraph = catalog.find(steward,cited.id(),iri,correlation).orElseThrow().graph();
                var blocked = new EnterpriseSemanticCatalog.Definition(namespace,"Application",
                        EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Application","Later correction.",
                        EnterpriseSemanticCatalog.Relation.SUBCLASS,ROOT + "asset/Application",
                        Set.of("Internal application"),Set.of("Business application"),
                        enriched.relationships());
                assertThrows(IllegalStateException.class, () -> catalog.revise(steward,cited.id(),
                        currentGraph,blocked,correlation));
                var withoutReference = new TreeSet<>(cited.active());
                withoutReference.remove(referenceGraph);
                var historical = new TreeSet<>(cited.references());
                historical.add(referenceGraph);
                var uncited = store.commit(cited.id(),Map.of(),withoutReference,historical).snapshot();
                var evolved = catalog.revise(steward,uncited.id(),currentGraph,blocked,correlation).snapshot();
                var reactivated = new TreeSet<>(evolved.active());
                reactivated.add(referenceGraph);
                var historyAfter = new TreeSet<>(evolved.references());
                historyAfter.remove(referenceGraph);
                assertThrows(IllegalArgumentException.class, () -> store.commit(evolved.id(),Map.of(),
                        reactivated,historyAfter));
                var latestGraph = catalog.find(steward,evolved.id(),iri,correlation).orElseThrow().graph();
                var resurrected = new TreeSet<>(evolved.active());
                resurrected.remove(latestGraph);
                resurrected.add(firstGraph);
                var retained = new TreeSet<>(evolved.references());
                retained.remove(firstGraph);
                retained.add(latestGraph);
                assertThrows(IllegalArgumentException.class, () -> store.commit(evolved.id(),Map.of(),
                        resurrected,retained));
                var omitted = new TreeSet<>(evolved.references());
                omitted.remove(referenceGraph);
                omitted.remove(firstGraph);
                var dropped = store.commit(evolved.id(),Map.of(),evolved.active(),omitted).snapshot();
                var laterActive = new TreeSet<>(dropped.active());
                laterActive.add(referenceGraph);
                assertThrows(IllegalArgumentException.class, () -> store.commit(dropped.id(),Map.of(),
                        laterActive,dropped.references()));
                var laterVocabulary = new TreeSet<>(dropped.active());
                laterVocabulary.remove(latestGraph);
                laterVocabulary.add(firstGraph);
                assertThrows(IllegalArgumentException.class, () -> store.commit(dropped.id(),Map.of(),
                        laterVocabulary,dropped.references()));
                var qualified = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
                try {
                    var association = qualified.createResource(namespace + "QualifiedAssociation");
                    var reference = qualified.createResource(namespace + "QualifiedReference")
                            .addProperty(org.apache.jena.vocabulary.RDF.type,
                                    qualified.createResource(core + "SemanticReference"))
                            .addProperty(qualified.createProperty(core + "referencedTermKind"),
                                    qualified.createResource(core + "CLASS"))
                            .addLiteral(qualified.createProperty(core + "referencedTermIRI"),
                                    qualified.createTypedLiteral(iri,org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI))
                            .addLiteral(qualified.createProperty(core + "referencedVocabularyGraphIRI"),
                                    qualified.createTypedLiteral(firstGraph,org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                    association.addProperty(qualified.createProperty(core + "hasSemanticReference"),reference);
                    var snapshotPin = qualified.createProperty(core + "referencedVocabularySnapshotIRI");
                    reference.addLiteral(snapshotPin,qualified.createTypedLiteral(
                            "urn:karabakom:enterprise:snapshot:" + dropped.id(),
                            org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                    String qualifiedGraph = "urn:karabakom:enterprise:assertions:catalog-qualified-reference";
                    var qualifiedActive = new TreeSet<>(dropped.active());
                    qualifiedActive.add(qualifiedGraph);
                    var qualifiedHistory = new TreeSet<>(dropped.references());
                    qualifiedHistory.add(firstGraph);
                    assertThrows(IllegalArgumentException.class, () -> store.commit(dropped.id(),
                            Map.of(qualifiedGraph,qualified),qualifiedActive,qualifiedHistory));
                    reference.removeAll(snapshotPin).addLiteral(snapshotPin,qualified.createTypedLiteral(
                            "urn:karabakom:enterprise:snapshot:" + firstId,
                            org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                    var graphPin = qualified.createProperty(core + "referencedVocabularyGraphIRI");
                    reference.removeAll(graphPin).addLiteral(graphPin,qualified.createTypedLiteral(
                            capGraph,org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                    assertThrows(IllegalArgumentException.class, () -> store.commit(dropped.id(),
                            Map.of(qualifiedGraph,qualified),qualifiedActive,qualifiedHistory));
                    reference.removeAll(graphPin).addLiteral(graphPin,qualified.createTypedLiteral(
                            firstGraph,org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                    var kind = qualified.createProperty(core + "referencedTermKind");
                    reference.removeAll(kind).addProperty(kind,qualified.createResource(core + "SKOS_CONCEPT"));
                    assertThrows(IllegalArgumentException.class, () -> store.commit(dropped.id(),
                            Map.of(qualifiedGraph,qualified),qualifiedActive,qualifiedHistory));
                    reference.removeAll(kind).addProperty(kind,qualified.createResource(core + "CLASS"));
                    var citedQualified = store.commit(dropped.id(),Map.of(qualifiedGraph,qualified),
                            qualifiedActive,qualifiedHistory).snapshot();
                    var later = new EnterpriseSemanticCatalog.Definition(namespace,"Application",
                            EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Application","Later compatible clarification.",
                            EnterpriseSemanticCatalog.Relation.SUBCLASS,ROOT + "asset/Application",
                            Set.of("Internal application"),Set.of("Business application"),enriched.relationships());
                    var successor = catalog.revise(steward,citedQualified.id(),latestGraph,later,correlation).snapshot();
                    assertTrue(successor.active().contains(qualifiedGraph));
                    assertTrue(successor.references().contains(firstGraph));
                    finalId = successor.id();
                } finally { qualified.close(); }
            } finally { citation.close(); }
        }
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            var catalog = new EnterpriseSemanticCatalog(reopened,security);
            assertEquals(finalId,reopened.current().id());
            assertEquals(firstGraph,catalog.find(steward,firstId,iri,correlation).orElseThrow().graph());
            assertNotEquals(firstGraph,catalog.find(steward,finalId,iri,correlation).orElseThrow().graph());
        }
    }

    @Test void internalPublicationPreservesTypedAndLanguageLiteralsAndApprovalDigest() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"),YAML);
        var installation = new Installation(directory);
        installation.apply();
        try (var initialized = Tdb2KnowledgeStore.create(installation)) { assertNotNull(initialized.current()); }
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit"),correlation);
            var reviewer = service.authenticate(issue(key,"reviewer","registry:validate registry:approve registry:publish"),correlation);
            var registry = service.attach(SemanticRegistry::new);
            String body = BODY.replace("\"1\"", "\"1\"^^<http://www.w3.org/2001/XMLSchema#string>")
                    + quad(ASSET,"<http://www.w3.org/2000/01/rdf-schema#label>","\"Asset\"@en");
            var storeField = RegistrationService.class.getDeclaredField("store");
            storeField.setAccessible(true);
            var store = (Tdb2KnowledgeStore)storeField.get(service);
            var id = service.submit(provider,"1",store.current().metadata().composition(),"literal-identity",
                    body.getBytes(StandardCharsets.UTF_8),correlation).receipt().registrationId();
            var validation = (RegistryJournal.Decision)registry.execute(reviewer,Operation.VALIDATE,id,null,correlation);
            registry.execute(reviewer,Operation.APPROVE,id,validation.plan(),correlation);
            var published = (RegistryJournal.Decision)registry.execute(reviewer,Operation.PUBLISH,id,validation.plan(),correlation);
            try (var view = store.view(published.snapshot(),false);
                    var result = view.sparql().execute("ASK { <" + ASSET + "> <http://www.w3.org/2000/01/rdf-schema#label> \"Asset\"@en . "
                            + "<" + REV + "> <" + ROOT + "core/versionIdentifier> \"1\"^^<http://www.w3.org/2001/XMLSchema#string> }",
                            org.karabakom.engine.query.QueryScope.semanticUnion(),
                            org.karabakom.engine.query.QueryOptions.defaults())) {
                assertTrue(((org.karabakom.engine.query.AskQueryResult)result).answer());
                try (var named = view.sparql().execute("ASK { GRAPH <" + SemanticRegistry.graphFor(ASSET)
                                + "> { <" + ASSET + "> <http://www.w3.org/2000/01/rdf-schema#label> \"Asset\"@en } "
                                + "GRAPH <" + SemanticRegistry.graphFor(REV) + "> { <" + REV + "> <" + ROOT
                                + "core/versionIdentifier> \"1\"^^<http://www.w3.org/2001/XMLSchema#string> } }",
                        org.karabakom.engine.query.QueryScope.selectedGraphs(List.of(
                                SemanticRegistry.graphFor(ASSET), SemanticRegistry.graphFor(REV))),
                        org.karabakom.engine.query.QueryOptions.defaults())) {
                    assertTrue(((org.karabakom.engine.query.AskQueryResult)named).answer());
                }
            }
        }
    }

    private static byte[] description(String domain, String body) {
        String prefixes = "@prefix ex: <urn:fixture:" + domain + ":> .\n"
                + "@prefix k: <" + ROOT + "core/> . @prefix a: <" + ROOT + "asset/> . "
                + "@prefix c: <" + ROOT + "capability/> . ";
        var dataset = org.apache.jena.query.DatasetFactory.create();
        try {
            var model = dataset.getNamedModel("urn:registration:assertions");
            org.apache.jena.riot.RDFParser.fromString(prefixes + body, org.apache.jena.riot.Lang.TTL).parse(model);
            var bytes = new java.io.ByteArrayOutputStream();
            org.apache.jena.riot.RDFDataMgr.write(bytes,dataset,org.apache.jena.riot.Lang.NQUADS);
            return bytes.toByteArray();
        } finally { dataset.close(); }
    }

    @Test void interruptedRegistryValidationKeepsModelsUntilProtectedUseCompletes() throws Exception {
        runAbandonedRegistryModelUse(Operation.VALIDATE, true);
    }

    @Test void timedOutRegistryPublicationKeepsModelsUntilProtectedUseCompletes() throws Exception {
        runAbandonedRegistryModelUse(Operation.PUBLISH, false);
    }

    private void runAbandonedRegistryModelUse(Operation operation, boolean interrupt) throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"),YAML);
        var installation = new Installation(directory);
        installation.apply();
        try (var initialized = Tdb2KnowledgeStore.create(installation)) { assertNotNull(initialized.current()); }
        var models = new java.util.concurrent.CopyOnWriteArrayList<org.apache.jena.rdf.model.Model>();
        try (var service = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit"),correlation);
            var reviewer = service.authenticate(issue(key,"reviewer","registry:validate registry:approve registry:publish"),correlation);
            var storeField = RegistrationService.class.getDeclaredField("store");
            storeField.setAccessible(true);
            var store = (Tdb2KnowledgeStore)storeField.get(service);
            var id = service.submit(provider,"1",store.current().metadata().composition(),"lifetime",
                    BODY.getBytes(StandardCharsets.UTF_8),correlation).receipt().registrationId();
            var registry = service.attach((security, owned, owners) ->
                    new SemanticRegistry(security, owned, owners, models::add));
            String plan = null;
            if (operation == Operation.PUBLISH) {
                plan = ((RegistryJournal.Decision)registry.execute(reviewer,Operation.VALIDATE,id,null,correlation)).plan();
                registry.execute(reviewer,Operation.APPROVE,id,plan,correlation);
                models.clear();
            }
            String expected = plan;
            var datasetField = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
            datasetField.setAccessible(true);
            var original = (org.apache.jena.query.Dataset)datasetField.get(store);
            var entered = new java.util.concurrent.CountDownLatch(1);
            var release = new java.util.concurrent.CountDownLatch(1);
            var ended = new java.util.concurrent.CountDownLatch(1);
            var blocked = new java.util.concurrent.atomic.AtomicBoolean();
            var observed = (org.apache.jena.query.Dataset)java.lang.reflect.Proxy.newProxyInstance(
                    org.apache.jena.query.Dataset.class.getClassLoader(),
                    new Class<?>[]{org.apache.jena.query.Dataset.class}, (proxy, method, args) -> {
                        if (method.getName().equals("begin") && args != null && args.length == 1
                                && args[0] == org.apache.jena.query.ReadWrite.WRITE && blocked.compareAndSet(false,true)) {
                            entered.countDown();
                            if (!release.await(145,java.util.concurrent.TimeUnit.SECONDS)) throw new AssertionError("worker barrier expired");
                        }
                        try { return method.invoke(original,args); }
                        catch (java.lang.reflect.InvocationTargetException failure) { throw failure.getCause(); }
                        finally { if (method.getName().equals("end") && blocked.get()) ended.countDown(); }
                    });
            datasetField.set(store,observed);
            var failure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
            var caller = new Thread(() -> {
                try { registry.execute(reviewer,operation,id,expected,correlation); }
                catch (Throwable thrown) { failure.set(thrown); }
            });
            try {
                caller.start();
                assertTrue(entered.await(10,java.util.concurrent.TimeUnit.SECONDS));
                assertTrue(models.size() >= 2, "registry created the parsed and definition models");
                if (interrupt) caller.interrupt();
                caller.join(interrupt ? 10_000 : 135_000);
                assertFalse(caller.isAlive());
                assertNotNull(failure.get());
                assertEquals(interrupt ? "PERSISTENCE_CALLER_INTERRUPTED_OUTCOME_UNKNOWN"
                        : "PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN", failure.get().getMessage());
                if (operation == Operation.PUBLISH) assertTrue(models.getFirst().isClosed(),
                        "the parsed model has no publication worker use");
                assertTrue(models.stream().skip(operation == Operation.PUBLISH ? 1 : 0)
                        .noneMatch(org.apache.jena.rdf.model.Model::isClosed),
                        "transferred models remain open while protected execution is paused");
            } finally { release.countDown(); }
            assertTrue(ended.await(10,java.util.concurrent.TimeUnit.SECONDS));
            assertTrue(blocked.get());
            assertNotNull(registry.execute(reviewer,operation,id,expected,correlation),
                    "a later valid request must succeed after abandoned work drains");
        }
        assertTrue(models.stream().allMatch(org.apache.jena.rdf.model.Model::isClosed));
    }

    @Test void fourthProviderAndOfferingWithdrawalPreserveExactHistory() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var providers = new StringBuilder();
        var assignments = new StringBuilder();
        var resources = new ArrayList<String>();
        for (String domain : List.of("one","two","three","four")) {
            String prefix = "urn:fixture:" + domain + ":";
            providers.append("        " + domain + ": {principal: " + domain + ", enabled: true, permissions: ['registration:submit'], allowed-resource-namespaces: ['" + prefix + "']}\n");
            for (String local : List.of("app","app1","role","cap","offer","offer1","offer2","offer3","contract","contract1","contract2","slot","slot2")) {
                resources.add("'" + prefix + local + "'");
                assignments.append("      '" + prefix + local + "': " + domain + "\n");
            }
        }
        String permissions = "registry:read registry:validate registry:approve registry:publish registry:withdraw";
        String yaml = YAML.substring(0,YAML.indexOf("      operators:")) + "      providers:\n" + providers
                + "      operators:\n        reviewer: {permissions: ['" + permissions.replace(" ","','")
                + "'], resources: [" + String.join(",",resources) + "]}\n  registration:\n    version: 1\n    assignments:\n" + assignments;
        Files.writeString(directory.resolve("karabakom.yaml"),yaml);
        var installation = new Installation(directory);
        installation.apply();
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) { composition = store.current().metadata().composition(); }
        var snapshots = new ArrayList<UUID>();
        var correlation = UUID.randomUUID();
        try (var service = RegistrationService.open(directory)) {
            var registry = service.attach(SemanticRegistry::new);
            var operator = service.authenticate(issue(key,"reviewer",permissions),correlation);
            UUID fourth = null;
            for (String domain : List.of("one","two","three","four","four")) {
                boolean successor = snapshots.size() == 4;
                String body = successor ? """
                        ex:contract2 a k:ResourceVersion ; k:isVersionOf ex:contract ; k:versionIdentifier "2" ;
                            k:supersedesVersion ex:contract1 ; c:hasOperationKind c:READ ; c:hasParameter ex:slot2 .
                        ex:slot2 a c:ContractParameter ; <http://www.w3.org/2000/01/rdf-schema#label> "updated output" ; c:direction c:OUTPUT ; c:minimumCardinality 0 .
                        ex:offer2 a k:ResourceVersion ; k:isVersionOf ex:offer ; k:versionIdentifier "2" ;
                            k:supersedesVersion ex:offer1 ; c:providerDeclaration ex:role ; c:realizesCapability ex:cap ;
                            c:commitsToContractRevision ex:contract2 .
                        """ : """
                        ex:app a a:Application . ex:role a a:ProviderRole .
                        ex:app1 a k:ResourceVersion ; k:isVersionOf ex:app ; k:versionIdentifier "1" ; a:hasProviderRole ex:role .
                        ex:cap a c:Capability . ex:contract a c:CapabilityContract . ex:offer a c:CapabilityOffering .
                        ex:contract1 a k:ResourceVersion ; k:isVersionOf ex:contract ; k:versionIdentifier "1" ;
                            c:hasOperationKind c:READ ; c:hasParameter ex:slot .
                        ex:slot a c:ContractParameter ; <http://www.w3.org/2000/01/rdf-schema#label> "output" ; c:direction c:OUTPUT ; c:minimumCardinality 0 .
                        ex:offer1 a k:ResourceVersion ; k:isVersionOf ex:offer ; k:versionIdentifier "1" ;
                            c:providerDeclaration ex:role ; c:realizesCapability ex:cap ; c:commitsToContractRevision ex:contract1 .
                        """;
                var provider = service.authenticate(issue(key,domain,"registration:submit"),correlation);
                var id = service.submit(provider,"1",composition,successor ? "next" : "first",description(domain,body),correlation)
                        .receipt().registrationId();
                var valid = (RegistryJournal.Decision)registry.execute(operator,Operation.VALIDATE,id,null,correlation);
                registry.execute(operator,Operation.APPROVE,id,valid.plan(),correlation);
                var outcome = (RegistryJournal.Decision)registry.execute(operator,Operation.PUBLISH,id,valid.plan(),correlation);
                snapshots.add(outcome.snapshot());
                if (snapshots.size() == 4) fourth = id;
                if (successor) {
                    UUID original = fourth;
                    assertThrows(IllegalArgumentException.class, () -> registry.withdraw(operator,original,
                            "urn:fixture:four:offer1","dependency test",correlation));
                    assertThrows(SecurityException.class, () -> registry.withdraw(provider,id,
                            "urn:fixture:four:offer2","unauthorized",correlation));
                    registry.withdraw(operator,id,"urn:fixture:four:offer2","retired",correlation);
                    var removed = (RegistryJournal.Decision)registry.withdraw(operator,original,"urn:fixture:four:offer1","retired",correlation);
                    snapshots.add(removed.snapshot());
                    String pinned = """
                            ex:offer3 a k:ResourceVersion ; k:isVersionOf ex:offer ; k:versionIdentifier "3" ;
                                k:supersedesVersion ex:offer1 ; c:providerDeclaration ex:role ; c:realizesCapability ex:cap ;
                                c:commitsToContractRevision ex:contract1 .
                            """;
                    assertThrows(IllegalArgumentException.class, () -> service.submit(provider,"1",composition,"broken",
                            description(domain,pinned.replace("supersedesVersion ex:offer1","supersedesVersion ex:missing")),correlation));
                    var later = service.submit(provider,"1",composition,"historical",description(domain,pinned),correlation).receipt().registrationId();
                    var plan = (RegistryJournal.Decision)registry.execute(operator,Operation.VALIDATE,later,null,correlation);
                    registry.execute(operator,Operation.APPROVE,later,plan.plan(),correlation);
                    registry.execute(operator,Operation.PUBLISH,later,plan.plan(),correlation);
                }
            }
        }
        var query = Files.readString(Path.of("../../libraries/karabakom-engine/src/test/resources/integration/provider-slots.rq"));
        try (var store = Tdb2KnowledgeStore.open(installation)) {
            assertEquals(1,store.current().references().size());
            for (var entry : Map.of(snapshots.get(2),3,snapshots.get(3),4,snapshots.get(4),4,snapshots.get(5),3,store.current().id(),4).entrySet()) {
                try (var view = store.view(entry.getKey(),false);
                     var result = view.sparql().execute(query,org.karabakom.engine.query.QueryScope.semanticUnion(),
                             org.karabakom.engine.query.QueryOptions.defaults())) {
                    var rows = ((org.karabakom.engine.query.SelectQueryResult)result).rows();
                    assertEquals(entry.getValue().longValue(),rows.stream().map(row -> row.get("asset")).distinct().count());
                    var contracts = rows.stream().filter(row -> row.get("asset").getURI().equals("urn:fixture:four:app"))
                            .map(row -> row.get("contract").getURI()).collect(java.util.stream.Collectors.toSet());
                    var firstContract = "urn:fixture:four:contract1";
                    if (entry.getKey().equals(snapshots.get(4)))
                        assertEquals(Set.of(firstContract,"urn:fixture:four:contract2"),contracts);
                    else if (entry.getValue() == 4) assertEquals(Set.of(firstContract),contracts);
                    else assertTrue(contracts.isEmpty());
                }
            }
        }
    }

    @Test void restartRechecksProviderAndPolicyBeforePublication() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml,YAML);
        var installation = new Installation(directory);
        installation.apply();
        EnterpriseKnowledgeStore.Snapshot original;
        try (var store = Tdb2KnowledgeStore.create(installation)) { original = store.current(); }
        UUID id;
        String plan;
        UUID corr = UUID.randomUUID();
        String grants = "registry:read registry:approve registry:publish registry:validate";
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"native","registration:submit"),corr);
            var caller = service.authenticate(issue(key,"reviewer",grants),corr);
            var registry = service.attach(SemanticRegistry::new);
            id = service.submit(provider,"1",original.metadata().composition(),"key",BODY.getBytes(StandardCharsets.UTF_8),corr)
                    .receipt().registrationId();
            plan = ((RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,id,null,corr)).plan();
            registry.execute(caller,Operation.APPROVE,id,plan,corr);
        }
        for (String config : List.of(YAML.replace("principal: native, enabled: true","principal: native, enabled: false"),
                YAML.replace("principal: native,", "principal: remapped,"),
                YAML.replace("'urn:fixture:native:asset:v1': native,", ""),
                YAML.replace("'registry:reject'", "'registry:withdraw'"))) {
            Files.writeString(yaml,config);
            try (var service = RegistrationService.open(directory)) {
                var caller = service.authenticate(issue(key,"reviewer",grants),corr);
                var registry = service.attach(SemanticRegistry::new);
                assertThrows(RuntimeException.class, () -> registry.execute(caller,Operation.PUBLISH,id,plan,corr));
            }
            try (var store = Tdb2KnowledgeStore.open(installation)) {
                assertEquals(original.id(),store.current().id());
                assertEquals("APPROVED",((RegistryJournal)store).latest(id).orElseThrow().state());
            }
        }
    }

    @Test void tlsManagementUsesSeparateGrantsAndProtectsExistence() throws Exception {
        var password=directory.resolve("password");
        Files.writeString(password,UUID.randomUUID().toString());
        var serverKeys=directory.resolve("server.p12");
        var keytool=Path.of(System.getProperty("java.home"),"bin","keytool").toString();
        int generated=new ProcessBuilder(keytool,"-genkeypair","-alias","server","-keyalg","RSA","-keysize","2048",
                "-storetype","PKCS12","-keystore",serverKeys.toString(),"-storepass:file",password.toString(),
                "-dname","CN=localhost","-ext","SAN=dns:localhost","-validity","2").inheritIO().start().waitFor();
        assertEquals(0,generated);
        var keys=java.security.KeyStore.getInstance(serverKeys.toFile(),Files.readString(password).toCharArray());
        var anchors=java.security.KeyStore.getInstance("PKCS12");
        anchors.load(null,null);
        anchors.setCertificateEntry("test-server",keys.getCertificate("server"));
        var trust=javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
        trust.init(anchors);
        var tls=javax.net.ssl.SSLContext.getInstance("TLS");
        tls.init(null,trust.getTrustManagers(),null);
        var client = HttpClient.newBuilder().sslContext(tls).build();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"),YAML.replace("      operators:", "      operators:\n        restricted: {permissions: ['registry:read'], resources: ['" + ASSET + "']}"));
        var installation = new Installation(directory);
        installation.apply();
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) { composition = store.current().metadata().composition(); }
        UUID id;
        try (var admission = RegistrationService.open(directory)) {
            var correlation = UUID.randomUUID();
            var provider = admission.authenticate(issue(key,"native","registration:submit"),correlation);
            id = admission.submit(provider,"1",composition,"test",BODY.getBytes(StandardCharsets.UTF_8),correlation).receipt().registrationId();
        }
        int port;
        try (var socket = new java.net.ServerSocket(0,1,java.net.InetAddress.getLoopbackAddress())) { port = socket.getLocalPort(); }
        var launch = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                "-cp",System.getProperty("java.class.path"),SemanticRegistry.class.getName(),directory.toString(),""+port,"https");
        launch.environment().put("KARABAKOM_TLS_BIND","127.0.0.1");
        launch.environment().put("KARABAKOM_TLS_KEYSTORE",serverKeys.toString());
        launch.environment().put("KARABAKOM_TLS_PASSWORD_FILE",password.toString());
        var process = launch.inheritIO().start();
        try {
            var uri = URI.create("https://localhost:"+port+"/api/v1/registry/registrations");
            HttpResponse<String> denied = null;
            for (int attempt=0; attempt<300 && process.isAlive(); attempt++) {
                try {
                    denied = client.send(HttpRequest.newBuilder(uri).header("Authorization","Bearer invalid").build(),HttpResponse.BodyHandlers.ofString());
                    break;
                } catch (java.io.IOException starting) { Thread.sleep(100); }
            }
            assertNotNull(denied);
            assertEquals(401,denied.statusCode());
            var restricted = issue(key,"restricted","registry:read");
            var list = client.send(HttpRequest.newBuilder(uri).header("Authorization","Bearer "+restricted).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,list.statusCode());
            assertEquals("[]",list.body());
            var detail = URI.create(uri+"/"+id);
            var missing = client.send(HttpRequest.newBuilder(detail).header("Authorization","Bearer "+restricted).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(404,missing.statusCode());
            assertFalse(missing.body().contains(ASSET));
            var reader = issue(key,"reviewer","registry:read");
            var visible = client.send(HttpRequest.newBuilder(detail).header("Authorization","Bearer "+reader).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,visible.statusCode());
            assertTrue(visible.body().contains(ASSET));
            var forbidden = client.send(HttpRequest.newBuilder(URI.create(detail+"/publish")).header("Authorization","Bearer "+reader)
                    .POST(HttpRequest.BodyPublishers.noBody()).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(403,forbidden.statusCode());
            var manipulation = client.send(HttpRequest.newBuilder(URI.create(detail+"/state")).header("Authorization","Bearer "+reader)
                    .POST(HttpRequest.BodyPublishers.ofString("PUBLISHED")).build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(404,manipulation.statusCode());
        } finally {
            process.destroy();
            if (!process.waitFor(15,java.util.concurrent.TimeUnit.SECONDS)) { process.destroyForcibly(); process.waitFor(); }
        }
    }

    @Test void equivalentDefinitionsInLegacyPacketProduceNoOp() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"),YAML);
        var installation = new Installation(directory);
        installation.apply();
        EnterpriseKnowledgeStore.Snapshot published;
        var bytes = BODY.getBytes(StandardCharsets.UTF_8);
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var packet = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            try {
                new SubmissionPolicy().parse(bytes,packet);
                String legacy = "urn:karabakom:enterprise:assertions:legacy";
                published = store.commit(store.current().id(),Map.of(legacy,packet),Set.of(legacy),Set.of()).snapshot();
            } finally { packet.close(); }
        }
        try (var service = RegistrationService.open(directory)) {
            var corr = UUID.randomUUID();
            var provider = service.authenticate(issue(key,"native","registration:submit"),corr);
            var caller = service.authenticate(issue(key,"reviewer","registry:validate registry:approve registry:publish"),corr);
            var registry = service.attach(SemanticRegistry::new);
            var id = service.submit(provider,"1",published.metadata().composition(),"legacy",bytes,corr).receipt().registrationId();
            var valid = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,id,null,corr);
            registry.execute(caller,Operation.APPROVE,id,valid.plan(),corr);
            var noop = (RegistryJournal.Decision)registry.execute(caller,Operation.PUBLISH,id,valid.plan(),corr);
            assertEquals(published.id(),noop.snapshot());
        }
    }

    @Test void corruptRetainedBytesCannotEnterAPlan() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"),YAML);
        var installation = new Installation(directory);
        installation.apply();
        UUID id;
        var corr = UUID.randomUUID();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var head = store.current();
            var model = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            try {
                byte[] original = BODY.getBytes(StandardCharsets.UTF_8);
                new SubmissionPolicy().parse(original,model);
                var packet = new RegistrationInbox.Packet("https://issuer.example","native","native","native","1",
                        head.metadata().composition(),"key","fixture","0".repeat(64),Base64.getEncoder().encodeToString(original),
                        corr,head.id());
                id = ((RegistrationInbox)store).admit(packet,model,() -> {}).pending().id();
            } finally { model.close(); }
        }
        try (var service = RegistrationService.open(directory)) {
            var registry = service.attach(SemanticRegistry::new);
            var caller = service.authenticate(issue(key,"reviewer","registry:validate"),corr);
            var failure = assertThrows(IllegalArgumentException.class, () -> registry.execute(caller,Operation.VALIDATE,id,null,corr));
            assertEquals("PAYLOAD_INTEGRITY",failure.getMessage());
        }
        try (var store = Tdb2KnowledgeStore.open(installation)) {
            var inspected = ((RegistryJournal)store).inspect(id);
            assertTrue(inspected.latest().isEmpty());
            assertEquals("PAYLOAD_INTEGRITY",inspected.recent().getFirst().evidence());
            assertTrue(store.current().active().isEmpty());
        }
    }

    @Test void incompatibleConcurrentPublicationsPreserveOneDefinition() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"),YAML);
        var installation = new Installation(directory);
        installation.apply();
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) { composition = store.current().metadata().composition(); }
        var correlation = UUID.randomUUID();
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"native","registration:submit"),correlation);
            var caller = service.authenticate(issue(key,"reviewer","registry:approve registry:publish registry:validate"),correlation);
            var registry = service.attach(SemanticRegistry::new);
            var plans = new ArrayList<RegistryJournal.Decision>();
            for (String label : List.of("first","second")) {
                var bytes = (BODY + quad(ASSET,"<http://www.w3.org/2000/01/rdf-schema#label>","\"" + label + "\"")).getBytes(StandardCharsets.UTF_8);
                var id = service.submit(provider,"1",composition,label,bytes,correlation).receipt().registrationId();
                var plan = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,id,null,correlation);
                registry.execute(caller,Operation.APPROVE,id,plan.plan(),correlation);
                plans.add(plan);
            }
            try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
                var futures = plans.stream().map(plan -> pool.submit(() -> {
                    try {
                        registry.execute(caller,Operation.PUBLISH,plan.registration(),plan.plan(),correlation);
                        return true;
                    } catch (IllegalArgumentException conflict) {
                        assertEquals("IMMUTABLE_REVISION_CONFLICT",conflict.getMessage());
                        return false;
                    }
                })).toList();
                assertNotEquals(futures.getFirst().get(),futures.getLast().get());
            }
        }
        try (var store = Tdb2KnowledgeStore.open(installation)) { assertEquals(2,store.snapshots().size()); }
    }

    private void run(boolean automatic, boolean configured) throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var yaml = directory.resolve("karabakom.yaml");
        String config = YAML.replace("resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1']",
                "resources: ['urn:fixture:native:asset','urn:fixture:native:asset:v1','urn:fixture:native:asset:v2']").replace("    assignments:", "    max-pending: " + (automatic ? 7 : 3) + "\n    assignments:");
        Files.writeString(yaml,config);
        var installation = new Installation(directory);
        installation.apply();
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) { composition = store.current().metadata().composition(); }
        if (configured) Files.writeString(yaml,config.replace("      operators:", "      automatic-application-v1: {enabled: " + automatic + ", provider: native, composition: '" +
                composition + "', resources: ['" + ASSET + "','" + REV + "']}\n      operators:"));
        var corr = UUID.randomUUID();
        UUID first;
        UUID second;
        String reviewed;
        var scope = "registry:read registry:approve registry:validate registry:publish registry:reject";
        try (var service = RegistrationService.open(directory)) {
            var provider = service.authenticate(issue(key,"native","registration:submit registration:read "+scope),corr);
            var caller = service.authenticate(issue(key,"reviewer",scope),corr);
            var registry = service.attach(SemanticRegistry::new);
            first = service.submit(provider,"1",composition,"first",BODY.getBytes(StandardCharsets.UTF_8),corr).receipt().registrationId();
            second = service.submit(provider,"1",composition,"second",BODY.getBytes(StandardCharsets.UTF_8),corr).receipt().registrationId();
            assertThrows(SecurityException.class, () -> registry.execute(provider,Operation.APPROVE,first,"x",corr));
            assertThrows(SecurityException.class, () -> registry.execute(provider,Operation.READ,null,null,corr));
            assertEquals(Set.of(first,second),new HashSet<>((List<?>)registry.execute(caller,Operation.READ,null,null,corr)));
            var rejected = service.submit(provider,"1",composition,"rejected",BODY.getBytes(StandardCharsets.UTF_8),corr).receipt().registrationId();
            registry.execute(caller,Operation.REJECT,rejected,null,corr);
            assertThrows(IllegalStateException.class, () -> registry.execute(caller,Operation.VALIDATE,rejected,null,corr));
            var check = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,first,null,corr);
            var next = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,second,null,corr);
            reviewed = check.plan();
            if (automatic) {
                assertEquals("system:automatic-application-v1",check.actor());
                var outsideScope = service.submit(provider,"1",composition,"outside-scope",
                        BODY.replace(REV,ASSET+":v2").getBytes(StandardCharsets.UTF_8),corr).receipt().registrationId();
                assertEquals("VALIDATED",((RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,
                        outsideScope,null,corr)).state());
                var declaration = (BODY + quad(ASSET,TYPE,"<"+ROOT+"governance/GovernancePolicy>")).getBytes(StandardCharsets.UTF_8);
                var privileged = service.submit(provider,"1",composition,"policy",declaration,corr).receipt().registrationId();
                assertThrows(SecurityException.class, () -> registry.execute(caller,Operation.VALIDATE,privileged,null,corr));
                var review = (BODY + quad(ASSET,TYPE,"<"+ROOT+"mapping/ReviewOutcome>")).getBytes(StandardCharsets.UTF_8);
                var prohibited = assertThrows(IllegalArgumentException.class,
                        () -> service.submit(provider,"1",composition,"mapping",review,corr));
                assertEquals("PROHIBITED_ASSERTION",prohibited.getMessage());
                // Rejected intake consumes no receipt. Fill the remaining inbox slot
                // with a valid packet so the capacity assertion below still exercises the boundary.
                assertTrue(service.submit(provider,"1",composition,"after-denial",BODY.getBytes(StandardCharsets.UTF_8),corr).created());
                var extra = (BODY + quad(ASSET,"<http://www.w3.org/2000/01/rdf-schema#label>","\"other\"")).getBytes(StandardCharsets.UTF_8);
                var outside = service.submit(provider,"1",composition,"unclassified",extra,corr).receipt().registrationId();
                var decision = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,outside,null,corr);
                assertEquals("VALIDATED",decision.state());
                assertThrows(IllegalStateException.class, () -> registry.execute(caller,Operation.PUBLISH,outside,decision.plan(),corr));
            }
            else {
                assertThrows(IllegalStateException.class, () -> registry.execute(caller,Operation.PUBLISH,first,reviewed,corr));
                assertThrows(IllegalStateException.class, () -> registry.execute(caller,Operation.APPROVE,second,reviewed,corr));
                registry.execute(caller,Operation.APPROVE,first,reviewed,corr);
                registry.execute(caller,Operation.APPROVE,second,next.plan(),corr);
            }
            Object published;
            try (var executor = java.util.concurrent.Executors.newFixedThreadPool(2)) {
                var one = executor.submit(() -> registry.execute(caller,Operation.PUBLISH,first,reviewed,corr));
                var two = executor.submit(() -> registry.execute(caller,Operation.PUBLISH,first,reviewed,corr));
                published = one.get();
                assertEquals(published,two.get());
            }
            assertEquals(published,registry.execute(caller,Operation.PUBLISH,first,reviewed,corr));
            assertThrows(IllegalStateException.class, () -> registry.execute(caller,Operation.PUBLISH,second,next.plan(),corr));
            var full = assertThrows(IllegalStateException.class, () -> service.submit(provider,"1",composition,
                    "capacity",BODY.getBytes(StandardCharsets.UTF_8),corr));
            assertEquals("INBOX_CAPACITY",full.getMessage());
            assertEquals("PUBLISHED",service.status(provider,first,corr).orElseThrow().status());
            assertEquals("ADMITTED",service.submit(provider,"1",composition,"first",BODY.getBytes(StandardCharsets.UTF_8),corr).receipt().status());
        }
        try (var service = RegistrationService.open(directory)) {
            var caller = service.authenticate(issue(key,"reviewer",scope),corr);
            var registry = service.attach(SemanticRegistry::new);
            var last = (RegistryJournal.Decision)registry.execute(caller,Operation.PUBLISH,first,reviewed,corr);
            var valid = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,second,null,corr);
            registry.execute(caller,Operation.APPROVE,second,valid.plan(),corr);
            var noop = (RegistryJournal.Decision)registry.execute(caller,Operation.PUBLISH,second,valid.plan(),corr);
            assertEquals(last.snapshot(),noop.snapshot());
        }
    }
}
