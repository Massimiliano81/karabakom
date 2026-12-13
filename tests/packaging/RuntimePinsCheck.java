// SPDX-License-Identifier: Apache-2.0
import java.nio.file.*;
import java.util.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import org.apache.jena.rdf.model.*;
import org.karabakom.persistence.*;
import org.karabakom.registration.SubmissionPolicy;
import org.karabakom.runtime.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** Rehearse a trusted persistence writer changing binding membership on a disposable
 * copy of the packaged native installation. Only the test writer can advance the
 * snapshot. The registry under observation has a read-only membership projection. */
class RuntimePinsCheck {
    public static void main(String[] args) throws Exception {
        var dir = Path.of(args[0]);
        var installation = new Installation(dir);
        boolean catalog = args.length > 1 && args[1].equals("catalog");
        String prefix = catalog ? "urn:fixture:factory:panel:" : "urn:fixture:native:intake:factory:";
        String provider = catalog ? "panel" : "native";
        String client = catalog ? "panel" : "native-client";
        String issuer = catalog ? "https://issuer.example" : "https://identity.example.org/machines";
        String audience = catalog ? "search" : "karabakom";
        String asset = prefix+(catalog ? "1" : "panel1");
        String offering = prefix+(catalog ? "Offer1" : "panelOffer1");
        String binding = prefix+(catalog ? "Binding1" : "panelBinding1");
        String next = prefix+(catalog ? "Binding2" : "panelBinding2");
        var config = dir.resolve("karabakom.yaml");
        Files.writeString(config,Files.readString(config).replace("    assignments:",
                "    assignments:\n      '"+next+"': "+provider));
        var key = new RSAKeyGenerator(2048).keyID("pins").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(dir.resolve(catalog ? "keys.json" : "public-keys.json"),
                new JWKSet(key.toPublicJWK()).toString());
        var verifier = ResourceServer.open(config);
        var correlation = UUID.randomUUID();
        var caller = verifier.authenticate(RegistrationCheck.token(key,client,provider,
                "runtime:register runtime:heartbeat",issuer,audience),correlation);
        try (var store = Tdb2KnowledgeStore.open(installation);
             var service = new RuntimeRegistry((PublishedMembership)store,verifier,installation.registrationAssignments(),
                     installation.runtimePolicy().orElseThrow())) {
            var before = store.current();
            var composition = before.metadata().composition();
            var instance = new RuntimeInstance("pins",composition,asset,Set.of(offering),Set.of(binding));
            var incompatible = new RuntimeInstance("wrong", "0".repeat(64), asset, Set.of(offering),Set.of(binding));
            try { service.register(caller,incompatible,correlation); throw new AssertionError("Wrong composition accepted"); }
            catch (IllegalStateException rejected) {
                if (!"COMPOSITION_MISMATCH".equals(rejected.getMessage())) throw rejected;
            }
            var excessive = new HashSet<String>();
            for (int i=0;i<33;i++) excessive.add(prefix+"binding"+i);
            try {
                service.register(caller,new RuntimeInstance("large",composition,asset,Set.of(offering),excessive),correlation);
                throw new AssertionError("Too many bindings");
            } catch (IllegalArgumentException rejected) {
                if (!"RUNTIME_LIMIT".equals(rejected.getMessage())) throw rejected;
            }
            var lease = service.register(caller,instance,correlation);
            if (service.lookup(provider,asset,offering,binding).size()!=1) throw new AssertionError("Missing binding");
            var model = ModelFactory.createDefaultModel();
            var successor = ModelFactory.createDefaultModel();
            try {
                if (!catalog) {
                    var historical = ((RegistrationInbox)store).retry(issuer,provider,"packaged").orElseThrow();
                    new SubmissionPolicy().parse(Base64.getDecoder().decode(historical.packet().payloadBase64()),model);
                }
                var previousGraph = ((RegistryJournal)store).existingGraphs(before.id(),Set.of(binding),model).get(binding);
                var version = model.getProperty("https://karabakom.org/karabakom/ontology/core/versionIdentifier");
                Model source = catalog ? store.definition(previousGraph) : model;
                var subject = successor.createResource(next);
                source.getResource(binding).listProperties().forEachRemaining(row -> {
                    if (!version.equals(row.getPredicate())) subject.addProperty(row.getPredicate(),row.getObject());
                });
                subject.addProperty(version,"2");
                if (catalog) source.close();
                var active = new HashSet<>(before.active());
                if (!active.remove(previousGraph))
                    throw new AssertionError("Original binding graph missing");
                String graph = "urn:karabakom:enterprise:assertions:test-binding-successor";
                active.add(graph);
                var after = store.commit(before.id(),Map.of(graph,successor),active,before.references()).snapshot();
                if (!service.lookup(provider,asset,offering,binding).isEmpty()) throw new AssertionError("Obsolete binding returned");
                try { service.renew(caller,"pins",lease.generation(),correlation); throw new AssertionError("Obsolete binding renewed"); }
                catch (IllegalStateException rejected) {
                    if (!"UNPUBLISHED_REVISION".equals(rejected.getMessage())) throw rejected;
                }
                var current = new RuntimeInstance("next",composition,asset,Set.of(offering),Set.of(next));
                service.register(caller,current,correlation);
                if (!service.lookup(provider,asset,offering,next).getFirst().snapshot().equals(after.id())
                        || !store.snapshot(before.id()).active().contains(previousGraph) || !store.current().equals(after))
                    throw new AssertionError("Binding history or verification context changed");
                // Recreate the service with a fresh startup assignment after the administrative change.
                String originalPolicy = Files.readString(config);
                Files.writeString(config,catalog
                        ? originalPolicy.replace("'runtime:register', ","")
                        : originalPolicy.replace("\"runtime:register\", ",""));
                var restricted = ResourceServer.open(config);
                var restrictedCaller = restricted.authenticate(RegistrationCheck.token(key,client,provider,
                        "runtime:register",issuer,audience),correlation);
                try (var limited = new RuntimeRegistry((PublishedMembership)store,restricted,
                        installation.registrationAssignments(),installation.runtimePolicy().orElseThrow())) {
                    try { limited.register(restrictedCaller,current,correlation); throw new AssertionError("Local permission bypass"); }
                    catch (SecurityException rejected) {
                        if (!"RESOURCE_DENIED".equals(rejected.getMessage())) throw rejected;
                    }
                }
                Files.writeString(config,originalPolicy.replace("'"+asset+"': "+provider,"'"+asset+"': second"));
                var restartedVerifier = ResourceServer.open(config);
                var restartedCaller = restartedVerifier.authenticate(RegistrationCheck.token(key,client,provider,
                        "runtime:register",issuer,audience),correlation);
                try (var restarted = new RuntimeRegistry((PublishedMembership)store,restartedVerifier,
                        installation.registrationAssignments(),installation.runtimePolicy().orElseThrow())) {
                    if (!restarted.lookup(provider,asset,offering,next).isEmpty()) throw new AssertionError("Lease restored");
                    try { restarted.register(restartedCaller,current,correlation); throw new AssertionError("Ownership change ignored"); }
                    catch (SecurityException rejected) {
                        if (!"RESOURCE_DENIED".equals(rejected.getMessage())) throw rejected;
                    }
                }
                System.out.println("RUNTIME verified binding replacement and historical membership");
            } finally { model.close(); successor.close(); }
        }
    }
}
