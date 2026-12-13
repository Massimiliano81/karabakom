// SPDX-License-Identifier: Apache-2.0
import com.google.gson.Gson;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.RDFDataMgr;
import org.karabakom.discovery.*;
import org.karabakom.persistence.*;
import org.karabakom.runtime.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.*;

/** Trusted catalog rehearsal on a disposable native store. The writer publishes two
 * successive snapshot memberships using the accepted inspection fixtures. A separate
 * consumer identity searches using the same semantic request and startup policy at
 * both heads. Each independent provider principal registers its own live pins in the real registry.
 * Publication uses the trusted snapshot writer. With a setup YAML supplied as the
 * second argument, the fixture prepares a four-provider store, exact owner assignments
 * and reference-only schema membership for the independent packaged protocol client.
 * The prepared store has no live runtime leases. */
class DiscoveryCatalogCheck {
    private static final String NS = "urn:fixture:factory:";
    private static final UUID CORRELATION = UUID.randomUUID();

    public static void main(String[] args) throws Exception {
        Path directory = Files.createDirectory(Path.of(args[0]));
        Path fixtures = Path.of("libraries/karabakom-engine/src/test/resources/integration");
        var first = RDFDataMgr.loadModel(fixtures.resolve("machine-temperature.ttl").toUri().toString());
        var fourth = RDFDataMgr.loadModel(fixtures.resolve("fourth-provider.ttl").toUri().toString());
        try {
            var providers = List.of("backup","observer","historian","panel");
            // Accepted fixture IDs share one namespace. Give each provider its own namespace
            // for the administrative owner check, keeping the shared capability and contracts.
            for (var model : List.of(first,fourth)) for (var subject : model.listSubjects().toList()) {
                for (String provider : providers) if (subject.getURI().startsWith(NS+provider)) {
                    String suffix = subject.getURI().substring((NS+provider).length());
                    org.apache.jena.util.ResourceUtils.renameResource(subject,NS+provider+":"+(suffix.isEmpty() ? "asset" : suffix));
                    break;
                }
            }
            // The panel publishes a REST access contract for its dataset revision.
            // Its schema lives in a separate immutable graph with independent membership.
            String root="https://karabakom.org/karabakom/ontology/";
            String data=root+"data/";
            var panel=first.getResource(NS+"panel:asset");
            panel.removeAll(org.apache.jena.vocabulary.RDF.type);
            panel.addProperty(org.apache.jena.vocabulary.RDF.type,first.getResource(data+"Dataset"));
            first.getResource(NS+"panel:1").addProperty(first.getProperty(data+"describedBySchemaRevision"),first.getResource(NS+"sampleSchema1"));
            first.getResource(NS+"panel:Read").addLiteral(first.getProperty(root+"interface/httpMethod"),"GET")
                    .addLiteral(first.getProperty(root+"interface/routeTemplate"),"/samples");
            // The dataset also reports the kind of source system. This is a class
            // citation, distinct from the named-individual citation of the Data element.
            String capability=root+"capability/", core=root+"core/", iface=root+"interface/";
            var system=first.createResource(NS+"sourceSystem",first.getResource(capability+"ContractParameter"));
            system.addLiteral(org.apache.jena.vocabulary.RDFS.label,"source system type")
                    .addProperty(first.getProperty(capability+"direction"),first.getResource(capability+"OUTPUT"))
                    .addLiteral(first.getProperty(capability+"minimumCardinality"),first.createTypedLiteral("1",
                            "http://www.w3.org/2001/XMLSchema#integer"));
            var citation=first.createResource(NS+"systemRef",first.getResource(core+"SemanticReference"));
            citation.addProperty(first.getProperty(core+"referencedTermKind"),first.getResource(core+"CLASS"))
                    .addLiteral(first.getProperty(core+"referencedTermIRI"),first.createTypedLiteral(root+"asset/SoftwareSystem",
                            "http://www.w3.org/2001/XMLSchema#anyURI"))
                    .addLiteral(first.getProperty(core+"referencedOntologyIRI"),first.createTypedLiteral(root+"asset/",
                            "http://www.w3.org/2001/XMLSchema#anyURI"))
                    .addLiteral(first.getProperty(core+"referencedOntologyRelease"),"0.1.0-SNAPSHOT");
            system.addProperty(first.getProperty(core+"hasSemanticReference"),citation);
            first.getResource(NS+"sampleContract1").addProperty(first.getProperty(capability+"hasParameter"),system);
            var field=first.createResource(NS+"panel:SystemField",first.getResource(iface+"ParameterCorrespondence"));
            field.addProperty(first.getProperty(iface+"contractSlot"),system).addProperty(first.getProperty(iface+"location"),first.getResource(iface+"RESULT"))
                    .addLiteral(first.getProperty(iface+"selectorNotation"),"field name").addLiteral(first.getProperty(iface+"selector"),"source");
            first.getResource(NS+"panel:Binding1").addProperty(first.getProperty(iface+"hasCorrespondence"),field);
            first.getResource(NS+"sampleKey").addProperty(first.getProperty(core+"hasSemanticReference"),citation);
            // A second current offering commits to the same contract with no technical binding.
            var catalogOffering = first.createResource(NS+"panel:catalogOffer",first.getResource(capability+"CapabilityOffering"));
            var catalogRevision = first.createResource(NS+"panel:catalogOffer1",first.getResource(core+"ResourceVersion"));
            catalogRevision.addProperty(first.getProperty(core+"isVersionOf"),catalogOffering)
                    .addLiteral(first.getProperty(core+"versionIdentifier"),"1");
            var boundOffering = first.getResource(NS+"panel:Offer1");
            for (String link : List.of("providerDeclaration","realizesCapability","commitsToContractRevision")) {
                var property = first.getProperty(capability+link);
                catalogRevision.addProperty(property,boundOffering.getRequiredProperty(property).getObject());
            }
            var owners = new TreeMap<String,String>();
            var grants = new TreeSet<String>();
            for (var model : List.of(first,fourth)) for (var row : model.listStatements().toList()) {
                String subject = row.getSubject().getURI();
                grants.add(subject);
                String provider = providers.stream()
                        .filter(actor -> subject.startsWith(NS+actor)).findFirst().orElse("shared");
                owners.put(subject,provider);
                if (row.getObject().isURIResource() && row.getResource().getURI().startsWith(NS)) grants.add(row.getResource().getURI());
            }
            grants.addAll(Set.of(NS+"sampleSchema2",NS+"replacementField"));
            var withoutSchema=new TreeSet<>(grants);
            withoutSchema.removeAll(Set.of(NS+"sampleSchema1",NS+"sampleField"));
            var withoutBinding=new TreeSet<>(grants);
            withoutBinding.remove(NS+"panel:Binding1");
            var limited = new TreeSet<>(grants);
            limited.removeIf(id -> "backup".equals(owners.get(id)));
            var key = new RSAKeyGenerator(2048).keyID("catalog").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
            Files.writeString(directory.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
            String yaml = """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                      discovery: {version: 1, enabled: true, deadline-millis: 5000}
                      security:
                        version: 1
                        authentication: {type: oauth2-jwt, issuer-uri: 'https://issuer.example', audience: search, principal-claim: client_id, jwks-file: keys.json}
                        authorization:
                          providers:
                    """;
            for (String provider : providers)
                yaml += "        "+provider+": {principal: "+provider+", enabled: true, permissions: ['runtime:register'], allowed-resource-namespaces: ['"
                        +NS+provider+":']}\n";
            yaml += "      consumers:\n";
            for (String client : List.of("catalog","limited","withoutSchema","withoutBinding"))
                yaml += "        "+client+": {enabled: true, permissions: ['discovery:read'], allow-unavailable: true, resources: "
                        +new Gson().toJson(client.equals("catalog") ? grants : client.equals("limited") ? limited : client.equals("withoutBinding") ? withoutBinding : withoutSchema)+"}\n";
            // The HTTPS parity client reuses this published catalog on each requested composition.
            boolean prepare = args.length >= 2;
            boolean runtimePins = args.length == 3 && args[2].equals("runtime-pins");
            if (prepare) {
                yaml = Files.readString(Path.of(args[1])) + yaml.substring(yaml.indexOf("  persistence:"));
                yaml += "  registration:\n    version: 1\n    assignments:\n";
                for (var entry : owners.entrySet())
                    yaml += "      '" + entry.getKey() + "': " + entry.getValue() + "\n";
            }
            var config = directory.resolve("karabakom.yaml");
            Files.writeString(config,yaml);
            var installation = new Installation(directory);
            installation.apply();
            var security = ResourceServer.open(config);
            var catalog = authenticate(security,key,"catalog");
            var narrow = authenticate(security,key,"limited");
            try (var store = (Tdb2KnowledgeStore)Tdb2KnowledgeStore.create(installation);
                 var runtime = new RuntimeRegistry(store,security,owners,new RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new DiscoveryService(store,security,runtime,owners,installation.discoveryPolicy().orElseThrow(),
                        new org.karabakom.registry.SemanticRegistry(security,store,owners));
                String graph = "urn:karabakom:enterprise:assertions:catalog";
                String schemaGraph=graph+"-schema";
                String bindingGraph=graph+"-binding";
                var oldSchema=ModelFactory.createDefaultModel();
                var isolatedBinding=ModelFactory.createDefaultModel();
                EnterpriseKnowledgeStore.Snapshot initial;
                try {
                    for (String id : List.of("sampleSchema1","sampleField")) {
                        var resource=first.getResource(NS+id);
                        oldSchema.add(resource.listProperties());
                        resource.removeProperties();
                    }
                    if (runtimePins) {
                        var binding=first.getResource(NS+"panel:Binding1");
                        isolatedBinding.add(binding.listProperties());
                        binding.removeProperties();
                    }
                    var packets=new HashMap<String,Model>(Map.of(graph,first,schemaGraph,oldSchema));
                    if (runtimePins) packets.put(bindingGraph,isolatedBinding);
                    initial=store.commit(store.current().id(),packets,packets.keySet(),Set.of()).snapshot();
                } finally { oldSchema.close(); isolatedBinding.close(); }
                if (prepare) {
                    var active=new HashSet<>(Set.of(graph,graph+"4"));
                    if (runtimePins) active.add(bindingGraph);
                    store.commit(initial.id(), Map.of(graph + "4", fourth), active, Set.of(schemaGraph));
                    return;
                }
                String composition = initial.metadata().composition();
                var request = new DiscoveryService.Request(composition,NS+"temperature",16,List.of(),List.of(),Set.of(),true,null);
                var three = discovery.search(catalog,request,CORRELATION);
                if (three.conditional().size()!=3 || three.truncated()) throw new AssertionError(three);
                var protocols = new HashSet<String>();
                for (var result : three.conditional()) {
                    protocols.add(result.technical().protocol());
                    if (result.technical().endpoint()==null || !result.availability().equals("NO_ACTIVE_INSTANCE"))
                        throw new AssertionError(result);
                }
                String prefix = "https://karabakom.org/karabakom/ontology/interface/";
                if (!protocols.equals(Set.of(prefix+"REST",prefix+"MCP",prefix+"A2A"))) throw new AssertionError(protocols);
                for (String preferred : List.of("REST","MCP","A2A")) {
                    var preference = new DiscoveryService.Request(composition,NS+"temperature",1,List.of(),List.of(),
                            Set.of(),true,null,new UsageEligibility.Requirement(null,null),preferred);
                    var ranked = discovery.search(catalog,preference,CORRELATION);
                    if (!ranked.truncated() || !ranked.conditional().getFirst().technical().protocol().equals(prefix+preferred))
                        throw new AssertionError(ranked);
                }
                var unbound = new DiscoveryService.Request(composition,NS+"temperature",16,List.of(),List.of(),Set.of(),
                        true,null,new UsageEligibility.Requirement(null,null),null,true);
                var catalogOnly = discovery.search(authenticate(security,key,"withoutBinding"),unbound,CORRELATION);
                var semanticOnly = catalogOnly.conditional().stream().filter(c -> c.provider().equals("panel")).toList();
                if (semanticOnly.size()!=2 || semanticOnly.stream().noneMatch(c -> c.offering().equals(catalogRevision.getURI()))
                        || semanticOnly.stream().anyMatch(c -> c.binding()!=null || c.technical()!=null
                        || c.bindingOutcome()!=Compatibility.INSUFFICIENT_EVIDENCE))
                    throw new AssertionError("Unbound or concealed binding changed the semantic catalog projection");
                var operational = new DiscoveryService.Request(composition,NS+"temperature",16);
                if (!discovery.search(catalog,operational,CORRELATION).conditional().isEmpty()) throw new AssertionError("Invented availability");
                var actors = new HashMap<String,ResourceServer.Principal>();
                for (String provider : providers) actors.put(provider,authenticate(security,key,provider));
                for (String provider : List.of("panel","historian","observer"))
                    register(runtime,actors.get(provider),provider,composition);
                var threeLive = discovery.search(catalog,operational,CORRELATION);
                if (threeLive.conditional().size()!=3) throw new AssertionError(threeLive);
                var newHead = store.commit(initial.id(),Map.of(graph+"4",fourth),Set.of(graph,graph+"4"),Set.of(schemaGraph)).snapshot();
                register(runtime,actors.get("backup"),"backup",composition);
                var fourLive = discovery.search(catalog,operational,CORRELATION);
                if (fourLive.conditional().size()!=4 || !fourLive.conditional().containsAll(threeLive.conditional()))
                    throw new AssertionError(fourLive);
                var addition = fourLive.conditional().stream().filter(c -> c.provider().equals("backup")).findFirst().orElseThrow();
                if (addition.technical().endpoint()==null || !addition.technical().unsupportedSlots().contains(NS+"sampleValue")
                        || addition.technical().fields().stream().anyMatch(f -> f.slot().equals(NS+"sampleValue")))
                    throw new AssertionError("Lost unsupported output distinction");
                var four = discovery.search(catalog,request,CORRELATION);
                if (four.conditional().size()!=4 || !four.snapshot().equals(newHead.id()))
                    throw new AssertionError(four);
                var authorized = discovery.search(narrow,request,CORRELATION);
                if (!threeLive.conditional().equals(authorized.conditional()) || authorized.truncated()) throw new AssertionError("Hidden provider affected ranking");
                var bounded = new DiscoveryService.Request(composition,NS+"temperature",1,List.of(),List.of(),Set.of("REST"),true,null);
                var rest = discovery.search(catalog,bounded,CORRELATION);
                if (!rest.truncated() || rest.conditional().size()!=1 || !rest.conditional().getFirst().technical().protocol().equals(prefix+"REST"))
                    throw new AssertionError(rest);
                if (!newHead.equals(store.current())) throw new AssertionError("Discovery wrote a snapshot");
                store.commit(newHead.id(),Map.of(),Set.of(graph),Set.of(graph+"4",schemaGraph));
                if (!discovery.search(catalog,operational,CORRELATION).conditional().equals(threeLive.conditional()))
                    throw new AssertionError("Obsolete live lease escaped membership check");
                var dataPin=new ContractCompatibility.DataPin(NS+"panel:1",NS+"sampleSchema1",NS+"sampleField",NS+"oneMachineAtInstant",null);
                var input=new ContractCompatibility.Field(NS+"systemRef",NS+"plantMachineKeys",null,null,null,NS+"machine");
                var output=new ContractCompatibility.Field(NS+"temperatureValue",null,NS+"sampleTime",
                        "http://www.w3.org/2001/XMLSchema#decimal",NS+"degreeCelsius",null,dataPin);
                var datasetRequest=new DiscoveryService.Request(composition,NS+"temperature",16,List.of(input),List.of(output),
                        Set.of("REST"),false,null);
                // Publish a successor while a reader holds a detached observation of
                // the previous head. Its replacement field intentionally has the same role.
                var beforeSuccessor=store.current();
                var projected=new java.util.concurrent.CountDownLatch(1);
                var published=new java.util.concurrent.CountDownLatch(1);
                var duringPublication=new PublishedDescription() {
                    public void prepareDiscoveryReasoning() { store.prepareDiscoveryReasoning(); }
                    public Description describe(Set<String> ids,int limit,long deadline) {
                        var view=store.describe(ids,limit,deadline);
                        if (!ids.isEmpty()) {
                            projected.countDown();
                            try {
                                if (!published.await(4,java.util.concurrent.TimeUnit.SECONDS)) throw new IllegalStateException("Writer timeout");
                            } catch (InterruptedException stopped) { Thread.currentThread().interrupt(); throw new IllegalStateException(stopped); }
                        }
                        return view;
                    }
                    public org.karabakom.engine.explorer.SemanticMatchResult compareOutputClasses(String a,String b,long deadline) {
                        return store.compareOutputClasses(a,b,deadline);
                    }
                };
                var concurrent=new DiscoveryService(duringPublication,security,runtime,owners,
                        installation.discoveryPolicy().orElseThrow(),null);
                var read=java.util.concurrent.CompletableFuture.supplyAsync(() -> concurrent.search(catalog,datasetRequest,CORRELATION));
                try {
                    if (!projected.await(4,java.util.concurrent.TimeUnit.SECONDS)) throw new AssertionError("Reader did not detach");
                    var nextSchema=ModelFactory.createDefaultModel();
                    try (var source=store.describe(Set.of(NS+"sampleSchema1",NS+"sampleField"),100,System.nanoTime()+3_000_000_000L)) {
                        var previous=source.references();
                        for (var fact : previous.listStatements().toList()) {
                            boolean element=fact.getSubject().getURI().equals(NS+"sampleField");
                            var changed=nextSchema.getResource(NS+(element ? "replacementField":"sampleSchema2"));
                            RDFNode value=fact.getObject();
                            if (fact.getPredicate().getURI().equals(core+"versionIdentifier")) value=nextSchema.createLiteral("2");
                            if (fact.getPredicate().getURI().equals(data+"hasElement")) value=nextSchema.getResource(NS+"replacementField");
                            changed.addProperty(fact.getPredicate(),value);
                        }
                        nextSchema.getResource(NS+"sampleSchema2").addProperty(nextSchema.getProperty(core+"supersedesVersion"),nextSchema.getResource(NS+"sampleSchema1"));
                        var active=new HashSet<>(beforeSuccessor.active()); active.add(schemaGraph+"2");
                        store.commit(beforeSuccessor.id(),Map.of(schemaGraph+"2",nextSchema),active,beforeSuccessor.references());
                    } finally { nextSchema.close(); }
                } finally { published.countDown(); }
                try { read.join(); throw new AssertionError("Mixed publication views"); }
                catch (java.util.concurrent.CompletionException failure) {
                    if (!"STALE_SNAPSHOT".equals(failure.getCause().getMessage())) throw failure;
                }
                var head=store.current();
                long firstStart=System.nanoTime();
                var result=discovery.search(catalog,datasetRequest,CORRELATION);
                long firstNanos=System.nanoTime()-firstStart;
                var warm=new long[5];
                for (int i=0;i<warm.length;i++) {
                    long start=System.nanoTime();
                    var repeat=discovery.search(catalog,datasetRequest,CORRELATION);
                    warm[i]=System.nanoTime()-start;
                    if (!result.compatible().equals(repeat.compatible()) || !result.conditional().equals(repeat.conditional())
                            || !result.rejected().equals(repeat.rejected()) || !result.snapshot().equals(repeat.snapshot()))
                        throw new AssertionError("Inconsistent evaluation in an unchanged context");
                }
                Arrays.sort(warm);
                System.out.printf("FULL_DATASET firstNs=%d warmMedianNs=%d%n",firstNanos,warm[2]);
                if (result.compatible().size()!=1 || !result.compatible().getFirst().asset().equals(dataPin.dataset())
                        || result.compatible().getFirst().contractAssessment().conditions().stream().noneMatch(c -> dataPin.equals(c.data()))
                        || !store.current().equals(head) || !head.references().contains(schemaGraph) || head.active().contains(schemaGraph))
                    throw new AssertionError(result);
                var changedOutput=new ContractCompatibility.Field(output.meaning(),null,output.temporalBasis(),output.datatype(),output.unit(),null,
                        new ContractCompatibility.DataPin(dataPin.dataset(),NS+"sampleSchema2",NS+"replacementField",dataPin.grain(),null));
                var successorRequest=new DiscoveryService.Request(composition,NS+"temperature",16,List.of(input),List.of(changedOutput),Set.of("REST"),false,null);
                if (!discovery.search(catalog,successorRequest,CORRELATION).compatible().isEmpty()) throw new AssertionError("Successor substitution");
                var restricted=discovery.search(authenticate(security,key,"withoutSchema"),datasetRequest,CORRELATION);
                String projection=new Gson().toJson(restricted);
                if (!restricted.compatible().isEmpty() || projection.contains(NS+"sampleSchema1") || projection.contains(NS+"sampleField"+(char)34))
                    throw new AssertionError("Historical metadata disclosure");
                System.out.println("SNAPSHOT concurrent head rejected; successor and hidden Data pins excluded");
                for (String required : List.of("DigitalAsset","Application")) {
                    var typed=new DiscoveryService.Request(composition,NS+"temperature",16,List.of(input),List.of(output),
                            Set.of("REST"),false,root+"asset/"+required);
                    var typedResult=discovery.search(catalog,typed,CORRELATION);
                    if (required.equals("DigitalAsset")) {
                        if (typedResult.compatible().size()!=1 || !typedResult.compatible().getFirst().ontology().offered().equals(root+"asset/SoftwareSystem"))
                            throw new AssertionError(typedResult);
                    } else if (!typedResult.compatible().isEmpty() || !typedResult.conditional().isEmpty()) throw new AssertionError(typedResult);
                }
                for (String supplied : List.of("SoftwareSystem","Application","DigitalAsset")) {
                    var typedInput = new ContractCompatibility.Field(null,NS+"plantMachineKeys",null,null,null,
                            NS+"machine",null,null,root+"asset/"+supplied);
                    var typed = new DiscoveryService.Request(composition,NS+"temperature",16,List.of(typedInput),List.of(output),
                            Set.of("REST"),false,null);
                    var evaluated = discovery.search(catalog,typed,CORRELATION);
                    int expected = supplied.equals("DigitalAsset") ? 0 : 1;
                    if (evaluated.compatible().size()!=expected) throw new AssertionError(evaluated);
                }
                runtime.close();
                var outage = discovery.search(catalog,request,CORRELATION);
                if (outage.conditional().size()!=3 || outage.conditional().stream().anyMatch(c -> !"UNKNOWN".equals(c.availability())))
                    throw new AssertionError(outage);
                try {
                    discovery.search(catalog,operational,CORRELATION);
                    throw new AssertionError("Operational discovery concealed the lease backend outage");
                } catch (IllegalStateException expected) {
                    if (!"SERVICE_SHUTDOWN".equals(expected.getMessage())) throw expected;
                }
                System.out.println("ONTOLOGY required superclass established, narrower required subclass excluded");
                System.out.println("DATASET established current REST offering with reference-only schema and exact Data element");
                System.out.println("CATALOG three then four live conditional offerings, three protocols, exact visibility, obsolete pin excluded");
            }
        } finally { fourth.close(); first.close(); }
    }

    private static void register(RuntimeRegistry runtime, ResourceServer.Principal provider,String name,String composition) {
        String prefix = NS+name+":";
        runtime.register(provider,new RuntimeInstance("replica",composition,prefix+"1",Set.of(prefix+"Offer1"),Set.of(prefix+"Binding1")),CORRELATION);
    }

    private static ResourceServer.Principal authenticate(ResourceServer security,RSAKey key,String client) throws Exception {
        Instant now = Instant.now();
        var claims = new JWTClaimsSet.Builder().issuer("https://issuer.example").audience("search")
                .subject(client).issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(180)))
                .claim("client_id",client).claim("gty","client_credentials").claim("scope",Set.of("limited","catalog","withoutSchema","withoutBinding").contains(client) ? "discovery:read" : "runtime:register").build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID(key.getKeyID()).build(),claims);
        jwt.sign(new RSASSASigner(key));
        return security.authenticate(jwt.serialize(),CORRELATION);
    }
}
