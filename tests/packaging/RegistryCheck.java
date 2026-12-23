// SPDX-License-Identifier: Apache-2.0
import java.nio.file.*;
import java.util.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.*;
import com.google.gson.JsonParser;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.registry.EnterpriseSemanticCatalog;
import org.karabakom.registration.RegistrationService;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.setup.Installation;
import org.karabakom.persistence.*;

/** Exercises packaged registry consumers with the installation's selected ontology artifacts.
 * The parent supplies an isolated cold copy. Each process rotates the synthetic signer and
 * authenticates a fresh client. Replays compare durable outcomes with the exact previous head. */
class RegistryCheck {
    private static String token(RSAKey key, String client, String scope) throws Exception {
        return RegistrationCheck.token(key,client,client,scope);
    }

    private static void denied(Runnable action) {
        try { action.run(); } catch (IllegalStateException | SecurityException expected) { return; }
        throw new AssertionError("Unexpected successful transition");
    }

    private static String human(RSAKey key, boolean studioClient) throws Exception {
        var now=java.time.Instant.now();
        String client = studioClient ? "studio-review" : "reviewer";
        var claims=new JWTClaimsSet.Builder().issuer("https://identity.example.org/machines")
                .audience("karabakom").subject("independent-reviewer")
                .claim("client_id",client).claim("azp",client)
                .claim("gty","authorization_code").claim("scope",
                        studioClient ? "openid registry:read registry:approve" : "registry:read registry:approve")
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build();
        var jwt=new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static void sectorOracle(String domain, String evidence) {
        var identity=JsonParser.parseString(evidence).getAsJsonObject().getAsJsonObject("identity");
        var actual=new HashSet<String>();
        var targets=identity.getAsJsonArray("targets");
        for (var item:targets) {
            var target=item.getAsJsonObject();
            actual.add(target.get("category").getAsString()+" "+target.getAsJsonArray("selector")
                    +" "+target.get("canonical").getAsString()+" "+target.get("edition").getAsString());
        }
        String root="urn:fixture:"+domain+":intake:"+domain+":";
        String catalog="urn:fixture:"+domain+":qualification:";
        var expected=new HashSet<String>();
        var gson=new com.google.gson.Gson();
        if (domain.equals("banking")) {
            if (!actual.removeIf(value -> value.startsWith("CAPABILITY "
                    +gson.toJson(List.of("operations",root+"binding1"))+" "+catalog+"read-principal "
                    +"urn:karabakom:enterprise:vocabulary:v-")))
                throw new AssertionError("Missing exact Banking capability target");
            expected.add("OUTPUT "+gson.toJson(List.of("operations",root+"binding1","outputSchema","properties","principal"))
                    +" https://example.org/independent-banking/vocab/BusinessScenario urn:bian:available-1:vocabulary");
        } else if (domain.equals("manufacturing")) {
            var capabilityEditions=Map.of(
                    "machine", "urn:karabakom:enterprise:vocabulary:v-8b99f362801353f01227eaf091eb49c448c77a925d8126627c8de30416dfd45c",
                    "batch", "urn:karabakom:enterprise:vocabulary:v-2b2eea1b79417e0b5645194722a253740319722e7d47a4005303a85556efa305");
            for (String name:List.of("machine","batch")) {
                String binding=root+name+"Binding1";
                expected.add("CAPABILITY "+gson.toJson(List.of("operations",binding))+" "+catalog+"read-"+name
                        +" "+capabilityEditions.get(name));
                expected.add("PARAMETER "+gson.toJson(List.of("operations",binding,"inputSchema","properties","textValue"))
                        +" https://spec.industrialontologies.org/ontology/construct/hasTextValue urn:karabakom:graph:ontology:iof");
                expected.add("OUTPUT "+gson.toJson(List.of("operations",binding,"outputSchema","properties","result"))
                        +" https://saref.etsi.org/saref4inma/"+(name.equals("batch")?"ItemBatch":"ProductionEquipment")
                        +" urn:karabakom:graph:ontology:saref4inma");
                if (name.equals("batch")) expected.add("OUTPUT "+gson.toJson(List.of("operations",binding,
                        "outputSchema","properties","cargo"))
                        +" https://spec.industrialontologies.org/ontology/construct/Cargo urn:karabakom:graph:ontology:iof");
            }
        } else if (domain.equals("insurance")) {
            var outputs=Map.of(
                    "policy", "https://spec.edmcouncil.org/fibo/ontology/FBC/DebtAndEquities/Guaranty/InsurancePolicy",
                    "coverage", "https://example.org/karabakom/fixtures/sector-insurance/coverageDescription",
                    "claimStatus", "https://example.org/karabakom/fixtures/sector-insurance/claimStatusCode",
                    "undertaking", "https://gov.tesseract.academy/def/insurance#InsuranceUndertaking");
            var capabilityEditions=Map.of(
                    "policy", "urn:karabakom:enterprise:vocabulary:v-c02432f8bb7b50f49f73f10b6c2bf66687bd10a17ce9cfca2c94e0663868ff36",
                    "coverage", "urn:karabakom:enterprise:vocabulary:v-6c7909bbea1cf0dc13057117d99cbf808c3b97ba099ce3196ab062a157a5d32b",
                    "claimStatus", "urn:karabakom:enterprise:vocabulary:v-95aece7c0fd47e18f06480bc85ba773d410e42311189adbf305cb6547389b8fd",
                    "undertaking", "urn:karabakom:enterprise:vocabulary:v-0f77d4bc9102e1114dfab01e1112d82d7a216ea6a7260cfb5b2ee6e11e567424");
            for (String name:List.of("policy","coverage","claimStatus","undertaking")) {
                String binding=root+name+"Binding1";
                expected.add("CAPABILITY "+gson.toJson(List.of("operations",binding))+" "+catalog+"read-"+name
                        +" "+capabilityEditions.get(name));
                expected.add("PARAMETER "+gson.toJson(List.of("operations",binding,"inputSchema","properties","textValue"))
                        +" https://example.org/karabakom/fixtures/sector-insurance/identifierTextValue"
                        +" urn:karabakom:graph:ontology:sector-insurance-fixture");
                expected.add("OUTPUT "+gson.toJson(List.of("operations",binding,"outputSchema","properties","result"))
                        +" "+outputs.get(name)+" "+switch(name) {
                            case "policy" -> "urn:karabakom:graph:ontology:fibo";
                            case "undertaking" -> "urn:karabakom:graph:ontology:insurance";
                            default -> "urn:karabakom:graph:ontology:sector-insurance-fixture";
                        });
            }
        } else throw new IllegalArgumentException("Missing independent sector oracle: "+domain);
        if (targets.size()!=expected.size()+(domain.equals("banking")?1:0) || !actual.equals(expected))
            throw new AssertionError("Sector qualification differs from pinned meaning: "+actual);
    }

    public static void main(String[] args) throws Exception {
        if (args[1].startsWith("native-")) {
            Class.forName("PackagedNativeCheck").getMethod("main",String[].class).invoke(null,
                    (Object)new String[]{args[1].substring("native-".length()),args[0]});
            return;
        }
        var dir = Path.of(args[0]);
        var installation = new Installation(dir);
        if (args[1].equals("initialize-sdk")) {
            installation.apply();
            try (var store = Tdb2KnowledgeStore.create(installation)) { store.current(); }
            return;
        }
        if (args[1].equals("inspect-sdk")) {
            var query = Files.readString(Path.of("libraries/karabakom-engine/src/test/resources/integration/provider-slots.rq"));
            try (var store = Tdb2KnowledgeStore.open(installation)) {
                var history = store.snapshots();
                for (int count : List.of(3,4)) {
                    var snapshot = history.get(4 - count); // Store history is newest first.
                    try (var view = store.view(snapshot.id(),false);
                         var result = view.sparql().execute(query,org.karabakom.engine.query.QueryScope.semanticUnion(),
                                 org.karabakom.engine.query.QueryOptions.defaults())) {
                        var rows = ((org.karabakom.engine.query.SelectQueryResult)result).rows();
                        if (rows.stream().map(row -> row.get("asset")).distinct().count()!=count)
                            throw new AssertionError("Unexpected provider count at "+snapshot.id());
                        System.out.println("SDK inspection "+count+" providers at "+snapshot.id());
                    }
                }
            }
            return;
        }
        var ids = new LinkedHashMap<String,UUID>();
        var sectorQualifications = new LinkedHashMap<String,RegistryJournal.Qualification>();
        var sectorConfirmations = new LinkedHashMap<String,RegistryJournal.Confirmation>();
        var sectorPublications = new LinkedHashMap<String,RegistryJournal.Decision>();
        UUID initial;
        try (var store = Tdb2KnowledgeStore.open(installation)) {
            initial = store.current().id();
            for (var domain : Arrays.copyOfRange(args, 2, args.length)) {
                var id = ((RegistrationInbox)store).retry("https://identity.example.org/machines",domain,"packaged")
                        .orElseThrow().id();
                ids.put(domain, id);
                var qualification = ((RegistryJournal)store).qualification(id);
                if (args[1].startsWith("sector-")) {
                    sectorQualifications.put(domain,qualification.orElseThrow());
                    ((RegistryJournal)store).confirmation(id).ifPresent(value -> sectorConfirmations.put(domain,value));
                    ((RegistryJournal)store).latest(id).ifPresent(value -> sectorPublications.put(domain,value));
                }
                if (qualification.isPresent())
                    System.out.println("PACKAGED QUALIFICATION " + domain + " " + qualification.get().state()
                            + " " + qualification.get().evidence());
                if (args[1].equals("publish") && qualification.isPresent()
                        && !qualification.get().state().equals("PENDING_CONFIRMATION"))
                    throw new AssertionError("Packaged Native receipt lacks confirmable qualification: "
                            + domain + " " + qualification.get().state());
            }
        }
        if (args[1].equals("probe")) return;
        var config = dir.resolve("karabakom.yaml");
        var permissions = "registry:read registry:validate registry:approve registry:publish registry:reject registry:declaration registry:withdraw";
        if (args[1].equals("sector-publish")) {
            var resources=new TreeSet<>(installation.registrationAssignments().keySet());
            if (ids.containsKey("banking")) try (var sourceStore=Tdb2KnowledgeStore.open(installation)) {
                var packet=((RegistrationInbox)sourceStore).pending(ids.get("banking")).orElseThrow().packet();
                var asserted=org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
                try {
                    resources.addAll(new org.karabakom.registration.SubmissionPolicy().parse(
                            Base64.getDecoder().decode(packet.payloadBase64()),asserted));
                } finally { asserted.close(); }
            }
            String domain=ids.keySet().iterator().next();
            resources.add(EnterpriseSemanticCatalog.namespaceGrant("urn:fixture:"+domain+":qualification:"));
            resources.add("urn:karabakom:catalog:standard-read");
            var grants="        reviewer: {permissions: ['registry:read','registry:approve'], resources: "
                    +new com.google.gson.Gson().toJson(resources)+"}\n";
            var configured=Files.readString(config);
            int heading=configured.indexOf("      operators:");
            if (heading<0) throw new AssertionError("Missing sector operators");
            int end=configured.indexOf('\n',heading);
            Files.writeString(config,configured.substring(0,end+1)+grants+configured.substring(end+1));
        }
        if (args[1].equals("publish")) {
            if (ids.containsKey("native"))
                Files.writeString(config,"      'urn:fixture:native:registrySuccessor': native\n", StandardOpenOption.APPEND);
            var grants = "        reviewer:\n          permissions: ['" +
                    permissions.replace(" ", "','") + "']\n          resources: ['" +
                    String.join("','", new TreeSet<>(installation.registrationAssignments().keySet())) + "']\n";
            var configured = Files.readString(config);
            if (configured.contains("      operators:"))
                Files.writeString(config, configured.replace("      operators:\n", "      operators:\n" + grants));
            else Files.writeString(config, configured.replace("      providers:","      operators:\n" + grants + "      providers:"));
        }
        var key = new RSAKeyGenerator(2048).keyID("registry").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(dir.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var correlation = UUID.randomUUID();
        try (var service = RegistrationService.open(dir)) {
            var registry = service.attach(SemanticRegistry::new);
            var caller = service.authenticate(token(key,"reviewer",permissions),correlation);
            if (args[1].startsWith("sector-")) {
                for (var entry:ids.entrySet()) {
                    var q=sectorQualifications.get(entry.getKey());
                    if (!"PENDING_CONFIRMATION".equals(q.state()))
                        throw new AssertionError("Sector receipt is not confirmable: "+q.state()+" "+q.evidence());
                    sectorOracle(entry.getKey(),q.evidence());
                    if (args[1].equals("sector-publish")) {
                        var machine=service.authenticate(token(key,"reviewer","registry:read registry:approve"),correlation);
                        denied(() -> registry.confirmNative(machine,entry.getValue(),q.id(),
                                JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString(),correlation));
                        var reviewer=service.authenticate(human(key, "1".equals(System.getenv("R13B_COMBINED"))), correlation);
                        var result=(RegistryJournal.Decision)registry.confirmNative(reviewer,entry.getValue(),q.id(),
                                JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString(),correlation);
                        if (!"PUBLISHED".equals(result.state()) || result.base().equals(result.snapshot()))
                            throw new AssertionError("Sector confirmation did not publish");
                        System.out.println("SECTOR CONFIRMED "+entry.getKey()+" "+result.snapshot());
                    } else {
                        var confirmation=sectorConfirmations.get(entry.getKey());
                        var publication=sectorPublications.get(entry.getKey());
                        if (confirmation==null || !confirmation.qualification().equals(q.id())
                                || publication==null || !"PUBLISHED".equals(publication.state())
                                || !publication.snapshot().equals(initial))
                            throw new AssertionError("Cold sector restore lost confirmation or publication");
                        System.out.println("SECTOR REOPEN "+entry.getKey()+" "+publication.snapshot());
                    }
                }
                return;
            }
            if (args[1].startsWith("stage-")) {
                for (var entry : ids.entrySet()) {
                    var id = entry.getValue();
                    if (args[1].equals("stage-reject")) {
                        registry.execute(caller,Operation.REJECT,id,null,correlation);
                        continue;
                    }
                    var provider = service.authenticate(token(key,entry.getKey()+"-client","registry:approve"),correlation);
                    denied(() -> registry.execute(provider,Operation.APPROVE,id,"x",correlation));
                    var decision = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,id,null,correlation);
                    boolean automatic = entry.getKey().equals("auto");
                    if (!(automatic ? "APPROVED" : "VALIDATED").equals(decision.state()))
                        throw new AssertionError("Unexpected governance decision "+decision.state());
                    if (args[1].equals("stage-publish")) {
                        if (!automatic) {
                            try {
                                registry.execute(caller, Operation.APPROVE, id, decision.plan(), correlation);
                                throw new AssertionError("Machine approved a semantic packet");
                            } catch (SecurityException denied) {
                                if (!"HUMAN_CONFIRMATION_REQUIRED".equals(denied.getMessage())) throw denied;
                            }
                            var reviewer = service.authenticate(human(key, true), correlation);
                            var published = (RegistryJournal.Decision) registry.execute(reviewer,
                                    Operation.APPROVE, id, decision.plan(), correlation);
                            if (!"PUBLISHED".equals(published.state()))
                                throw new AssertionError("Human approval did not invoke the application publisher");
                        }
                        // Replaying the same plan must remain safe after governed publication.
                        registry.execute(caller,Operation.PUBLISH,id,decision.plan(),correlation);
                    }
                }
                return;
            }
            String previousPlan = null;
            for (var entry : ids.entrySet()) {
                var id = entry.getValue();
                var provider = service.authenticate(token(key,entry.getKey()+"-client",permissions+" registration:read"),correlation);
                denied(() -> registry.execute(provider,Operation.APPROVE,id,"x",correlation));
                if (args[1].equals("publish")) {
                    denied(() -> registry.execute(caller,Operation.PUBLISH,id,"x",correlation));
                    var validation = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,id,null,correlation);
                    denied(() -> registry.execute(caller,Operation.APPROVE,id,"x",correlation));
                    denied(() -> registry.execute(caller,Operation.PUBLISH,id,validation.plan(),correlation));
                    registry.execute(caller,Operation.APPROVE,id,validation.plan(),correlation);
                    if (previousPlan != null) {
                        String foreign = previousPlan;
                        denied(() -> registry.execute(caller,Operation.PUBLISH,id,foreign,correlation));
                    }
                    previousPlan = validation.plan();
                    var outcome = (RegistryJournal.Decision)registry.execute(caller,Operation.PUBLISH,id,validation.plan(),correlation);
                    if (outcome.base().equals(outcome.snapshot())) throw new AssertionError("Expected new snapshot");
                }
                var status = (Map<?,?>)registry.execute(caller,Operation.READ,id,null,correlation);
                var outcome = (RegistryJournal.Decision)((List<?>)status.get("latest")).getFirst();
                if (!outcome.equals(registry.execute(caller,Operation.PUBLISH,id,outcome.plan(),correlation))
                        || !"PUBLISHED".equals(service.status(provider,id,correlation).orElseThrow().status()))
                    throw new AssertionError("Publication outcome or replay changed");
            }
            if (ids.containsKey("native")) {
                var nativeId = ids.get("native");
                var status = (Map<?,?>)registry.execute(caller,Operation.READ,nativeId,null,correlation);
                var bytes = status.get("description").toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                var provider = service.authenticate(token(key,"native-client","registration:submit registration:read"),correlation);
                String composition = service.context(service.authenticate(token(key,"native-client","registration:context:read"),
                        correlation),correlation).get("composition").getAsString();
                try {
                    service.submit(provider,"1","0".repeat(64),"wrong-composition",bytes,correlation);
                    throw new AssertionError("Mismatched composition admitted");
                } catch (IllegalArgumentException invalid) {
                    if (!"COMPOSITION_MISMATCH".equals(invalid.getMessage())) throw invalid;
                }
                var successorModel = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
                var successorDataset = org.apache.jena.query.DatasetFactory.create();
                String successor = "urn:fixture:native:registrySuccessor";
                try {
                    new org.karabakom.registration.SubmissionPolicy().parse(bytes, successorModel);
                    String root = "https://karabakom.org/karabakom/ontology/";
                    var prior = successorModel.getResource("urn:fixture:native:intake:factory:panelOffer1");
                    var version = successorModel.getProperty(root + "core/versionIdentifier");
                    var assertions = successorDataset.getNamedModel("urn:registration:assertions");
                    var next = assertions.createResource(successor);
                    prior.listProperties().forEachRemaining(row -> {
                        if (!version.equals(row.getPredicate())) next.addProperty(row.getPredicate(),row.getObject());
                    });
                    next.addProperty(version,"registry-successor").addProperty(assertions.getProperty(root+"core/supersedesVersion"),prior);
                    var output = new java.io.ByteArrayOutputStream();
                    org.apache.jena.riot.RDFDataMgr.write(output,successorDataset,org.apache.jena.riot.Lang.NQUADS);
                    var receipt = service.submit(provider,"1",composition,"successor",output.toByteArray(),correlation);
                    var id = receipt.receipt().registrationId();
                    if (args[1].equals("publish")) {
                        var validation = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,id,null,correlation);
                        registry.execute(caller,Operation.APPROVE,id,validation.plan(),correlation);
                        registry.execute(caller,Operation.PUBLISH,id,validation.plan(),correlation);
                        try {
                            registry.withdraw(caller,nativeId,prior.getURI(),"dependency check",correlation);
                            throw new AssertionError("Current offering dependency lost");
                        } catch (IllegalArgumentException unsafe) {
                            if (!"REQUIRED_CURRENT_DEPENDENCY".equals(unsafe.getMessage())) throw unsafe;
                        }
                        var operational = service.authenticate(token(key,"native-client","runtime:register runtime:heartbeat"),correlation);
                        var runtimePolicy = installation.runtimePolicy().orElseThrow();
                        var attached = new org.karabakom.runtime.RuntimeRegistry[1];
                        service.attach((verifier,store,owners) -> {
                            attached[0] = new org.karabakom.runtime.RuntimeRegistry((PublishedMembership)store,verifier,owners,runtimePolicy);
                            return registry;
                        });
                        try (var runtime = attached[0]) {
                            String asset = "urn:fixture:native:intake:factory:panel1";
                            var instance = new org.karabakom.runtime.RuntimeInstance("withdrawal",composition,asset,Set.of(successor),Set.of());
                            var lease = runtime.register(operational,instance,correlation);
                            if (runtime.lookup("native",asset,successor,null).size()!=1) throw new AssertionError("Missing published lease");
                            registry.withdraw(caller,id,successor,"retired synthetic offering",correlation);
                            denied(() -> runtime.renew(operational,"withdrawal",lease.generation(),correlation));
                            if (!runtime.lookup("native",asset,successor,null).isEmpty()) throw new AssertionError("Withdrawn lease returned");
                        }
                    }
                    var inspect = (Map<?,?>)registry.execute(caller,Operation.READ,id,null,correlation);
                    var withdrawal = (RegistryJournal.Decision)((List<?>)inspect.get("decisions")).getFirst();
                    if (!"WITHDRAWN".equals(withdrawal.state()) || !"PUBLISHED".equals(inspect.get("state")))
                        throw new AssertionError("Historical publication or withdrawal changed");
                } finally { successorDataset.close(); successorModel.close(); }
                for (String state : List.of("ADMITTED","VALIDATED","APPROVED","REJECTED")) {
                    var submission = service.submit(provider,"1",composition,"history-"+state,bytes,correlation);
                    var id = submission.receipt().registrationId();
                    if (args[1].equals("publish")) {
                        if (state.equals("REJECTED")) registry.execute(caller,Operation.REJECT,id,null,correlation);
                        if (Set.of("APPROVED","VALIDATED").contains(state)) {
                            var valid = (RegistryJournal.Decision)registry.execute(caller,Operation.VALIDATE,id,null,correlation);
                            if (state.equals("APPROVED")) registry.execute(caller,Operation.APPROVE,id,valid.plan(),correlation);
                        }
                    } else if (submission.created()) throw new AssertionError("Missing idempotency record");
                    if (!state.equals(service.status(provider,id,correlation).orElseThrow().status()) ||
                            !"ADMITTED".equals(submission.receipt().status()))
                        throw new AssertionError("Workflow projection diverged from intake");
                    if (state.equals("APPROVED") && args[1].equals("reopen")) {
                        var restored = (Map<?,?>)registry.execute(caller,Operation.READ,id,null,correlation);
                        var decision = (RegistryJournal.Decision)((List<?>)restored.get("approval")).getFirst();
                        var noop = (RegistryJournal.Decision)registry.execute(caller,Operation.PUBLISH,id,decision.plan(),correlation);
                        if (!noop.snapshot().equals(initial)) throw new AssertionError("Restored approval changed effect");
                    }
                }
            }
        }
        try (var store = Tdb2KnowledgeStore.open(installation)) {
            var head = store.current();
            var graphs = head.active().stream().filter(name -> name.startsWith("urn:karabakom:enterprise:assertions:r-")).toList();
            var expected = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            try (var view = store.view(head.id(),false);
                 var result = (org.karabakom.engine.query.RdfQueryResult)view.sparql().execute("CONSTRUCT WHERE { ?s ?p ?o }",
                         org.karabakom.engine.query.QueryScope.selectedGraphs(graphs),org.karabakom.engine.query.QueryOptions.defaults())) {
                for (UUID id : ids.values()) {
                    var packet = ((RegistrationInbox)store).pending(id).orElseThrow().packet();
                    var assertions = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
                    try {
                        new org.karabakom.registration.SubmissionPolicy().parse(Base64.getDecoder().decode(packet.payloadBase64()), assertions);
                        expected.add(assertions);
                    } finally { assertions.close(); }
                }
                if (ids.containsKey("operational")) {
                    var published = result.model();
                    String vocabulary = "https://karabakom.org/karabakom/ontology/";
                    var protocols = new HashSet<String>();
                    for (String domain : List.of("banking","closing","operational")) {
                        String local = "urn:fixture:" + domain + ":intake:banking:";
                        var operation = published.getResource(local + "read");
                        protocols.add(operation.getRequiredProperty(published.getProperty(vocabulary + "interface/protocol"))
                                .getResource().getLocalName());
                        if (!published.getResource(local+"binding1").hasProperty(published.getProperty(
                                vocabulary+"interface/implementsContractRevision"),published.getResource(local+"contract1"))
                                || !published.getResource(local+"key").hasProperty(published.getProperty(vocabulary+"capability/identifierScheme"))
                                || !published.getResource(local+"declaration").hasProperty(published.getProperty(vocabulary+"governance/aboutRevision")))
                            throw new AssertionError("Missing published contract, identifier or declaration");
                        if (!domain.equals("banking") && !published.getResource(local+"value").hasProperty(
                                published.getProperty(vocabulary+"capability/temporalBasis"),
                                published.getResource(local+(domain.equals("closing") ? "historicalClosing" : "operational"))))
                            throw new AssertionError("Lost banking temporal basis");
                    }
                    if (!protocols.equals(Set.of("REST","MCP","A2A"))) throw new AssertionError(protocols);
                }
                if (!expected.isIsomorphicWith(result.model())) throw new AssertionError("Published domain assertions changed");
            } finally { expected.close(); }
            if (args[1].equals("reopen") != initial.equals(store.current().id()))
                throw new AssertionError("Unexpected head after workflow");
        }
        System.out.println("REGISTRY " + args[1] + " " + ids.keySet());
    }
}
