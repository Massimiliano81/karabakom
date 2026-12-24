// SPDX-License-Identifier: Apache-2.0
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import com.google.gson.JsonParser;
import com.nimbusds.jwt.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import org.karabakom.provider.SemanticDescriptionBuilder;
import org.karabakom.registry.*;
import org.karabakom.persistence.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import org.karabakom.runtime.RuntimeRegistry;
import org.karabakom.discovery.DiscoveryService;

/** Focused packaged Native admission, independent confirmation and Discovery fixture. */
public class PackagedNativeCheck {
    private static final String PREFIX = "urn:fixture:native:";
    private static final String NAMESPACE = "urn:fixture:work:";

    private static String human(RSAKey key) throws Exception {
        var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer("https://identity.example.org/machines")
                        .audience("karabakom").subject("independent-reviewer")
                        .claim("client_id","studio-review").claim("azp","studio-review")
                        .claim("gty","authorization_code")
                        .claim("scope","openid registry:read registry:approve")
                        .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static String config() {
        var names = List.of("asset","asset1","role","cap","offer","offer1","contract","contract1",
                "in","out","inputSelector","outputSelector","iface","iface1","op","endpoint",
                "spec","spec1","binding","binding1");
        String resources = names.stream().map(n -> "'"+PREFIX+n+"'")
                .collect(java.util.stream.Collectors.joining(","));
        String assignments = names.stream().map(n -> "      '"+PREFIX+n+"': native\n")
                .collect(java.util.stream.Collectors.joining());
        String grant = EnterpriseSemanticCatalog.namespaceGrant(NAMESPACE);
        String setup = "1".equals(System.getenv("R13B_SECTORS")) ? """
                  setup:
                    version: 1
                    ontologies:
                      fibo: {release: "2026Q3"}
                      insurance: {entry: iro-core, release: "0.1.0"}
                      iof: {entry: supplychain, release: "202502"}
                      saref: {entry: saref4inma, release: "2.1.1"}
                      ssn: {entry: ssn, release: "2017-10-19"}
                """ : "  setup: {version: 1}\n";
        return "karabakom:\n" + setup
                + "  persistence: {version: 1, type: tdb2, directory: db}\n"
                + "  discovery: {version: 1, enabled: true, deadline-millis: 2000}\n"
                + "  runtime: {version: 1, enabled: true, registrations-per-minute: 30, heartbeats-per-minute: 60}\n"
                + "  security:\n    version: 1\n"
                + "    authentication: {type: oauth2-jwt, issuer-uri: https://identity.example.org/machines, audience: karabakom, principal-claim: client_id, jwks-file: public-keys.json}\n"
                + "    authorization:\n      operators:\n"
                + "        steward: {permissions: ['registry:read','registry:declaration'], resources: ['"+grant+"','urn:karabakom:catalog:standard-read']}\n"
                + "        application-uniqueness: {permissions: ['registry:read'], resources: ['"+grant+"','urn:karabakom:catalog:standard-read']}\n"
                + "        application-assessor: {permissions: ['registry:read','registry:validate'], resources: ["+resources+",'"+grant+"','urn:karabakom:catalog:standard-read']}\n"
                + "        application-publisher: {permissions: ['registry:publish'], resources: ["+resources+"]}\n"
                + "        reviewer: {permissions: ['registry:read','registry:approve'], resources: ["+resources+",'"+grant+"','urn:karabakom:catalog:standard-read']}\n"
                + "      consumers:\n        search: {enabled: true, permissions: ['discovery:read','describe:read'], allow-unavailable: true, resources: ["+resources+",'"+NAMESPACE+"OrchestrateInternalWork']}\n"
                + "      providers:\n        native: {principal: native-client, enabled: true, permissions: ['registration:submit','registration:read','registration:context:read'], allowed-resource-namespaces: ['urn:fixture:native:']}\n"
                + "  registration:\n    version: 1\n    assignments:\n"+assignments;
    }

    private static SemanticDescriptionBuilder fixture() {
        var g = SemanticDescriptionBuilder.Graph.ASSERTIONS;
        var prefix = PREFIX;
        final String ROOT = "https://karabakom.org/karabakom/ontology/";
        return new SemanticDescriptionBuilder()
                .type(g,prefix+"asset","asset/Application")
                .type(g,prefix+"asset1","core/ResourceVersion")
                .link(g,prefix+"asset1","core/isVersionOf",prefix+"asset")
                .literal(g,prefix+"asset1","core/versionIdentifier","1","string")
                .type(g,prefix+"role","asset/ProviderRole")
                .link(g,prefix+"asset1","asset/hasProviderRole",prefix+"role")
                .type(g,prefix+"cap","capability/Capability")
                .label(g,prefix+"cap","Governed work coordination","en")
                .label(g,prefix+"cap","Coordinamento del lavoro governato","it")
                .type(g,prefix+"offer","capability/CapabilityOffering")
                .type(g,prefix+"offer1","core/ResourceVersion")
                .label(g,prefix+"offer1","Internal work offering","en")
                .link(g,prefix+"offer1","core/isVersionOf",prefix+"offer")
                .literal(g,prefix+"offer1","core/versionIdentifier","1","string")
                .link(g,prefix+"offer1","capability/providerDeclaration",prefix+"role")
                .link(g,prefix+"offer1","capability/realizesCapability",prefix+"cap")
                .link(g,prefix+"offer1","capability/commitsToContractRevision",prefix+"contract1")
                .type(g,prefix+"contract","capability/CapabilityContract")
                .type(g,prefix+"contract1","core/ResourceVersion")
                .label(g,prefix+"contract1","Internal work contract","en")
                .link(g,prefix+"contract1","core/isVersionOf",prefix+"contract")
                .literal(g,prefix+"contract1","core/versionIdentifier","1","string")
                .link(g,prefix+"contract1","capability/hasParameter",prefix+"in")
                .link(g,prefix+"contract1","capability/hasParameter",prefix+"out")
                .type(g,prefix+"in","capability/ContractParameter").label(g,prefix+"in","minimum cardinality","")
                .link(g,prefix+"in","capability/direction",ROOT+"capability/INPUT")
                .literal(g,prefix+"in","capability/minimumCardinality","1","integer")
                .literal(g,prefix+"in","capability/valueDatatype","http://www.w3.org/2001/XMLSchema#integer","anyURI")
                .type(g,prefix+"out","capability/ContractParameter").label(g,prefix+"out","work receipt","")
                .link(g,prefix+"out","capability/direction",ROOT+"capability/OUTPUT")
                .literal(g,prefix+"out","capability/minimumCardinality","1","integer")
                .type(g,prefix+"iface","interface/TechnicalInterface")
                .type(g,prefix+"iface1","core/ResourceVersion")
                .link(g,prefix+"iface1","core/isVersionOf",prefix+"iface")
                .literal(g,prefix+"iface1","core/versionIdentifier","1","string")
                .type(g,prefix+"op","interface/InterfaceOperation")
                .link(g,prefix+"iface1","interface/hasOperation",prefix+"op")
                .literal(g,prefix+"op","interface/operationIdentifier","OrchestrateInternalWork","string")
                .comment(g,prefix+"op","Coordinate a governed internal work sequence.")
                .link(g,prefix+"op","interface/protocol",ROOT+"interface/REST")
                .literal(g,prefix+"op","interface/protocolVersion","1","string")
                .link(g,prefix+"op","interface/usesEndpoint",prefix+"endpoint")
                .type(g,prefix+"endpoint","interface/Endpoint")
                .literal(g,prefix+"endpoint","interface/accessLocation","https://provider.example","anyURI")
                .literal(g,prefix+"endpoint","interface/transport","HTTPS","string")
                .type(g,prefix+"spec","interface/InterfaceSpecification")
                .type(g,prefix+"spec1","core/ResourceVersion")
                .link(g,prefix+"spec1","core/isVersionOf",prefix+"spec")
                .literal(g,prefix+"spec1","core/versionIdentifier","1","string")
                .link(g,prefix+"op","interface/specifiedBy",prefix+"spec1")
                .literal(g,prefix+"spec1","interface/artifactLocation","https://provider.example/schema","anyURI")
                .literal(g,prefix+"spec1","interface/artifactKind","Native","string")
                .literal(g,prefix+"spec1","interface/dialectVersion","json-schema-2020-12","string")
                .type(g,prefix+"binding","interface/ProtocolBinding")
                .type(g,prefix+"binding1","core/ResourceVersion")
                .link(g,prefix+"binding1","core/isVersionOf",prefix+"binding")
                .literal(g,prefix+"binding1","core/versionIdentifier","1","string")
                .link(g,prefix+"binding1","interface/exposesOfferingRevision",prefix+"offer1")
                .link(g,prefix+"binding1","interface/implementsContractRevision",prefix+"contract1")
                .link(g,prefix+"binding1","interface/usesOperation",prefix+"op")
                .link(g,prefix+"binding1","interface/interactionMode",ROOT+"interface/REQUEST_RESPONSE")
                .technicalSchema(prefix+"binding1",true,"json-schema-2020-12",
                        "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"minimumCardinality\":{\"type\":\"integer\",\"title\":\"minimum cardinality\",\"description\":\"Specifies the least number of occurrences of this slot in a conforming exchange.\"}},\"required\":[\"minimumCardinality\"]}")
                .technicalSchema(prefix+"binding1",false,"json-schema-2020-12",
                        "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"workReceipt\":{\"type\":\"object\",\"title\":\"work receipt\",\"description\":\"Recorded completion of governed internal work.\",\"additionalProperties\":false}},\"required\":[\"workReceipt\"]}")
                .technicalCorrespondence(prefix+"binding1",prefix+"inputSelector",prefix+"in","ARGUMENT","/minimumCardinality","JSON Pointer")
                .technicalCorrespondence(prefix+"binding1",prefix+"outputSelector",prefix+"out","RESULT","/workReceipt","JSON Pointer");
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("packet")) {
            String provider = args[1];
            String prefix = "urn:demo:"+provider+":";
            String packet = new String(fixture().prepare("0".repeat(64), "work").payload(),
                    java.nio.charset.StandardCharsets.UTF_8).replace(PREFIX,prefix)
                    .replace("https://provider.example", "PUBLISHED_ORIGIN");
            String graph="<urn:registration:assertions> .\n";
            String iface="https://karabakom.org/karabakom/ontology/interface/";
            packet += "<"+prefix+"op> <"+iface+"httpMethod> \"GET\" "+graph;
            packet += "<"+prefix+"op> <"+iface+"routeTemplate> \"PUBLISHED_ROUTE\" "+graph;
            packet += "<"+prefix+"op> <"+iface+"outputMediaType> \"application/json\" "+graph;
            Files.writeString(Path.of(args[2]),packet);
            packet.lines().filter(line -> line.startsWith("<"+prefix))
                    .map(line -> line.substring(1,line.indexOf('>'))).distinct()
                    .forEach(System.out::println);
            return;
        }
        var dir = Path.of(args[1]);
        var installation = new Installation(dir);
        var definition = new EnterpriseSemanticCatalog.Definition(NAMESPACE,"OrchestrateInternalWork",
                EnterpriseSemanticCatalog.Kind.CAPABILITY,"Orchestrate internal work",
                "Coordinate a governed internal work sequence.",null,null);
        var outputMeaning = new EnterpriseSemanticCatalog.Definition(NAMESPACE,"WorkReceipt",
                EnterpriseSemanticCatalog.Kind.OWL_CLASS,"work receipt",
                "Recorded completion of governed internal work.",null,null);
        if (args[0].equals("prepare") || args[0].equals("prepare-standalone")) {
            Files.createDirectories(dir);
            String yaml = config();
            if (args[0].equals("prepare-standalone")) {
                var reviewer = yaml.lines().filter(line -> line.startsWith("        reviewer: {"))
                        .findFirst().orElseThrow();
                yaml = yaml.replace("jwks-file: public-keys.json}",
                        "jwks-file: public-keys.json, desktop-public-client-id: studio-review, required-scopes: [openid]}")
                        .replace("      consumers:\n", "      human-operators:\n"
                        + reviewer.replace("reviewer:", "independent-reviewer:") + "\n      consumers:\n");
            }
            Files.writeString(dir.resolve("karabakom.yaml"),yaml);
            installation.apply();
            var key = new RSAKeyGenerator(2048).keyID("native-packaged").algorithm(JWSAlgorithm.RS256)
                    .keyUse(KeyUse.SIGNATURE).generate();
            Files.writeString(dir.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
            try (var store = Tdb2KnowledgeStore.create(installation)) {
                var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
                var steward = security.authenticate(RegistrationCheck.token(key,"steward","steward",
                        "registry:read registry:declaration"),UUID.randomUUID());
                var catalog = new EnterpriseSemanticCatalog(store,security);
                var base = store.current().id();
                catalog.resolve(steward,base,definition,new EnterpriseSemanticCatalog.Adjudication(
                        EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,null,null,Set.of(),
                        "Steward confirms a distinct internal work capability.",
                        new EnterpriseSemanticCatalog.NoveltyEvidence(base,definition,
                                "Coordinate governed internal work.","Produce the requested coordinated outcome.",
                                "Enterprise internal work context.","Distinct governed sequence of work.",
                                Set.of(),Set.of(),Set.of())),null,UUID.randomUUID());
                var next = store.current().id();
                catalog.resolve(steward,next,outputMeaning,new EnterpriseSemanticCatalog.Adjudication(
                        EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,null,null,Set.of(),
                        "Steward confirms a distinct work receipt meaning.",
                        new EnterpriseSemanticCatalog.NoveltyEvidence(next,outputMeaning,
                                "Represent a completed work receipt.","Return its structured outcome.",
                                "Governed work result context.","Distinct result record meaning.",
                                Set.of(),Set.of(),Set.of())),null,UUID.randomUUID());
                var payload = fixture().prepare(store.current().metadata().composition(),"packaged").payload();
                var parsed = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
                try { new org.karabakom.registration.SubmissionPolicy().parse(payload,parsed); }
                finally { parsed.close(); }
                Files.write(dir.resolve("native.nq"),payload);
            }
            System.out.println("NATIVE packaged catalog and fixture prepared");
            return;
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var inbox = (RegistrationInbox)store;
            var registration = inbox.retry("https://identity.example.org/machines","native","packaged")
                    .orElseThrow().id();
            var journal = (RegistryJournal)store;
            var qualification = journal.qualification(registration).orElseThrow();
            if (!"PENDING_CONFIRMATION".equals(qualification.state()))
                throw new AssertionError("Native qualification " + qualification.state() + " " + qualification.evidence());
            var evidence = JsonParser.parseString(qualification.evidence()).getAsJsonObject();
            var targets = evidence.getAsJsonObject("identity").getAsJsonArray("targets");
            if (targets.size()!=3 || targets.asList().stream().noneMatch(t -> {
                var target = t.getAsJsonObject();
                return definition.iri().equals(target.get("canonical").getAsString())
                        && target.getAsJsonArray("selector").asList().stream()
                                .map(com.google.gson.JsonElement::getAsString)
                                .toList().equals(List.of("operations",PREFIX+"binding1"));
            }) || targets.asList().stream().noneMatch(t -> {
                var target = t.getAsJsonObject();
                return "https://karabakom.org/karabakom/ontology/capability/minimumCardinality"
                        .equals(target.get("canonical").getAsString())
                        && target.getAsJsonArray("selector").asList().stream()
                                .map(com.google.gson.JsonElement::getAsString)
                                .toList().equals(List.of("operations",PREFIX+"binding1",
                                        "inputSchema","properties","minimumCardinality"));
            }) || targets.asList().stream().noneMatch(t -> {
                var target = t.getAsJsonObject();
                return outputMeaning.iri().equals(target.get("canonical").getAsString())
                        && target.getAsJsonArray("selector").asList().stream()
                                .map(com.google.gson.JsonElement::getAsString)
                                .toList().equals(List.of("operations",PREFIX+"binding1",
                                        "outputSchema","properties","workReceipt"));
            })) throw new AssertionError("Missing exact Native associations: " + evidence);
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var search = security.authenticate(RegistrationCheck.token(
                    JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey(),
                    "search","search","discovery:read describe:read"),UUID.randomUUID());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                var request = new DiscoveryService.Request(store.current().metadata().composition(),
                        definition.iri(),16,List.of(),List.of(),Set.of(),true,null);
                if (args[0].equals("pending")) {
                    if (!discovery.search(search,request,UUID.randomUUID()).conditional().isEmpty())
                        throw new AssertionError("Pending Native offering is discoverable");
                    System.out.println("NATIVE durable PENDING_CONFIRMATION " + registration + " " + qualification.id());
                    return;
                }
                var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                var result = (RegistryJournal.Decision)registry.confirmNative(reviewer,registration,
                        qualification.id(),evidence.get("digest").getAsString(),UUID.randomUUID());
                if (!"PUBLISHED".equals(result.state())) throw new AssertionError("Confirmation did not publish");
                if (discovery.search(search,request,UUID.randomUUID()).conditional().stream()
                        .noneMatch(c -> c.offering().equals(PREFIX+"offer1")
                                && c.capability().equals(definition.iri())))
                    throw new AssertionError("Published Native offering absent from Discovery");
                if (!PREFIX.concat("offer1").equals(discovery.describe(search,
                        DiscoveryService.Kind.OFFERING,PREFIX+"offer1",UUID.randomUUID()).iri()))
                    throw new AssertionError("Published Native offering absent from Describe");
                System.out.println("NATIVE PUBLISHED and DISCOVERED " + registration + " " + result.id());
            }
        }
    }
}
