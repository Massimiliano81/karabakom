// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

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
import org.karabakom.persistence.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Preserves catalog authorization, immutable edition and TDB2 lifecycle regressions with
 * the trusted English-3 provider available on this module's test classpath. */
class CatalogRegistryTest {
    @TempDir Path directory;
    private static final String ROOT = "https://karabakom.org/karabakom/ontology/";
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


    private static EnterpriseKnowledgeStore.Commit author(EnterpriseSemanticCatalog catalog,
            ResourceServer.Principal actor, UUID expected, EnterpriseSemanticCatalog.Definition definition,
            UUID correlation) {
        String target = definition.target();
        String revision = target == null ? null : catalog.findInstalled(actor, expected, target, correlation)
                .or(() -> catalog.find(actor, expected, target, correlation))
                .map(EnterpriseSemanticCatalog.Entry::graph).orElse(null);
        return catalog.resolve(actor, expected, definition,
                new EnterpriseSemanticCatalog.Adjudication(
                        EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                        target, revision, Set.of(),
                        "The authenticated steward reviewed this exact definition and affirms its distinct meaning.",
                        new EnterpriseSemanticCatalog.NoveltyEvidence(expected, definition,
                                "Define " + definition.label() + " for enterprise work.",
                                "Support the outcome described as " + definition.description(),
                                "Enterprise catalog scope for the governed namespace.",
                                "The stated business meaning differs from existing reviewed meanings.",
                                Set.of(), Set.of(), Set.of())), null, correlation).commit();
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
                + otherGrant + "','" + standardRead + "']}\n");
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
        String concept = namespace + "Qzxvatory";
        String capability = namespace + "CoordinateUnits";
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
            var definition = new EnterpriseSemanticCatalog.Definition(namespace,"Qzxvatory",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Qzxvatory",
                    "A distinct qzxvatory declaration.",EnterpriseSemanticCatalog.Relation.SUBCLASS,
                    ROOT + "asset/Application");
            assertThrows(SecurityException.class, () -> author(catalog,other,base.id(),definition,correlation));
            var first = author(catalog,steward,base.id(),definition,correlation).snapshot();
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
            assertThrows(IllegalStateException.class, () -> author(catalog,steward,base.id(),
                    new EnterpriseSemanticCatalog.Definition(namespace,"OldHead",
                            EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Old Head","Should not commit.",null,null),
                    correlation));
            active = author(catalog,steward,first.id(),new EnterpriseSemanticCatalog.Definition(namespace,
                    "CoordinateUnits",EnterpriseSemanticCatalog.Kind.CAPABILITY,"Coordinate units",
                    "Retrieve a principal balance without a provider.",null,null),correlation).snapshot().id();
            assertEquals(EnterpriseSemanticCatalog.Kind.CAPABILITY,
                    catalog.find(steward,active,capability,correlation).orElseThrow().kind());
            var capabilityHead = active;
            assertThrows(IllegalArgumentException.class, () -> author(catalog,steward,capabilityHead,definition,correlation));
            var skos = author(catalog,steward,active,new EnterpriseSemanticCatalog.Definition(namespace,
                    "LocalTaxonomyCluster",EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,"Local taxonomy cluster",
                    "A local customer category.",null,null),correlation).snapshot();
            assertThrows(IllegalArgumentException.class, () -> author(catalog,steward,skos.id(),
                    new EnterpriseSemanticCatalog.Definition(namespace,"WrongSubclass",
                            EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Wrong Subclass",
                            "A class with an invalid SKOS parent.",EnterpriseSemanticCatalog.Relation.SUBCLASS,
                            namespace + "LocalTaxonomyCluster"),correlation));
            active = author(catalog,steward,skos.id(),new EnterpriseSemanticCatalog.Definition(namespace,
                    "NarrowTaxonomyCluster",EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,"Narrow taxonomy cluster",
                    "A narrower local customer category.",EnterpriseSemanticCatalog.Relation.SKOS_BROADER,
                    namespace + "LocalTaxonomyCluster"),correlation).snapshot().id();
            assertEquals(EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,
                    catalog.find(steward,active,namespace + "NarrowTaxonomyCluster",correlation).orElseThrow().kind());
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
                    () -> author(catalog,steward,retired.id(),new EnterpriseSemanticCatalog.Definition(
                            namespace,"Qzxvatory",EnterpriseSemanticCatalog.Kind.OWL_CLASS,
                            "Different label","A prohibited historical identity reuse.",null,null),correlation));
            assertEquals(EnterpriseSemanticCatalog.Kind.OWL_CLASS,
                    catalog.findInstalled(steward,retired.id(),ROOT + "asset/Application",correlation)
                            .orElseThrow().kind());
            assertEquals(installedBefore,
                    catalog.findInstalled(steward,retired.id(),ROOT + "asset/Application",correlation)
                            .orElseThrow().description());
            var otherIri = otherNamespace + "PolicyCategory";
            var separated = author(catalog,other,retired.id(),new EnterpriseSemanticCatalog.Definition(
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
                        + grant + "','urn:karabakom:catalog:standard-read']}\n"));
        var installation = new Installation(directory);
        installation.apply();
        var security = ResourceServer.open(directory.resolve("karabakom.yaml"));
        var correlation = UUID.randomUUID();
        var steward = security.authenticate(issue(key,"steward","registry:read registry:declaration"),correlation);
        var localSteward = security.authenticate(issue(key,"local-steward",
                "registry:read registry:declaration"),correlation);
        var other = security.authenticate(issue(key,"reviewer","registry:read registry:declaration"),correlation);
        String iri = namespace + "QzxvatoryTwo";
        var original = new EnterpriseSemanticCatalog.Definition(namespace,"QzxvatoryTwo",
                EnterpriseSemanticCatalog.Kind.OWL_CLASS,"QzxvatoryTwo","A distinct qzxvatory declaration.",
                EnterpriseSemanticCatalog.Relation.SUBCLASS,ROOT + "asset/Application");
        UUID firstId;
        String firstGraph;
        UUID finalId;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var catalog = new EnterpriseSemanticCatalog(store,security);
            var first = author(catalog,steward,store.current().id(),original,correlation).snapshot();
            firstId = first.id();
            firstGraph = catalog.find(steward,firstId,iri,correlation).orElseThrow().graph();
            var synonym = new EnterpriseSemanticCatalog.Definition(namespace,"QzxvatoryTwo",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"QzxvatoryTwo","A distinct qzxvatory declaration.",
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
            var enriched = new EnterpriseSemanticCatalog.Definition(namespace,"QzxvatoryTwo",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"QzxvatoryTwo","A clarified qzxvatory declaration.",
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
            var concurrentA = new EnterpriseSemanticCatalog.Definition(namespace,"QzxvatoryTwo",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"QzxvatoryTwo","Concurrent clarification A.",
                    EnterpriseSemanticCatalog.Relation.SUBCLASS,ROOT + "asset/Application",
                    Set.of("Internal application"),Set.of("Business application"),
                    enriched.relationships());
            var concurrentB = new EnterpriseSemanticCatalog.Definition(namespace,"QzxvatoryTwo",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"QzxvatoryTwo","Concurrent clarification B.",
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
            var parent = author(catalog,localSteward,concurrentHead,new EnterpriseSemanticCatalog.Definition(
                    namespace,"TaxonomyRoot",EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,"TaxonomyRoot",
                    "Parent category.",null,null),correlation).snapshot();
            var category = new EnterpriseSemanticCatalog.Definition(namespace,"TaxonomyChild",
                    EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,"TaxonomyChild","A subcategory.",
                    EnterpriseSemanticCatalog.Relation.SKOS_BROADER,namespace + "TaxonomyRoot");
            var child = author(catalog,localSteward,parent.id(),category,correlation).snapshot();
            String childGraph = catalog.find(steward,child.id(),namespace + "TaxonomyChild",correlation)
                    .orElseThrow().graph();
            var skosRevision = new EnterpriseSemanticCatalog.Definition(namespace,"TaxonomyChild",
                    EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,"TaxonomyChild","A clarified subcategory.",
                    EnterpriseSemanticCatalog.Relation.SKOS_BROADER,namespace + "TaxonomyRoot",
                    Set.of("Related category"),Set.of(),Set.of());
            var skosHead = catalog.revise(localSteward,child.id(),childGraph,skosRevision,correlation).snapshot();
            assertEquals(namespace + "TaxonomyChild",catalog.find(steward,skosHead.id(),
                    namespace + "TaxonomyChild",correlation).orElseThrow().iri());
            var capability = new EnterpriseSemanticCatalog.Definition(namespace,"InternalOrchestration",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"InternalOrchestration","Abstract service.",null,null);
            var capHead = author(catalog,steward,skosHead.id(),capability,correlation).snapshot();
            String capGraph = catalog.find(steward,capHead.id(),namespace + "InternalOrchestration",correlation)
                    .orElseThrow().graph();
            var capRevision = new EnterpriseSemanticCatalog.Definition(namespace,"InternalOrchestration",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"InternalOrchestration","Clarified abstract service.",null,null,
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
                var blocked = new EnterpriseSemanticCatalog.Definition(namespace,"QzxvatoryTwo",
                        EnterpriseSemanticCatalog.Kind.OWL_CLASS,"QzxvatoryTwo","Later correction.",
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
                    var later = new EnterpriseSemanticCatalog.Definition(namespace,"QzxvatoryTwo",
                            EnterpriseSemanticCatalog.Kind.OWL_CLASS,"QzxvatoryTwo","Later compatible clarification.",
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

    @Test void propertySignaturesUseTypedAuthorizedReferencesAndImmutableRevisions() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"), new JWKSet(key.toPublicJWK()).toString());
        String namespace = "https://example.org/enterprise/";
        String otherNamespace = "https://example.org/insurance/";
        String grant = EnterpriseSemanticCatalog.namespaceGrant(namespace);
        String otherGrant = EnterpriseSemanticCatalog.namespaceGrant(otherNamespace);
        String standard = "urn:karabakom:catalog:standard-read";
        Files.writeString(directory.resolve("karabakom.yaml"), YAML.replace("      operators:\n",
                "      operators:\n"
                + "        steward: {permissions: ['registry:read','registry:declaration'], resources: ['"
                + grant + "','" + standard + "']}\n"
                + "        insurance: {permissions: ['registry:read','registry:declaration'], resources: ['"
                + otherGrant + "','" + standard + "']}\n"
                + "        cross: {permissions: ['registry:read','registry:declaration'], resources: ['"
                + grant + "','" + otherGrant + "','" + standard + "']}\n"));
        var installation = new Installation(directory);
        installation.apply();
        var security = ResourceServer.open(directory.resolve("karabakom.yaml"));
        var request = UUID.randomUUID();
        var steward = security.authenticate(issue(key,"steward","registry:read registry:declaration"),request);
        var insurance = security.authenticate(issue(key,"insurance","registry:read registry:declaration"),request);
        var cross = security.authenticate(issue(key,"cross","registry:read registry:declaration"),request);
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var catalog = new EnterpriseSemanticCatalog(store,security);
            var bank = new EnterpriseSemanticCatalog.Definition(namespace,"LoanAccount",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Loan account",
                    "An enterprise account that records a customer's loan balance.",null,null);
            var factory = new EnterpriseSemanticCatalog.Definition(namespace,"FactoryMachine",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Factory machine",
                    "A manufacturing machine tracked by the enterprise catalog.",null,null);
            var claim = new EnterpriseSemanticCatalog.Definition(otherNamespace,"InsuranceClaim",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Insurance claim",
                    "A submitted claim requiring assessment by an insurer.",null,null);
            var head = author(catalog,steward,store.current().id(),bank,UUID.randomUUID()).snapshot().id();
            head = author(catalog,steward,head,factory,UUID.randomUUID()).snapshot().id();
            head = author(catalog,insurance,head,claim,UUID.randomUUID()).snapshot().id();
            var amount = new EnterpriseSemanticCatalog.Definition(namespace,"LoanBalanceAmount",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY,"Loan balance amount",
                    "A numeric balance amount for a loan account.",null,null,
                    Set.of(),Set.of(),Set.of(),bank.iri(),"http://www.w3.org/2001/XMLSchema#decimal");
            var amountCommit = author(catalog,steward,head,amount,UUID.randomUUID());
            head = amountCommit.snapshot().id();
            var originalGraph = catalog.find(steward,head,amount.iri(),request).orElseThrow().graph();
            var original = store.definition(originalGraph);
            try {
                assertTrue(original.contains(original.createResource(amount.iri()),
                        org.apache.jena.vocabulary.RDFS.domain,original.createResource(bank.iri())));
                assertTrue(original.contains(original.createResource(amount.iri()),
                        org.apache.jena.vocabulary.RDFS.range,
                        original.createResource("http://www.w3.org/2001/XMLSchema#decimal")));
            } finally { original.close(); }
            var optional = new EnterpriseSemanticCatalog.Definition(namespace,"MachineCode",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY,"Machine code",
                    "A locally assigned code for a manufacturing machine.",null,null);
            var optionalCommit = author(catalog,steward,head,optional,UUID.randomUUID());
            head = optionalCommit.snapshot().id();
            var model = store.definition(catalog.find(steward,head,optional.iri(),request).orElseThrow().graph());
            try {
                assertFalse(model.contains(model.createResource(optional.iri()),
                        org.apache.jena.vocabulary.RDFS.domain));
                assertFalse(model.contains(model.createResource(optional.iri()),
                        org.apache.jena.vocabulary.RDFS.range));
            } finally { model.close(); }
            var crossDomain = new EnterpriseSemanticCatalog.Definition(namespace,"MachineClaim",
                    EnterpriseSemanticCatalog.Kind.OBJECT_PROPERTY,"Machine claim",
                    "An insurance claim associated with a factory machine.",null,null,
                    Set.of(),Set.of(),Set.of(),factory.iri(),claim.iri());
            UUID beforeDenied = head;
            assertThrows(SecurityException.class, () -> author(catalog,steward,beforeDenied,crossDomain,UUID.randomUUID()));
            head = author(catalog,cross,head,crossDomain,UUID.randomUUID()).snapshot().id();
            var standardDomain = new EnterpriseSemanticCatalog.Definition(namespace,"ApplicationCode",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY,"Application code",
                    "A code identifying an installed enterprise application.",null,null,
                    Set.of(),Set.of(),Set.of(),ROOT + "asset/Application",
                    "http://www.w3.org/2001/XMLSchema#string");
            head = author(catalog,steward,head,standardDomain,UUID.randomUUID()).snapshot().id();
            var authorizedObject = new EnterpriseSemanticCatalog.Definition(namespace,"MachineLoanAccount",
                    EnterpriseSemanticCatalog.Kind.OBJECT_PROPERTY,"Machine loan account",
                    "A loan account associated with a factory machine.",null,null,
                    Set.of(),Set.of(),Set.of(),factory.iri(),bank.iri());
            head = author(catalog,steward,head,authorizedObject,UUID.randomUUID()).snapshot().id();
            var objectGraph = catalog.find(steward,head,authorizedObject.iri(),request).orElseThrow().graph();
            var objectModel = store.definition(objectGraph);
            try {
                assertTrue(objectModel.contains(objectModel.createResource(authorizedObject.iri()),
                        org.apache.jena.vocabulary.RDFS.range,objectModel.createResource(bank.iri())));
            } finally { objectModel.close(); }
            var invalidKind = new EnterpriseSemanticCatalog.Definition(namespace,"InvalidKind",
                    EnterpriseSemanticCatalog.Kind.OBJECT_PROPERTY,"Invalid kind",
                    "An incorrectly typed object relationship.",null,null,
                    Set.of(),Set.of(),Set.of(),factory.iri(),"http://www.w3.org/2001/XMLSchema#string");
            UUID afterObject = head;
            assertThrows(IllegalArgumentException.class, () -> author(catalog,steward,afterObject,invalidKind,UUID.randomUUID()));
            var invalidDatatype = new EnterpriseSemanticCatalog.Definition(namespace,"InvalidDatatype",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY,"Invalid datatype",
                    "A datatype property with an incompatible class range.",null,null,
                    Set.of(),Set.of(),Set.of(),bank.iri(),factory.iri());
            assertThrows(IllegalArgumentException.class, () -> author(catalog,steward,afterObject,
                    invalidDatatype,UUID.randomUUID()));
            var unknown = new EnterpriseSemanticCatalog.Definition(namespace,"UnknownTarget",
                    EnterpriseSemanticCatalog.Kind.OBJECT_PROPERTY,"Unknown target",
                    "A relationship to an unknown enterprise class.",null,null,
                    Set.of(),Set.of(),Set.of(),factory.iri(),namespace + "MissingClass");
            assertThrows(RuntimeException.class, () -> author(catalog,steward,afterObject,unknown,UUID.randomUUID()));
            var revised = new EnterpriseSemanticCatalog.Definition(namespace,"LoanBalanceAmount",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY,"Loan balance amount",
                    "A numeric balance amount for a loan account.",null,null,
                    Set.of("Outstanding loan amount"),Set.of(),Set.of(),bank.iri(),
                    "http://www.w3.org/2001/XMLSchema#decimal");
            var changedRange = new EnterpriseSemanticCatalog.Definition(namespace,"LoanBalanceAmount",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY,"Loan balance amount",
                    "A numeric balance amount for a loan account.",null,null,
                    Set.of(),Set.of(),Set.of(),bank.iri(),"http://www.w3.org/2001/XMLSchema#integer");
            UUID beforeRevision = head;
            assertThrows(IllegalArgumentException.class, () -> catalog.revise(steward,beforeRevision,
                    originalGraph,changedRange,UUID.randomUUID()));
            var next = catalog.revise(steward,head,originalGraph,revised,UUID.randomUUID()).snapshot().id();
            assertEquals(originalGraph,catalog.find(steward,head,amount.iri(),request).orElseThrow().graph());
            assertNotEquals(originalGraph,catalog.find(steward,next,amount.iri(),request).orElseThrow().graph());
        }
    }
}
