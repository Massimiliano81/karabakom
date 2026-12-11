// SPDX-License-Identifier: Apache-2.0
import java.nio.file.*;
import java.util.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import org.karabakom.registry.SemanticRegistry;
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
        UUID initial;
        try (var store = Tdb2KnowledgeStore.open(installation)) {
            initial = store.current().id();
            for (var domain : Arrays.copyOfRange(args, 2, args.length)) {
                var id = ((RegistrationInbox)store).retry("https://identity.example.org/machines",domain,"packaged")
                        .orElseThrow().id();
                ids.put(domain, id);
                var qualification = ((RegistryJournal)store).qualification(id);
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
                        if (!automatic) registry.execute(caller,Operation.APPROVE,id,decision.plan(),correlation);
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
