// SPDX-License-Identifier: Apache-2.0
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.net.*;
import java.net.http.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import com.google.gson.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.*;
import org.karabakom.discovery.DiscoveryService;
import org.karabakom.integration.ContractSource;
import org.karabakom.persistence.*;
import org.karabakom.registry.EnterpriseSemanticCatalog;
import org.karabakom.registry.EnglishCatalogAssessment;
import org.karabakom.registry.ProviderRegistry;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.registration.RegistrationService;
import org.karabakom.runtime.RuntimeRegistry;
import org.karabakom.runtime.RuntimeInstance;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.setup.Installation;

/** One packaged installation and catalog shared by four independently registered origins. */
public final class PackagedFourOriginCheck {
    private static final String CAPABILITY = "urn:fixture:work:OrchestrateInternalWork";
    private static final String OUTPUT = "urn:fixture:work:WorkReceipt";
    private static final String INPUT = "https://karabakom.org/karabakom/ontology/capability/minimumCardinality";
    private static final List<String> ORIGINS = List.of("NATIVE","OPENAPI","MCP","A2A");
    private static final Map<String,String> SOURCES = Map.of("OPENAPI","urn:fixture:openapi:source",
            "MCP","urn:fixture:mcp:source","A2A","urn:fixture:a2a:source");
    private static final Map<String,String> PROVIDERS = Map.of("NATIVE","native","OPENAPI","api",
            "MCP","mcp","A2A","a2a");

    private static boolean usesHumanReviewer() {
        String batch = System.getenv("AR72_BATCH");
        return batch == null || Set.of("R13B","F","CP8AREMEDIATION").contains(batch);
    }

    private static String human(RSAKey key) throws Exception {
        return human(key, "reviewer");
    }

    private static String human(RSAKey key, String client) throws Exception {
        var now = Instant.now();
        boolean providers = usesHumanReviewer();
        String subject = client.equals("limited") ? "independent-limited"
                : client.equals("d40-mcp") ? "d40-mcp-reader"
                : client.equals("d40-foreign") ? "d40-foreign-reader" : RegistrationCheck.REVIEWER;
        if (providers) client = RegistrationCheck.REVIEW_CLIENT;
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer(RegistrationCheck.ISSUER)
                        .audience("karabakom").subject(subject)
                        .claim("client_id",client).claim("azp",client)
                        .claim("gty","authorization_code")
                        .claim("scope",providers ? "openid registry:read registry:approve" : "registry:read registry:approve")
                        .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static String addResources(String yaml, String client, Collection<String> additions) {
        String marker = "        " + client + ": {";
        int start = yaml.indexOf(marker);
        if (start < 0) throw new IllegalStateException("Missing grant " + client);
        int end = yaml.indexOf('\n', start);
        String line = yaml.substring(start,end);
        int left = line.indexOf('[',line.indexOf("resources:"));
        int right = line.indexOf(']',left);
        var resources = new TreeSet<String>(List.of(new Gson().fromJson(line.substring(left,right+1),String[].class)));
        resources.addAll(additions);
        return yaml.substring(0,start) + line.substring(0,left) + new Gson().toJson(resources)
                + line.substring(right+1) + yaml.substring(end);
    }

    private static void prepare(Path dir) throws Exception {
        PackagedNativeCheck.main(new String[]{"prepare",dir.toString()});
        PackagedOpenApiCheck.main(new String[]{"prepare-source",dir.toString()});
        PackagedMcpCheck.main(new String[]{"prepare-source",dir.toString()});
        PackagedA2aCheck.main(new String[]{"prepare-source",dir.toString()});
        String yaml = Files.readString(dir.resolve("karabakom.yaml"));
        StringBuilder providers = new StringBuilder();
        StringBuilder sources = new StringBuilder("    import-sources: {");
        StringBuilder pins = new StringBuilder("    import-configurations: {");
        StringBuilder assignments = new StringBuilder();
        boolean grouped = "1".equals(System.getenv("R13B_MULTI"));
        for (String origin : List.of("OPENAPI","MCP","A2A")) {
            String name = origin.toLowerCase(Locale.ROOT);
            String provider = PROVIDERS.get(origin);
            String source = SOURCES.get(origin);
            UUID id = UUID.nameUUIDFromBytes((name+"-startup-source").getBytes(StandardCharsets.UTF_8));
            byte[] config = Files.readAllBytes(dir.resolve(name+"-source.json"));
            String pin = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(config));
            if (!origin.equals("OPENAPI")) { sources.append(", "); pins.append(", "); }
            sources.append("'").append(source).append("': '").append(id).append("'");
            pins.append("'").append(id).append("': '").append(pin).append("'");
            assignments.append("      '").append(source).append("': ").append(grouped ? "native" : provider).append('\n');
            if (!grouped) providers.append("        ").append(provider).append(": {principal: ").append(provider)
                    .append("-client, enabled: true, permissions: ['registration:submit','registration:read','integration:write','integration:read','runtime:register','runtime:heartbeat','runtime:deregister'], allowed-resource-namespaces: ['urn:fixture:")
                    .append(name).append(":']}\n");
        }
        if (grouped) yaml = yaml.replace("'registration:context:read']","'registration:context:read','integration:write','integration:read']")
                .replace("allowed-resource-namespaces: ['urn:fixture:native:']",
                        "allowed-resource-namespaces: ['urn:fixture:native:','urn:fixture:openapi:',"
                                + "'urn:fixture:mcp:','urn:fixture:a2a:']");
        yaml = yaml.replace("        native: {principal:",providers + "        native: {principal:");
        if ("N".equals(System.getenv("AR72_BATCH"))
                || "native".equals(System.getenv("D40_SUPERSESSION_ONLY"))
                || "L".equals(System.getenv("AR72_BATCH"))
                || "H".equals(System.getenv("AR72_BATCH"))
                || "I".equals(System.getenv("AR72_BATCH"))) {
            var revisionResources = new TreeSet<String>();
            boolean returnBatch = "H".equals(System.getenv("AR72_BATCH"))
                    || "I".equals(System.getenv("AR72_BATCH"));
            for (String suffix : returnBatch ? List.of("R") : List.of("2","3"))
                for (String name : returnBatch ? List.of("asset","asset1","offer","offer1","contract",
                        "contract1","iface","iface1","spec","spec1","binding","binding1",
                        "op","endpoint","inputSelector","outputSelector","cap","in","out","role")
                        : List.of("asset","offer","contract","iface","spec","binding","op",
                        "endpoint","inputSelector","outputSelector","cap","in","out","role"))
                    revisionResources.add("urn:fixture:native:"+name+suffix);
            if ("I".equals(System.getenv("AR72_BATCH")))
                for (String name : List.of("asset2","asset12","role2","cap2","offer2","offer12",
                        "contract2","contract12","in2","out2","inputSelector2","outputSelector2",
                        "iface2","iface12","op2","endpoint2","spec2","spec12","binding2","binding12"))
                    revisionResources.add("urn:fixture:native:"+name+"R");
            for (String client : List.of("application-assessor","application-publisher","reviewer","search"))
                yaml = addResources(yaml,client,revisionResources);
            for (String resource : revisionResources)
                yaml = yaml.replace("    assignments:\n", "    assignments:\n      '"+resource+"': native\n");
            yaml = addResources(yaml,"search",List.of("urn:fixture:work:ArchiveInternalWork"));
        }
        if ("G".equals(System.getenv("AR72_BATCH")) || "I".equals(System.getenv("AR72_BATCH"))) {
            var resources = List.of("asset","asset1","role","cap","offer","offer1","contract",
                    "contract1","in","out","inputSelector","outputSelector","iface","iface1",
                    "op","endpoint","spec","spec1","binding","binding1").stream()
                    .map(name -> "urn:fixture:native:"+name+"2").toList();
            for (String client : List.of("application-assessor","application-publisher","reviewer","search"))
                yaml = addResources(yaml,client,resources);
            for (String resource : resources)
                yaml = yaml.replace("    assignments:\n", "    assignments:\n      '"+resource+"': native\n");
            String original = Files.readString(dir.resolve("native.nq"));
            StringBuilder additional = new StringBuilder();
            for (String line : original.lines().toList()) {
                if (!line.startsWith("<urn:fixture:native:")) continue;
                String changed = line;
                for (String name : List.of("inputSelector","outputSelector","contract1","binding1",
                        "asset1","offer1","iface1","spec1","endpoint","contract","binding",
                        "asset","offer","iface","spec","role","cap","in","out","op"))
                    changed = changed.replaceAll("(<urn:fixture:native:"+name+")(>)", "$1"+"2$2");
                additional.append(changed).append('\n');
            }
            Files.writeString(dir.resolve("native.nq"),original+additional);
        }
        yaml = yaml.replace("'registration:context:read'], allowed-resource-namespaces:",
                "'registration:context:read','runtime:register','runtime:heartbeat','runtime:deregister'], allowed-resource-namespaces:");
        yaml = yaml.replace("  registration:\n    version: 1\n    assignments:\n",
                "  registration:\n    version: 1\n"+sources+"}\n"+pins+"}\n    assignments:\n"+assignments);
        for (String client : List.of("application-assessor","application-publisher","reviewer","search"))
            yaml = addResources(yaml,client,SOURCES.values());
        String reviewerLine = yaml.lines().filter(line -> line.startsWith("        reviewer: {")).findFirst().orElseThrow();
        if (usesHumanReviewer() && !"F".equals(System.getenv("AR72_BATCH"))) {
            String reviewer = reviewerLine.replace("reviewer:","independent-reviewer:");
            int left = reviewer.indexOf('[',reviewer.indexOf("resources:"));
            int right = reviewer.indexOf(']',left);
            var resources = Arrays.stream(new Gson().fromJson(reviewer.substring(left,right+1),String[].class))
                    .filter(iri -> !iri.matches("urn:fixture:(native|a2a|openapi):.*")).toList();
            String limited = (reviewer.substring(0,left) + new Gson().toJson(resources) + reviewer.substring(right+1))
                    .replace("independent-reviewer:","independent-limited:");
            yaml = yaml.replace("jwks-file: public-keys.json}", "jwks-file: public-keys.json, desktop-public-client-id: studio-review, required-scopes: [openid]}")
                    .replace("      consumers:\n","      human-operators:\n"+reviewer+"\n"+limited+"\n      consumers:\n");
        }
        if ("F".equals(System.getenv("AR72_BATCH"))) {
            // This campaign's reviewer token is a human authorization-code token.
            // Give that exact identity the fixture's existing reviewer scope.
            yaml = yaml.replace("jwks-file: public-keys.json}",
                            "jwks-file: public-keys.json, desktop-public-client-id: studio-review, required-scopes: [openid]}")
                    .replace("      consumers:\n","      human-operators:\n"
                    + reviewerLine.replace("reviewer:","independent-reviewer:") + "\n      consumers:\n");
        }
        if ("CP5A".equals(System.getenv("AR72_BATCH")))
            yaml = yaml.replace(reviewerLine + "\n", reviewerLine + "\n"
                    + reviewerLine.replace("reviewer:", "reviewer-other:") + "\n");
        String withdrawer = reviewerLine.replace("reviewer:","withdrawer:")
                .replaceFirst("permissions: \\[.*?\\]", "permissions: ['registry:withdraw']");
        yaml = yaml.replace(reviewerLine+"\n",reviewerLine+"\n"+withdrawer+"\n");
        String searchLine = yaml.lines().filter(line -> line.startsWith("        search: {")).findFirst().orElseThrow();
        String originalSearch = Files.readString(dir.resolve("karabakom.yaml")).lines()
                .filter(line -> line.startsWith("        search: {")).findFirst().orElseThrow();
        yaml = yaml.replace(searchLine + "\n", searchLine + "\n"
                + originalSearch.replace("search:","restricted:") + "\n");
        for (String origin : List.of("OPENAPI","MCP","A2A")) {
            String client = origin.toLowerCase(Locale.ROOT) + "-restricted";
            String scoped = originalSearch.replace("search:",client+":");
            int left = scoped.indexOf('[',scoped.indexOf("resources:"));
            int right = scoped.indexOf(']',left);
            var resources = Arrays.stream(new Gson().fromJson(scoped.substring(left,right+1),String[].class))
                    .filter(resource -> !resource.startsWith("urn:fixture:native:"))
                    .collect(java.util.stream.Collectors.toCollection(TreeSet::new));
            resources.add(SOURCES.get(origin));
            scoped = scoped.substring(0,left) + new Gson().toJson(resources) + scoped.substring(right+1);
            yaml = yaml.replace(searchLine + "\n",searchLine + "\n" + scoped + "\n");
        }
        Files.writeString(dir.resolve("karabakom.yaml"),yaml);
        int baseline = catalogCount(new Installation(dir));
        if (baseline != 2) throw new AssertionError("Expected two canonical catalog entries, got " + baseline);
        System.out.println("FOUR-ORIGIN PREPARED catalog="+baseline+" sources="+SOURCES.values());
    }

    private static int catalogCount(Installation installation) throws Exception {
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            return (int)store.current().active().stream()
                    .filter(graph -> graph.startsWith("urn:karabakom:enterprise:vocabulary:v-")).count();
        }
    }

    private static Map<String,Set<String>> canonicalDefinitions(Installation installation) throws Exception {
        var definitions = new TreeMap<String,Set<String>>();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            for (String graph : store.current().active()) {
                if (!graph.startsWith("urn:karabakom:enterprise:vocabulary:v-")) continue;
                var model = store.definition(graph);
                try { definitions.put(graph,model.listStatements().toList().stream()
                        .map(Object::toString).collect(java.util.stream.Collectors.toSet())); }
                finally { model.close(); }
            }
        }
        return Map.copyOf(definitions);
    }

    private static Map<String,Set<String>> nativeDefinitions(Installation installation) throws Exception {
        var definitions = new TreeMap<String,Set<String>>();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            for (String graph : store.current().active()) {
                var model = store.definition(graph);
                try {
                    var statements = model.listStatements().toList();
                    if (statements.stream().anyMatch(row -> row.getSubject().getURI()!=null
                            && row.getSubject().getURI().startsWith("urn:fixture:native:")))
                        definitions.put(graph,statements.stream().map(Object::toString)
                                .collect(java.util.stream.Collectors.toSet()));
                } finally { model.close(); }
            }
        }
        return Map.copyOf(definitions);
    }

    private static UUID registration(RegistryJournal journal, RegistrationInbox inbox, String origin) {
        if (origin.equals("NATIVE")) return inbox.retry("https://identity.example.org/machines","native","packaged")
                .orElseThrow().id();
        var ids = journal.list(Optional.empty(),envelope -> origin.equals(envelope.origin()));
        if (ids.size()==1) return ids.getFirst();
        if (("CP6E".equals(System.getenv("AR72_BATCH")) && origin.equals("MCP"))
                || "CP7AC".equals(System.getenv("AR72_BATCH")))
            return inbox.technicalRetry("https://identity.example.org/machines", PROVIDERS.get(origin), "packaged")
                    .orElseThrow().id();
        throw new AssertionError(origin+" registrations "+ids);
    }

    private static void check(Path dir, String stage, String origin, int expected) throws Exception {
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            UUID id = registration(journal,(RegistrationInbox)store,origin);
            var q = journal.qualification(id).orElseThrow();
            var evidence = JsonParser.parseString(q.evidence()).getAsJsonObject();
            if (!q.state().equals("PENDING_CONFIRMATION"))
                throw new AssertionError(origin+" "+q.state()+" "+evidence.get("diagnostic"));
            var targets = evidence.getAsJsonObject("identity").getAsJsonArray("targets");
            boolean sizeProbe = "1".equals(System.getenv("R13B_RESPONSE_SIZE"));
            if (targets.size()!=(sizeProbe ? 12 : 3) || !targets.asList().stream().map(JsonElement::getAsJsonObject)
                    .map(target -> target.get("category").getAsString()).collect(java.util.stream.Collectors.toSet())
                    .equals(Set.of("CAPABILITY","PARAMETER","OUTPUT"))
                    || targets.asList().stream().map(JsonElement::getAsJsonObject)
                    .filter(target -> "CAPABILITY".equals(target.get("category").getAsString()))
                    .anyMatch(target -> !CAPABILITY.equals(target.get("canonical").getAsString()))
                    || targets.asList().stream().map(JsonElement::getAsJsonObject)
                    .filter(target -> "PARAMETER".equals(target.get("category").getAsString()))
                    .anyMatch(target -> !INPUT.equals(target.get("canonical").getAsString()))
                    || targets.asList().stream().map(JsonElement::getAsJsonObject)
                    .filter(target -> "OUTPUT".equals(target.get("category").getAsString()))
                    .anyMatch(target -> !OUTPUT.equals(target.get("canonical").getAsString())))
                throw new AssertionError(origin+" canonical associations "+targets);
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            if (usesHumanReviewer())
                org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
            if (sizeProbe) {
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                var decision = (RegistryJournal.Decision)registry.confirmNative(reviewer,id,q.id(),
                        evidence.get("digest").getAsString(),UUID.randomUUID());
                if (!"PUBLISHED".equals(decision.state())) throw new AssertionError(decision.state());
                System.out.printf("R13B_RESPONSE_PUBLICATION receipt=%s effect=%s targets=%d%n",
                        id,decision.id(),targets.size());
                return;
            }
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60),registry)) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                var request = new DiscoveryService.Request(store.current().metadata().composition(),
                        CAPABILITY,16,List.of(),List.of(),Set.of(),true,null);
                var before = discovery.search(consumer,request,UUID.randomUUID()).conditional();
                var previousProviders = ORIGINS.subList(0,expected).stream().map(PROVIDERS::get)
                        .collect(java.util.stream.Collectors.toSet());
                if (expected > 0 && "1".equals(System.getenv("R13B_MULTI"))) previousProviders = Set.of("native");
                if (before.size()!=expected || !before.stream().map(DiscoveryService.Candidate::provider)
                        .collect(java.util.stream.Collectors.toSet()).equals(previousProviders))
                    throw new AssertionError(origin+" pending visibility "+before+" expected "+previousProviders);
                if (stage.equals("pending")) {
                    System.out.println("FOUR-ORIGIN PENDING origin="+origin+" registration="+id
                            +" qualification="+q.id()+" digest="+evidence.get("digest").getAsString()
                            +" publishedBefore="+expected);
                    return;
                }
                var reviewer = security.authenticate(human(key, "CP5A".equals(System.getenv("AR72_BATCH"))
                        && !origin.equals("OPENAPI") ? "reviewer-other" : "reviewer"),UUID.randomUUID());
                try {
                    registry.confirmNative(reviewer,id,UUID.randomUUID(),
                            evidence.get("digest").getAsString(),UUID.randomUUID());
                    throw new AssertionError(origin+" accepted foreign qualification revision");
                } catch (IllegalArgumentException | IllegalStateException rejected) {
                    System.out.println("FOUR-ORIGIN REJECTED-REVISION origin="+origin);
                }
                try {
                    registry.confirmNative(reviewer,id,q.id(),"0".repeat(64),UUID.randomUUID());
                    throw new AssertionError(origin+" accepted foreign association digest");
                } catch (IllegalArgumentException | IllegalStateException rejected) {
                    System.out.println("FOUR-ORIGIN REJECTED-DIGEST origin="+origin);
                }
                var provider = security.authenticate(RegistrationCheck.token(key,PROVIDERS.get(origin)+"-client",
                        PROVIDERS.get(origin),"registry:approve"),UUID.randomUUID());
                try {
                    registry.confirmNative(provider,id,q.id(),evidence.get("digest").getAsString(),UUID.randomUUID());
                    throw new AssertionError(origin+" accepted provider confirmation");
                } catch (SecurityException | IllegalArgumentException rejected) {
                    System.out.println("FOUR-ORIGIN REJECTED-PROVIDER-CONFIRMATION origin="+origin);
                }
                var result = (RegistryJournal.Decision)registry.confirmNative(reviewer,id,q.id(),
                        evidence.get("digest").getAsString(),UUID.randomUUID());
                if (!result.state().equals("PUBLISHED")) throw new AssertionError(origin+" "+result.state());
                var after = discovery.search(consumer,request,UUID.randomUUID()).conditional();
                var publishedProviders = ORIGINS.subList(0,expected+1).stream().map(PROVIDERS::get)
                        .collect(java.util.stream.Collectors.toSet());
                if ("1".equals(System.getenv("R13B_MULTI"))) publishedProviders = Set.of("native");
                if (after.size()!=expected+1 || !after.stream().map(DiscoveryService.Candidate::provider)
                        .collect(java.util.stream.Collectors.toSet()).equals(publishedProviders))
                    throw new AssertionError(origin+" published visibility "+after+" expected "+publishedProviders);
                System.out.println("FOUR-ORIGIN PUBLISHED origin="+origin+" registration="+id
                        +" qualification="+q.id()+" digest="+evidence.get("digest").getAsString()
                        +" confirmation="+journal.confirmation(id).orElseThrow().id()+" publication="+result.id());
            }
        }
    }

    private static void verify(Path dir) throws Exception {
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            int catalog = (int)store.current().active().stream()
                    .filter(graph -> graph.startsWith("urn:karabakom:enterprise:vocabulary:v-")).count();
            if (catalog != 2) throw new AssertionError("Duplicate canonical catalog entries: "+catalog);
            var journal = (RegistryJournal)store;
            var inbox = (RegistrationInbox)store;
            var registrationIds = new HashSet<UUID>();
            for (String origin : ORIGINS) {
                UUID id = registration(journal,inbox,origin);
                if (!registrationIds.add(id)) throw new AssertionError("Duplicate registration identity");
                var q = journal.qualification(id).orElseThrow();
                var confirmation = journal.confirmation(id).orElseThrow();
                var published = journal.latest(id).orElseThrow();
                if (!q.state().equals("PENDING_CONFIRMATION") || !confirmation.qualification().equals(q.id())
                        || !published.state().equals("PUBLISHED"))
                    throw new AssertionError(origin+" incomplete governed lifecycle");
                var targets = JsonParser.parseString(q.evidence()).getAsJsonObject()
                        .getAsJsonObject("identity").getAsJsonArray("targets");
                if (targets.size()!=3 || !targets.asList().stream().map(JsonElement::getAsJsonObject)
                        .map(target -> target.get("category").getAsString())
                        .collect(java.util.stream.Collectors.toSet())
                        .equals(Set.of("CAPABILITY","PARAMETER","OUTPUT")))
                    throw new AssertionError(origin+" incomplete canonical targets");
                for (var entry : targets) {
                    var target = entry.getAsJsonObject();
                    String expected = switch (target.get("category").getAsString()) {
                        case "CAPABILITY" -> CAPABILITY;
                        case "PARAMETER" -> INPUT;
                        case "OUTPUT" -> OUTPUT;
                        default -> throw new AssertionError("Unexpected association category");
                    };
                    if (!expected.equals(target.get("canonical").getAsString()))
                        throw new AssertionError(origin+" mismatched canonical target "+target);
                }
            }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            if (usesHumanReviewer()) org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
            var search = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            var restricted = security.authenticate(RegistrationCheck.token(key,"restricted","restricted",
                    "discovery:read describe:read"),UUID.randomUUID());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                var request = new DiscoveryService.Request(store.current().metadata().composition(),
                        CAPABILITY,16,List.of(),List.of(),Set.of(),true,null);
                var offerings = discovery.search(search,request,UUID.randomUUID()).conditional();
                if (offerings.size()!=4 || offerings.stream().map(DiscoveryService.Candidate::provider).distinct().count()!=4
                        || offerings.stream().map(DiscoveryService.Candidate::offering).distinct().count()!=4
                        || offerings.stream().map(DiscoveryService.Candidate::contract).distinct().count()!=4
                        || offerings.stream().map(DiscoveryService.Candidate::binding).distinct().count()!=4)
                    throw new AssertionError("Four distinct provider offerings unavailable: "+offerings);
                for (var offering : offerings) {
                    if (!CAPABILITY.equals(offering.capability())
                            || !Set.copyOf(PROVIDERS.values()).contains(offering.provider()))
                        throw new AssertionError("Wrong provider or canonical meaning: "+offering);
                    String sourcePrefix = switch (offering.provider()) {
                        case "native" -> "urn:fixture:native:";
                        case "api" -> SOURCES.get("OPENAPI") + ":published:";
                        case "mcp" -> SOURCES.get("MCP") + ":published:";
                        case "a2a" -> SOURCES.get("A2A") + ":published:";
                        default -> throw new AssertionError("Unexpected provider");
                    };
                    if (!offering.offering().startsWith(sourcePrefix)
                            || !offering.contract().startsWith(sourcePrefix)
                            || !offering.binding().startsWith(sourcePrefix))
                        throw new AssertionError("Provider source identity mismatch: "+offering);
                    var detail = discovery.describe(search,DiscoveryService.Kind.OFFERING,
                            offering.offering(),UUID.randomUUID());
                    if (!offering.offering().equals(detail.iri()) || !offering.contract().equals(detail.contract()))
                        throw new AssertionError("Describe mismatch: "+offering.offering());
                    String expectedProtocol = switch (offering.provider()) {
                        case "native", "api" -> "REST";
                        case "mcp" -> "MCP";
                        case "a2a" -> "A2A";
                        default -> throw new AssertionError("Unexpected provider");
                    };
                    if (offering.technical()==null || offering.technical().protocol()==null
                            || !offering.technical().protocol().endsWith("/"+expectedProtocol))
                        throw new AssertionError("Protocol mismatch: "+offering.provider());
                    System.out.println("FOUR-ORIGIN OFFERING provider="+offering.provider()+" offering="+offering.offering()
                            +" contract="+offering.contract()+" binding="+offering.binding()
                            +" protocol="+offering.technical().protocol());
                }
                var limited = discovery.search(restricted,request,UUID.randomUUID()).conditional();
                if (limited.size()!=1 || !limited.getFirst().provider().equals("native"))
                    throw new AssertionError("Restricted consumer visibility: "+limited);
                for (var hidden : offerings) if (!hidden.provider().equals("native")) {
                    try {
                        discovery.describe(restricted,DiscoveryService.Kind.OFFERING,
                                hidden.offering(),UUID.randomUUID());
                        throw new AssertionError("Restricted Describe exposed "+hidden.offering());
                    } catch (IllegalArgumentException expected) { /* Exact source grant is absent. */ }
                }
                for (String origin : List.of("OPENAPI","MCP","A2A")) {
                    String provider = PROVIDERS.get(origin);
                    String client = origin.toLowerCase(Locale.ROOT) + "-restricted";
                    var sourceConsumer = security.authenticate(RegistrationCheck.token(key,client,client,
                            "discovery:read describe:read"),UUID.randomUUID());
                    var visible = discovery.search(sourceConsumer,request,UUID.randomUUID()).conditional();
                    if (visible.size()!=1 || !provider.equals(visible.getFirst().provider()))
                        throw new AssertionError(client+" source visibility "+visible);
                    for (var offering : offerings) {
                        try {
                            var detail = discovery.describe(sourceConsumer,DiscoveryService.Kind.OFFERING,
                                    offering.offering(),UUID.randomUUID());
                            if (!provider.equals(offering.provider()) || !offering.offering().equals(detail.iri()))
                                throw new AssertionError(client+" described foreign offering");
                        } catch (IllegalArgumentException denied) {
                            if (provider.equals(offering.provider())) throw denied;
                        }
                    }
                    System.out.println("FOUR-ORIGIN SOURCE-SCOPED client="+client+" provider="+provider);
                }
                System.out.println("FOUR-ORIGIN VERIFIED reopened offerings=4 restricted=1 catalogBefore=2 catalogAfter="+catalog);
            }
        }
    }

    private static void negative(Path dir) throws Exception {
        var installation = new Installation(dir);
        var originalOfferings = publishedOfferings(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var distinct = new EnterpriseSemanticCatalog.Definition("urn:fixture:work:","ArchiveInternalWork",
                EnterpriseSemanticCatalog.Kind.CAPABILITY,"archive internal work",
                "Preserve a completed internal work record for later retrieval.",null,null);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var steward = security.authenticate(RegistrationCheck.token(key,"steward","steward",
                    "registry:read registry:declaration"),UUID.randomUUID());
            var catalog = new EnterpriseSemanticCatalog(store,security);
            var base = store.current().id();
            catalog.resolve(steward,base,distinct,new EnterpriseSemanticCatalog.Adjudication(
                    EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,null,null,Set.of(),
                    "Archiving a completed record has a different business result from coordinating work.",
                    new EnterpriseSemanticCatalog.NoveltyEvidence(base,distinct,
                            "Preserve completed work records.","Return an archived record identifier.",
                            "Records retention context.","Does not coordinate a work sequence.",
                            Set.of(),Set.of(),Set.of())),null,UUID.randomUUID());
            if (catalog.find(steward,store.current().id(),CAPABILITY,UUID.randomUUID()).isEmpty()
                    || catalog.find(steward,store.current().id(),distinct.iri(),UUID.randomUUID()).isEmpty())
                throw new AssertionError("Distinct business meanings were merged");
            System.out.println("FOUR-ORIGIN DISTINCT meaning="+distinct.iri()+" catalogAfterDistinct="
                    +store.current().active().stream().filter(graph ->
                    graph.startsWith("urn:karabakom:enterprise:vocabulary:v-")).count());
        }
        var source = new Gson().fromJson(Files.readString(dir.resolve("openapi-source.json")),ContractSource.class);
        String original = Files.readString(dir.resolve("openapi.json"));
        String ambiguous = original.replace("OrchestrateInternalWork", "InternalWork")
                .replace("Orchestrate internal work", "Coordinate or archive internal work")
                .replace("Coordinate a governed internal work sequence.",
                        "Coordinate internal work or archive its completed record.");
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var assessor = security.applicationAssessor();
            var contract = new org.karabakom.integration.OpenApiAdapter().normalizeContract(
                    source,"1",ambiguous.getBytes(StandardCharsets.UTF_8));
            var assessment = new EnglishCatalogAssessment().assessTechnical(store,assessor,security,
                    contract,UUID.randomUUID());
            var capabilityDecisions = assessment.decisions().stream().filter(decision ->
                    decision.selector().category().name().equals("CAPABILITY"))
                    .toList();
            if (capabilityDecisions.size()!=1 || capabilityDecisions.getFirst().outcome()
                    != org.karabakom.engine.matching.DeterministicMatching.Outcome.AMBIGUOUS)
                throw new AssertionError("Expected ambiguous capability association: "+capabilityDecisions);
            capabilityDecisions.forEach(decision -> System.out.println("FOUR-ORIGIN NEGATIVE-MATCH outcome="+decision.outcome()
                            +" reason="+decision.reason()+" proposals="+decision.proposals().size()
                            +" conflicts="+decision.rejected().size()));
        }
        UUID registration;
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"api-client","api",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            registration = service.submitOpenApi(provider,source,UUID.randomUUID(),"1","shared-semantic-triage",
                    ambiguous.getBytes(StandardCharsets.UTF_8),UUID.randomUUID()).receipt().registrationId();
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            String state = registry.qualifyTechnical(provider,registration,UUID.randomUUID());
            if (!state.equals("EXCEPTION_TRIAGE")) throw new AssertionError("Ambiguous meaning was not private: "+state);
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var q = ((RegistryJournal)store).qualification(registration).orElseThrow();
            if (!q.state().equals("EXCEPTION_TRIAGE") || ((RegistryJournal)store).confirmation(registration).isPresent())
                throw new AssertionError("Triage gained confirmation");
            System.out.println("FOUR-ORIGIN TRIAGE registration="+registration+" state="+q.state()
                    +" evidence="+q.evidence());
        }
        String distinctDocument = original.replace("OrchestrateInternalWork", "ArchiveInternalWork")
                .replace("Orchestrate internal work", "Archive internal work")
                .replace("Coordinate a governed internal work sequence.",
                        "Preserve a completed internal work record for later retrieval.");
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var contract = new org.karabakom.integration.OpenApiAdapter().normalizeContract(
                    source,"1",distinctDocument.getBytes(StandardCharsets.UTF_8));
            var assessment = new EnglishCatalogAssessment().assessTechnical(store,
                    security.applicationAssessor(),security,contract,UUID.randomUUID());
            var capability = assessment.decisions().stream().filter(decision ->
                    decision.selector().category().name().equals("CAPABILITY")).toList();
            if (capability.size()!=1 || capability.getFirst().outcome()
                    == org.karabakom.engine.matching.DeterministicMatching.Outcome.STRONG_EVIDENCE
                    && capability.getFirst().proposals().stream().anyMatch(proposal ->
                            CAPABILITY.equals(proposal.concept())))
                throw new AssertionError("Distinct archive meaning merged into orchestration: "+capability);
            System.out.println("FOUR-ORIGIN DISTINCT-MATCH outcome="+capability.getFirst().outcome()
                    +" proposals="+capability.getFirst().proposals().stream().map(p -> p.concept()).toList());
        }
        UUID distinctRegistration;
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"api-client","api",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            distinctRegistration = service.submitOpenApi(provider,source,UUID.randomUUID(),"1",
                    "shared-distinct-meaning",distinctDocument.getBytes(StandardCharsets.UTF_8),
                    UUID.randomUUID()).receipt().registrationId();
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            String state = registry.qualifyTechnical(provider,distinctRegistration,UUID.randomUUID());
            if (!Set.of("PENDING_CONFIRMATION","EXCEPTION_TRIAGE").contains(state))
                throw new AssertionError("Distinct meaning published unexpectedly: "+state);
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var q = ((RegistryJournal)store).qualification(distinctRegistration).orElseThrow();
            if (q.state().equals("PENDING_CONFIRMATION")) {
                var targets = JsonParser.parseString(q.evidence()).getAsJsonObject()
                        .getAsJsonObject("identity").getAsJsonArray("targets");
                var capabilities = targets.asList().stream().map(JsonElement::getAsJsonObject)
                        .filter(target -> "CAPABILITY".equals(target.get("category").getAsString()))
                        .map(target -> target.get("canonical").getAsString()).toList();
                if (!capabilities.equals(List.of(distinct.iri())))
                    throw new AssertionError("Distinct registration merged: "+capabilities);
            }
            if (((RegistryJournal)store).confirmation(distinctRegistration).isPresent())
                throw new AssertionError("Distinct private registration gained confirmation");
            System.out.println("FOUR-ORIGIN DISTINCT-REGISTRATION registration="+distinctRegistration
                    +" state="+q.state());
        }
        if (!publishedOfferings(dir).equals(originalOfferings))
            throw new AssertionError("Triage changed the four published offering identities");
    }

    private static Set<String> publishedOfferings(Path dir) throws Exception {
        var offerings = visibleOfferings(dir);
        if (offerings.size()!=4) throw new AssertionError("Expected four published offerings: "+offerings);
        return offerings;
    }

    private static Set<String> visibleOfferings(Path dir) throws Exception {
        return visibleOfferings(dir,CAPABILITY);
    }

    private static Set<String> visibleOfferings(Path dir,String capability) throws Exception {
        return visibleCandidates(dir,capability).stream().map(DiscoveryService.Candidate::offering)
                .collect(java.util.stream.Collectors.toSet());
    }

    private static Set<String> visibleContracts(Path dir) throws Exception {
        return visibleCandidates(dir,CAPABILITY).stream().map(DiscoveryService.Candidate::contract)
                .collect(java.util.stream.Collectors.toSet());
    }

    private static List<DiscoveryService.Candidate> visibleCandidates(Path dir,String capability) throws Exception {
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
            var search = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60),registry)) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                var request = new DiscoveryService.Request(store.current().metadata().composition(),
                        capability,16,List.of(),List.of(),Set.of(),true,null);
                var response = discovery.search(search,request,UUID.randomUUID());
                var visible = new java.util.ArrayList<DiscoveryService.Candidate>(response.compatible());
                visible.addAll(response.conditional());
                return List.copyOf(visible);
            }
        }
    }

    private static void unchanged(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var before = new TreeMap<String,List<String>>();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            for (String origin : ORIGINS) {
                UUID id = registration(journal,(RegistrationInbox)store,origin);
                var q = journal.qualification(id).orElseThrow();
                var c = journal.confirmation(id).orElseThrow();
                var p = journal.latest(id).orElseThrow();
                before.put(origin,List.of(id.toString(),q.id().toString(),
                        JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString(),
                        c.id().toString(),p.id().toString()));
            }
        }
        Set<String> originalOfferings = publishedOfferings(dir);
        for (String origin : ORIGINS) {
            try (var service = RegistrationService.open(dir)) {
                String providerName = PROVIDERS.get(origin);
                var provider = service.authenticate(RegistrationCheck.token(key,providerName+"-client",providerName,
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                UUID id = UUID.fromString(before.get(origin).getFirst());
                String state = origin.equals("NATIVE") ? registry.qualifyNative(provider,id,UUID.randomUUID())
                        : registry.qualifyTechnical(provider,id,UUID.randomUUID());
                if (!"PUBLISHED".equals(state)) throw new AssertionError(origin+" unchanged state "+state);
            }
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                UUID id = UUID.fromString(before.get(origin).getFirst());
                var q = journal.qualification(id).orElseThrow();
                var c = journal.confirmation(id).orElseThrow();
                var p = journal.latest(id).orElseThrow();
                var after = List.of(id.toString(),q.id().toString(),
                        JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString(),
                        c.id().toString(),p.id().toString());
                if (!before.get(origin).equals(after))
                    throw new AssertionError(origin+" unchanged lifecycle changed "+before.get(origin)+" -> "+after);
                System.out.println("FOUR-ORIGIN UNCHANGED origin="+origin+" registration="+id+
                        " qualification="+q.id()+" digest="+after.get(2)+" confirmation="+c.id()+
                        " publication="+p.id());
            }
        }
        if (!publishedOfferings(dir).equals(originalOfferings) || catalogCount(installation)!=2)
            throw new AssertionError("Unchanged qualification changed semantic publication");
    }

    private static void availability(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            if (usesHumanReviewer()) org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            var policy = new org.karabakom.setup.RuntimePolicy(true,2,1,16,16,8,8,64,4096,10,60);
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),policy)) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                String composition = store.current().metadata().composition();
                var all = new DiscoveryService.Request(composition,CAPABILITY,16,List.of(),List.of(),Set.of(),true,null);
                var live = new DiscoveryService.Request(composition,CAPABILITY,16,List.of(),List.of(),Set.of(),false,null);
                var offerings = discovery.search(consumer,all,UUID.randomUUID()).conditional();
                if (offerings.size()!=4 || !discovery.search(consumer,live,UUID.randomUUID()).conditional().isEmpty())
                    throw new AssertionError("Initial availability differs from semantic publication");
                var nativeOffering = offerings.stream().filter(row -> row.provider().equals("native")).findFirst().orElseThrow();
                var provider = security.authenticate(RegistrationCheck.token(key,"native-client","native",
                        "runtime:register runtime:heartbeat runtime:deregister"),UUID.randomUUID());
                var first = new RuntimeInstance("replica-one",composition,nativeOffering.asset(),
                        Set.of(nativeOffering.offering()),Set.of(nativeOffering.binding()));
                var second = new RuntimeInstance("replica-two",composition,nativeOffering.asset(),
                        Set.of(nativeOffering.offering()),Set.of(nativeOffering.binding()));
                var leaseOne = runtime.register(provider,first,UUID.randomUUID());
                if (!leaseOne.generation().equals(runtime.register(provider,first,UUID.randomUUID()).generation()))
                    throw new AssertionError("Identical instance replay changed generation");
                var leaseTwo = runtime.register(provider,second,UUID.randomUUID());
                if (leaseOne.generation().equals(leaseTwo.generation())
                        || runtime.lookup("native",nativeOffering.asset(),nativeOffering.offering(),nativeOffering.binding()).size()!=2)
                    throw new AssertionError("Independent replicas share lease identity");
                if (discovery.search(consumer,live,UUID.randomUUID()).conditional().stream()
                        .filter(row -> row.provider().equals("native")).count()!=1)
                    throw new AssertionError("Replicas duplicated semantic offering");
                runtime.renew(provider,first.instanceId(),leaseOne.generation(),UUID.randomUUID());
                Thread.sleep(2300);
                if (!runtime.lookup("native",nativeOffering.asset(),nativeOffering.offering(),nativeOffering.binding()).isEmpty()
                        || !discovery.search(consumer,live,UUID.randomUUID()).conditional().isEmpty()
                        || discovery.search(consumer,all,UUID.randomUUID()).conditional().size()!=4
                        || store.current().active().stream().filter(graph ->
                                graph.startsWith("urn:karabakom:enterprise:vocabulary:v-")).count()!=2)
                    throw new AssertionError("Expiration changed semantic publication or availability");
                System.out.println("FOUR-ORIGIN AVAILABILITY provider=native replicas=2 generations="+
                        leaseOne.generation()+","+leaseTwo.generation()+" expired=true published=4 catalog=2");
            }
        }
    }

    private record ReplayInput(UUID original, String origin, String composition, String key,
            String revision, UUID attempt, byte[] document, ContractSource source,
            UUID qualification, UUID confirmation, UUID publication, String digest) {}

    private static void replay(Path dir, boolean exactOnly) throws Exception {
        var installation = new Installation(dir);
        var inputs = new LinkedHashMap<String,ReplayInput>();
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        Set<String> initialOfferings = publishedOfferings(dir);
        Set<String> initialContracts = visibleContracts(dir);
        if (initialContracts.size()!=4) throw new AssertionError("Expected four distinct semantic contracts");
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var inbox = (RegistrationInbox)store;
            for (String origin : ORIGINS) {
                UUID id = registration(journal,inbox,origin);
                var envelope = inbox.envelope(id).orElseThrow();
                var q = journal.qualification(id).orElseThrow();
                var c = journal.confirmation(id).orElseThrow();
                var p = journal.latest(id).orElseThrow();
                if (origin.equals("NATIVE")) {
                    var packet = inbox.pending(id).orElseThrow().packet();
                    inputs.put(origin,new ReplayInput(id,origin,packet.composition(),packet.key(),"1",null,
                            Base64.getDecoder().decode(packet.payloadBase64()),null,q.id(),c.id(),p.id(),
                            JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString()));
                } else {
                    var technical = inbox.requireTechnical(id).registration();
                    var source = new Gson().fromJson(technical.configuration(),ContractSource.class);
                    inputs.put(origin,new ReplayInput(id,origin,envelope.composition(),technical.key(),
                            technical.revision(),technical.attempt(),Files.readAllBytes(dir.resolve(
                                    origin.toLowerCase(Locale.ROOT)+".json")),source,q.id(),c.id(),p.id(),
                            JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString()));
                }
            }
        }
        for (var input : inputs.values()) {
            String origin = input.origin();
            String providerName = PROVIDERS.get(origin);
            try (var service = RegistrationService.open(dir)) {
                var provider = service.authenticate(RegistrationCheck.token(key,providerName+"-client",providerName,
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                RegistrationService.Submission replay = origin.equals("NATIVE")
                        ? service.submit(provider,"1",input.composition(),input.key(),input.document(),UUID.randomUUID())
                        : service.submitTechnical(provider,input.source(),input.attempt(),input.revision(),
                                input.key(),input.document(),UUID.randomUUID());
                if (replay.created() || !input.original().equals(replay.receipt().registrationId()))
                    throw new AssertionError(origin+" exact submission created a registration");
                System.out.println("FOUR-ORIGIN EXACT-REPLAY origin="+origin+" registration="+input.original()+
                        " qualification="+input.qualification()+" digest="+input.digest()+
                        " confirmation="+input.confirmation()+" publication="+input.publication());
            }
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                if (!journal.qualification(input.original()).orElseThrow().id().equals(input.qualification())
                        || !journal.confirmation(input.original()).orElseThrow().id().equals(input.confirmation())
                        || !journal.latest(input.original()).orElseThrow().id().equals(input.publication()))
                    throw new AssertionError(origin+" replay changed governance evidence");
            }
        }
        if (exactOnly) {
            if (!publishedOfferings(dir).equals(initialOfferings) || !visibleContracts(dir).equals(initialContracts)
                    || catalogCount(installation)!=2)
                throw new AssertionError("Exact replay changed publication or catalog");
            return;
        }
        var nativeInput = inputs.get("NATIVE");
        UUID nativeEquivalent;
        UUID nativeHead;
        UUID nativeReuseDecision;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) { nativeHead = store.current().id(); }
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"native-client","native",
                    "registration:submit registration:read registration:context:read"),UUID.randomUUID());
            var acquired = service.submit(provider,"1",nativeInput.composition(),
                    "equivalent-native",nativeInput.document(),UUID.randomUUID());
            nativeEquivalent = acquired.receipt().registrationId();
            if (!acquired.created() || nativeEquivalent.equals(nativeInput.original()))
                throw new AssertionError("Native equivalent acquisition did not get independent receipt");
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            var state = registry.qualifyNative(provider,nativeEquivalent,UUID.randomUUID());
            if (!"PUBLISHED".equals(state))
                throw new AssertionError("Native equivalent acquisition did not reuse publication: "+state);
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var confirmation = journal.confirmation(nativeEquivalent).orElseThrow();
            var decision = journal.latest(nativeEquivalent).orElseThrow();
            nativeReuseDecision = decision.id();
            if (!store.current().id().equals(nativeHead)
                    || !confirmation.id().equals(nativeInput.confirmation())
                    || !decision.state().equals("PUBLISHED")
                    || !decision.actor().equals("REUSED_CONFIRMATION")
                    || !decision.evidence().equals(confirmation.id().toString())
                    || !journal.latest(nativeInput.original()).orElseThrow().id().equals(nativeInput.publication()))
                throw new AssertionError("Native equivalent acquisition changed governed publication");
            System.out.println("FOUR-ORIGIN EQUIVALENT origin=NATIVE registration="+nativeEquivalent
                    +" qualification="+journal.qualification(nativeEquivalent).orElseThrow().id()
                    +" reusedConfirmation="+confirmation.id()+" reuseDecision="+decision.id());
        }
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"native-client","native",
                    "registration:submit registration:read registration:context:read"),UUID.randomUUID());
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            if (!"PUBLISHED".equals(registry.qualifyNative(provider,nativeEquivalent,UUID.randomUUID())))
                throw new AssertionError("Native equivalent restart did not reuse confirmation");
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            if (!journal.latest(nativeEquivalent).orElseThrow().id().equals(nativeReuseDecision)
                    || !journal.confirmation(nativeEquivalent).orElseThrow().id().equals(nativeInput.confirmation())
                    || !store.current().id().equals(nativeHead))
                throw new AssertionError("Native equivalent restart changed governance evidence");
        }
        String originalText = new String(nativeInput.document(),StandardCharsets.UTF_8);
        String conflictingText = originalText.replace("Coordinate a governed internal work sequence.",
                "Archive a governed internal work sequence.");
        if (conflictingText.equals(originalText)) throw new AssertionError("Native conflict fixture was unchanged");
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"native-client","native",
                    "registration:submit registration:read registration:context:read"),UUID.randomUUID());
            try {
                service.submit(provider,"1",nativeInput.composition(),"conflicting-native",
                        conflictingText.getBytes(StandardCharsets.UTF_8),UUID.randomUUID());
                throw new AssertionError("Conflicting immutable Native content was admitted");
            } catch (IllegalArgumentException rejected) {
                if (!"IMMUTABLE_REVISION_CONFLICT".equals(rejected.getMessage())) throw rejected;
                System.out.println("FOUR-ORIGIN CONFLICT-REJECTED origin=NATIVE");
            }
        }
        if (!publishedOfferings(dir).equals(initialOfferings) || !visibleContracts(dir).equals(initialContracts)
                || catalogCount(installation)!=2)
            throw new AssertionError("Exact replay changed publication or catalog");
        for (String origin : List.of("OPENAPI","MCP","A2A")) {
            var input = inputs.get(origin);
            String providerName = PROVIDERS.get(origin);
            UUID headBefore;
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) { headBefore = store.current().id(); }
            UUID equivalent;
            try (var service = RegistrationService.open(dir)) {
                var provider = service.authenticate(RegistrationCheck.token(key,providerName+"-client",providerName,
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                var acquired = service.submitTechnical(provider,input.source(),UUID.randomUUID(),input.revision(),
                        "equivalent-"+origin.toLowerCase(Locale.ROOT),input.document(),UUID.randomUUID());
                UUID id = acquired.receipt().registrationId();
                equivalent = id;
                if (!acquired.created() || id.equals(input.original()))
                    throw new AssertionError(origin+" independent acquisition reused registration identity");
                if (origin.equals("A2A")) service.supplementA2a(provider,id,"OrchestrateInternalWork",
                        UUID.randomUUID(),Files.readAllBytes(dir.resolve("a2a-supplement.json")),UUID.randomUUID());
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                String state = registry.qualifyTechnical(provider,id,UUID.randomUUID());
                if (!"PUBLISHED".equals(state)) throw new AssertionError(origin+" equivalent acquisition "+state);
                System.out.println("FOUR-ORIGIN EQUIVALENT origin="+origin+" original="+input.original()+
                        " registration="+id+" state="+state);
            }
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                var q = journal.qualification(equivalent).orElseThrow();
                var c = journal.confirmation(equivalent).orElseThrow();
                var p = journal.latest(equivalent).orElseThrow();
                if (!store.current().id().equals(headBefore) || q.id().equals(input.qualification())
                        || !c.id().equals(input.confirmation()) || !p.state().equals("PUBLISHED")
                        || !p.actor().equals("REUSED_CONFIRMATION")
                        || !p.evidence().equals(c.id().toString())
                        || !journal.latest(input.original()).orElseThrow().id().equals(input.publication()))
                    throw new AssertionError(origin+" equivalent acquisition did not reuse governance evidence");
                System.out.println("FOUR-ORIGIN EQUIVALENT-EVIDENCE origin="+origin+
                        " qualification="+q.id()+" reusedConfirmation="+c.id()+
                        " reusedPublication="+input.publication()+" reuseDecision="+p.id()+
                        " snapshot="+headBefore);
            }
        }
        if (!publishedOfferings(dir).equals(initialOfferings) || !visibleContracts(dir).equals(initialContracts)
                || catalogCount(installation)!=2)
            throw new AssertionError("Equivalent acquisition duplicated semantic publication");
        String configuration = Files.readString(dir.resolve("karabakom.yaml"));
        String reviewerLine = configuration.lines().filter(line -> line.startsWith("        reviewer: {"))
                .findFirst().orElseThrow();
        String disabledReviewer = reviewerLine.replace(",'registry:approve'", "");
        if (disabledReviewer.equals(reviewerLine)) throw new AssertionError("Reviewer invalidation fixture unchanged");
        UUID invalidated;
        Files.writeString(dir.resolve("karabakom.yaml"),configuration.replace(reviewerLine,disabledReviewer));
        try {
            try (var service = RegistrationService.open(dir)) {
                var provider = service.authenticate(RegistrationCheck.token(key,"native-client","native",
                        "registration:submit registration:read registration:context:read"),UUID.randomUUID());
                invalidated = service.submit(provider,"1",nativeInput.composition(),"invalidated-native",
                        nativeInput.document(),UUID.randomUUID()).receipt().registrationId();
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                if ("PUBLISHED".equals(registry.qualifyNative(provider,invalidated,UUID.randomUUID())))
                    throw new AssertionError("Invalidated reviewer evidence reactivated Native publication");
            }
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                if (journal.confirmation(invalidated).isPresent()
                        || journal.latest(invalidated).filter(d -> d.state().equals("PUBLISHED")).isPresent()
                        || !store.current().id().equals(nativeHead))
                    throw new AssertionError("Invalidated Native evidence changed publication");
            }
            System.out.println("FOUR-ORIGIN INVALIDATED-REUSE-REJECTED origin=NATIVE");
        } finally { Files.writeString(dir.resolve("karabakom.yaml"),configuration); }
        if (!"C".equals(System.getenv("AR72_BATCH")) && !"H".equals(System.getenv("AR72_BATCH")))
                try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var before = store.current();
            var active = new TreeSet<>(before.active());
            int retired = 0;
            for (String graph : before.active()) {
                var definition = store.definition(graph);
                try {
                    if (definition.listSubjects().toList().stream().anyMatch(subject ->
                            subject.getURI() != null && subject.getURI().startsWith("urn:fixture:native:"))) {
                        active.remove(graph);
                        retired++;
                    }
                } finally { definition.close(); }
            }
            if (retired == 0) throw new AssertionError("Inactive membership fixture found no Native graphs");
            var inactive = store.commit(before.id(),Map.of(),active,before.references()).snapshot();
            if (!journal.latest(nativeInput.original()).orElseThrow().state().equals("PUBLISHED"))
                throw new AssertionError("Inactive fixture erased Native publication history");
            try {
                journal.reusePublishedTechnical(nativeEquivalent,nativeInput.original(),inactive.id(),() -> {});
                throw new AssertionError("Inactive Native publication evidence was reused");
            } catch (IllegalStateException rejected) {
                if (!"CONFIRMATION_STALE".equals(rejected.getMessage())) throw rejected;
            }
            System.out.println("FOUR-ORIGIN INACTIVE-REUSE-REJECTED origin=NATIVE removedGraphs="+retired);
        }
    }

    private static byte[] nativeSuccessor(byte[] original, String suffix, boolean distinct) {
        String packet = new String(original,StandardCharsets.UTF_8);
        for (String name : List.of("asset1","offer1","contract1","iface1","spec1","binding1",
                "op","endpoint","inputSelector","outputSelector","cap","in","out","role")) {
            String next = name.endsWith("1") ? name.substring(0,name.length()-1)+suffix : name+suffix;
            packet = packet.replace("<urn:fixture:native:"+name+">","<urn:fixture:native:"+next+">");
        }
        packet = packet.lines().map(line -> line.contains("core/versionIdentifier")
                ? line.replace("\"1\"","\""+suffix+"\"") : line)
                .collect(java.util.stream.Collectors.joining("\n","","\n"));
        packet = packet.replace("https://provider.example","https://provider.example/v"+suffix);
        if (distinct) packet = packet.replace("OrchestrateInternalWork","ArchiveInternalWork")
                .replace("Coordinate a governed internal work sequence.",
                        "Preserve a completed internal work record for later retrieval.");
        return packet.getBytes(StandardCharsets.UTF_8);
    }

    private static void nativeSuccessors(Path dir) throws Exception {
        boolean supersession = "1".equals(System.getenv("D40_SUPERSESSION_CHECK"));
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        UUID original;
        byte[] packet;
        UUID originalQualification;
        String originalDigest;
        String originalEvidence;
        Set<String> originalGraphs;
        Set<String> originalMembers;
        UUID originalConfirmation;
        UUID originalPublication;
        String composition;
        Set<String> originalMeanings;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            original = registration(journal,(RegistrationInbox)store,"NATIVE");
            packet = Base64.getDecoder().decode(((RegistrationInbox)store).pending(original).orElseThrow()
                    .packet().payloadBase64());
            var qualification = journal.qualification(original).orElseThrow();
            originalQualification = qualification.id();
            originalDigest = JsonParser.parseString(qualification.evidence()).getAsJsonObject()
                    .get("digest").getAsString();
            originalEvidence = qualification.evidence();
            originalGraphs = Set.copyOf(store.current().active());
            originalMembers = Set.copyOf(journal.activePublicationMembers(original,store.current().id()));
            originalConfirmation = journal.confirmation(original).orElseThrow().id();
            originalPublication = journal.latest(original).orElseThrow().id();
            composition = store.current().metadata().composition();
            originalMeanings = JsonParser.parseString(qualification.evidence()).getAsJsonObject()
                    .getAsJsonObject("identity").getAsJsonArray("targets").asList().stream()
                    .map(JsonElement::getAsJsonObject).map(target -> target.get("canonical").getAsString())
                    .collect(java.util.stream.Collectors.toSet());
        }
        var originalDefinitions = canonicalDefinitions(installation);
        var originalNativeDefinitions = nativeDefinitions(installation);
        var originalOfferings = visibleOfferings(dir);
        UUID previousQualification = originalQualification;
        String previousDigest = originalDigest;
        UUID previousConfirmation = originalConfirmation;
        for (String suffix : List.of("2","3")) {
            boolean distinct = suffix.equals("3");
            if (distinct) {
                var definition = new EnterpriseSemanticCatalog.Definition("urn:fixture:work:",
                        "ArchiveInternalWork",EnterpriseSemanticCatalog.Kind.CAPABILITY,
                        "archive internal work","Preserve a completed internal work record for later retrieval.",
                        null,null);
                try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                    var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
                    var steward = security.authenticate(RegistrationCheck.token(key,"steward","steward",
                            "registry:read registry:declaration"),UUID.randomUUID());
                    var catalog = new EnterpriseSemanticCatalog(store,security);
                    UUID base = store.current().id();
                    catalog.resolve(steward,base,definition,new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,null,null,Set.of(),
                            "Archiving a completed record has a different result from coordinating work.",
                            new EnterpriseSemanticCatalog.NoveltyEvidence(base,definition,
                                    "Preserve completed work records.","Return an archived record identifier.",
                                    "Records retention context.","Does not coordinate a work sequence.",
                                    Set.of(),Set.of(),Set.of())),null,UUID.randomUUID());
                }
            }
            var before = visibleOfferings(dir);
            var archiveBefore = visibleOfferings(dir,"urn:fixture:work:ArchiveInternalWork");
            var beforeNativeDefinitions = nativeDefinitions(installation);
            byte[] successorPacket = nativeSuccessor(packet,suffix,distinct);
            UUID successor;
            try (var service = RegistrationService.open(dir)) {
                var provider = service.authenticate(RegistrationCheck.token(key,"native-client","native",
                        "registration:submit registration:read registration:context:read"),UUID.randomUUID());
                var admitted = service.submit(provider,"1",composition,
                        "native-successor-"+suffix,successorPacket,UUID.randomUUID());
                successor = admitted.receipt().registrationId();
                if (!admitted.created() || successor.equals(original))
                    throw new AssertionError("Native successor did not get a new registration");
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                service.declare(provider,successor,supersession ? "REPLACE" : "COEXIST",
                        original,originalPublication,null,UUID.randomUUID());
                if (!"PENDING_CONFIRMATION".equals(registry.qualifyNative(provider,successor,UUID.randomUUID())))
                    throw new AssertionError("Native successor was not independently qualified");
            }
            if (!visibleOfferings(dir).equals(before)
                    || !visibleOfferings(dir,"urn:fixture:work:ArchiveInternalWork").equals(archiveBefore))
                throw new AssertionError("Unconfirmed Native successor appeared in Discovery");
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                var qualification = journal.qualification(successor).orElseThrow();
                String digest = JsonParser.parseString(qualification.evidence()).getAsJsonObject()
                        .get("digest").getAsString();
                var targets = JsonParser.parseString(qualification.evidence()).getAsJsonObject()
                        .getAsJsonObject("identity").getAsJsonArray("targets");
                String expectedMeaning = "urn:fixture:work:"+
                        (distinct ? "ArchiveInternalWork" : "OrchestrateInternalWork");
                if (targets.asList().stream().map(JsonElement::getAsJsonObject)
                        .filter(target -> "CAPABILITY".equals(target.get("category").getAsString()))
                        .noneMatch(target -> expectedMeaning.equals(target.get("canonical").getAsString())))
                    throw new AssertionError("Native successor associated with wrong canonical meaning: "+targets);
                var meanings = targets.asList().stream().map(JsonElement::getAsJsonObject)
                        .map(target -> target.get("canonical").getAsString())
                        .collect(java.util.stream.Collectors.toSet());
                if (distinct ? !meanings.containsAll(Set.of(expectedMeaning,INPUT,OUTPUT))
                        || meanings.contains(CAPABILITY) || meanings.size()!=3
                        : !meanings.equals(originalMeanings))
                    throw new AssertionError("Native successor canonical identity reuse or separation failed: "+meanings);
                if (qualification.id().equals(originalQualification) || digest.equals(originalDigest)
                        || qualification.id().equals(previousQualification) || digest.equals(previousDigest)
                        || journal.confirmation(successor).isPresent())
                    throw new AssertionError("Native successor reused previous evidence");
                var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
                org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                try {
                    registry.confirmNative(reviewer,successor,previousQualification,previousDigest,UUID.randomUUID());
                    throw new AssertionError("Previous Native confirmation was accepted");
                } catch (IllegalArgumentException | IllegalStateException rejected) {
                    System.out.println("NATIVE SUCCESSOR OLD-CONFIRMATION-REJECTED revision="+suffix);
                }
                var published = (RegistryJournal.Decision)(supersession
                        ? registry.confirmReplacing(reviewer,successor,qualification.id(),digest,
                                original,originalPublication,UUID.randomUUID())
                        : registry.confirmNative(reviewer,successor,qualification.id(),digest,UUID.randomUUID()));
                if (supersession && !published.equals(registry.confirmReplacing(reviewer,successor,
                        qualification.id(),digest,original,originalPublication,UUID.randomUUID())))
                    throw new AssertionError("Native replacement replay changed the decision");
                if (!"PUBLISHED".equals(published.state())
                        || journal.confirmation(successor).orElseThrow().id().equals(previousConfirmation)
                        || !journal.confirmation(original).orElseThrow().id().equals(originalConfirmation)
                        || !journal.qualification(original).orElseThrow().id().equals(originalQualification)
                        || !journal.latest(original).orElseThrow().id().equals(originalPublication))
                    throw new AssertionError("Native successor governance or predecessor changed");
                previousQualification = qualification.id();
                previousDigest = digest;
                previousConfirmation = journal.confirmation(successor).orElseThrow().id();
                System.out.println("NATIVE SUCCESSOR-PUBLISHED revision="+suffix+" registration="+successor+
                        " qualification="+qualification.id()+" confirmation="+
                        journal.confirmation(successor).orElseThrow().id()+" publication="+published.id());
            }
            var after = visibleOfferings(dir);
            var archiveAfter = visibleOfferings(dir,"urn:fixture:work:ArchiveInternalWork");
            if (supersession) {
                if (after.size()!=before.size() || after.equals(before) || archiveAfter.size()!=archiveBefore.size())
                    throw new AssertionError("Native supersession discovery eligibility "+after);
                try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                    var journal = (RegistryJournal)store;
                    var oldOfferings = new java.util.HashSet<>(before);
                    oldOfferings.retainAll(originalMembers);
                    if (oldOfferings.isEmpty() || !java.util.Collections.disjoint(oldOfferings,after)
                            || !store.current().active().containsAll(originalGraphs)
                            || !originalEvidence.equals(journal.qualification(original).orElseThrow().evidence())
                            || !journal.confirmation(original).orElseThrow().id().equals(originalConfirmation)
                            || !journal.latest(original).orElseThrow().id().equals(originalPublication)
                            || !journal.superseded(original)
                            || !journal.activePublicationMembers(original,store.current().id()).isEmpty())
                        throw new AssertionError("Native predecessor remained current");
                }
                System.out.println("D40_SUPERSESSION origin=NATIVE discovery=PASS predecessor=INELIGIBLE history=RETAINED");
                return;
            }
            if (distinct ? !after.equals(before) || archiveAfter.size()!=archiveBefore.size()+1
                    || !archiveAfter.containsAll(archiveBefore) || catalogCount(installation)!=3
                    : after.size()!=before.size()+1 || !after.containsAll(before)
                    || !archiveAfter.equals(archiveBefore) || catalogCount(installation)!=2)
                throw new AssertionError("Native successor did not preserve independently active offerings");
            if (!after.containsAll(originalOfferings))
                throw new AssertionError("Native successor removed unrelated offerings");
            if (!canonicalDefinitions(installation).entrySet().containsAll(originalDefinitions.entrySet()))
                throw new AssertionError("Native successor changed canonical history");
            if (!nativeDefinitions(installation).entrySet().containsAll(originalNativeDefinitions.entrySet()))
                throw new AssertionError("Native successor changed predecessor definitions");
            if (!nativeDefinitions(installation).entrySet().containsAll(beforeNativeDefinitions.entrySet()))
                throw new AssertionError("Native successor changed an independently active revision");
            System.out.println("NATIVE SUCCESSOR revision="+suffix+" meaning="+
                    (distinct ? "ArchiveInternalWork" : "OrchestrateInternalWork")+
                    " before="+before+" after="+after+" archive="+archiveAfter);
            if ("1".equals(System.getenv("D40_CONCURRENT_CHECK"))) return;
        }
    }

    private static void batchB(Path dir) throws Exception {
        boolean supersession = "1".equals(System.getenv("D40_SUPERSESSION_CHECK"));
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        for (String origin : List.of("OPENAPI","MCP","A2A")) {
            String providerName = PROVIDERS.get(origin);
            Set<String> before = visibleOfferings(dir);
            UUID oldId;
            UUID oldPublication;
            UUID oldQualification;
            String oldDigest;
            String oldEvidence;
            Set<String> oldGraphs;
            Set<String> oldMembers;
            RegistrationInbox.TechnicalRegistration old;
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                var pending = ((RegistrationInbox)store).technicalRetry(
                        "https://identity.example.org/machines",providerName,"packaged").orElseThrow();
                oldId = pending.id();
                oldPublication = journal.latest(oldId).orElseThrow().id();
                old = pending.registration();
                var q = journal.qualification(oldId).orElseThrow();
                oldQualification = q.id();
                oldDigest = JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
                oldEvidence = q.evidence();
                oldGraphs = Set.copyOf(store.current().active());
                oldMembers = Set.copyOf(journal.activePublicationMembers(oldId,store.current().id()));
            }
            var source = new Gson().fromJson(old.configuration(),ContractSource.class);
            String document = Files.readString(dir.resolve(origin.toLowerCase(Locale.ROOT)+".json"));
            String revision = old.revision();
            if (origin.equals("OPENAPI")) {
                document = document.replace("\"version\":\"1\"","\"version\":\"2\"")
                        .replace("https://provider.example","https://provider.example/v2");
                revision = "2";
            } else if (origin.equals("MCP")) {
                document = document.replace("Coordinate a governed internal work sequence.",
                        "Coordinate a governed internal work sequence with updated transport behavior.");
            } else {
                document = document.replace("\"version\":\"7\"","\"version\":\"8\"")
                        .replace("Coordinate governed work","Coordinate governed work with updated transport behavior");
                revision = "8";
            }
            UUID successor;
            try (var service = RegistrationService.open(dir)) {
                var provider = service.authenticate(RegistrationCheck.token(key,providerName+"-client",providerName,
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                var result = service.submitTechnical(provider,source,UUID.randomUUID(),revision,
                        "technical-revision-"+origin.toLowerCase(Locale.ROOT),
                        document.getBytes(StandardCharsets.UTF_8),UUID.randomUUID());
                successor = result.receipt().registrationId();
                if (!result.created() || successor.equals(oldId)) throw new AssertionError(origin+" revision not admitted");
                if (origin.equals("A2A")) service.supplementA2a(provider,successor,"OrchestrateInternalWork",
                        UUID.randomUUID(),Files.readAllBytes(dir.resolve("a2a-supplement.json")),UUID.randomUUID());
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                service.declare(provider,successor,supersession ? "REPLACE" : "COEXIST",
                        oldId,oldPublication,null,UUID.randomUUID());
                String state = registry.qualifyTechnical(provider,successor,UUID.randomUUID());
                if (!"PENDING_CONFIRMATION".equals(state)) throw new AssertionError(origin+" revision "+state);
            }
            UUID newQualification;
            String newDigest;
            if (!visibleOfferings(dir).equals(before))
                throw new AssertionError(origin+" pending revision became discoverable");
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                var q = journal.qualification(successor).orElseThrow();
                newQualification = q.id();
                newDigest = JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
                if (newQualification.equals(oldQualification) || newDigest.equals(oldDigest)
                        || journal.confirmation(successor).isPresent())
                    throw new AssertionError(origin+" material revision reused obsolete confirmation");
                var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
                org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                try {
                    registry.confirmNative(reviewer,successor,oldQualification,oldDigest,UUID.randomUUID());
                    throw new AssertionError(origin+" old confirmation bound to successor");
                } catch (IllegalArgumentException | IllegalStateException rejected) {
                    System.out.println("FOUR-ORIGIN REVISION-REJECTED-OLD origin="+origin);
                }
                var result = (RegistryJournal.Decision)(supersession
                        ? registry.confirmReplacing(reviewer,successor,newQualification,newDigest,
                                oldId,oldPublication,UUID.randomUUID())
                        : registry.confirmNative(reviewer,successor,newQualification,newDigest,UUID.randomUUID()));
                if (!"PUBLISHED".equals(result.state())) throw new AssertionError(origin+" revision not published");
                if (supersession && !result.equals(registry.confirmReplacing(reviewer,successor,
                        newQualification,newDigest,oldId,oldPublication,UUID.randomUUID())))
                    throw new AssertionError(origin+" replacement replay changed the decision");
                System.out.println("FOUR-ORIGIN REVISION origin="+origin+" old="+oldId+
                        " oldQualification="+oldQualification+" oldDigest="+oldDigest+
                        " successor="+successor+" qualification="+newQualification+" digest="+newDigest+
                        " confirmation="+journal.confirmation(successor).orElseThrow().id()+
                        " publication="+result.id());
            }
            Set<String> after = visibleOfferings(dir);
            if (supersession) {
                if (after.size()!=before.size() || after.equals(before))
                    throw new AssertionError(origin+" supersession discovery eligibility before="+before+" after="+after);
                try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                    var journal = (RegistryJournal)store;
                    var oldOfferings = new java.util.HashSet<>(before);
                    oldOfferings.retainAll(oldMembers);
                    if (oldOfferings.isEmpty() || !java.util.Collections.disjoint(oldOfferings,after)
                            || !store.current().active().containsAll(oldGraphs)
                            || !oldEvidence.equals(journal.qualification(oldId).orElseThrow().evidence())
                            || !journal.latest(oldId).orElseThrow().id().equals(oldPublication)
                            || !journal.superseded(oldId)
                            || !journal.activePublicationMembers(oldId,store.current().id()).isEmpty())
                        throw new AssertionError(origin+" predecessor remained current");
                }
                System.out.println("D40_SUPERSESSION origin="+origin+" discovery=PASS predecessor=INELIGIBLE history=RETAINED");
                continue;
            }
            if (after.size()!=before.size()+1 || !after.containsAll(before))
                throw new AssertionError(origin+" successor did not preserve existing offerings: "+after);
            System.out.println("FOUR-ORIGIN TECHNICAL-SUCCESSOR origin="+origin+
                    " predecessorActive=true before="+before+" after="+after);
        }
        if (supersession || "1".equals(System.getenv("D40_CONCURRENT_CHECK"))) return;
        String archive = "urn:fixture:work:ArchiveInternalWork";
        Set<String> before = visibleOfferings(dir);
        var distinct = new EnterpriseSemanticCatalog.Definition("urn:fixture:work:","ArchiveInternalWork",
                EnterpriseSemanticCatalog.Kind.CAPABILITY,"archive internal work",
                "Preserve a completed internal work record for later retrieval.",null,null);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var steward = security.authenticate(RegistrationCheck.token(key,"steward","steward",
                    "registry:read registry:declaration"),UUID.randomUUID());
            var catalog = new EnterpriseSemanticCatalog(store,security);
            UUID base = store.current().id();
            catalog.resolve(steward,base,distinct,new EnterpriseSemanticCatalog.Adjudication(
                    EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,null,null,Set.of(),
                    "Archiving a completed record has a different business result from coordinating work.",
                    new EnterpriseSemanticCatalog.NoveltyEvidence(base,distinct,
                            "Preserve completed work records.","Return an archived record identifier.",
                            "Records retention context.","Does not coordinate a work sequence.",
                            Set.of(),Set.of(),Set.of())),null,UUID.randomUUID());
        }
        for (String origin : List.of("OPENAPI","MCP","A2A")) {
            String name = origin.toLowerCase(Locale.ROOT);
            String original = Files.readString(dir.resolve(name+".json"));
            String document = original.replace("OrchestrateInternalWork","ArchiveInternalWork")
                    .replace("Orchestrate internal work","Archive internal work")
                    .replace("Coordinate a governed internal work sequence.",
                            "Preserve a completed internal work record for later retrieval.");
            String revision = origin.equals("OPENAPI") ? "3" : origin.equals("A2A") ? "9" : "2026-07-28";
            if (origin.equals("OPENAPI")) document = document.replace("\"version\":\"1\"","\"version\":\"3\"");
            if (origin.equals("A2A")) document = document.replace("\"version\":\"7\"","\"version\":\"9\"");
            var source = new Gson().fromJson(Files.readString(dir.resolve(name+"-source.json")),ContractSource.class);
            UUID baseline;
            UUID publication;
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                baseline = store.technicalRetry("https://identity.example.org/machines",
                        PROVIDERS.get(origin),"packaged").orElseThrow().id();
                publication = store.latest(baseline).orElseThrow().id();
            }
            UUID registration;
            try (var service = RegistrationService.open(dir)) {
                String providerName = PROVIDERS.get(origin);
                var provider = service.authenticate(RegistrationCheck.token(key,providerName+"-client",providerName,
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                var admitted = service.submitTechnical(provider,source,UUID.randomUUID(),revision,
                        "semantic-revision-"+name,document.getBytes(StandardCharsets.UTF_8),UUID.randomUUID());
                registration = admitted.receipt().registrationId();
                if (origin.equals("A2A")) service.supplementA2a(provider,registration,"ArchiveInternalWork",
                        UUID.randomUUID(),Files.readString(dir.resolve("a2a-supplement.json"))
                                .replace("OrchestrateInternalWork","ArchiveInternalWork")
                                .getBytes(StandardCharsets.UTF_8),UUID.randomUUID());
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                service.declare(provider,registration,"COEXIST",baseline,publication,null,UUID.randomUUID());
                if (!"PENDING_CONFIRMATION".equals(registry.qualifyTechnical(provider,registration,UUID.randomUUID())))
                    throw new AssertionError(origin+" distinct semantic revision did not await confirmation");
            }
            if (!visibleOfferings(dir).equals(before)) throw new AssertionError(origin+" unconfirmed distinct meaning escaped");
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                var q = journal.qualification(registration).orElseThrow();
                var evidence = JsonParser.parseString(q.evidence()).getAsJsonObject();
                var targets = evidence.getAsJsonObject("identity").getAsJsonArray("targets");
                if (targets.asList().stream().map(JsonElement::getAsJsonObject).filter(target ->
                        "CAPABILITY".equals(target.get("category").getAsString()))
                        .noneMatch(target -> archive.equals(target.get("canonical").getAsString())))
                    throw new AssertionError(origin+" distinct meaning merged with orchestration");
                var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                var published = (RegistryJournal.Decision)registry.confirmNative(reviewer,registration,q.id(),
                        evidence.get("digest").getAsString(),UUID.randomUUID());
                if (!"PUBLISHED".equals(published.state())) throw new AssertionError(origin+" distinct meaning not published");
                System.out.println("FOUR-ORIGIN SEMANTIC-REVISION origin="+origin+" registration="+registration+
                        " qualification="+q.id()+" digest="+evidence.get("digest").getAsString()+
                        " confirmation="+journal.confirmation(registration).orElseThrow().id()+
                        " publication="+published.id()+" canonical="+archive);
            }
            Set<String> archived = visibleOfferings(dir,archive);
            if (!visibleOfferings(dir).equals(before) || archived.size()!=List.of("OPENAPI","MCP","A2A").indexOf(origin)+1
                    || catalogCount(installation)!=3)
                throw new AssertionError(origin+" distinct semantic publication changed unrelated offerings or catalog");
            System.out.println("FOUR-ORIGIN SEMANTIC-VISIBILITY origin="+origin+
                    " archiveOfferings="+archived+" unrelatedOfferings="+before.size()+" catalog=3");
        }
    }

    private static void batchC(Path dir) throws Exception {
        var installation = new Installation(dir);
        var canonicalBefore = canonicalDefinitions(installation);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var candidates = visibleCandidates(dir,CAPABILITY);
        Set<String> before = candidates.stream().map(DiscoveryService.Candidate::offering)
                .collect(java.util.stream.Collectors.toSet());
        var nativeOffering = candidates.stream().filter(row -> row.provider().equals("native"))
                .findFirst().orElseThrow(() -> new AssertionError("Native candidate missing: "+candidates));
        UUID nativeId;
        UUID equivalent;
        UUID publication;
        UUID confirmation;
        String composition;
        UUID withdrawal;
        byte[] originalBytes;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            nativeId = ((RegistrationInbox)store).retry(
                    "https://identity.example.org/machines","native","packaged").orElseThrow().id();
            var intake = ((RegistrationInbox)store).pending(nativeId).orElseThrow().packet();
            originalBytes = Base64.getDecoder().decode(intake.payloadBase64());
            composition = intake.composition();
            equivalent = ((RegistrationInbox)store).retry(
                    "https://identity.example.org/machines","native","equivalent-native").orElseThrow().id();
            publication = journal.latest(nativeId).orElseThrow().id();
            confirmation = journal.confirmation(nativeId).orElseThrow().id();
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var provider = security.authenticate(RegistrationCheck.token(key,"native-client","native",
                    "runtime:register"),UUID.randomUUID());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var pin = new RuntimeInstance("withdrawal-pin",store.current().metadata().composition(),
                        nativeOffering.asset(),Set.of(nativeOffering.offering()),Set.of(nativeOffering.binding()));
                runtime.register(provider,pin,UUID.randomUUID());
                if (runtime.lookup("native",nativeOffering.asset(),nativeOffering.offering(),nativeOffering.binding()).isEmpty())
                    throw new AssertionError("Runtime pin was not eligible before withdrawal");
                var withdrawer = security.authenticate(RegistrationCheck.token(key,"withdrawer","withdrawer",
                        "registry:withdraw"),UUID.randomUUID());
                var denied = security.authenticate(RegistrationCheck.token(key,"native-client","native",
                        "registration:submit"),UUID.randomUUID());
                try { registry.withdraw(denied,nativeId,"urn:fixture:native:offer1",
                        "provider retirement",UUID.randomUUID()); throw new AssertionError("Unauthorized withdrawal succeeded"); }
                catch (SecurityException expected) { /* authorization boundary */ }
                var result = (RegistryJournal.Decision)registry.withdraw(withdrawer,nativeId,
                        "urn:fixture:native:offer1","provider retirement",UUID.randomUUID());
                if (!"WITHDRAWN".equals(result.state())) throw new AssertionError("Withdrawal did not retire offering");
                withdrawal = result.id();
                if (!runtime.lookup("native",nativeOffering.asset(),nativeOffering.offering(),nativeOffering.binding()).isEmpty())
                    throw new AssertionError("Withdrawn runtime pin remained eligible");
            }
            System.out.println("FOUR-ORIGIN WITHDRAW origin=NATIVE registration="+nativeId+
                    " equivalent="+equivalent+" publication="+publication+" withdrawal="+withdrawal);
        }
        var after = visibleOfferings(dir);
        var expected = new HashSet<>(before);
        expected.remove("urn:fixture:native:offer1");
        if (!after.equals(expected) || !canonicalDefinitions(installation).equals(canonicalBefore))
            throw new AssertionError("Withdrawal changed unrelated offerings or canonical concepts");
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            if (!journal.latest(nativeId).orElseThrow().id().equals(publication)
                    || !journal.latest(equivalent).orElseThrow().state().equals("PUBLISHED")
                    || !journal.confirmation(nativeId).orElseThrow().id().equals(confirmation)
                    || journal.inspect(nativeId).recent().stream().noneMatch(d -> d.id().equals(withdrawal)))
                throw new AssertionError("Historical publication or withdrawal evidence unavailable");
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            if (!registry.execute(reviewer,Operation.READ,nativeId,null,UUID.randomUUID())
                    .toString().contains(withdrawal.toString()))
                throw new AssertionError("Authorized Registry inspection lost withdrawal evidence");
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                try { discovery.describe(consumer,DiscoveryService.Kind.OFFERING,
                        nativeOffering.offering(),UUID.randomUUID());
                    throw new AssertionError("Withdrawn offering remained describable"); }
                catch (IllegalArgumentException expectedFailure) { /* no active source publication */ }
                if (!runtime.lookup("native",nativeOffering.asset(),nativeOffering.offering(),nativeOffering.binding()).isEmpty())
                    throw new AssertionError("Reopened runtime pin became eligible");
            }
            var withdrawer = security.authenticate(RegistrationCheck.token(key,"withdrawer","withdrawer",
                    "registry:withdraw"),UUID.randomUUID());
            try { registry.withdraw(withdrawer,equivalent,"urn:fixture:native:offer1",
                    "provider retirement",UUID.randomUUID()); throw new AssertionError("Equivalent replay withdrew publication"); }
            catch (IllegalStateException expectedFailure) {
                if (!"PLAN_MISMATCH".equals(expectedFailure.getMessage())) throw expectedFailure;
            }
        }
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"native-client","native",
                    "registration:submit registration:read registration:context:read"),UUID.randomUUID());
            var replay = service.submit(provider,"1",composition,"packaged",originalBytes,UUID.randomUUID());
            if (replay.created() || !replay.receipt().registrationId().equals(nativeId))
                throw new AssertionError("Exact replay changed withdrawn registration");
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            try {
                if ("PUBLISHED".equals(registry.qualifyNative(provider,equivalent,UUID.randomUUID())))
                    throw new AssertionError("Equivalent replay reactivated withdrawal");
            } catch (IllegalStateException stale) {
                if (!"QUALIFICATION_STALE".equals(stale.getMessage())) throw stale;
            }
        }
        if (!visibleOfferings(dir).equals(expected)) throw new AssertionError("Reopen reactivated withdrawn offering");
    }

    private static void batchE(Path dir) throws Exception { batchE(dir,List.of("OPENAPI", "MCP", "A2A")); }

    private static void batchE(Path dir,List<String> origins) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        for (String origin : origins) {
            String providerName = PROVIDERS.get(origin);
            var candidate = visibleCandidates(dir,CAPABILITY).stream()
                    .filter(row -> row.provider().equals(providerName)).findFirst().orElseThrow();
            var before = visibleOfferings(dir);
            var canonical = canonicalDefinitions(installation);
            UUID original;
            UUID equivalent;
            UUID publication;
            UUID confirmation;
            UUID withdrawal;
            Set<String> members;
            ContractSource source;
            UUID attempt;
            String revision;
            String intakeKey;
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                var inbox = (RegistrationInbox)store;
                var ids = journal.list(Optional.empty(),row -> origin.equals(row.origin()));
                original = ids.stream().filter(id -> journal.latest(id)
                        .filter(decision -> !decision.actor().equals("REUSED_CONFIRMATION")).isPresent())
                        .findFirst().orElseThrow();
                equivalent = ids.stream().filter(id -> !id.equals(original)).findFirst().orElseThrow();
                publication = journal.latest(original).orElseThrow().id();
                confirmation = journal.confirmation(original).orElseThrow().id();
                var technical = inbox.requireTechnical(original).registration();
                source = new Gson().fromJson(technical.configuration(),ContractSource.class);
                attempt = technical.attempt();
                revision = technical.revision();
                intakeKey = technical.key();
                if (!journal.confirmation(equivalent).orElseThrow().id().equals(confirmation))
                    throw new AssertionError(origin+" equivalent did not reuse original confirmation");
                var evidence = JsonParser.parseString(journal.qualification(original).orElseThrow().evidence())
                        .getAsJsonObject().getAsJsonObject("publication");
                byte[] triples = evidence.get("triples").getAsString().getBytes(StandardCharsets.UTF_8);
                var compiled = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
                try {
                    org.apache.jena.riot.RDFDataMgr.read(compiled,new java.io.ByteArrayInputStream(triples),
                            org.apache.jena.riot.Lang.NTRIPLES);
                    var selected = new TreeSet<String>();
                    compiled.listSubjects().forEachRemaining(subject -> {
                        if (subject.getURI() != null) selected.add(subject.getURI());
                    });
                    members = Set.copyOf(selected);
                } finally { compiled.close(); }
                if (members.size() < 2 || !members.containsAll(Set.of(candidate.offering(),candidate.binding())))
                    throw new AssertionError(origin+" invalid publication member evidence");
                var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var withdrawer = security.authenticate(RegistrationCheck.token(key,"withdrawer","withdrawer",
                        "registry:withdraw"),UUID.randomUUID());
                var denied = security.authenticate(RegistrationCheck.token(key,providerName+"-client",providerName,
                        "registration:submit"),UUID.randomUUID());
                var provider = security.authenticate(RegistrationCheck.token(key,providerName+"-client",providerName,
                        "runtime:register"),UUID.randomUUID());
                try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                        new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                    runtime.register(provider,new RuntimeInstance(origin.toLowerCase(Locale.ROOT)+"-withdrawal-pin",
                            store.current().metadata().composition(),candidate.asset(),
                            Set.of(candidate.offering()),Set.of(candidate.binding())),UUID.randomUUID());
                    if (runtime.lookup(providerName,candidate.asset(),candidate.offering(),candidate.binding()).isEmpty())
                        throw new AssertionError(origin+" runtime pin unavailable before withdrawal");
                    try { registry.withdrawImported(denied,original,store.current().id(),members,
                            "provider retirement",UUID.randomUUID());
                        throw new AssertionError(origin+" unauthorized withdrawal succeeded");
                    } catch (SecurityException expected) { /* authorization boundary */ }
                    try { registry.withdrawImported(withdrawer,equivalent,store.current().id(),members,
                            "provider retirement",UUID.randomUUID());
                        throw new AssertionError(origin+" equivalent receipt withdrew original");
                    } catch (IllegalStateException expected) { /* reuse receipt cannot retire membership */ }
                    var outcome = (RegistryJournal.Decision)registry.withdrawImported(withdrawer,original,
                            store.current().id(),members,"provider retirement",UUID.randomUUID());
                    if (!outcome.state().equals("WITHDRAWN")) throw new AssertionError(origin+" withdrawal failed");
                    withdrawal = outcome.id();
                    if (!runtime.lookup(providerName,candidate.asset(),candidate.offering(),candidate.binding()).isEmpty())
                        throw new AssertionError(origin+" withdrawn runtime pin eligible");
                }
            }
            var expected = new HashSet<>(before);
            expected.remove(candidate.offering());
            if (!visibleOfferings(dir).equals(expected) || !canonicalDefinitions(installation).equals(canonical))
                throw new AssertionError(origin+" changed unrelated offerings or canonical concepts");
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                if (!journal.latest(original).orElseThrow().id().equals(publication)
                        || !journal.confirmation(original).orElseThrow().id().equals(confirmation)
                        || journal.inspect(original).recent().stream().noneMatch(row -> row.id().equals(withdrawal))
                        || !journal.publishedTechnicalRegistrations(Set.of(SOURCES.get(origin)),256,
                                System.nanoTime()+2_000_000_000L).isEmpty())
                    throw new AssertionError(origin+" historical evidence or active source membership incorrect");
                var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                if (!registry.execute(reviewer,Operation.READ,original,null,UUID.randomUUID())
                        .toString().contains(withdrawal.toString()))
                    throw new AssertionError(origin+" operator history unavailable");
                var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                        "discovery:read describe:read"),UUID.randomUUID());
                try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                        new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                    var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                            installation.discoveryPolicy().orElseThrow(),registry);
                    var sourceConsumer = security.authenticate(RegistrationCheck.token(key,
                            origin.toLowerCase(Locale.ROOT)+"-restricted",origin.toLowerCase(Locale.ROOT)+"-restricted",
                            "discovery:read describe:read"),UUID.randomUUID());
                    var request = new DiscoveryService.Request(store.current().metadata().composition(),CAPABILITY,
                            16,List.of(),List.of(),Set.of(),true,null);
                    if (discovery.search(sourceConsumer,request,UUID.randomUUID()).conditional().stream()
                            .anyMatch(row -> row.offering().equals(candidate.offering())))
                        throw new AssertionError(origin+" source-scoped Discovery restored withdrawn offering");
                    try { discovery.describe(consumer,DiscoveryService.Kind.OFFERING,
                            candidate.offering(),UUID.randomUUID());
                        throw new AssertionError(origin+" withdrawn offering describable after reopen");
                    } catch (IllegalArgumentException expectedFailure) { /* retired membership */ }
                    try { discovery.describe(sourceConsumer,DiscoveryService.Kind.OFFERING,
                            candidate.offering(),UUID.randomUUID());
                        throw new AssertionError(origin+" source-scoped Describe restored withdrawn offering");
                    } catch (IllegalArgumentException | SecurityException expectedFailure) { /* retired membership */ }
                    if (!runtime.lookup(providerName,candidate.asset(),candidate.offering(),candidate.binding()).isEmpty())
                        throw new AssertionError(origin+" withdrawn runtime pin eligible");
                }
            }
            try (var service = RegistrationService.open(dir)) {
                var provider = service.authenticate(RegistrationCheck.token(key,providerName+"-client",providerName,
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                var replay = service.submitTechnical(provider,source,attempt,revision,intakeKey,
                        Files.readAllBytes(dir.resolve(origin.toLowerCase(Locale.ROOT)+".json")),UUID.randomUUID());
                if (replay.created() || !replay.receipt().registrationId().equals(original))
                    throw new AssertionError(origin+" historical submission replay changed receipt");
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                try {
                    if ("PUBLISHED".equals(registry.qualifyTechnical(provider,equivalent,UUID.randomUUID())))
                        throw new AssertionError(origin+" historical reuse restored withdrawal");
                } catch (IllegalStateException stale) {
                    if (!Set.of("QUALIFICATION_STALE","CONFIRMATION_STALE").contains(stale.getMessage())) throw stale;
                }
            }
            if (!visibleOfferings(dir).equals(expected))
                throw new AssertionError(origin+" replay restored withdrawn offering");
            System.out.println("FOUR-ORIGIN ACQUIRED-WITHDRAW origin="+origin+" original="+original+
                    " equivalent="+equivalent+" publication="+publication+" withdrawal="+withdrawal+
                    " members="+members.size());
        }
    }

    private static UUID submitReturnHttp(Path dir,String origin,String composition,
            ContractSource source,String revision,byte[] document,RSAKey key) throws Exception {
        int port;
        try (var socket = new java.net.ServerSocket(0,1,InetAddress.getLoopbackAddress())) {
            port = socket.getLocalPort();
        }
        var server = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                "-Xmx3g","-cp",System.getProperty("java.class.path"),"RegistrationCheck","--serve",
                dir.toString(),Integer.toString(port),"https")
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .redirectOutput(ProcessBuilder.Redirect.INHERIT).start();
        try {
            System.setProperty("javax.net.ssl.trustStore",System.getenv("SDK_CHECK_TRUST"));
            System.setProperty("javax.net.ssl.trustStorePassword",Files.readString(
                    Path.of(System.getenv("KARABAKOM_TLS_PASSWORD_FILE"))));
            var client = HttpClient.newHttpClient();
            var base = URI.create("https://127.0.0.1:"+port);
            boolean ready = false;
            for (int attempt=0;attempt<1200 && server.isAlive();attempt++) {
                try {
                    var response = client.send(HttpRequest.newBuilder(base.resolve("/api/v1/registration-context"))
                            .GET().build(),HttpResponse.BodyHandlers.discarding());
                    if (response.statusCode()==401) { ready=true; break; }
                } catch (java.io.IOException starting) { Thread.sleep(100); }
            }
            if (!ready) throw new AssertionError("Packaged Server unavailable");
            String providerName = PROVIDERS.get(origin);
            var request = HttpRequest.newBuilder(base.resolve(origin.equals("NATIVE")
                    ? "/api/v1/registrations" : "/api/v1/registrations/"+origin.toLowerCase(Locale.ROOT)))
                    .header("Authorization","Bearer "+RegistrationCheck.token(key,providerName+"-client",
                            providerName,"registration:submit registration:read registration:context:read "
                                    +"integration:write integration:read"));
            if (origin.equals("NATIVE")) request.header("Content-Type","application/n-quads")
                    .header("Registration-Version","1").header("Ontology-Composition",composition)
                    .header("Idempotency-Key","reactivate-native")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(document));
            else {
                var fields = new JsonObject();
                fields.add("source",new Gson().toJsonTree(source));
                fields.addProperty("attempt",UUID.randomUUID().toString());
                fields.addProperty("revision",revision);
                fields.addProperty("key","reactivate-"+origin.toLowerCase(Locale.ROOT));
                fields.addProperty("documentBase64",Base64.getEncoder().encodeToString(document));
                request.header("Content-Type","application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(fields.toString(),StandardCharsets.UTF_8));
            }
            var response = client.send(request.build(),HttpResponse.BodyHandlers.ofString());
            if (response.statusCode()!=202)
                throw new AssertionError(origin+" successor HTTP intake "+response.statusCode()+" "+response.body());
            var receipt = JsonParser.parseString(response.body()).getAsJsonObject();
            if (!"PRIVATE_QUALIFICATION".equals(receipt.get("status").getAsString()))
                throw new AssertionError(origin+" successor HTTP qualification "+receipt);
            if (origin.equals("A2A")) {
                var supplement = new JsonObject();
                supplement.addProperty("registration",receipt.get("registrationId").getAsString());
                supplement.addProperty("skillId","OrchestrateInternalWork");
                supplement.addProperty("attempt",UUID.randomUUID().toString());
                supplement.addProperty("documentBase64",Base64.getEncoder().encodeToString(
                        Files.readAllBytes(dir.resolve("a2a-supplement.json"))));
                var supplemented = client.send(HttpRequest.newBuilder(base.resolve(
                        "/api/v1/registrations/a2a/supplement"))
                        .header("Authorization","Bearer "+RegistrationCheck.token(key,"a2a-client","a2a",
                                "registration:submit registration:read integration:write integration:read"))
                        .header("Content-Type","application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(supplement.toString(),StandardCharsets.UTF_8))
                        .build(),HttpResponse.BodyHandlers.ofString());
                if (supplemented.statusCode()!=202 || !"PENDING_CONFIRMATION".equals(
                        JsonParser.parseString(supplemented.body()).getAsJsonObject().get("state").getAsString()))
                    throw new AssertionError("A2A successor supplement "+supplemented.statusCode()+" "+
                            supplemented.body());
            }
            return UUID.fromString(receipt.get("registrationId").getAsString());
        } finally {
            server.destroy();
            if (!server.waitFor(15,java.util.concurrent.TimeUnit.SECONDS)) server.destroyForcibly();
        }
    }

    private static Set<String> publishedOfferings(String qualificationEvidence) {
        var triples = JsonParser.parseString(qualificationEvidence).getAsJsonObject()
                .getAsJsonObject("publication").get("triples").getAsString();
        var model = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
        try {
            org.apache.jena.riot.RDFDataMgr.read(model,new java.io.ByteArrayInputStream(
                    triples.getBytes(StandardCharsets.UTF_8)),org.apache.jena.riot.Lang.NTRIPLES);
            return model.listSubjectsWithProperty(model.getProperty(
                    "https://karabakom.org/karabakom/ontology/capability/providerDeclaration"))
                    .toList().stream().map(org.apache.jena.rdf.model.Resource::getURI)
                    .collect(java.util.stream.Collectors.toSet());
        } finally { model.close(); }
    }

    private static void batchH(Path dir,String origin) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        String providerName = PROVIDERS.get(origin);
        UUID original;
        UUID oldConfirmation;
        UUID oldPublication;
        UUID oldQualification;
        String oldDigest;
        String oldQualificationEvidence;
        Set<String> oldOfferings;
        String composition;
        byte[] document;
        ContractSource source = null;
        String revision = "1";
        var canonical = canonicalDefinitions(installation);
        var before = visibleOfferings(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var inbox = (RegistrationInbox)store;
            original = origin.equals("NATIVE") ? registration(journal,inbox,origin)
                    : journal.list(Optional.empty(),row -> origin.equals(row.origin())).stream()
                            .filter(id -> journal.latest(id).filter(decision ->
                                    !decision.actor().equals("REUSED_CONFIRMATION")).isPresent())
                            .findFirst().orElseThrow();
            oldConfirmation = journal.confirmation(original).orElseThrow().id();
            oldPublication = journal.latest(original).orElseThrow().id();
            var oldEvidence = journal.qualification(original).orElseThrow();
            oldQualification = oldEvidence.id();
            oldQualificationEvidence = oldEvidence.evidence();
            oldOfferings = publishedOfferings(oldQualificationEvidence);
            oldDigest = JsonParser.parseString(oldEvidence.evidence()).getAsJsonObject()
                    .get("digest").getAsString();
            composition = inbox.envelope(original).orElseThrow().composition();
            if (origin.equals("NATIVE")) document = Base64.getDecoder().decode(
                    inbox.pending(original).orElseThrow().packet().payloadBase64());
            else {
                var technical = inbox.requireTechnical(original).registration();
                source = new Gson().fromJson(technical.configuration(),ContractSource.class);
                revision = technical.revision();
                document = Files.readAllBytes(dir.resolve(origin.toLowerCase(Locale.ROOT)+".json"));
            }
            if (!journal.activePublicationMembers(original,store.current().id()).isEmpty())
                throw new AssertionError(origin+" predecessor still active");
        }
        if (origin.equals("NATIVE")) {
            String changed = new String(document,StandardCharsets.UTF_8)
                    .replaceAll("<urn:fixture:native:([^>]+)>","<urn:fixture:native:$1R>");
            document = changed.getBytes(StandardCharsets.UTF_8);
        } else {
            String changed = new String(document,StandardCharsets.UTF_8);
            if (origin.equals("OPENAPI")) {
                changed = changed.replace("\"version\":\"1\"","\"version\":\"2\"")
                        .replace("https://provider.example","https://provider.example/v2");
                revision = "2";
            } else if (origin.equals("MCP")) {
                changed = changed.replace("Coordinate a governed internal work sequence.",
                        "Coordinate a governed internal work sequence with updated transport behavior.");
            } else {
                changed = changed.replace("\"version\":\"7\"","\"version\":\"8\"")
                        .replace("Coordinate governed work","Coordinate governed work with updated transport behavior");
                revision = "8";
            }
            if (changed.equals(new String(document,StandardCharsets.UTF_8)))
                throw new AssertionError(origin+" deliberate revision unchanged");
            document = changed.getBytes(StandardCharsets.UTF_8);
        }
        UUID fresh = submitReturnHttp(dir,origin,composition,source,revision,document,key);
        if (fresh.equals(original)) throw new AssertionError(origin+" deliberate registration reused historical receipt");
        String state;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            state = ((RegistryJournal)store).qualification(fresh).orElseThrow().state();
        }
        if (!"PENDING_CONFIRMATION".equals(state)) try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            throw new AssertionError(origin+" reactivation qualification: "+state+" "+
                    ((RegistryJournal)store).qualification(fresh).orElseThrow().evidence());
        }
        if (!visibleOfferings(dir).equals(before))
            throw new AssertionError(origin+" unconfirmed reactivation became discoverable");
        UUID confirmation;
        UUID publication;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var q = journal.qualification(fresh).orElseThrow();
            var evidence = JsonParser.parseString(q.evidence()).getAsJsonObject();
            var targets = evidence.getAsJsonObject("identity").getAsJsonArray("targets").asList().stream()
                    .map(JsonElement::getAsJsonObject).map(row -> row.get("canonical").getAsString())
                    .collect(java.util.stream.Collectors.toSet());
            if (!targets.equals(Set.of(CAPABILITY,INPUT,OUTPUT)))
                throw new AssertionError(origin+" successor changed canonical targets: "+targets);
            if (journal.confirmation(fresh).isPresent())
                throw new AssertionError(origin+" inherited historical confirmation");
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            try {
                registry.confirmNative(reviewer,fresh,oldQualification,oldDigest,UUID.randomUUID());
                throw new AssertionError(origin+" historical confirmation authorized reactivation");
            } catch (IllegalArgumentException | IllegalStateException expected) { /* exact new qualification required */ }
            try {
                registry.confirmNative(reviewer,fresh,q.id(),oldDigest,UUID.randomUUID());
                throw new AssertionError(origin+" historical digest authorized reactivation");
            } catch (IllegalArgumentException | IllegalStateException expected) { /* exact new digest required */ }
            var decision = (RegistryJournal.Decision)registry.confirmNative(reviewer,fresh,q.id(),
                    evidence.get("digest").getAsString(),UUID.randomUUID());
            if (!decision.state().equals("PUBLISHED")) throw new AssertionError(origin+" reactivation not published");
            confirmation = journal.confirmation(fresh).orElseThrow().id();
            publication = decision.id();
            if (confirmation.equals(oldConfirmation) || publication.equals(oldPublication)
                    || !journal.latest(original).orElseThrow().id().equals(oldPublication)
                    || !journal.confirmation(original).orElseThrow().id().equals(oldConfirmation))
                throw new AssertionError(origin+" historical evidence changed");
        }
        var after = visibleOfferings(dir);
        int additions = "I".equals(System.getenv("AR72_BATCH")) && origin.equals("NATIVE") ? 2 : 1;
        if (after.size() != before.size()+additions || !after.containsAll(before))
            throw new AssertionError(origin+" successor not discoverable");
        if (!canonicalDefinitions(installation).equals(canonical))
            throw new AssertionError(origin+" canonical definitions changed");
        var newOffering = new HashSet<>(after);
        newOffering.removeAll(before);
        if (oldOfferings.isEmpty() || !Collections.disjoint(after,oldOfferings))
            throw new AssertionError(origin+" predecessor offering identity reactivated");
        var candidates = visibleCandidates(dir,CAPABILITY).stream()
                .filter(row -> newOffering.contains(row.offering())).toList();
        if (candidates.size()!=additions || candidates.stream().anyMatch(row -> !row.provider().equals(providerName)))
            throw new AssertionError(origin+" successor associated with another provider");
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            if (!journal.activePublicationMembers(original,store.current().id()).isEmpty()
                    || !journal.latest(original).orElseThrow().id().equals(oldPublication)
                    || !journal.qualification(original).orElseThrow().id().equals(oldQualification)
                    || !journal.qualification(original).orElseThrow().evidence().equals(oldQualificationEvidence)
                    || !journal.confirmation(original).orElseThrow().id().equals(oldConfirmation)
                    || journal.inspect(original).recent().stream().noneMatch(row -> row.state().equals("WITHDRAWN"))
                    || !journal.latest(fresh).orElseThrow().id().equals(publication)
                    || !journal.confirmation(fresh).orElseThrow().id().equals(confirmation))
                throw new AssertionError(origin+" reopened lifecycle evidence changed");
            if (!origin.equals("NATIVE") && !journal.publishedTechnicalRegistrations(
                    Set.of(SOURCES.get(origin)),256,System.nanoTime()+2_000_000_000L).equals(List.of(fresh)))
                throw new AssertionError(origin+" reopened source membership incorrect");
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            var provider = security.authenticate(RegistrationCheck.token(key,providerName+"-client",providerName,
                    "runtime:register"),UUID.randomUUID());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                var scoped = origin.equals("NATIVE") ? consumer : security.authenticate(
                        RegistrationCheck.token(key,origin.toLowerCase(Locale.ROOT)+"-restricted",
                                origin.toLowerCase(Locale.ROOT)+"-restricted",
                                "discovery:read describe:read"),UUID.randomUUID());
                var request = new DiscoveryService.Request(store.current().metadata().composition(),CAPABILITY,
                        16,List.of(),List.of(),Set.of(),true,null);
                if (!discovery.search(scoped,request,UUID.randomUUID()).conditional().stream()
                        .map(DiscoveryService.Candidate::offering).collect(java.util.stream.Collectors.toSet())
                        .containsAll(newOffering))
                    throw new AssertionError(origin+" successor source-scoped Discovery unavailable");
                for (int index = 0; index < candidates.size(); index++) {
                    var candidate = candidates.get(index);
                    if (!discovery.describe(scoped,DiscoveryService.Kind.OFFERING,
                            candidate.offering(),UUID.randomUUID()).iri().equals(candidate.offering()))
                        throw new AssertionError(origin+" successor Describe unavailable");
                    runtime.register(provider,new RuntimeInstance(origin.toLowerCase(Locale.ROOT)+"-return-pin-"+index,
                            store.current().metadata().composition(),candidate.asset(),Set.of(candidate.offering()),
                            Set.of(candidate.binding())),UUID.randomUUID());
                    if (runtime.lookup(providerName,candidate.asset(),candidate.offering(),candidate.binding()).isEmpty())
                        throw new AssertionError(origin+" successor runtime pin unavailable");
                }
            }
        }
        System.out.println("FOUR-ORIGIN REACTIVATED origin="+origin+" original="+original+
                " registration="+fresh+" confirmation="+confirmation+" publication="+publication);
    }

    private static void batchF(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        UUID original;
        Set<String> members;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            original = journal.list(Optional.empty(),row -> row.origin().equals("OPENAPI")).getFirst();
            var qualification = journal.qualification(original).orElseThrow();
            var evidence = JsonParser.parseString(qualification.evidence()).getAsJsonObject();
            if (!qualification.state().equals("PENDING_CONFIRMATION") || !evidence.has("digest"))
                throw new AssertionError("Multi-offering qualification " + qualification.state() + " " + evidence);
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            var published = (RegistryJournal.Decision)registry.confirmNative(reviewer,original,qualification.id(),
                    evidence.get("digest").getAsString(),UUID.randomUUID());
            if (!published.state().equals("PUBLISHED")) throw new AssertionError("Multi-offering publication failed");
            var detail = new ProviderRegistry(store,registry,security,installation.registrationAssignments(),null)
                    .projectDetail(reviewer,"api",false,false,"en",UUID.randomUUID(),new ProviderReadBudget(),
                            (view,metadata) -> {
                                var contracts = view.providers().get("api").contracts();
                                var contract = contracts.getFirst();
                                var related = contracts.stream().filter(item -> item.origin() == contract.origin()
                                        && java.util.Objects.equals(item.sourceId(),contract.sourceId())
                                        && java.util.Objects.equals(item.sourceRevision(),contract.sourceRevision())).toList();
                                return metadata.contractDetail(related);
                            });
            if (detail.members().size() != 2)
                throw new AssertionError("Multi-operation published contract was split: "+detail.members().size());
            if ("1".equals(System.getenv("D40_GROUP_ONLY"))) {
                System.out.println("D40_MULTI_OPERATION published=2 projected="+detail.members().size());
                return;
            }
            var compiled = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            try {
                org.apache.jena.riot.RDFDataMgr.read(compiled,new java.io.ByteArrayInputStream(evidence
                        .getAsJsonObject("publication").get("triples").getAsString()
                        .getBytes(StandardCharsets.UTF_8)),org.apache.jena.riot.Lang.NTRIPLES);
                var selected = new TreeSet<String>();
                compiled.listSubjects().forEachRemaining(subject -> {
                    if (subject.getURI() != null) selected.add(subject.getURI());
                });
                members = Set.copyOf(selected);
                if (compiled.listSubjectsWithProperty(compiled.getProperty(
                        "https://karabakom.org/karabakom/ontology/capability/providerDeclaration"))
                        .toList().size() != 2)
                    throw new AssertionError("Fixture did not publish two offerings");
            } finally { compiled.close(); }
        }
        var publishedOfferings = visibleOfferings(dir);
        if (publishedOfferings.size() != 3) throw new AssertionError("Multi-offering discovery missing sibling: "+publishedOfferings);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var withdrawer = security.authenticate(RegistrationCheck.token(key,"withdrawer","withdrawer",
                    "registry:withdraw"),UUID.randomUUID());
            var partial = new HashSet<>(members);
            partial.remove(publishedOfferings.stream().filter(members::contains).findFirst().orElseThrow());
            try { registry.withdrawImported(withdrawer,original,store.current().id(),partial,
                    "retire one offering",UUID.randomUUID());
                throw new AssertionError("Partial withdrawal silently retired a sibling");
            } catch (IllegalStateException expected) { /* complete publication required */ }
            var outcome = (RegistryJournal.Decision)registry.withdrawImported(withdrawer,original,store.current().id(),
                    members,"retire complete publication",UUID.randomUUID());
            if (!outcome.state().equals("WITHDRAWN")) throw new AssertionError("Aggregate withdrawal failed");
        }
        if (!visibleOfferings(dir).equals(Set.of("urn:fixture:native:offer1")))
            throw new AssertionError("Multi-offering withdrawal changed unrelated Native publication");
        System.out.println("FOUR-ORIGIN MULTI-OFFERING origin=OPENAPI registration="+original+
                " members="+members.size()+" withdrawn=2");
    }

    /** Recheck a live human assignment after selected contract metadata has been read. */
    private static void d40ProjectionRevocation(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* bounded startup verification */ }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var resources = security.installationPolicy().humanOperators()
                    .get("independent-reviewer").resources();
            var enabled = new ResourceServer.HumanGrant(false,Set.of(),Set.of("registry:read"),
                    resources,Set.of(),Map.of(),false,null,null,Set.of());
            var revoked = new java.util.concurrent.atomic.AtomicBoolean(false);
            security.installHumanLookup(subject -> subject.equals("independent-reviewer")
                    ? Optional.of(new ResourceServer.HumanGrant(revoked.get(),enabled.roles(),
                            enabled.directPermissions(),enabled.registryResources(),enabled.discoveryResources(),
                            enabled.reviewRevisions(),enabled.allowUnavailable(),enabled.organization(),
                            enabled.category(),enabled.mappingReviewRevisions())) : Optional.empty());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            try {
                new ProviderRegistry(store,registry,security,installation.registrationAssignments(),null)
                        .projectDetail(reviewer,"api",false,false,"en",UUID.randomUUID(),
                                new ProviderReadBudget(),(view,metadata) -> {
                                    var contracts = view.providers().get("api").contracts();
                                    var detail = metadata.contractDetail(contracts);
                                    if (detail.members().isEmpty())
                                        throw new AssertionError("No selected contract metadata before revocation");
                                    revoked.set(true);
                                    return detail;
                                });
                throw new AssertionError("Revoked contract metadata escaped the final authorization recheck");
            } catch (SecurityException expected) { /* Final recheck suppressed the selected metadata. */ }
            System.out.println("D36B_PROJECTION_REVOKED selected=contract finalDisclosure=DENIED");
        }
    }

    /** Commit a material publication withdrawal after selection and before the final head check. */
    private static void d40ProjectionPublicationChange(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* bounded startup verification */ }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var resources = security.installationPolicy().humanOperators()
                    .get("independent-reviewer").resources();
            var enabled = new ResourceServer.HumanGrant(false,Set.of(),Set.of("registry:read"),
                    resources,Set.of(),Map.of(),false,null,null,Set.of());
            var armed = new java.util.concurrent.atomic.AtomicBoolean(false);
            var committed = new java.util.concurrent.CountDownLatch(1);
            var writerFailure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
            security.installHumanLookup(subject -> {
                if (subject.equals("independent-reviewer") && armed.get()) {
                    try {
                        if (!committed.await(1500,java.util.concurrent.TimeUnit.MILLISECONDS))
                            throw new IllegalStateException("PUBLICATION_RACE_WRITER_TIMEOUT");
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException("PUBLICATION_RACE_INTERRUPTED",interrupted);
                    }
                }
                return subject.equals("independent-reviewer") ? Optional.of(enabled) : Optional.empty();
            });
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            var withdrawer = security.authenticate(RegistrationCheck.token(key,"withdrawer","withdrawer",
                    "registry:withdraw"),UUID.randomUUID());
            var journal = (RegistryJournal)store;
            var registrations = journal.publishedTechnicalRegistrations(Set.of(SOURCES.get("OPENAPI")),
                    2,System.nanoTime()+2_000_000_000L);
            if (registrations.size()!=1) throw new AssertionError("Expected one OpenAPI publication");
            var original = registrations.getFirst();
            var base = store.current().id();
            var members = journal.activePublicationMembers(original,base);
            if (members.isEmpty()) throw new AssertionError("OpenAPI publication lacks active members");
            try {
                new ProviderRegistry(store,registry,security,installation.registrationAssignments(),null)
                        .projectDetail(reviewer,"api",false,false,"en",UUID.randomUUID(),
                                new ProviderReadBudget(),(view,metadata) -> {
                                    var detail = metadata.contractDetail(view.providers().get("api").contracts());
                                    if (detail.members().isEmpty())
                                        throw new AssertionError("Selected contract missing before publication change");
                                    Thread.startVirtualThread(() -> {
                                        try {
                                            registry.withdrawImported(withdrawer,original,base,members,
                                                    "publication race fixture",UUID.randomUUID());
                                        } catch (Throwable failure) { writerFailure.set(failure); }
                                        finally { committed.countDown(); }
                                    });
                                    armed.set(true);
                                    return detail;
                                });
                throw new AssertionError("Stale selected contract escaped final publication check");
            } catch (IllegalStateException expected) {
                if (!"PROVIDER_READ_UNAVAILABLE".equals(expected.getMessage())) throw expected;
            }
            if (!committed.await(2,java.util.concurrent.TimeUnit.SECONDS) || writerFailure.get()!=null)
                throw new AssertionError("Publication race fixture did not commit",writerFailure.get());
            if (store.current().id().equals(base) || !journal.activePublicationMembers(original,store.current().id()).isEmpty())
                throw new AssertionError("Publication race did not change active head");
            System.out.println("D36B_PROJECTION_PUBLICATION_CHANGED selected=contract finalDisclosure=DENIED");
        }
    }

    private static void batchAggregate(Path dir,String origin) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        UUID original;
        UUID publication;
        Set<String> members;
        Set<String> offerings;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            original = registration(journal,(RegistrationInbox)store,origin);
            var q = journal.qualification(original).orElseThrow();
            if (!q.state().equals("PENDING_CONFIRMATION"))
                throw new AssertionError(origin+" aggregate qualification "+q.state()+" "+q.evidence());
            offerings = publishedOfferings(q.evidence());
            if (offerings.size()!=2) throw new AssertionError(origin+" aggregate offering count "+offerings);
            var compiled = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            try {
                org.apache.jena.riot.RDFDataMgr.read(compiled,new java.io.ByteArrayInputStream(
                        JsonParser.parseString(q.evidence()).getAsJsonObject().getAsJsonObject("publication")
                                .get("triples").getAsString().getBytes(StandardCharsets.UTF_8)),
                        org.apache.jena.riot.Lang.NTRIPLES);
                var selected = new TreeSet<String>();
                compiled.listSubjects().forEachRemaining(subject -> {
                    if (subject.getURI()!=null) selected.add(subject.getURI());
                });
                members = Set.copyOf(selected);
            } finally { compiled.close(); }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var decision = (RegistryJournal.Decision)registry.confirmNative(reviewer,original,q.id(),
                    JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString(),UUID.randomUUID());
            if (!decision.state().equals("PUBLISHED")) throw new AssertionError(origin+" aggregate publication failed");
            publication = decision.id();
        }
        var before = visibleOfferings(dir);
        if (before.size()!=3 || !before.containsAll(offerings))
            throw new AssertionError(origin+" aggregate Discovery missing sibling");
        var candidates = visibleCandidates(dir,CAPABILITY).stream()
                .filter(row -> offerings.contains(row.offering())).toList();
        if (candidates.size()!=2 || candidates.stream().anyMatch(row ->
                !row.provider().equals(PROVIDERS.get(origin))))
            throw new AssertionError(origin+" aggregate provider candidates incorrect");
        Set<String> unrelated = new HashSet<>(before);
        unrelated.removeAll(offerings);
        var canonical = canonicalDefinitions(installation);
        UUID withdrawal;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var withdrawer = security.authenticate(RegistrationCheck.token(key,"withdrawer","withdrawer",
                    "registry:withdraw"),UUID.randomUUID());
            var provider = security.authenticate(RegistrationCheck.token(key,
                    PROVIDERS.get(origin)+"-client",PROVIDERS.get(origin),"runtime:register"),UUID.randomUUID());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                for (int index=0; index<candidates.size(); index++) {
                    var row = candidates.get(index);
                    runtime.register(provider,new RuntimeInstance(origin.toLowerCase(Locale.ROOT)+"-aggregate-pin-"+index,
                            store.current().metadata().composition(),row.asset(),Set.of(row.offering()),
                            Set.of(row.binding())),UUID.randomUUID());
                    if (runtime.lookup(PROVIDERS.get(origin),row.asset(),row.offering(),row.binding()).isEmpty())
                        throw new AssertionError(origin+" aggregate runtime pin unavailable before withdrawal");
                }
                var base = store.current().id();
                var partial = new HashSet<>(members);
                partial.remove(offerings.iterator().next());
                try { registry.withdrawImported(withdrawer,original,base,partial,"partial",UUID.randomUUID());
                    throw new AssertionError(origin+" partial aggregate withdrawal succeeded");
                } catch (IllegalStateException | IllegalArgumentException expected) { /* exact complete membership */ }
                if (!store.current().id().equals(base)
                        || !journal.activePublicationMembers(original,base).equals(members))
                    throw new AssertionError(origin+" rejected withdrawal changed active state");
                for (var row : candidates)
                    if (runtime.lookup(PROVIDERS.get(origin),row.asset(),row.offering(),row.binding()).isEmpty())
                        throw new AssertionError(origin+" rejected withdrawal changed runtime eligibility");
                var result = (RegistryJournal.Decision)registry.withdrawImported(withdrawer,original,base,members,
                        "retire both offerings",UUID.randomUUID());
                if (!result.state().equals("WITHDRAWN")) throw new AssertionError(origin+" aggregate withdrawal failed");
                withdrawal = result.id();
                for (var row : candidates)
                    if (!runtime.lookup(PROVIDERS.get(origin),row.asset(),row.offering(),row.binding()).isEmpty())
                        throw new AssertionError(origin+" aggregate runtime pin eligible after withdrawal");
            }
        }
        if (!visibleOfferings(dir).equals(unrelated) || !canonicalDefinitions(installation).equals(canonical))
            throw new AssertionError(origin+" aggregate withdrawal changed unrelated offerings or meanings");
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            if (!journal.activePublicationMembers(original,store.current().id()).isEmpty()
                    || !journal.latest(original).orElseThrow().id().equals(publication)
                    || journal.inspect(original).recent().stream().noneMatch(row -> row.id().equals(withdrawal))
                    || !journal.publishedTechnicalRegistrations(Set.of(SOURCES.get(origin)),256,
                            System.nanoTime()+2_000_000_000L).isEmpty())
                throw new AssertionError(origin+" aggregate history or source membership changed after reopen");
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var scoped = security.authenticate(RegistrationCheck.token(key,origin.toLowerCase(Locale.ROOT)+"-restricted",
                    origin.toLowerCase(Locale.ROOT)+"-restricted","discovery:read describe:read"),UUID.randomUUID());
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                var request = new DiscoveryService.Request(store.current().metadata().composition(),CAPABILITY,
                        16,List.of(),List.of(),Set.of(),true,null);
                if (discovery.search(scoped,request,UUID.randomUUID()).conditional().stream()
                        .anyMatch(row -> offerings.contains(row.offering())))
                    throw new AssertionError(origin+" retired aggregate source still discoverable");
                for (String offering : unrelated)
                    if (!discovery.describe(consumer,DiscoveryService.Kind.OFFERING,offering,
                            UUID.randomUUID()).iri().equals(offering))
                        throw new AssertionError(origin+" unrelated offering unavailable after reopen");
                for (String offering : offerings) {
                    try { discovery.describe(scoped,DiscoveryService.Kind.OFFERING,offering,UUID.randomUUID());
                        throw new AssertionError(origin+" retired aggregate offering describable");
                    } catch (IllegalArgumentException | SecurityException expected) { /* retired */ }
                }
                for (var row : candidates)
                    if (!runtime.lookup(PROVIDERS.get(origin),row.asset(),row.offering(),row.binding()).isEmpty())
                        throw new AssertionError(origin+" aggregate runtime pin eligible after reopen");
            }
        }
        System.out.println("FOUR-ORIGIN AGGREGATE origin="+origin+" registration="+original+
                " publication="+publication+" withdrawal="+withdrawal+" members="+members.size());
    }

    private static void batchGConfirm(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            UUID original = registration(journal,(RegistrationInbox)store,"NATIVE");
            var qualification = journal.qualification(original).orElseThrow();
            var evidence = JsonParser.parseString(qualification.evidence()).getAsJsonObject();
            if (!qualification.state().equals("PENDING_CONFIRMATION"))
                throw new AssertionError("Two-offering Native qualification failed: "+qualification.state());
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            var decision = (RegistryJournal.Decision)registry.confirmNative(reviewer,original,qualification.id(),
                    evidence.get("digest").getAsString(),UUID.randomUUID());
            if (!decision.state().equals("PUBLISHED")) throw new AssertionError("Native publication failed");
        }
    }

    private static void batchGConfirmOpenApi(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            UUID id = registration(journal,(RegistrationInbox)store,"OPENAPI");
            var qualification = journal.qualification(id).orElseThrow();
            if (!qualification.state().equals("PENDING_CONFIRMATION"))
                throw new AssertionError("Unrelated OpenAPI qualification failed");
            var evidence = JsonParser.parseString(qualification.evidence()).getAsJsonObject();
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            var decision = (RegistryJournal.Decision)registry.confirmNative(reviewer,id,qualification.id(),
                    evidence.get("digest").getAsString(),UUID.randomUUID());
            if (!decision.state().equals("PUBLISHED")) throw new AssertionError("Unrelated publication failed");
        }
    }

    private static void batchG(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        UUID original;
        UUID publication;
        UUID confirmation;
        String composition;
        Set<String> members;
        byte[] packet;
        var canonical = canonicalDefinitions(installation);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var inbox = (RegistrationInbox)store;
            composition = store.current().metadata().composition();
            original = registration(journal,inbox,"NATIVE");
            packet = Base64.getDecoder().decode(inbox.pending(original).orElseThrow().packet().payloadBase64());
            publication = journal.latest(original).orElseThrow().id();
            confirmation = journal.confirmation(original).orElseThrow().id();
            members = journal.activePublicationMembers(original,store.current().id());
            if (!members.containsAll(Set.of("urn:fixture:native:offer1","urn:fixture:native:offer12")))
                throw new AssertionError("Native publication has no two-offering scope: "+members);
        }
        var definitions = nativeDefinitions(installation);
        var unrelated = new HashSet<>(visibleOfferings(dir));
        unrelated.removeAll(Set.of("urn:fixture:native:offer1","urn:fixture:native:offer12"));
        if (unrelated.size()!=1 || visibleOfferings(dir).size()!=3)
            throw new AssertionError("Two Native offerings and unrelated publication were not discoverable");
        UUID withdrawal;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var denied = security.authenticate(RegistrationCheck.token(key,"native-client","native",
                    "registration:submit"),UUID.randomUUID());
            var withdrawer = security.authenticate(RegistrationCheck.token(key,"withdrawer","withdrawer",
                    "registry:withdraw"),UUID.randomUUID());
            UUID base = store.current().id();
            try { registry.withdrawImported(denied,original,base,members,"unauthorized",UUID.randomUUID());
                throw new AssertionError("Unauthorized Native aggregate withdrawal succeeded"); }
            catch (SecurityException expected) { /* authorization boundary */ }
            var incomplete = new HashSet<>(members);
            incomplete.remove("urn:fixture:native:offer12");
            try { registry.withdrawImported(withdrawer,original,base,incomplete,"incomplete",UUID.randomUUID());
                throw new AssertionError("Incomplete Native aggregate withdrawal succeeded"); }
            catch (IllegalStateException expected) { /* exact complete membership required */ }
            var other = registration((RegistryJournal)store,(RegistrationInbox)store,"OPENAPI");
            var expanded = new HashSet<>(members);
            expanded.addAll(((RegistryJournal)store).activePublicationMembers(other,base));
            try { registry.withdrawImported(withdrawer,original,base,expanded,"overbroad",UUID.randomUUID());
                throw new AssertionError("Native withdrawal retired an unrelated publication"); }
            catch (IllegalStateException expected) { /* exact original membership required */ }
            var decision = (RegistryJournal.Decision)registry.withdrawImported(withdrawer,original,base,members,
                    "retire complete Native publication",UUID.randomUUID());
            if (!decision.state().equals("WITHDRAWN")) throw new AssertionError("Native withdrawal failed");
            withdrawal = decision.id();
            var journal = (RegistryJournal)store;
            if (!journal.latest(original).orElseThrow().id().equals(publication)
                    || !journal.confirmation(original).orElseThrow().id().equals(confirmation)
                    || journal.inspect(original).recent().stream().noneMatch(row -> row.id().equals(withdrawal)))
                throw new AssertionError("Native publication history changed");
        }
        if (!visibleOfferings(dir).equals(unrelated))
            throw new AssertionError("Withdrawal changed unrelated publication or retained Native offering");
        if (!canonicalDefinitions(installation).equals(canonical))
            throw new AssertionError("Withdrawal changed canonical concepts");
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            if (!journal.activePublicationMembers(original,store.current().id()).isEmpty())
                throw new AssertionError("Withdrawn membership active after reopen");
            if (!journal.latest(original).orElseThrow().id().equals(publication)
                    || !journal.confirmation(original).orElseThrow().id().equals(confirmation)
                    || journal.inspect(original).recent().stream().noneMatch(row -> row.id().equals(withdrawal)))
                throw new AssertionError("Native aggregate history changed after reopen");
            for (var entry : definitions.entrySet()) {
                var model = store.definition(entry.getKey());
                try { if (!model.listStatements().toList().stream().map(Object::toString)
                        .collect(java.util.stream.Collectors.toSet()).equals(entry.getValue()))
                    throw new AssertionError("Immutable Native definition changed: "+entry.getKey()); }
                finally { model.close(); }
            }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                for (String offering : Set.of("urn:fixture:native:offer1","urn:fixture:native:offer12")) {
                    try { discovery.describe(consumer,DiscoveryService.Kind.OFFERING,offering,UUID.randomUUID());
                        throw new AssertionError("Withdrawn Native offering describable: "+offering); }
                    catch (IllegalArgumentException expected) { /* inactive publication */ }
                }
                discovery.describe(consumer,DiscoveryService.Kind.OFFERING,unrelated.iterator().next(),UUID.randomUUID());
            }
        }
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"native-client","native",
                    "registration:submit registration:read registration:context:read"),UUID.randomUUID());
            try {
                var replay = service.submit(provider,"1",composition,"historical-reuse",packet,UUID.randomUUID());
                if (replay.receipt().status().equals("PUBLISHED"))
                    throw new AssertionError("Withdrawn Native membership reused publication confirmation");
            }
            catch (RuntimeException rejected) { /* immutable history may reject the replay */ }
        }
        if (!visibleOfferings(dir).equals(unrelated)) throw new AssertionError("Historical replay restored membership");
        System.out.println("FOUR-ORIGIN NATIVE-AGGREGATE registration="+original+" members="+members.size()+
                " publication="+publication+" withdrawal="+withdrawal);
    }

    private static byte[] dependentNativePacket(byte[] original, String suffix, String predecessor) {
        String packet = new String(nativeSuccessor(original,suffix,false),StandardCharsets.UTF_8);
        var inherited = Set.of("asset","offer","contract","iface","spec","binding");
        packet = packet.lines().filter(line -> inherited.stream().noneMatch(name ->
                line.startsWith("<urn:fixture:native:"+name+"> ")))
                .collect(java.util.stream.Collectors.joining("\n","","\n"));
        packet += "<urn:fixture:native:contract"+suffix+"> "
                + "<https://karabakom.org/karabakom/ontology/core/supersedesVersion> "
                + "<urn:fixture:native:contract1> <urn:registration:assertions> .\n";
        if (predecessor != null) packet += "<urn:fixture:native:offer"+suffix+"> "
                + "<https://karabakom.org/karabakom/ontology/core/supersedesVersion> "
                + "<urn:fixture:native:offer"+predecessor+"> <urn:registration:assertions> .\n";
        if (!packet.contains("/supersedesVersion> <urn:fixture:native:contract1>"))
            throw new AssertionError("Dependent Native packet did not cite the exact contract revision");
        return packet.getBytes(StandardCharsets.UTF_8);
    }

    private static UUID publishDependentNative(Path dir, byte[] packet, String keySuffix, RSAKey key,
            String composition) throws Exception {
        UUID id;
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"native-client","native",
                    "registration:submit registration:read registration:context:read"),UUID.randomUUID());
            var admitted = service.submit(provider,"1",composition,"shared-contract-"+keySuffix,
                    packet,UUID.randomUUID());
            if (!admitted.created()) throw new AssertionError("Dependent Native receipt was reused");
            id = admitted.receipt().registrationId();
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            String state = registry.qualifyNative(provider,id,UUID.randomUUID());
            if (!"PENDING_CONFIRMATION".equals(state))
                throw new AssertionError("Dependent Native qualification "+keySuffix+": "+state);
        }
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var q = journal.qualification(id).orElseThrow();
            var evidence = JsonParser.parseString(q.evidence()).getAsJsonObject();
            if (!"PENDING_CONFIRMATION".equals(q.state()) || journal.confirmation(id).isPresent())
                throw new AssertionError("Dependent Native publication inherited confirmation");
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            if ("R13B".equals(System.getenv("AR72_BATCH"))
                    || "CP8AREMEDIATION".equals(System.getenv("AR72_BATCH")))
                org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var published = (RegistryJournal.Decision)registry.confirmNative(reviewer,id,q.id(),
                    evidence.get("digest").getAsString(),UUID.randomUUID());
            if (!"PUBLISHED".equals(published.state()))
                throw new AssertionError("Dependent Native publication failed");
        }
        return id;
    }

    private static void batchL(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        UUID original;
        UUID second;
        UUID successor;
        String composition;
        byte[] packet;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var inbox = (RegistrationInbox)store;
            original = registration(journal,inbox,"NATIVE");
            packet = Base64.getDecoder().decode(inbox.pending(original).orElseThrow().packet().payloadBase64());
            composition = store.current().metadata().composition();
            if (!journal.activePublicationMembers(original,store.current().id()).contains(
                    "urn:fixture:native:contract1"))
                throw new AssertionError("Original lacks removable shared contract definition");
        }
        second = publishDependentNative(dir,dependentNativePacket(packet,"2",null),"second",key,composition);
        successor = publishDependentNative(dir,dependentNativePacket(packet,"3","2"),"successor",key,composition);
        var candidates = visibleCandidates(dir,CAPABILITY).stream()
                .filter(row -> row.provider().equals("native")).toList();
        if (candidates.size()!=3 || !candidates.stream().map(DiscoveryService.Candidate::offering)
                .collect(java.util.stream.Collectors.toSet()).equals(Set.of(
                        "urn:fixture:native:offer1","urn:fixture:native:offer2","urn:fixture:native:offer3")))
            throw new AssertionError("Three independently qualified Native offerings unavailable");
        var canonical = canonicalDefinitions(installation);
        var immutableDefinitions = nativeDefinitions(installation);
        var history = new HashMap<UUID,UUID>();
        var confirmations = new HashMap<UUID,UUID>();
        var priorEvents = new HashMap<UUID,Set<UUID>>();
        var qualifications = new HashMap<UUID,String>();
        var packets = new HashMap<UUID,String>();
        var members = new HashMap<UUID,Set<String>>();
        var withdrawals = new HashMap<UUID,UUID>();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var withdrawer = security.authenticate(RegistrationCheck.token(key,"withdrawer","withdrawer",
                    "registry:withdraw"),UUID.randomUUID());
            var provider = security.authenticate(RegistrationCheck.token(key,"native-client","native",
                    "runtime:register"),UUID.randomUUID());
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            UUID base = store.current().id();
            Set<String> active = Set.copyOf(store.current().active());
            for (UUID id : List.of(original,second,successor)) {
                history.put(id,journal.latest(id).orElseThrow().id());
                confirmations.put(id,journal.confirmation(id).orElseThrow().id());
                priorEvents.put(id,journal.inspect(id).recent().stream().map(RegistryJournal.Decision::id)
                        .collect(java.util.stream.Collectors.toSet()));
                qualifications.put(id,journal.qualification(id).orElseThrow().evidence());
                packets.put(id,((RegistrationInbox)store).pending(id).orElseThrow().packet().payloadBase64());
                members.put(id,journal.activePublicationMembers(id,base));
                if (members.get(id).isEmpty()) throw new AssertionError("Inactive dependent publication: "+id);
            }
            if (!members.get(original).contains("urn:fixture:native:contract1")
                    || members.get(second).contains("urn:fixture:native:contract1")
                    || members.get(successor).contains("urn:fixture:native:contract1")
                    || !Collections.disjoint(members.get(original),members.get(second))
                    || !Collections.disjoint(members.get(original),members.get(successor)))
                throw new AssertionError("Shared definition ownership is ambiguous");
            for (UUID id : List.of(second,successor)) {
                var triples = JsonParser.parseString(qualifications.get(id)).getAsJsonObject()
                        .getAsJsonObject("publication").get("triples").getAsString();
                var model = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
                try {
                    org.apache.jena.riot.RDFDataMgr.read(model,new java.io.ByteArrayInputStream(
                            triples.getBytes(StandardCharsets.UTF_8)),org.apache.jena.riot.Lang.NTRIPLES);
                    String contract = id.equals(second) ? "contract2" : "contract3";
                    if (!model.contains(model.getResource("urn:fixture:native:"+contract),
                            model.getProperty("https://karabakom.org/karabakom/ontology/core/supersedesVersion"),
                            model.getResource("urn:fixture:native:contract1")))
                        throw new AssertionError("Confirmed publication lacks exact shared contract dependency");
                } finally { model.close(); }
            }
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                for (int index=0; index<candidates.size(); index++) {
                    var row = candidates.get(index);
                    runtime.register(provider,new RuntimeInstance("shared-contract-pin-"+index,composition,
                            row.asset(),Set.of(row.offering()),Set.of(row.binding())),UUID.randomUUID());
                    if (runtime.lookup("native",row.asset(),row.offering(),row.binding()).isEmpty()
                            || !discovery.describe(consumer,DiscoveryService.Kind.OFFERING,
                                    row.offering(),UUID.randomUUID()).iri().equals(row.offering()))
                        throw new AssertionError("Dependent offering unavailable before withdrawal");
                }
                System.out.println("SHARED-DEFINITION ORIGINAL-WITHDRAW-ATTEMPT");
                try { registry.withdrawImported(withdrawer,original,base,members.get(original),
                        "retire original",UUID.randomUUID());
                    throw new AssertionError("Shared definition withdrawal succeeded with active dependents");
                } catch (IllegalArgumentException blocked) {
                    if (!"REQUIRED_CURRENT_DEPENDENCY".equals(blocked.getMessage())) throw blocked;
                }
                if (!store.current().id().equals(base) || !store.current().active().equals(active))
                    throw new AssertionError("Rejected dependency withdrawal changed semantic head");
                for (UUID id : List.of(original,second,successor))
                    if (!journal.latest(id).orElseThrow().id().equals(history.get(id))
                            || !journal.confirmation(id).orElseThrow().id().equals(confirmations.get(id))
                            || !journal.inspect(id).recent().stream().map(RegistryJournal.Decision::id)
                                    .collect(java.util.stream.Collectors.toSet()).equals(priorEvents.get(id))
                            || !journal.activePublicationMembers(id,base).equals(members.get(id)))
                        throw new AssertionError("Rejected withdrawal changed publication history");
                for (var row : candidates)
                    if (runtime.lookup("native",row.asset(),row.offering(),row.binding()).isEmpty()
                            || !discovery.describe(consumer,DiscoveryService.Kind.OFFERING,
                                    row.offering(),UUID.randomUUID()).iri().equals(row.offering()))
                        throw new AssertionError("Rejected withdrawal changed Describe or runtime eligibility");
                var request = new DiscoveryService.Request(composition,CAPABILITY,16,
                        List.of(),List.of(),Set.of(),true,null);
                if (!discovery.search(consumer,request,UUID.randomUUID()).conditional().stream()
                        .map(DiscoveryService.Candidate::offering)
                        .collect(java.util.stream.Collectors.toSet()).equals(Set.of(
                                "urn:fixture:native:offer1","urn:fixture:native:offer2",
                                "urn:fixture:native:offer3")))
                    throw new AssertionError("Rejected withdrawal changed Discovery");
                System.out.println("SHARED-DEFINITION ORIGINAL-WITHDRAW-REJECTED");
                System.out.println("SHARED-DEFINITION NATIVE-SINGLE-WITHDRAW-ATTEMPT");
                var single = (RegistryJournal.Decision)registry.withdraw(withdrawer,successor,
                        "urn:fixture:native:offer3","retire dependent",UUID.randomUUID());
                if (!"WITHDRAWN".equals(single.state())
                        || !journal.activePublicationMembers(successor,store.current().id()).isEmpty()
                        || !journal.activePublicationMembers(original,store.current().id()).equals(members.get(original))
                        || !journal.activePublicationMembers(second,store.current().id()).equals(members.get(second)))
                    throw new AssertionError("Native single withdrawal retired predecessor definitions");
                if (!discovery.search(consumer,request,UUID.randomUUID()).conditional().stream()
                        .map(DiscoveryService.Candidate::offering)
                        .collect(java.util.stream.Collectors.toSet()).equals(Set.of(
                                "urn:fixture:native:offer1","urn:fixture:native:offer2")))
                    throw new AssertionError("Native source index retained retired successor");
                withdrawals.put(successor,single.id());
                System.out.println("SHARED-DEFINITION NATIVE-SINGLE-WITHDRAWN");
                for (UUID id : List.of(second)) {
                    System.out.println("SHARED-DEFINITION DEPENDENT-WITHDRAW-ATTEMPT id="+id);
                    var result = (RegistryJournal.Decision)registry.withdrawImported(withdrawer,id,
                            store.current().id(),members.get(id),"retire dependent",UUID.randomUUID());
                    if (!"WITHDRAWN".equals(result.state())) throw new AssertionError("Dependent withdrawal failed");
                    withdrawals.put(id,result.id());
                }
                System.out.println("SHARED-DEFINITION ORIGINAL-WITHDRAW-RETRY");
                var result = (RegistryJournal.Decision)registry.withdrawImported(withdrawer,original,
                        store.current().id(),members.get(original),"retire original",UUID.randomUUID());
                if (!"WITHDRAWN".equals(result.state())) throw new AssertionError("Original withdrawal failed");
                withdrawals.put(original,result.id());
            }
        }
        if (!visibleOfferings(dir).isEmpty() || !canonicalDefinitions(installation).equals(canonical))
            throw new AssertionError("Shared-definition offerings or meanings changed");
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            for (UUID id : List.of(original,second,successor))
                if (!journal.activePublicationMembers(id,store.current().id()).isEmpty()
                        || !journal.latest(id).orElseThrow().id().equals(history.get(id))
                        || !journal.confirmation(id).orElseThrow().id().equals(confirmations.get(id))
                        || !journal.qualification(id).orElseThrow().evidence().equals(qualifications.get(id))
                        || !((RegistrationInbox)store).pending(id).orElseThrow().packet().payloadBase64()
                                .equals(packets.get(id))
                        || !journal.inspect(id).recent().stream().map(RegistryJournal.Decision::id)
                                .collect(java.util.stream.Collectors.toSet()).containsAll(priorEvents.get(id))
                        || journal.inspect(id).recent().stream().noneMatch(row ->
                                row.id().equals(withdrawals.get(id)) && row.state().equals("WITHDRAWN")))
                    throw new AssertionError("Reopened shared-definition history changed");
            for (var entry : immutableDefinitions.entrySet()) {
                var model = store.definition(entry.getKey());
                try { if (!model.listStatements().toList().stream().map(Object::toString)
                        .collect(java.util.stream.Collectors.toSet()).equals(entry.getValue()))
                    throw new AssertionError("Immutable definition changed: "+entry.getKey()); }
                finally { model.close(); }
            }
        }
        System.out.println("FOUR-ORIGIN SHARED-DEFINITION original="+original+" second="+second+
                " successor="+successor+" withdrawals="+withdrawals);
    }

    private static void batchD(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            var policy = new org.karabakom.setup.RuntimePolicy(true,5,1,16,16,8,8,64,4096,10,60);
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),policy)) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                String composition = store.current().metadata().composition();
                var all = new DiscoveryService.Request(composition,CAPABILITY,16,List.of(),List.of(),Set.of(),true,null);
                var live = new DiscoveryService.Request(composition,CAPABILITY,16,List.of(),List.of(),Set.of(),false,null);
                var offerings = discovery.search(consumer,all,UUID.randomUUID()).conditional();
                if (offerings.size()!=4 || !discovery.search(consumer,live,UUID.randomUUID()).conditional().isEmpty())
                    throw new AssertionError("Runtime fixture began with active instances");
                for (String origin : ORIGINS) {
                    var row = offerings.stream().filter(candidate ->
                            PROVIDERS.get(origin).equals(candidate.provider())).findFirst().orElseThrow();
                    String providerName = PROVIDERS.get(origin);
                    var provider = security.authenticate(RegistrationCheck.token(key,providerName+"-client",providerName,
                            "runtime:register runtime:heartbeat runtime:deregister"),UUID.randomUUID());
                    var first = new RuntimeInstance(origin.toLowerCase(Locale.ROOT)+"-one",composition,row.asset(),
                            Set.of(row.offering()),Set.of(row.binding()));
                    var second = new RuntimeInstance(origin.toLowerCase(Locale.ROOT)+"-two",composition,row.asset(),
                            Set.of(row.offering()),Set.of(row.binding()));
                    var one = runtime.register(provider,first,UUID.randomUUID());
                    if (!runtime.register(provider,first,UUID.randomUUID()).generation().equals(one.generation()))
                        throw new AssertionError(origin+" runtime replay changed identity");
                    var two = runtime.register(provider,second,UUID.randomUUID());
                    if (one.generation().equals(two.generation())
                            || runtime.lookup(providerName,row.asset(),row.offering(),row.binding()).size()!=2)
                        throw new AssertionError(origin+" replica identity collision");
                    if (discovery.search(consumer,live,UUID.randomUUID()).conditional().stream()
                            .filter(candidate -> providerName.equals(candidate.provider())).count()!=1)
                        throw new AssertionError(origin+" runtime replicas duplicated semantic offering");
                    runtime.remove(provider,second.instanceId(),two.generation(),UUID.randomUUID());
                    if (runtime.lookup(providerName,row.asset(),row.offering(),row.binding()).size()!=1)
                        throw new AssertionError(origin+" deregistration failed");
                    Thread.sleep(1200);
                    var renewed = runtime.renew(provider,first.instanceId(),one.generation(),UUID.randomUUID());
                    if (!renewed.generation().equals(one.generation())
                            || !renewed.expires().isAfter(one.expires()))
                        throw new AssertionError(origin+" renewal did not extend the same generation");
                    long beyondOriginal = java.time.Duration.between(Instant.now(),one.expires()).toMillis()+150;
                    if (beyondOriginal>0) Thread.sleep(beyondOriginal);
                    if (runtime.lookup(providerName,row.asset(),row.offering(),row.binding()).size()!=1)
                        throw new AssertionError(origin+" renewed lease expired at its old deadline");
                    long beyondRenewed = java.time.Duration.between(Instant.now(),renewed.expires()).toMillis()+150;
                    if (beyondRenewed>0) Thread.sleep(beyondRenewed);
                    if (!runtime.lookup(providerName,row.asset(),row.offering(),row.binding()).isEmpty()
                            || discovery.search(consumer,live,UUID.randomUUID()).conditional().stream()
                                    .anyMatch(candidate -> providerName.equals(candidate.provider()))
                            || discovery.search(consumer,all,UUID.randomUUID()).conditional().size()!=4)
                        throw new AssertionError(origin+" expiration changed publication or availability");
                    System.out.println("FOUR-ORIGIN RUNTIME origin="+origin+" offering="+row.offering()+
                            " instances="+first.instanceId()+","+second.instanceId()+
                            " generations="+one.generation()+","+two.generation()+
                            " replay=true renewed=true deregistered=true expired=true published=4");
                }
            }
        }
    }

    /** Exercise restart activated policy changes against a pending acquired registration. */
    private static void checkpoint5Policy(Path dir) throws Exception {
        var installation = new Installation(dir);
        var baseline = visibleCandidates(dir,CAPABILITY);
        if (baseline.size()!=4 || !baseline.stream().map(DiscoveryService.Candidate::provider)
                .collect(java.util.stream.Collectors.toSet()).equals(Set.copyOf(PROVIDERS.values())))
            throw new AssertionError("Four independent publications required before policy change");
        var unaffected = baseline.stream().filter(row -> !row.provider().equals("api"))
                .map(DiscoveryService.Candidate::offering).collect(java.util.stream.Collectors.toSet());
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var source = new Gson().fromJson(Files.readString(dir.resolve("openapi-source.json")),ContractSource.class);
        var card = JsonParser.parseString(Files.readString(dir.resolve("openapi.json"))).getAsJsonObject();
        var sibling = card.getAsJsonObject("paths").getAsJsonObject("/work").getAsJsonObject("post").deepCopy();
        sibling.addProperty("operationId", "OrchestrateInternalWork");
        var checkpointPath = new JsonObject();
        checkpointPath.add("post",sibling);
        card.getAsJsonObject("paths").add("/checkpoint",checkpointPath);
        card.getAsJsonObject("paths").remove("/work");
        var document = card.toString();
        var normalized = new org.karabakom.integration.OpenApiAdapter().normalize(source.format(),document);
        if (normalized.candidate()==null)
            throw new AssertionError("Checkpoint OpenAPI document rejected: "+normalized.diagnostics());
        UUID pending;
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"api-client","api",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            pending = service.submitTechnical(provider,source,UUID.randomUUID(),"1","cp5-policy",
                    document.getBytes(StandardCharsets.UTF_8),UUID.randomUUID()).receipt().registrationId();
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            String state = registry.qualifyTechnical(provider,pending,UUID.randomUUID());
            if (!"PENDING_CONFIRMATION".equals(state))
                throw new AssertionError("Policy fixture did not reach pending confirmation: "+state);
        }
        UUID obsolete;
        String digest;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var q = ((RegistryJournal)store).qualification(pending).orElseThrow();
            obsolete = q.id();
            digest = JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
        }
        var policy = dir.resolve("karabakom.yaml");
        String original = Files.readString(policy);
        String originalActivation = activationAuditIdentity(policy);
        String apiGrant = original.lines().filter(line -> line.startsWith("        api: {")).findFirst().orElseThrow();
        String changed = original.replace(apiGrant,apiGrant.replace("enabled: true","enabled: false"));
        if (changed.equals(original)) throw new AssertionError("Provider policy fixture unchanged");
        Files.writeString(policy,changed);
        String revokedProviderActivation = activationAuditIdentity(policy);
        if (revokedProviderActivation.equals(originalActivation))
            throw new AssertionError("Provider revocation did not activate a distinct policy");
        try {
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var security = ResourceServer.open(policy);
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                try { registry.confirmNative(reviewer,pending,obsolete,digest,UUID.randomUUID());
                    throw new AssertionError("Obsolete qualification authorized publication after policy change");
                } catch (IllegalStateException expected) {
                    if (!"QUALIFICATION_STALE".equals(expected.getMessage())) throw expected;
                }
                var apiProvider = security.authenticate(RegistrationCheck.token(key,"api-client","api",
                        "registration:submit"),UUID.randomUUID());
                try { security.requireSubmitter(apiProvider.issuer(),apiProvider.client(),"api",
                            Set.of(SOURCES.get("OPENAPI")));
                    throw new AssertionError("Revoked pending provider retained submit authority");
                } catch (SecurityException expected) { /* Current provider authority is revoked. */ }
                if (security.provider(apiProvider,Operation.CREATE,UUID.randomUUID()).isPresent())
                    throw new AssertionError("Revoked provider passed audited dispatch");
            }
            checkPolicyVisibility(dir,baseline,unaffected);
            System.out.println("CP5 POLICY ACTIVATED provider=api denied=true unaffected="+unaffected);
            Files.writeString(policy,original);
            if (!activationAuditIdentity(policy).equals(originalActivation))
                throw new AssertionError("Provider restoration did not activate original policy");
            try (var service = RegistrationService.open(dir)) {
                var api = service.authenticate(RegistrationCheck.token(key,"api-client","api",
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                if (!"PENDING_CONFIRMATION".equals(((SemanticRegistry)service.attach(SemanticRegistry::new))
                        .qualifyTechnical(api,pending,UUID.randomUUID())))
                    throw new AssertionError("Authorized OpenAPI provider could not reassess");
            }
            UUID fresh;
            String freshDigest;
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var q = ((RegistryJournal)store).qualification(pending).orElseThrow();
                fresh = q.id();
                freshDigest = JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
                if (!q.policy().equals(org.karabakom.registration.RegistrationService.publicationPolicyIdentity(
                        ResourceServer.open(policy),installation.registrationAssignments(),"api-client")))
                    throw new AssertionError("Restored qualification is not current");
            }
            String reviewerGrant = original.lines().filter(line -> line.startsWith("        reviewer: {"))
                    .findFirst().orElseThrow();
            String revoked = original.replace(reviewerGrant,reviewerGrant.replace(",'registry:approve'", ""));
            if (revoked.equals(original)) throw new AssertionError("Reviewer revocation fixture unchanged");
            Files.writeString(policy,revoked);
            if (activationAuditIdentity(policy).equals(originalActivation))
                throw new AssertionError("Reviewer revocation did not activate a distinct policy");
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var security = ResourceServer.open(policy);
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                try { SemanticRegistry.fromStorage(security,store,installation.registrationAssignments())
                        .confirmNative(reviewer,pending,fresh,freshDigest,UUID.randomUUID());
                    throw new AssertionError("Revoked reviewer confirmed pending registration");
                } catch (SecurityException expected) { /* Pending confirmation remains private. */ }
                try { security.govern(reviewer,Operation.APPROVE,Set.of(SOURCES.get("OPENAPI")),UUID.randomUUID());
                    throw new AssertionError("Revoked reviewer passed audited dispatch");
                } catch (SecurityException expected) { /* Denial is emitted to the audit sink. */ }
                if (((RegistryJournal)store).confirmation(pending).isPresent())
                    throw new AssertionError("Denied pending confirmation changed history");
            }
            Files.writeString(policy,original);
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var security = ResourceServer.open(policy);
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                var published = (RegistryJournal.Decision)registry.confirmNative(reviewer,pending,fresh,freshDigest,UUID.randomUUID());
                if (!published.state().equals("PUBLISHED")) throw new AssertionError("Restored provider did not publish");
            }
            String retainedQualification;
            RegistryJournal.Confirmation retainedConfirmation;
            RegistryJournal.Decision retainedPublication;
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                retainedQualification = journal.qualification(pending).orElseThrow().evidence();
                retainedConfirmation = journal.confirmation(pending).orElseThrow();
                retainedPublication = journal.latest(pending).orElseThrow();
            }
            var allPublished = visibleCandidates(dir,CAPABILITY);
            var restored = visibleOfferings(dir);
            if (restored.size()!=5 || !restored.containsAll(unaffected))
                throw new AssertionError("Restoration did not preserve unrelated publications");
            checkPolicyVisibility(dir,allPublished,restored);
            System.out.println("CP5 POLICY RESTORED provider=api publication="+pending+" visible="+restored);
            Files.writeString(policy,revoked);
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var security = ResourceServer.open(policy);
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                try { registry.confirmNative(reviewer,pending,fresh,freshDigest,UUID.randomUUID());
                    throw new AssertionError("Revoked reviewer authorized confirmation");
                } catch (SecurityException expected) { /* Current reviewer authority is revoked. */ }
                if (((RegistryJournal)store).confirmation(pending).isEmpty()
                        || ((RegistryJournal)store).latest(pending).isEmpty())
                    throw new AssertionError("Reviewer revocation rewrote immutable history");
            }
            checkPolicyVisibility(dir,allPublished,unaffected);
            System.out.println("CP5 POLICY ACTIVATED reviewer=reviewer denied=true unaffected="+unaffected);
            Files.writeString(policy,original);
            String assessorGrant = original.lines().filter(line -> line.startsWith("        application-assessor: {"))
                    .findFirst().orElseThrow();
            String global = original.replace(assessorGrant,assessorGrant.replace(",'registry:validate'", ""));
            if (global.equals(original)) throw new AssertionError("Global policy activation fixture unchanged");
            Files.writeString(policy,global);
            if (activationAuditIdentity(policy).equals(originalActivation))
                throw new AssertionError("Shared policy edit did not activate a distinct policy");
            checkPolicyVisibility(dir,allPublished,Set.of());
            System.out.println("CP5 POLICY ACTIVATED global-assessor visible=0");
            Files.writeString(policy,original);
            if (!activationAuditIdentity(policy).equals(originalActivation))
                throw new AssertionError("Global restoration did not activate original policy");
            checkPolicyVisibility(dir,allPublished,restored);
            try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)reopened;
                var q = journal.qualification(pending).orElseThrow();
                if (!q.id().equals(fresh) || !q.evidence().equals(retainedQualification)
                        || !journal.confirmation(pending).orElseThrow().equals(retainedConfirmation)
                        || !journal.latest(pending).orElseThrow().equals(retainedPublication))
                    throw new AssertionError("Reopen changed immutable qualification or confirmation");
            }
            checkPolicyVisibility(dir,allPublished,restored);
            System.out.println("CP5 POLICY obsoleteQualification="+obsolete+" freshQualification="+fresh
                    +" providerRevoked=true reviewerRevoked=true globalPolicyActivated=true unaffected="+unaffected);
        } finally { Files.writeString(policy,original); }
    }

    private static String activationAuditIdentity(Path policy) throws Exception {
        var events = new ArrayList<ResourceServer.AuditEvent>();
        ResourceServer.open(policy,events::add);
        if (events.size()!=1 || !events.getFirst().code().equals("POLICY_ACTIVATED")
                || events.getFirst().resource()==null
                || !events.getFirst().resource().startsWith("policy:sha256:"))
            throw new AssertionError("Successful policy load lacked activation audit evidence");
        return events.getFirst().resource();
    }

    private static void checkPolicyVisibility(Path dir, List<DiscoveryService.Candidate> baseline,
            Set<String> expected) throws Exception {
        if (!visibleOfferings(dir).equals(expected))
            throw new AssertionError("Policy visibility differs from exact unaffected set: "+visibleOfferings(dir));
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,600,30,16,16,8,8,64,4096,10,60),registry)) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                for (var row : baseline) {
                    boolean eligible = expected.contains(row.offering());
                    try {
                        var detail = discovery.describe(consumer,DiscoveryService.Kind.OFFERING,
                                row.offering(),UUID.randomUUID());
                        if (!eligible || !detail.iri().equals(row.offering()))
                            throw new AssertionError("Ineligible offering describable: "+row.offering());
                    } catch (IllegalArgumentException absent) {
                        if (eligible) throw absent;
                    }
                    if (runtime.currentlyPublished(store.current().id(),store.current().metadata().composition(),
                            row.provider(),row.asset(),row.offering(),row.binding())!=eligible)
                        throw new AssertionError("Runtime eligibility differs: "+row.offering());
                }
            }
        }
    }

    /** Change a canonical dependency between private qualification and human confirmation. */
    private static void checkpoint5Catalog(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        UUID pending;
        UUID obsolete;
        String oldDigest;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var inbox = (RegistrationInbox)store;
            pending = inbox.technicalRetry("https://identity.example.org/machines","api","cp5-policy")
                    .orElseThrow().id();
        }
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"api-client","api",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            if (!"PENDING_CONFIRMATION".equals(((SemanticRegistry)service.attach(SemanticRegistry::new))
                    .qualifyTechnical(provider,pending,UUID.randomUUID())))
                throw new AssertionError("Restored policy did not admit fresh qualification");
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var q = ((RegistryJournal)store).qualification(pending).orElseThrow();
            obsolete = q.id();
            oldDigest = JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var steward = security.authenticate(RegistrationCheck.token(key,"steward","steward",
                    "registry:read registry:declaration"),UUID.randomUUID());
            var catalog = new EnterpriseSemanticCatalog(store,security);
            var base = store.current().id();
            var old = catalog.find(steward,base,CAPABILITY,UUID.randomUUID()).orElseThrow();
            var revision = new EnterpriseSemanticCatalog.Definition("urn:fixture:work:","OrchestrateInternalWork",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"orchestrate internal work",
                    "Coordinate a governed internal work sequence with updated business guidance.",null,null);
            catalog.revise(steward,base,old.graph(),revision,UUID.randomUUID());
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            try { registry.confirmNative(reviewer,pending,obsolete,oldDigest,UUID.randomUUID());
                throw new AssertionError("Stale catalog qualification authorized publication");
            } catch (IllegalStateException expected) {
                if (!"QUALIFICATION_STALE".equals(expected.getMessage())) throw expected;
            }
            if (((RegistryJournal)store).confirmation(pending).isPresent())
                throw new AssertionError("Stale catalog qualification gained confirmation");
        }
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"api-client","api",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            if (!"PENDING_CONFIRMATION".equals(((SemanticRegistry)service.attach(SemanticRegistry::new))
                    .qualifyTechnical(provider,pending,UUID.randomUUID())))
                throw new AssertionError("Catalog change did not allow reassessment");
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var q = ((RegistryJournal)store).qualification(pending).orElseThrow();
            if (q.id().equals(obsolete)) throw new AssertionError("Catalog change reused obsolete qualification");
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            var digest = JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
            var result = (RegistryJournal.Decision)registry.confirmNative(reviewer,pending,q.id(),digest,UUID.randomUUID());
            if (!"PUBLISHED".equals(result.state())) throw new AssertionError("Fresh confirmation failed");
            System.out.println("CP5 CATALOG obsoleteQualification="+obsolete+" freshQualification="+q.id()
                    +" publication="+result.id());
        }
    }

    /** Check exact provider, source, operator and consumer boundaries in the shared installation. */
    private static void checkpoint5Isolation(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var baseline = visibleCandidates(dir,CAPABILITY);
        var offerings = baseline.stream().map(DiscoveryService.Candidate::offering)
                .collect(java.util.stream.Collectors.toSet());
        if (baseline.size()!=4 || offerings.size()!=4)
            throw new AssertionError("Isolation fixture needs four distinct publications");
        var assignments = installation.registrationAssignments();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var inbox = (RegistrationInbox)store;
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,assignments);
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            var publisher = security.applicationPublisher();
            var assessor = security.applicationAssessor();
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            for (String origin : ORIGINS) {
                String owner = PROVIDERS.get(origin);
                var row = baseline.stream().filter(candidate -> owner.equals(candidate.provider()))
                        .findFirst().orElseThrow();
                UUID id = registration(journal,inbox,origin);
                var members = journal.activePublicationMembers(id,store.current().id());
                if (!owner.equals(inbox.envelope(id).orElseThrow().provider())
                        || members.isEmpty() || !members.containsAll(Set.of(row.asset(),row.offering(),
                                row.contract(),row.binding()))
                        || members.stream().anyMatch(resource -> !owner.equals(
                                SemanticRegistry.ownerOf(assignments,resource)))
                        || !owner.equals(SemanticRegistry.ownerOf(assignments,row.offering()))
                        || !owner.equals(SemanticRegistry.ownerOf(assignments,row.contract()))
                        || !owner.equals(SemanticRegistry.ownerOf(assignments,row.binding())))
                    throw new AssertionError(origin+" publication ownership differs from assignment");
                if (!origin.equals("NATIVE")) {
                    var source = inbox.requireTechnical(id).registration();
                    var configured = new Gson().fromJson(Files.readString(dir.resolve(
                            origin.toLowerCase(Locale.ROOT)+"-source.json")),ContractSource.class);
                    if (!SOURCES.get(origin).equals(source.resource()) || !configured.id().equals(source.source())
                            || !owner.equals(assignments.get(source.resource())))
                        throw new AssertionError(origin+" exact technical source assignment changed");
                }
                var principal = security.authenticate(RegistrationCheck.token(key,owner+"-client",owner,
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                if (security.authorize(principal,Operation.MODIFY,row.offering(),
                        new ResourceServer.Owned(owner),UUID.randomUUID()).isEmpty())
                    throw new AssertionError(origin+" owner was denied its assigned resource");
                for (String foreign : ORIGINS) if (!foreign.equals(origin)) {
                    String other = PROVIDERS.get(foreign);
                    var outsider = security.authenticate(RegistrationCheck.token(key,other+"-client",other,
                            "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                    if (security.authorize(outsider,Operation.MODIFY,row.offering(),
                            new ResourceServer.Owned(owner),UUID.randomUUID()).isPresent())
                        throw new AssertionError(foreign+" modified "+origin+" resource");
                    if (security.authorize(outsider,Operation.MODIFY,row.offering(),
                            new ResourceServer.Owned(other),UUID.randomUUID()).isPresent())
                        throw new AssertionError(foreign+" claimed foreign namespace as its own");
                }
                if (!origin.equals("NATIVE")) {
                    var generated = new HashMap<String,String>();
                    for (String resource : members) {
                        if (!resource.startsWith(SOURCES.get(origin)+":published:"))
                            throw new AssertionError(origin+" generated member escaped assigned source");
                        generated.put(resource,SOURCES.get(origin));
                    }
                    security.govern(publisher,Operation.PUBLISH,members,generated,UUID.randomUUID());
                    try { security.govern(publisher,Operation.PUBLISH,Set.of(row.offering()),
                            Map.of(row.offering(),SOURCES.get(origin.equals("OPENAPI") ? "MCP" : "OPENAPI")),
                            UUID.randomUUID());
                        throw new AssertionError("Wrong generated source authorized "+origin);
                    } catch (SecurityException denied) {
                        if (!"RESOURCE_DENIED".equals(denied.getMessage())) throw denied;
                    }
                }
                security.govern(reviewer,Operation.APPROVE,Set.of(origin.equals("NATIVE")
                        ? row.offering() : SOURCES.get(origin)),UUID.randomUUID());
                if (!journal.qualification(id).isPresent() || !journal.confirmation(id).isPresent()
                        || !"PUBLISHED".equals(journal.latest(id).orElseThrow().state()))
                    throw new AssertionError(origin+" governed publication history missing");
            }
            security.govern(assessor,Operation.VALIDATE,Set.of(SOURCES.get("OPENAPI")),UUID.randomUUID());
            security.govern(publisher,Operation.PUBLISH,Set.of(SOURCES.get("OPENAPI")),UUID.randomUUID());
            for (var role : List.of(reviewer,publisher,assessor,consumer)) {
                Operation forbidden = role==reviewer ? Operation.PUBLISH : Operation.APPROVE;
                try { security.govern(role,forbidden,Set.of(SOURCES.get("OPENAPI")),UUID.randomUUID());
                    throw new AssertionError("Role crossed approval/publication boundary");
                } catch (SecurityException denied) {
                    if (!"RESOURCE_DENIED".equals(denied.getMessage())) throw denied;
                }
            }
            try { security.discoveryResources(reviewer,UUID.randomUUID());
                throw new AssertionError("Reviewer acquired consumer access");
            } catch (SecurityException denied) {
                if (!"RESOURCE_DENIED".equals(denied.getMessage())) throw denied;
            }
            if (!registry.execute(reviewer,Operation.READ,registration(journal,inbox,"NATIVE"),
                    null,UUID.randomUUID()).toString().contains("PUBLISHED"))
                throw new AssertionError("Reviewer lost authorized history access");
        }
        for (String origin : List.of("OPENAPI","MCP","A2A")) {
            var source = new Gson().fromJson(Files.readString(dir.resolve(
                    origin.toLowerCase(Locale.ROOT)+"-source.json")),ContractSource.class);
            try (var service = RegistrationService.open(dir)) {
                String foreign = PROVIDERS.get(origin.equals("OPENAPI") ? "MCP" : "OPENAPI");
                var outsider = service.authenticate(RegistrationCheck.token(key,foreign+"-client",foreign,
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                try { service.submitTechnical(outsider,source,UUID.randomUUID(),"1","cp5c-foreign",
                        Files.readAllBytes(dir.resolve(origin.toLowerCase(Locale.ROOT)+".json")),UUID.randomUUID());
                    throw new AssertionError(foreign+" submitted "+origin+" source");
                } catch (SecurityException denied) {
                    if (!"RESOURCE_DENIED".equals(denied.getMessage())) throw denied;
                }
            }
        }
        if (!visibleOfferings(dir).equals(offerings))
            throw new AssertionError("Isolation denials changed unrelated publications");
        verify(dir);
        System.out.println("CP5 ISOLATION providers=4 sources=3 crossProviderDenied=12 rolesSeparated=true"
                +" generatedSources=3 reopenedOfferings="+offerings.size());
    }

    private static void checkEffectiveTechnicalIndex(SemanticRegistry registry, RegistryJournal journal,
            Tdb2KnowledgeStore store, Map<UUID,String> registrations, Set<String> validSources) {
        var expected = new HashSet<String>();
        for (var entry : registrations.entrySet()) if (validSources.contains(entry.getValue()))
            for (String resource : journal.activePublicationMembers(entry.getKey(),store.current().id()))
                if (resource.startsWith(entry.getValue()+":published:")) expected.add(resource);
        var actual = registry.publishedGeneratedResources(Set.copyOf(SOURCES.values()),store.current().id(),
                System.nanoTime()+30_000_000_000L);
        if (!actual.equals(expected))
            throw new AssertionError("Effective technical source index differs from publication membership: expected="
                    +expected+" actual="+actual);
    }

    /** Compare recovered source indexes with current journal membership without changing the store. */
    private static void checkpoint7Index(Path dir) throws Exception {
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var inbox = (RegistrationInbox)store;
            var registrations = new LinkedHashMap<UUID,String>();
            for (String origin : List.of("OPENAPI", "MCP", "A2A"))
                for (UUID id : journal.list(Optional.empty(),envelope -> origin.equals(envelope.origin())))
                    if (journal.confirmation(id).isPresent()) registrations.put(id,SOURCES.get(origin));
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            checkEffectiveTechnicalIndex(registry,journal,store,registrations,Set.copyOf(SOURCES.values()));
            UUID nativeId = registration(journal,inbox,"NATIVE");
            if (!journal.activePublicationMembers(nativeId,store.current().id())
                    .contains("urn:fixture:native:offer1")
                    || !journal.nativeOfferingRegistration("urn:fixture:native:offer1")
                            .equals(Optional.of(nativeId)))
                throw new AssertionError("Recovered Native source index differs from publication membership");
            System.out.println("CP7 INDEX verified at head="+store.current().id());
        }
    }

    /** Retain one independently confirmable registration alongside the four published origins. */
    private static void checkpoint7Pending(Path dir) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var source = new Gson().fromJson(Files.readString(dir.resolve("openapi-source.json")),ContractSource.class);
        var card = JsonParser.parseString(Files.readString(dir.resolve("openapi.json"))).getAsJsonObject();
        var operation = card.getAsJsonObject("paths").getAsJsonObject("/work").getAsJsonObject("post").deepCopy();
        operation.addProperty("operationId","OrchestrateInternalWork");
        var path = new JsonObject();
        path.add("post",operation);
        card.getAsJsonObject("paths").remove("/work");
        card.getAsJsonObject("paths").add("/cp7-pending",path);
        card.getAsJsonObject("info").addProperty("version","3");
        UUID pending;
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"api-client","api",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            pending = service.submitTechnical(provider,source,UUID.randomUUID(),"3","cp7-pending",
                    card.toString().getBytes(StandardCharsets.UTF_8),UUID.randomUUID()).receipt().registrationId();
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            if (!"PENDING_CONFIRMATION".equals(registry.qualifyTechnical(provider,pending,UUID.randomUUID())))
                throw new AssertionError("CP7 registration did not reach Pending Confirmation");
        }
        Files.writeString(dir.resolve("cp7-pending-id"),pending.toString());
        System.out.println("CP7 PENDING registration="+pending);
    }

    /** Compare exact durable governance and private evidence with the pre-export state. */
    private static void checkpoint7State(Path dir,boolean baseline) throws Exception {
        var installation = new Installation(dir);
        UUID pending = UUID.fromString(Files.readString(dir.resolve("cp7-pending-id")));
        var rows = new LinkedHashMap<String,Object>();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var inbox = (RegistrationInbox)store;
            rows.put("head",store.current().id().toString());
            for (String origin : ORIGINS) {
                UUID id = registration(journal,inbox,origin);
                if (!"PUBLISHED".equals(journal.latest(id).orElseThrow().state()))
                    throw new AssertionError(origin+" baseline publication changed");
                rows.put(origin+"-id",id.toString());
                rows.put(origin+"-qualification",journal.qualification(id).orElseThrow().toString());
                rows.put(origin+"-confirmation",journal.confirmation(id).orElseThrow().toString());
                rows.put(origin+"-publication",journal.latest(id).orElseThrow().toString());
                rows.put(origin+"-members",new TreeSet<>(journal.activePublicationMembers(id,store.current().id())));
            }
            var withdrawn = journal.list(Optional.empty(),envelope -> "OPENAPI".equals(envelope.origin()))
                    .stream().filter(id -> journal.inspect(id).recent().stream()
                            .anyMatch(row -> "WITHDRAWN".equals(row.state()))).toList();
            if (withdrawn.size()!=1) throw new AssertionError("Expected one withdrawn publication: "+withdrawn);
            UUID withdrawnId = withdrawn.getFirst();
            if (!journal.activePublicationMembers(withdrawnId,store.current().id()).isEmpty()
                    || journal.inspect(withdrawnId).recent().stream().noneMatch(row -> "PUBLISHED".equals(row.state()))
                    || journal.inspect(withdrawnId).recent().stream().noneMatch(row -> "WITHDRAWN".equals(row.state())))
                throw new AssertionError("Withdrawal history or membership changed");
            rows.put("withdrawn-id",withdrawnId.toString());
            rows.put("withdrawn-qualification",journal.qualification(withdrawnId).orElseThrow().toString());
            rows.put("withdrawn-confirmation",journal.confirmation(withdrawnId).orElseThrow().toString());
            rows.put("withdrawn-history",journal.inspect(withdrawnId).recent().toString());
            var q = journal.qualification(pending).orElseThrow();
            if (!"PENDING_CONFIRMATION".equals(q.state()) || journal.confirmation(pending).isPresent()
                    || journal.latest(pending).isPresent())
                throw new AssertionError("Pending registration was confirmed or published");
            rows.put("pending-id",pending.toString());
            rows.put("pending-qualification",q.toString());
            UUID incomplete = inbox.technicalRetry("https://identity.example.org/machines","mcp","triage")
                    .orElseThrow().id();
            var triage = journal.qualification(incomplete).orElseThrow();
            if (!"EXCEPTION_TRIAGE".equals(triage.state()) || journal.confirmation(incomplete).isPresent()
                    || journal.latest(incomplete).map(row -> "PUBLISHED".equals(row.state())).orElse(false))
                throw new AssertionError("Incomplete MCP registration left private triage");
            rows.put("triage-id",incomplete.toString());
            rows.put("triage-qualification",triage.toString());
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            try { registry.execute(consumer,Operation.READ,pending,null,UUID.randomUUID());
                throw new AssertionError("Consumer read private pending registration");
            } catch (SecurityException expected) { /* Current resource grant denies private evidence. */ }
            try { registry.execute(consumer,Operation.READ,incomplete,null,UUID.randomUUID());
                throw new AssertionError("Consumer read private triage registration");
            } catch (SecurityException expected) { /* Private triage is never public catalog evidence. */ }
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            if (!registry.execute(reviewer,Operation.READ,pending,null,UUID.randomUUID())
                    .toString().contains(pending.toString()))
                throw new AssertionError("Reviewer cannot inspect pending registration");
        }
        String state = new Gson().toJson(rows);
        Path witness = dir.resolve("cp7-state.json");
        if (baseline) Files.writeString(witness,state);
        else if (!state.equals(Files.readString(witness)))
            throw new AssertionError("Restart or restore changed immutable CP7 state");
        if (visibleCandidates(dir,CAPABILITY).size()!=4)
            throw new AssertionError("Pending, triage or withdrawal changed Discovery");
        System.out.println("CP7 STATE "+(baseline?"CAPTURED":"VERIFIED")+" pending="+pending);
    }

    /** Complete the restored pending registration only through current independent reviewer authority. */
    private static void checkpoint7Complete(Path dir) throws Exception {
        UUID pending = UUID.fromString(Files.readString(dir.resolve("cp7-pending-id")));
        var before = visibleOfferings(dir);
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var q = journal.qualification(pending).orElseThrow();
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
            var provider = security.authenticate(RegistrationCheck.token(key,"api-client","api",
                    "registry:approve"),UUID.randomUUID());
            String digest = JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
            try { registry.confirmNative(provider,pending,q.id(),digest,UUID.randomUUID());
                throw new AssertionError("Provider bypassed independent confirmation");
            } catch (SecurityException | IllegalArgumentException expected) { /* Independent reviewer required. */ }
            if (journal.confirmation(pending).isPresent())
                throw new AssertionError("Denied confirmation wrote history");
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            var published = (RegistryJournal.Decision)registry.confirmNative(reviewer,pending,q.id(),digest,
                    UUID.randomUUID());
            if (!"PUBLISHED".equals(published.state()) || journal.confirmation(pending).isEmpty())
                throw new AssertionError("Restored pending registration did not publish");
        }
        var after = visibleOfferings(dir);
        if (after.size()!=5 || !after.containsAll(before))
            throw new AssertionError("Restored confirmation disturbed the four original offerings");
        System.out.println("CP7 RESTORED CONFIRMATION registration="+pending+" offerings="+after.size());
    }

    /** A fresh packaged JVM must acquire a new lease without changing semantic publication. */
    private static void checkpoint7Lease(Path dir,boolean restarted) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        Path witness = dir.resolve("cp7-lease.txt");
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            var provider = security.authenticate(RegistrationCheck.token(key,"native-client","native",
                    "runtime:register runtime:heartbeat runtime:deregister"),UUID.randomUUID());
            var policy = new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60);
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),policy,registry)) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                String composition = store.current().metadata().composition();
                var all = new DiscoveryService.Request(composition,CAPABILITY,16,List.of(),List.of(),Set.of(),true,null);
                var live = new DiscoveryService.Request(composition,CAPABILITY,16,List.of(),List.of(),Set.of(),false,null);
                var published = discovery.search(consumer,all,UUID.randomUUID()).conditional();
                if (published.size()!=4 || !discovery.search(consumer,live,UUID.randomUUID()).conditional().isEmpty())
                    throw new AssertionError("Restart retained a process-local runtime lease");
                var nativeRow = published.stream().filter(row -> "native".equals(row.provider()))
                        .findFirst().orElseThrow();
                var instance = new RuntimeInstance("cp7-restart",composition,nativeRow.asset(),
                        Set.of(nativeRow.offering()),Set.of(nativeRow.binding()));
                if (!runtime.lookup("native",nativeRow.asset(),nativeRow.offering(),nativeRow.binding()).isEmpty())
                    throw new AssertionError("Runtime lookup retained prior process state");
                var lease = runtime.register(provider,instance,UUID.randomUUID());
                if (discovery.search(consumer,live,UUID.randomUUID()).conditional().stream()
                        .filter(row -> nativeRow.offering().equals(row.offering())).count()!=1)
                    throw new AssertionError("Explicit restarted lease did not restore availability");
                if (restarted) {
                    String[] original = Files.readString(witness).split("\\|",-1);
                    if (!original[0].equals(store.current().id().toString())
                            || original[1].equals(lease.generation().toString()))
                        throw new AssertionError("Restart duplicated publication or reused old lease generation");
                } else Files.writeString(witness,store.current().id()+"|"+lease.generation());
                System.out.println("CP7 LEASE "+(restarted?"RESTARTED":"STARTED")+
                        " generation="+lease.generation()+" published="+published.size());
            }
        }
    }

    /** Inject one post-confirmation publication interruption through the existing journal seam. */
    private static void checkpoint7Interrupt(Path dir) throws Exception {
        UUID pending = UUID.fromString(Files.readString(dir.resolve("cp7-pending-id")));
        var installation = new Installation(dir);
        var before = visibleOfferings(dir);
        if (before.size()!=4) throw new AssertionError("Interruption fixture lost baseline publications");
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var q = journal.qualification(pending).orElseThrow();
            UUID head = store.current().id();
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            var fault = (RegistryJournal)java.lang.reflect.Proxy.newProxyInstance(
                    RegistryJournal.class.getClassLoader(),new Class<?>[]{RegistryJournal.class},
                    (proxy,method,args) -> {
                        if (method.getName().equals("publishConfirmedNative"))
                            throw new IllegalStateException("INJECTED_INTERRUPTION");
                        try { return method.invoke(store,args); }
                        catch (java.lang.reflect.InvocationTargetException wrapped) { throw wrapped.getCause(); }
                    });
            var registry = new SemanticRegistry(security,store,store,fault,store,store,
                    installation.registrationAssignments());
            String digest = JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
            try { registry.confirmNative(reviewer,pending,q.id(),digest,UUID.randomUUID());
                throw new AssertionError("Injected publication interruption did not occur");
            } catch (IllegalStateException expected) {
                if (!"INJECTED_INTERRUPTION".equals(expected.getMessage())) throw expected;
            }
            if (!head.equals(store.current().id()) || journal.confirmation(pending).isEmpty()
                    || !"CONFIRMED".equals(journal.latest(pending).orElseThrow().state()))
                throw new AssertionError("Interrupted confirmation had non-atomic publication outcome");
            Files.writeString(dir.resolve("cp7-interrupted-head"),head.toString());
            Files.writeString(dir.resolve("cp7-interrupted-qualification"),q.toString());
            Files.writeString(dir.resolve("cp7-interrupted-registrations"),
                    new TreeSet<>(journal.list(Optional.empty(),envelope -> true)).toString());
        }
        if (!before.equals(visibleOfferings(dir)))
            throw new AssertionError("Interrupted publication changed visible offerings");
        System.out.println("CP7 INTERRUPTED confirmed="+pending+" visible="+before.size());
    }

    /** Reconcile the confirmed journal event in a fresh packaged JVM exactly once. */
    private static void checkpoint7Reconcile(Path dir) throws Exception {
        UUID pending = UUID.fromString(Files.readString(dir.resolve("cp7-pending-id")));
        var installation = new Installation(dir);
        var before = visibleOfferings(dir);
        if (before.size()!=4) throw new AssertionError("Partial publication visible before reconciliation");
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            UUID head = UUID.fromString(Files.readString(dir.resolve("cp7-interrupted-head")));
            if (!head.equals(store.current().id())
                    || !journal.qualification(pending).orElseThrow().toString()
                            .equals(Files.readString(dir.resolve("cp7-interrupted-qualification"))))
                throw new AssertionError("Restart changed interrupted evidence");
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var confirmation = journal.confirmation(pending).orElseThrow();
            if (registry.reconcileNative(16)!=1 || registry.reconcileNative(16)!=0)
                throw new AssertionError("Reconciliation did not complete exactly once");
            if (!"PUBLISHED".equals(journal.latest(pending).orElseThrow().state())
                    || !confirmation.equals(journal.confirmation(pending).orElseThrow())
                    || head.equals(store.current().id())
                    || !journal.qualification(pending).orElseThrow().toString()
                            .equals(Files.readString(dir.resolve("cp7-interrupted-qualification")))
                    || !new TreeSet<>(journal.list(Optional.empty(),envelope -> true)).toString()
                            .equals(Files.readString(dir.resolve("cp7-interrupted-registrations"))))
                throw new AssertionError("Reconciliation changed confirmation or missed publication");
            long catalog = store.current().active().stream()
                    .filter(graph -> graph.startsWith("urn:karabakom:enterprise:vocabulary:v-")).count();
            if (catalog!=2) throw new AssertionError("Reconciliation duplicated canonical catalog identity");
        }
        var after = visibleOfferings(dir);
        if (after.size()!=5 || !after.containsAll(before))
            throw new AssertionError("Reconciliation duplicated or lost an unrelated offering");
        checkpoint7Index(dir);
        System.out.println("CP7 RECONCILED registration="+pending+" offerings="+after.size());
    }

    /** Compare indexed membership and the two existing governance evidence channels. */
    private static void checkpoint5IndexAudit(Path dir) throws Exception {
        var installation = new Installation(dir);
        var policy = dir.resolve("karabakom.yaml");
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var baseline = visibleCandidates(dir,CAPABILITY);
        if (baseline.size()!=4) throw new AssertionError("Audit fixture needs four published origins");
        var originalPolicy = Files.readString(policy);
        var events = new ArrayList<ResourceServer.AuditEvent>();
        var registrations = new LinkedHashMap<UUID,String>();
        var qualifications = new HashMap<UUID,RegistryJournal.Qualification>();
        var confirmations = new HashMap<UUID,RegistryJournal.Confirmation>();
        var publications = new HashMap<UUID,RegistryJournal.Decision>();
        UUID originalApi;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var inbox = (RegistrationInbox)store;
            originalApi = registration(journal,inbox,"OPENAPI");
            for (String origin : ORIGINS) {
                UUID id = registration(journal,inbox,origin);
                qualifications.put(id,journal.qualification(id).orElseThrow());
                confirmations.put(id,journal.confirmation(id).orElseThrow());
                publications.put(id,journal.latest(id).orElseThrow());
                if (!origin.equals("NATIVE")) registrations.put(id,SOURCES.get(origin));
            }
            var security = ResourceServer.open(policy,events::add);
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            checkEffectiveTechnicalIndex(registry,journal,store,registrations,Set.copyOf(SOURCES.values()));
            if (!journal.activePublicationMembers(registration(journal,inbox,"NATIVE"),store.current().id())
                    .contains("urn:fixture:native:offer1")
                    || !journal.nativeOfferingRegistration("urn:fixture:native:offer1")
                            .equals(Optional.of(registration(journal,inbox,"NATIVE"))))
                throw new AssertionError("Native source membership differs from published offering");
        }
        var oldSource = new Gson().fromJson(Files.readString(dir.resolve("openapi-source.json")),ContractSource.class);
        var card = JsonParser.parseString(Files.readString(dir.resolve("openapi.json"))).getAsJsonObject();
        var path = new JsonObject();
        path.add("post",card.getAsJsonObject("paths").getAsJsonObject("/work")
                .getAsJsonObject("post").deepCopy());
        card.getAsJsonObject("paths").remove("/work");
        card.getAsJsonObject("paths").add("/cp5d-successor",path);
        card.getAsJsonObject("info").addProperty("version","2");
        UUID successor = submitReturnHttp(dir,"OPENAPI",installation.verify(),oldSource,"2",
                card.toString().getBytes(StandardCharsets.UTF_8),key);
        UUID confirmationCorrelation = UUID.randomUUID();
        UUID withdrawalCorrelation = UUID.randomUUID();
        UUID denialCorrelation = UUID.randomUUID();
        RegistryJournal.Decision withdrawal;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var q = journal.qualification(successor).orElseThrow();
            if (!"PENDING_CONFIRMATION".equals(q.state()) || journal.confirmation(successor).isPresent())
                throw new AssertionError("Successor lacked private automatic qualification");
            qualifications.put(successor,q);
            var security = ResourceServer.open(policy,events::add);
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            var digest = JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
            var published = (RegistryJournal.Decision)registry.confirmNative(reviewer,successor,q.id(),digest,
                    confirmationCorrelation);
            if (!"PUBLISHED".equals(published.state())) throw new AssertionError("Successor not published");
            confirmations.put(successor,journal.confirmation(successor).orElseThrow());
            publications.put(successor,published);
            registrations.put(successor,SOURCES.get("OPENAPI"));
            checkEffectiveTechnicalIndex(registry,journal,store,registrations,Set.copyOf(SOURCES.values()));
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            try { registry.execute(consumer,Operation.READ,originalApi,null,denialCorrelation);
                throw new AssertionError("Consumer inspected private governance history");
            } catch (SecurityException denied) {
                if (!"RESOURCE_DENIED".equals(denied.getMessage())) throw denied;
            }
            if (!registry.execute(reviewer,Operation.READ,originalApi,null,UUID.randomUUID())
                    .toString().contains(publications.get(originalApi).id().toString()))
                throw new AssertionError("Authorized reviewer lost historical publication access");
            var withdrawer = security.authenticate(RegistrationCheck.token(key,"withdrawer","withdrawer",
                    "registry:withdraw"),UUID.randomUUID());
            var members = journal.activePublicationMembers(successor,store.current().id());
            withdrawal = (RegistryJournal.Decision)registry.withdrawImported(withdrawer,successor,
                    store.current().id(),members,"retire successor",withdrawalCorrelation);
            if (!"WITHDRAWN".equals(withdrawal.state())
                    || !journal.activePublicationMembers(successor,store.current().id()).isEmpty())
                throw new AssertionError("Withdrawal retained successor membership");
            checkEffectiveTechnicalIndex(registry,journal,store,registrations,Set.copyOf(SOURCES.values()));
        }
        checkPolicyVisibility(dir,baseline,baseline.stream().map(DiscoveryService.Candidate::offering)
                .collect(java.util.stream.Collectors.toSet()));
        String oldSourceJson = new Gson().toJson(oldSource);
        var newSource = new ContractSource(UUID.nameUUIDFromBytes("openapi-cp5d-source".getBytes(StandardCharsets.UTF_8)),
                oldSource.configuration(),oldSource.format(),oldSource.adapter());
        String newSourceJson = new Gson().toJson(newSource);
        String oldPin = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(oldSourceJson.getBytes(StandardCharsets.UTF_8)));
        String newPin = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(newSourceJson.getBytes(StandardCharsets.UTF_8)));
        String sourceEntry = "'"+SOURCES.get("OPENAPI")+"': '"+oldSource.id()+"'";
        String pinEntry = "'"+oldSource.id()+"': '"+oldPin+"'";
        if (!originalPolicy.contains(sourceEntry) || !originalPolicy.contains(pinEntry))
            throw new AssertionError("Original source configuration differs from fixture");
        String stalePolicy = originalPolicy.replace(sourceEntry,
                "'"+SOURCES.get("OPENAPI")+"': '"+newSource.id()+"'")
                .replace(pinEntry,"'"+newSource.id()+"': '"+newPin+"'");
        Files.writeString(policy,stalePolicy);
        try {
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                var security = ResourceServer.open(policy,events::add);
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var valid = Set.of(SOURCES.get("MCP"),SOURCES.get("A2A"));
                checkEffectiveTechnicalIndex(registry,journal,store,registrations,valid);
            }
            var unaffected = baseline.stream().filter(row -> !"api".equals(row.provider()))
                    .map(DiscoveryService.Candidate::offering)
                    .collect(java.util.stream.Collectors.toSet());
            checkPolicyVisibility(dir,baseline,unaffected);
            String reviewerGrant = originalPolicy.lines().filter(line -> line.startsWith("        reviewer: {"))
                    .findFirst().orElseThrow();
            String revoked = originalPolicy.replace(reviewerGrant,
                    reviewerGrant.replace(",'registry:approve'",""));
            if (revoked.equals(originalPolicy)) throw new AssertionError("Reviewer revocation changed nothing");
            Files.writeString(policy,revoked);
            UUID revokedCorrelation = UUID.randomUUID();
            var revokedSecurity = ResourceServer.open(policy,events::add);
            var revokedReviewer = revokedSecurity.authenticate(human(key),UUID.randomUUID());
            try { revokedSecurity.govern(revokedReviewer,Operation.APPROVE,
                    Set.of(SOURCES.get("OPENAPI")),revokedCorrelation);
                throw new AssertionError("Revoked reviewer retained approval authority");
            } catch (SecurityException denied) {
                if (!"RESOURCE_DENIED".equals(denied.getMessage())) throw denied;
            }
            Files.writeString(policy,originalPolicy);
            ResourceServer.open(policy,events::add);
            if (events.stream().noneMatch(event -> confirmationCorrelation.equals(event.correlation())
                    && event.code().equals("AUTHORIZED") && event.operation()==Operation.APPROVE)
                    || events.stream().noneMatch(event -> confirmationCorrelation.equals(event.correlation())
                    && event.code().equals("AUTHORIZED") && event.operation()==Operation.PUBLISH)
                    || events.stream().noneMatch(event -> withdrawalCorrelation.equals(event.correlation())
                    && event.code().equals("AUTHORIZED") && event.operation()==Operation.WITHDRAW)
                    || events.stream().noneMatch(event -> denialCorrelation.equals(event.correlation())
                    && event.code().equals("RESOURCE_DENIED") && event.operation()==Operation.READ)
                    || events.stream().noneMatch(event -> revokedCorrelation.equals(event.correlation())
                    && event.code().equals("RESOURCE_DENIED") && event.operation()==Operation.APPROVE))
                throw new AssertionError("Security audit lacks correlated governance or denial event");
            var activations = events.stream().filter(event -> event.code().equals("POLICY_ACTIVATED"))
                    .map(ResourceServer.AuditEvent::resource).toList();
            if (activations.size()<4 || !activations.getLast().equals(activations.getFirst())
                    || activations.stream().noneMatch(identity -> !identity.equals(activations.getFirst())))
                throw new AssertionError("Policy activation and revocation audit identities missing");
            for (var event : events) if (event.event()==null || event.timestamp()==null
                    || event.code()==null || event.issuer()!=null
                    && !"https://identity.example.org/machines".equals(event.issuer())
                    || event.resource()!=null && !event.resource().matches("policy:sha256:[0-9a-f]{64}"))
                throw new AssertionError("Security audit contained unredacted or malformed event: "+event);
            try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)reopened;
                for (var entry : qualifications.entrySet()) {
                    UUID id = entry.getKey();
                    if (!journal.qualification(id).orElseThrow().equals(entry.getValue())
                            || !journal.confirmation(id).orElseThrow().equals(confirmations.get(id))
                            || !journal.latest(id).orElseThrow().equals(publications.get(id)))
                        throw new AssertionError("Reopen changed immutable governance evidence: "+id);
                }
                if (journal.inspect(successor).recent().stream().noneMatch(row -> row.equals(withdrawal))
                        || !journal.activePublicationMembers(successor,reopened.current().id()).isEmpty())
                    throw new AssertionError("Reopen lost withdrawal history or membership");
                var security = ResourceServer.open(policy,events::add);
                var registry = SemanticRegistry.fromStorage(security,reopened,installation.registrationAssignments());
                checkEffectiveTechnicalIndex(registry,journal,reopened,registrations,Set.copyOf(SOURCES.values()));
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                if (!registry.execute(reviewer,Operation.READ,successor,null,UUID.randomUUID())
                        .toString().contains(withdrawal.id().toString()))
                    throw new AssertionError("Authorized reviewer could not inspect withdrawal history");
            }
            checkPolicyVisibility(dir,baseline,baseline.stream().map(DiscoveryService.Candidate::offering)
                    .collect(java.util.stream.Collectors.toSet()));
            System.out.println("CP5 INDEX AUDIT successor="+successor+" withdrawal="+withdrawal.id()
                    +" indexedTechnical="+registrations.size()+" securityEvents="+events.size()
                    +" activations="+activations.size()+" correlated=true redacted=true reopened=true");
        } finally { Files.writeString(policy,originalPolicy); }
    }

    /** Rotate an installed technical source after qualification, retaining all original evidence. */
    private static void checkpoint5Technical(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var baseline = visibleCandidates(dir,CAPABILITY);
        if (baseline.size()!=4) throw new AssertionError("Expected four governed publications");
        var canonical = canonicalDefinitions(installation);
        var unaffected = baseline.stream().filter(row -> !row.provider().equals("api"))
                .map(DiscoveryService.Candidate::offering).collect(java.util.stream.Collectors.toSet());
        var oldApiOfferings = baseline.stream().filter(row -> row.provider().equals("api"))
                .map(DiscoveryService.Candidate::offering).collect(java.util.stream.Collectors.toSet());
        var oldSource = new Gson().fromJson(Files.readString(dir.resolve("openapi-source.json")),ContractSource.class);
        var card = JsonParser.parseString(Files.readString(dir.resolve("openapi.json"))).getAsJsonObject();
        var operation = card.getAsJsonObject("paths").getAsJsonObject("/work").getAsJsonObject("post").deepCopy();
        var path = new JsonObject();
        path.add("post",operation);
        card.getAsJsonObject("paths").remove("/work");
        card.getAsJsonObject("paths").add("/checkpoint",path);
        byte[] pendingBytes = card.toString().getBytes(StandardCharsets.UTF_8);
        UUID pending;
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"api-client","api",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            pending = service.submitTechnical(provider,oldSource,UUID.randomUUID(),"1","cp5b-pending",
                    pendingBytes,UUID.randomUUID()).receipt().registrationId();
            if (!"PENDING_CONFIRMATION".equals(((SemanticRegistry)service.attach(SemanticRegistry::new))
                    .qualifyTechnical(provider,pending,UUID.randomUUID())))
                throw new AssertionError("Original technical source did not qualify");
        }
        RegistryJournal.Qualification oldQualification;
        RegistryJournal.Qualification oldPublishedQualification;
        RegistryJournal.Confirmation oldPublishedConfirmation;
        RegistryJournal.Decision oldPublication;
        UUID oldPublished;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            oldQualification = journal.qualification(pending).orElseThrow();
            String binding = oldSource.id()+"/1";
            var identity = JsonParser.parseString(oldQualification.evidence()).getAsJsonObject()
                    .getAsJsonObject("identity");
            var contracts = identity.getAsJsonArray("contracts");
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(pendingBytes));
            if (contracts.size()!=1 || !binding.equals(contracts.get(0).getAsJsonObject().get("binding").getAsString())
                    || !"1".equals(contracts.get(0).getAsJsonObject().get("revision").getAsString())
                    || !digest.equals(contracts.get(0).getAsJsonObject().get("documentDigest").getAsString()))
                throw new AssertionError("Qualification lacks exact technical contract pin");
            oldPublished = journal.list(Optional.empty(),row -> "OPENAPI".equals(row.origin())).stream()
                    .filter(id -> journal.latest(id).filter(decision -> "PUBLISHED".equals(decision.state()))
                            .isPresent()).findFirst().orElseThrow();
            oldPublishedQualification = journal.qualification(oldPublished).orElseThrow();
            oldPublishedConfirmation = journal.confirmation(oldPublished).orElseThrow();
            oldPublication = journal.latest(oldPublished).orElseThrow();
        }
        var newSource = new ContractSource(UUID.nameUUIDFromBytes("openapi-cp5b-source".getBytes(StandardCharsets.UTF_8)),
                oldSource.configuration(),oldSource.format(),oldSource.adapter());
        var policy = dir.resolve("karabakom.yaml");
        String oldPolicy = Files.readString(policy);
        String oldSourceJson = new Gson().toJson(oldSource);
        String newSourceJson = new Gson().toJson(newSource);
        String oldPin = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(oldSourceJson.getBytes(StandardCharsets.UTF_8)));
        String newPin = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(newSourceJson.getBytes(StandardCharsets.UTF_8)));
        String sourceEntry = "'"+SOURCES.get("OPENAPI")+"': '"+oldSource.id()+"'";
        String pinEntry = "'"+oldSource.id()+"': '"+oldPin+"'";
        if (!oldPolicy.contains(sourceEntry) || !oldPolicy.contains(pinEntry))
            throw new AssertionError("Installed original source pin differs from fixture");
        Files.writeString(policy,oldPolicy.replace(sourceEntry,"'"+SOURCES.get("OPENAPI")+"': '"+newSource.id()+"'")
                .replace(pinEntry,"'"+newSource.id()+"': '"+newPin+"'"));
        try {
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                var security = ResourceServer.open(policy);
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                String oldDigest = JsonParser.parseString(oldQualification.evidence()).getAsJsonObject()
                        .get("digest").getAsString();
                try { registry.confirmNative(reviewer,pending,oldQualification.id(),oldDigest,UUID.randomUUID());
                    throw new AssertionError("Obsolete technical source confirmed pending qualification");
                } catch (IllegalStateException | IllegalArgumentException rejected) {
                    if (!Set.of("INVALID_TECHNICAL_REGISTRATION","STALE_IMPORT_CONTEXT",
                            "QUALIFICATION_STALE").contains(rejected.getMessage())) throw rejected;
                }
                if (journal.confirmation(pending).isPresent() || journal.latest(pending).isPresent())
                    throw new AssertionError("Stale technical dependency changed pending history");
            }
            checkPolicyVisibility(dir,baseline,unaffected);
            card.getAsJsonObject("paths").remove("/checkpoint");
            card.getAsJsonObject("paths").add("/checkpoint2",path);
            byte[] successorBytes = card.toString().getBytes(StandardCharsets.UTF_8);
            UUID successor = submitReturnHttp(dir,"OPENAPI",installation.verify(),newSource,"1",successorBytes,key);
            RegistryJournal.Qualification fresh;
            RegistryJournal.Confirmation confirmation;
            RegistryJournal.Decision publication;
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                fresh = journal.qualification(successor).orElseThrow();
                String binding = newSource.id()+"/1";
                var contracts = JsonParser.parseString(fresh.evidence()).getAsJsonObject()
                        .getAsJsonObject("identity").getAsJsonArray("contracts");
                String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                        .digest(successorBytes));
                if (!"PENDING_CONFIRMATION".equals(fresh.state()) || fresh.id().equals(oldQualification.id())
                        || contracts.size()!=1 || !binding.equals(contracts.get(0).getAsJsonObject()
                                .get("binding").getAsString())
                        || !"1".equals(contracts.get(0).getAsJsonObject().get("revision").getAsString())
                        || !digest.equals(contracts.get(0).getAsJsonObject().get("documentDigest").getAsString())
                        || journal.confirmation(successor).isPresent())
                    throw new AssertionError("Successor did not receive automatic independent qualification");
                var security = ResourceServer.open(policy);
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                try { registry.confirmNative(reviewer,successor,oldQualification.id(),
                        JsonParser.parseString(oldQualification.evidence()).getAsJsonObject().get("digest").getAsString(),
                        UUID.randomUUID());
                    throw new AssertionError("Stale qualification authorized successor");
                } catch (IllegalStateException rejected) {
                    if (!"QUALIFICATION_STALE".equals(rejected.getMessage())) throw rejected;
                }
                if (journal.latest(successor).isPresent())
                    throw new AssertionError("Successor published before independent confirmation");
                publication = (RegistryJournal.Decision)registry.confirmNative(reviewer,successor,fresh.id(),
                        JsonParser.parseString(fresh.evidence()).getAsJsonObject().get("digest").getAsString(),
                        UUID.randomUUID());
                if (!"PUBLISHED".equals(publication.state())) throw new AssertionError("Fresh publication failed");
                confirmation = journal.confirmation(successor).orElseThrow();
            }
            var current = visibleCandidates(dir,CAPABILITY);
            var expected = current.stream().map(DiscoveryService.Candidate::offering)
                    .collect(java.util.stream.Collectors.toSet());
            var freshOfferings = publishedOfferings(fresh.evidence());
            if (expected.size()!=4 || !expected.containsAll(unaffected)
                    || freshOfferings.size()!=1 || !expected.containsAll(freshOfferings)
                    || !Collections.disjoint(expected,oldApiOfferings))
                throw new AssertionError("Successor changed unrelated publication set");
            var all = new ArrayList<>(baseline);
            all.addAll(current.stream().filter(row -> row.provider().equals("api")).toList());
            checkPolicyVisibility(dir,all,expected);
            if (!canonicalDefinitions(installation).equals(canonical))
                throw new AssertionError("Technical source rotation changed canonical catalog history");
            try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)reopened;
                if (!journal.qualification(pending).orElseThrow().equals(oldQualification)
                        || journal.confirmation(pending).isPresent() || journal.latest(pending).isPresent()
                        || !journal.qualification(oldPublished).orElseThrow().equals(oldPublishedQualification)
                        || !journal.confirmation(oldPublished).orElseThrow().equals(oldPublishedConfirmation)
                        || !journal.latest(oldPublished).orElseThrow().equals(oldPublication)
                        || !journal.qualification(successor).orElseThrow().equals(fresh)
                        || !journal.confirmation(successor).orElseThrow().equals(confirmation)
                        || !journal.latest(successor).orElseThrow().equals(publication))
                    throw new AssertionError("Technical dependency transition rewrote immutable history");
            }
            checkPolicyVisibility(dir,all,expected);
            if (!canonicalDefinitions(installation).equals(canonical))
                throw new AssertionError("Reopen changed canonical catalog history");
            System.out.println("CP5 TECHNICAL pending="+pending+" obsoleteQualification="+oldQualification.id()
                    +" source="+oldSource.id()+" successor="+successor+" freshQualification="+fresh.id()
                    +" source="+newSource.id()+" confirmation="+confirmation.id()+" publication="+publication.id()
                    +" unaffected="+unaffected);
        } finally { Files.writeString(policy,oldPolicy); }
    }

    /** Add technical revisions through the same admission, qualification and independent
     * confirmation path used by the accepted four-origin package fixture. */
    private static void checkpoint8Populate(Path dir,int start,int target) throws Exception {
        if (start < 4 || target < start || target > 250) throw new IllegalArgumentException("Invalid benchmark size");
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        for (int ordinal = start; ordinal < target; ordinal++) {
            String origin = List.of("OPENAPI","MCP","A2A").get((ordinal-4)%3);
            String name = origin.toLowerCase(Locale.ROOT);
            String providerName = PROVIDERS.get(origin);
            var source = new Gson().fromJson(Files.readString(dir.resolve(name+"-source.json")),ContractSource.class);
            String revision = origin.equals("MCP") ? "2026-07-28" : Integer.toString(1000+ordinal);
            byte[] document;
            if (origin.equals("MCP")) {
                var catalog = JsonParser.parseString(Files.readString(dir.resolve("mcp.json"))).getAsJsonObject();
                var page = JsonParser.parseString(catalog.get("page0").getAsString()).getAsJsonObject();
                var tool = page.getAsJsonObject("result").getAsJsonArray("tools").get(0).getAsJsonObject();
                tool.addProperty("description",tool.get("description").getAsString()+" Deployment "+ordinal+".");
                catalog.addProperty("page0",page.toString());
                document = catalog.toString().getBytes(StandardCharsets.UTF_8);
            } else {
                var card = JsonParser.parseString(Files.readString(dir.resolve(name+".json"))).getAsJsonObject();
                if (origin.equals("OPENAPI")) {
                    card.getAsJsonObject("info").addProperty("version",revision);
                    card.getAsJsonArray("servers").get(0).getAsJsonObject()
                            .addProperty("url","https://provider.example/cp8/"+ordinal);
                } else {
                    card.addProperty("version",revision);
                    card.getAsJsonArray("supportedInterfaces").get(0).getAsJsonObject()
                            .addProperty("url","https://agent.example/a2a/cp8/"+ordinal);
                }
                document = card.toString().getBytes(StandardCharsets.UTF_8);
            }
            UUID baseline, publication;
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                baseline = store.technicalRetry("https://identity.example.org/machines",providerName,"packaged")
                        .orElseThrow().id();
                publication = store.latest(baseline).orElseThrow().id();
            }
            UUID id;
            try (var service = RegistrationService.open(dir)) {
                var provider = service.authenticate(RegistrationCheck.token(key,providerName+"-client",providerName,
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                var admitted = service.submitTechnical(provider,source,UUID.randomUUID(),revision,
                        "cp8-"+name+"-"+ordinal,document,UUID.randomUUID());
                if (!admitted.created()) throw new AssertionError("Benchmark revision was reused");
                id = admitted.receipt().registrationId();
                if (origin.equals("A2A")) service.supplementA2a(provider,id,"OrchestrateInternalWork",
                        UUID.randomUUID(),Files.readAllBytes(dir.resolve("a2a-supplement.json")),UUID.randomUUID());
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                service.declare(provider,id,"COEXIST",baseline,publication,null,UUID.randomUUID());
                String state = registry.qualifyTechnical(provider,id,UUID.randomUUID());
                if (!"PENDING_CONFIRMATION".equals(state))
                    throw new AssertionError("Benchmark qualification "+origin+" ordinal="+ordinal+" state="+state);
            }
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                var q = journal.qualification(id).orElseThrow();
                var targets = JsonParser.parseString(q.evidence()).getAsJsonObject()
                        .getAsJsonObject("identity").getAsJsonArray("targets");
                var meanings = new HashMap<String,String>();
                for (var entry : targets) {
                    var targetEntry = entry.getAsJsonObject();
                    if (meanings.put(targetEntry.get("category").getAsString(),
                            targetEntry.get("canonical").getAsString()) != null)
                        throw new AssertionError("Duplicate benchmark association category");
                }
                if (!meanings.equals(Map.of("CAPABILITY",CAPABILITY,"PARAMETER",INPUT,"OUTPUT",OUTPUT)))
                    throw new AssertionError("Benchmark canonical meanings changed: "+meanings);
                if (journal.confirmation(id).isPresent() || journal.latest(id).isPresent())
                    throw new AssertionError("Unconfirmed benchmark registration published");
                var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
                org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                String digest = JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
                var published = (RegistryJournal.Decision)registry.confirmNative(reviewer,id,q.id(),digest,UUID.randomUUID());
                if (!"PUBLISHED".equals(published.state()) || journal.confirmation(id).isEmpty()
                        || journal.activePublicationMembers(id,store.current().id()).isEmpty())
                    throw new AssertionError("Benchmark publication failed");
            }
            System.out.println("CP8_POPULATED ordinal="+(ordinal+1)+" origin="+origin+" registration="+id);
        }
    }

    /** Measure the installed Discovery boundary after all publications have committed. */
    private static void checkpoint8Measure(Path dir,int target) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            var scoped = security.authenticate(RegistrationCheck.token(key,"openapi-restricted","openapi-restricted",
                    "discovery:read describe:read"),UUID.randomUUID());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,600,30,16,16,8,8,64,4096,10,60),registry)) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                var composition = store.current().metadata().composition();
                var all = new DiscoveryService.Request(composition,CAPABILITY,16,List.of(),List.of(),Set.of(),true,null);
                var live = new DiscoveryService.Request(composition,CAPABILITY,16,List.of(),List.of(),Set.of(),false,null);
                var exact = security.discoveryGrant(consumer,true,UUID.randomUUID()).resources();
                var expanded = new HashSet<String>(exact);
                var counts = new TreeMap<String,Integer>();
                var journal = (RegistryJournal)store;
                var registrations = new ArrayList<UUID>();
                Optional<UUID> cursor = Optional.empty();
                while (true) {
                    var page = journal.list(cursor, envelope -> true);
                    registrations.addAll(page);
                    if (page.size()<16) break;
                    cursor = Optional.of(page.getLast());
                }
                if (registrations.size()!=target) throw new AssertionError("Expected governed registration count "+target
                        +" got "+registrations.size());
                var expectedOfferings = new HashSet<String>();
                var expectedRegistrations = new HashMap<String,UUID>();
                var expectedOpenApi = new HashSet<String>();
                for (var id : registrations) {
                    var envelope = ((RegistrationInbox)store).envelope(id).orElseThrow();
                    var q = journal.qualification(id).orElseThrow();
                    if (!"PENDING_CONFIRMATION".equals(q.state())
                            || !"PUBLISHED".equals(journal.latest(id).orElseThrow().state())
                            || journal.confirmation(id).isEmpty())
                        throw new AssertionError("Benchmark registration lacks governed evidence: "+id);
                    String offering;
                    if ("NATIVE".equals(envelope.origin())) offering = "urn:fixture:native:offer1";
                    else {
                        String triples = JsonParser.parseString(q.evidence()).getAsJsonObject()
                                .getAsJsonObject("publication").get("triples").getAsString();
                        offering = triples.lines().filter(line -> line.contains("capability/realizesCapability"))
                                .map(line -> line.substring(1,line.indexOf('>'))).findFirst().orElseThrow();
                    }
                    if (!journal.activePublicationMembers(id,store.current().id()).contains(offering)
                            || !expectedOfferings.add(offering))
                        throw new AssertionError("Benchmark offering missing or duplicated: "+offering);
                    expectedRegistrations.put(offering,id);
                    if ("OPENAPI".equals(envelope.origin())) expectedOpenApi.add(offering);
                }
                for (String origin : List.of("OPENAPI","MCP","A2A")) {
                    var generated = new HashSet<String>();
                    for (var id : registrations) {
                        var envelope = ((RegistrationInbox)store).envelope(id).orElseThrow();
                        if (!origin.equals(envelope.origin())) continue;
                        if (!"PUBLISHED".equals(journal.latest(id).orElseThrow().state())
                                || journal.confirmation(id).isEmpty())
                            throw new AssertionError("Benchmark registration lacks governed publication: "+id);
                        for (var resource : journal.activePublicationMembers(id,store.current().id()))
                            if (resource.startsWith(SOURCES.get(origin)+":published:")) generated.add(resource);
                    }
                    counts.put(origin,generated.size());
                    expanded.addAll(generated);
                }
                System.out.println("CP8_A size="+target+" exactGrant="+exact.size()+" generatedByOrigin="+counts
                        +" expandedUnique="+expanded.size()+" resourceLimit=256");
                DiscoveryService.Response initial = null;
                int coldTimeouts = 0;
                for (int attempt=0;attempt<5 && initial==null;attempt++) {
                    try { initial = discovery.search(consumer,all,UUID.randomUUID()); }
                    catch (IllegalStateException timeout) {
                        if (!"DISCOVERY_TIMEOUT".equals(timeout.getMessage()) || attempt==4) throw timeout;
                        coldTimeouts++;
                    }
                }
                System.out.println("CP8_A size="+target+" prewarmTimeouts="+coldTimeouts
                        +" prewarmAttempts="+(coldTimeouts+1));
                var first = initial.conditional();
                if (first.size()!=Math.min(target,16) || first.stream().map(DiscoveryService.Candidate::offering).distinct().count()!=first.size())
                    throw new AssertionError("Benchmark Search count or identity mismatch: "+first.size()+" target="+target);
                if (!expectedOfferings.stream().sorted().limit(16).toList().equals(first.stream()
                        .map(DiscoveryService.Candidate::offering).toList())
                        || initial.truncated() != (target>16))
                    throw new AssertionError("Search differs from independently published offerings");
                if (Boolean.getBoolean("karabakom.cp8.once")) {
                    System.out.println("CP8_ONESHOT size="+target+" exactResults="+first.size());
                    return;
                }
                var selected = first.getFirst();
                String nativeOffering = "urn:fixture:native:offer1";
                var provider = security.authenticate(RegistrationCheck.token(key,"native-client","native",
                        "runtime:register runtime:heartbeat runtime:deregister"),UUID.randomUUID());
                var baseline = first.stream().map(DiscoveryService.Candidate::offering).toList().toString();
                checkpoint8Samples(target,"search",() -> discovery.search(consumer,all,UUID.randomUUID()),
                        value -> ((DiscoveryService.Response)value).conditional().stream()
                                .map(DiscoveryService.Candidate::offering).toList().toString(),baseline);
                var restricted = discovery.search(scoped,all,UUID.randomUUID()).conditional().stream()
                        .map(DiscoveryService.Candidate::offering).toList().toString();
                var scopedResponse = discovery.search(scoped,all,UUID.randomUUID());
                if (!expectedOpenApi.stream().sorted().limit(16).toList().equals(scopedResponse.conditional().stream()
                        .map(DiscoveryService.Candidate::offering).toList())
                        || scopedResponse.conditional().size()!=Math.min(expectedOpenApi.size(),16)
                        || scopedResponse.truncated() != (expectedOpenApi.size()>16))
                    throw new AssertionError("Source-scoped Search differs from published OpenAPI offerings");
                checkpoint8Samples(target,"source-scoped",() -> discovery.search(scoped,all,UUID.randomUUID()),
                        value -> ((DiscoveryService.Response)value).conditional().stream()
                                .map(DiscoveryService.Candidate::offering).toList().toString(),restricted);
                checkpoint8Samples(target,"describe",() -> discovery.describe(consumer,
                        DiscoveryService.Kind.OFFERING,selected.offering(),UUID.randomUUID()),
                        value -> ((DiscoveryService.ResourceDetail)value).iri(),selected.offering());
                runtime.register(provider,new RuntimeInstance("cp8-native",composition,"urn:fixture:native:asset1",
                        Set.of(nativeOffering),Set.of("urn:fixture:native:binding1")),UUID.randomUUID());
                var liveBaseline = discovery.search(consumer,live,UUID.randomUUID()).conditional().stream()
                        .map(DiscoveryService.Candidate::offering).toList().toString();
                if (!liveBaseline.equals(List.of(nativeOffering).toString()))
                    throw new AssertionError("Runtime-aware Search differs from the sole active lease: "+liveBaseline);
                checkpoint8Samples(target,"runtime-aware",() -> discovery.search(consumer,live,UUID.randomUUID()),
                        value -> ((DiscoveryService.Response)value).conditional().stream()
                                .map(DiscoveryService.Candidate::offering).toList().toString(),liveBaseline);
                checkpoint8Samples(target,"publication-revalidation",() -> registry.publicationEligibilityBatch(
                        Set.of(selected.offering()),Map.of(selected.offering(),expectedRegistrations.get(selected.offering())),
                        store.current().id(),System.nanoTime()+2_000_000_000L).get(selected.offering()),
                        Object::toString,"true");
            }
        }
    }

    /** Characterize the Providers read budget on the existing CP8 offering installation. */
    private static void checkpoint8Providers(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* bounded startup verification */ }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(human(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reader = new org.karabakom.registry.ProviderRegistry(store,registry,security,
                    installation.registrationAssignments(),null);
            if ("1".equals(System.getenv("R14_PROJECTION_CHECK"))) {
                int total=0;
                for (String provider:PROVIDERS.values()) {
                    var anchors=new java.util.HashSet<UUID>();
                    var revisions=new java.util.LinkedHashMap<String,UUID>();
                    UUID head=store.current().id();
                    String position=null;
                    do {
                        var page=reader.publications(reviewer,provider,position,8,head,UUID.randomUUID(),
                                new org.karabakom.persistence.ProviderReadBudget());
                        for (var row:page.items())
                            if (!anchors.add(row.publicationId())) throw new AssertionError("Repeated release");
                        position=page.next();
                    } while (position!=null);
                    org.karabakom.registry.ProviderRegistry.LightCapabilityCursor cursor=null;
                    do {
                        var page=reader.lightCapabilityPage(reviewer,provider,cursor,16,head,UUID.randomUUID(),
                                new org.karabakom.persistence.ProviderReadBudget());
                        for (var row:page.items()) {
                            if (!anchors.contains(row.publicationId()) ||
                                    revisions.put(row.offeringRevisionIri(),row.publicationId())!=null)
                                throw new AssertionError("Offering duplicate or missing anchor");
                        }
                        cursor=page.next();
                    } while (cursor!=null);
                    if (revisions.isEmpty() || !anchors.equals(new java.util.HashSet<>(revisions.values())))
                        throw new AssertionError("Incomplete publication coverage");
                    var selected=revisions.values().iterator().next();
                    var expected=revisions.entrySet().stream().filter(entry -> entry.getValue().equals(selected))
                            .map(Map.Entry::getKey).toList();
                    var actual=new java.util.ArrayList<String>();
                    do {
                        var page=reader.lightCapabilityPage(reviewer,provider,cursor,16,"",selected,head,UUID.randomUUID(),
                                new org.karabakom.persistence.ProviderReadBudget());
                        for (var row:page.items()) actual.add(row.offeringRevisionIri());
                        cursor=page.next();
                    } while (cursor!=null);
                    if (!actual.equals(expected)) throw new AssertionError("Publication filter changed order");
                    total+=revisions.size();
                    System.out.println("R14_SCALE provider="+provider+" releases="+anchors.size()+" offerings="+revisions.size());
                }
                System.out.println("R14_SCALE total="+total);
                return;
            }
            for (String mode : List.of("collection","exact","detail","history")) {
                var budget = new org.karabakom.persistence.ProviderReadBudget();
                long started = System.nanoTime();
                try {
                    var view = mode.equals("detail")
                            ? reader.summary(reviewer,"api",false,UUID.randomUUID(),budget)
                            : mode.equals("history")
                            ? reader.projectHistory(reviewer,"api","en",UUID.randomUUID(),budget,
                                    (visible,metadata) -> visible)
                            : reader.search(reviewer,new org.karabakom.registry.ProviderRegistry.SearchCriteria(
                                    mode.equals("exact") ? "api" : "",
                                    org.karabakom.registry.ProviderRegistry.Visibility.CURRENT,
                                    null,null,null,null,16),UUID.randomUUID(),budget);
                    System.out.println("D46_CP8_PROVIDERS mode="+mode+" rows="+view.providers().size()
                            +" work="+budget.examined()+" millis="+(System.nanoTime()-started)/1_000_000);
                } catch (RuntimeException failure) {
                    System.out.println("D46_CP8_PROVIDERS mode="+mode+" failure="+failure.getClass().getSimpleName()
                            +":"+failure.getMessage()+" work="+budget.examined()
                            +" millis="+(System.nanoTime()-started)/1_000_000);
                }
            }
        }
    }

    private static void checkpoint8Samples(int target,String name,java.util.function.Supplier<?> work,
            java.util.function.Function<Object,String> identity,String expected) {
        int warmupTimeouts=0;
        for (int i=0;i<10;i++) {
            try { work.get(); }
            catch (IllegalStateException failure) {
                if (!"DISCOVERY_TIMEOUT".equals(failure.getMessage())) throw failure;
                warmupTimeouts++;
            }
        }
        long[] times = new long[120];
        long bytes=0;
        int errors=0, timeouts=0, deadlineExcess=0;
        var cpu = (com.sun.management.OperatingSystemMXBean)
                java.lang.management.ManagementFactory.getOperatingSystemMXBean();
        var pools = java.lang.management.ManagementFactory.getMemoryPoolMXBeans();
        pools.forEach(java.lang.management.MemoryPoolMXBean::resetPeakUsage);
        long cpuStart=cpu.getProcessCpuTime(), wallStart=System.nanoTime();
        for (int i=0;i<times.length;i++) {
            long start=System.nanoTime();
            Object result=null;
            try { result=work.get(); }
            catch (IllegalStateException failure) {
                if (!"DISCOVERY_TIMEOUT".equals(failure.getMessage())) throw failure;
                timeouts++;
            }
            catch (RuntimeException failure) { errors++; throw failure; }
            times[i]=System.nanoTime()-start;
            if (times[i]>2_000_000_000L) deadlineExcess++;
            if (result==null) continue;
            if (!expected.equals(identity.apply(result))) throw new AssertionError(name+" changed result identity");
            bytes+=new Gson().toJson(result).getBytes(StandardCharsets.UTF_8).length;
        }
        long wall=System.nanoTime()-wallStart, processCpu=cpu.getProcessCpuTime()-cpuStart;
        long peakHeap=pools.stream().filter(pool -> pool.getType()==java.lang.management.MemoryType.HEAP)
                .mapToLong(pool -> pool.getPeakUsage().getUsed()).sum();
        Arrays.sort(times);
        System.out.printf(Locale.ROOT,"CP8_A size=%d operation=%s warmup=10 samples=120 medianMs=%.3f "
                        +"p95Ms=%.3f p99Ms=%.3f maxMs=%.3f throughputPerSec=%.2f "
                        +"responseBytesAvg=%.1f cpuMs=%.3f peakHeapBytes=%d warmupTimeouts=%d "
                        +"timeouts=%d deadlineExcess=%d errors=%d%n",
                target,name,(times[59]+times[60])/2e6,times[113]/1e6,times[118]/1e6,times[119]/1e6,
                times.length/(wall/1e9),times.length==timeouts ? 0 : bytes/(double)(times.length-timeouts),
                processCpu/1e6,peakHeap,
                warmupTimeouts,timeouts,deadlineExcess,errors);
    }

    /** Force a committed head change between Discovery's first head read and candidate selection. */
    private static void checkpoint8SnapshotRace(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search","discovery:read"),
                    UUID.randomUUID());
            var observed = new java.util.concurrent.CountDownLatch(1);
            var released = new java.util.concurrent.CountDownLatch(1);
            var intercepted = new java.util.concurrent.atomic.AtomicBoolean();
            PublishedDescription changing = new PublishedDescription() {
                @Override public void prepareDiscoveryReasoning() { store.prepareDiscoveryReasoning(); }
                @Override public void requireAvailable() { store.requireAvailable(); }
                @Override public org.karabakom.engine.explorer.SemanticMatchResult compareOutputClasses(
                        String offered,String required,long deadline) {
                    return store.compareOutputClasses(offered,required,deadline);
                }
                @Override public Description describe(Set<String> subjects,int maximumTriples,long deadline) {
                    var description = store.describe(subjects,maximumTriples,deadline);
                    if (subjects.isEmpty() && intercepted.compareAndSet(false,true)) {
                        observed.countDown();
                        try {
                            if (!released.await(30,java.util.concurrent.TimeUnit.SECONDS))
                                throw new IllegalStateException("RACE_FIXTURE_TIMEOUT");
                        } catch (InterruptedException interrupted) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException("RACE_FIXTURE_INTERRUPTED",interrupted);
                        }
                    }
                    return description;
                }
            };
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60),registry)) {
                var discovery = new DiscoveryService(changing,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                var before = store.current();
                var request = new DiscoveryService.Request(before.metadata().composition(),CAPABILITY,16,
                        List.of(),List.of(),Set.of(),true,null);
                var result = new java.util.concurrent.atomic.AtomicReference<Throwable>();
                var search = Thread.ofPlatform().start(() -> {
                    try { discovery.search(consumer,request,UUID.randomUUID()); }
                    catch (Throwable failure) { result.set(failure); }
                });
                try {
                    if (!observed.await(10,java.util.concurrent.TimeUnit.SECONDS))
                        throw new AssertionError("Discovery did not read the initial head");
                    var committed = store.commit(before.id(),Map.of(),before.active(),before.references(),() -> {});
                    if (committed.snapshot().id().equals(before.id()))
                        throw new AssertionError("Concurrent fixture did not advance the head");
                } finally { released.countDown(); }
                search.join(10_000);
                if (search.isAlive()) throw new AssertionError("Discovery failed to complete after head change");
                if (!(result.get() instanceof IllegalStateException stale)
                        || !Set.of("STALE_SNAPSHOT","DISCOVERY_TIMEOUT","PERSISTENCE_ADMISSION_TIMEOUT",
                                "PERSISTENCE_DEADLINE_CANCELLED","PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN")
                                .contains(stale.getMessage()))
                    throw new AssertionError("Discovery returned a result across committed heads",result.get());
                var fresh = discovery.search(consumer,request,UUID.randomUUID());
                if (!fresh.snapshot().equals(store.current().id()) || fresh.conditional().size()!=16
                        || !fresh.truncated())
                    throw new AssertionError("Fresh Discovery did not observe the committed head");
                System.out.println("CP8_SNAPSHOT_RACE old="+before.id()+" new="+store.current().id()
                        +" firstDiscovery="+stale.getMessage()+" freshResults="+fresh.conditional().size());
            }
        }
    }

    private record WithdrawalFixture(UUID registration,UUID snapshot,Set<String> members) {}

    private static void prepareResponseSize(Path dir) throws Exception {
        var config = dir.resolve("karabakom.yaml");
        var nativePacket = dir.resolve("native.nq");
        String yaml = Files.readString(config).replace("registrations-per-minute: 30, heartbeats-per-minute: 60",
                "lease-seconds: 600, registrations-per-minute: 75, heartbeats-per-minute: 15");
        String packet = Files.readString(nativePacket);
        // Replicas repeat the same exact authorized deployment pins in the response.
        String namespace = "urn:fixture:native:" + "operations:regional:coordination:audit:".repeat(12);
        String bindingNamespace = "urn:fixture:native:" + "regional:coordination:".repeat(4);
        var bindingStatements = packet.lines().filter(line -> List.of("offer","offer1","binding","binding1",
                "inputSelector","outputSelector").stream().anyMatch(name ->
                line.startsWith("<urn:fixture:native:"+name+">"))).toList();
        String secondPacket = packet.lines().filter(line -> !bindingStatements.contains(line))
                .collect(java.util.stream.Collectors.joining("\n","","\n"));
        for (int binding=2;binding<=8;binding++) {
            String clone = String.join("\n",bindingStatements);
            for (String name : List.of("offer","offer1","binding","binding1","inputSelector","outputSelector")) {
                String original = "urn:fixture:native:"+name;
                String prefix = name.equals("offer1") ? namespace : name.equals("binding1") ? bindingNamespace
                        : "urn:fixture:native:";
                String revision = prefix+name+"-"+binding;
                clone = clone.replace("<"+original+">","<"+revision+">");
                yaml = yaml.replace("    assignments:\n","    assignments:\n      '"+revision+"': native\n");
                for (String actor : List.of("application-assessor","application-publisher","independent-reviewer"))
                    yaml = addResources(yaml,actor,List.of(revision));
            }
            if (binding<=4) packet += "\n"+clone+"\n";
            else secondPacket += "\n"+clone+"\n";
        }
        for (String name : List.of("contract","contract1","cap","in","out","iface","iface1","op","endpoint","spec","spec1")) {
            String original = "urn:fixture:native:"+name;
            String revision = original+"-regional";
            secondPacket = secondPacket.replace("<"+original+">","<"+revision+">");
            yaml = yaml.replace("    assignments:\n","    assignments:\n      '"+revision+"': native\n");
            for (String actor : List.of("application-assessor","application-publisher","independent-reviewer"))
                yaml = addResources(yaml,actor,List.of(revision));
        }
        for (String name : List.of("asset1","offer1","binding1")) {
            String original = "urn:fixture:native:" + name;
            String revision = (name.equals("binding1") ? bindingNamespace : namespace)+name;
            packet = packet.replace("<"+original+">","<"+revision+">");
            secondPacket = secondPacket.replace("<"+original+">","<"+revision+">");
            yaml = yaml.replace("'"+original+"'","'"+revision+"'")
                    .replace("\""+original+"\"","\""+revision+"\"");
        }
        Files.writeString(config,yaml);
        Files.writeString(nativePacket,packet);
        Files.writeString(dir.resolve("native-second.nq"),secondPacket);
    }

    private static void publishResponseSize(Path dir) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var id = publishDependentNative(dir,Files.readAllBytes(dir.resolve("native-second.nq")),"response-size",
                key,new Installation(dir).verify());
        System.out.println("R13B_RESPONSE_SECOND receipt="+id);
    }

    private static void checkProviderResponseSize(Path dir,HttpClient client,URI base,String reader,RSAKey key)
            throws Exception {
        var capabilities = providerReply(providerRequest(client,base.resolve("native/capabilities/search"),reader,"{}"),200)
                .getAsJsonArray("items").asList();
        if (capabilities.size()!=8) throw new AssertionError("Expected eight published offerings");
        var contracts = providerReply(providerRequest(client,base.resolve("native/contracts/search"),reader,"{}"),200)
                .getAsJsonArray("items").asList().stream().map(row ->
                        row.getAsJsonObject().get("bindingRevisionIri").getAsString()).toList();
        if (contracts.size()!=8) throw new AssertionError("Expected eight published bindings");
        String token = RegistrationCheck.token(key,"native-client","native","runtime:register");
        String composition = new Installation(dir).verify();
        var gson = new Gson();
        var pins = gson.toJsonTree(Map.of("composition",composition,
                "asset",capabilities.getFirst().getAsJsonObject().get("assetRevisionIri").getAsString(),
                "offerings",capabilities.stream().map(row ->
                        row.getAsJsonObject().get("offeringRevisionIri").getAsString()).toList(),
                "bindings",contracts)).getAsJsonObject();
        // Start with a deployment using only the independently confirmed first
        // receipt. Later replicas expose both receipts' complete exact pin sets.
        var narrowPins = pins.deepCopy();
        narrowPins.add("offerings",gson.toJsonTree(capabilities.subList(0,4).stream().map(row ->
                row.getAsJsonObject().get("offeringRevisionIri").getAsString()).toList()));
        narrowPins.add("bindings",gson.toJsonTree(contracts.subList(0,4)));
        URI route = base.resolve("native/instances/search");
        int limit = 256 * 1024;
        int rowBytes = 0;
        int boundedSize = 0;
        int largestBytes = 0;
        int largestRows = 0;
        for (int replica=0;replica<65;replica++) {
            var deployedPins = replica<32 ? narrowPins : pins;
            deployedPins.addProperty("instanceId",String.format(Locale.ROOT,"regional-deployment-replica-%02d",replica));
            providerReply(providerRequest(client,base.resolve("/api/v1/runtime/instances"),token,deployedPins.toString()),200);
            int count = replica+1;
            if (count==1) {
                var sample = providerReply(providerRequest(client,route,reader,"{\"pageSize\":1}"),200);
                var narrow = sample.getAsJsonArray("items").get(0).getAsJsonObject();
                var full = narrow.deepCopy();
                full.add("offeringRevisionIris",pins.get("offerings"));
                full.add("bindingRevisionIris",pins.get("bindings"));
                rowBytes = narrow.toString().getBytes(StandardCharsets.UTF_8).length
                        + full.toString().getBytes(StandardCharsets.UTF_8).length;
                if (rowBytes*32 <= limit) throw new AssertionError("Fixture cannot exceed the serialized response limit");
                int narrowBytes = narrow.toString().getBytes(StandardCharsets.UTF_8).length+1;
                boundedSize = Math.min(63,32+(limit-512-32*narrowBytes)/(rowBytes+2-narrowBytes));
            }
            if (count != 8 && count != 16 && count != 24 && count != 32 && count != boundedSize) continue;
            var bounded = providerRequest(client,route,reader,"{\"pageSize\":"+Math.min(count,boundedSize)+"}");
            if (bounded.statusCode()==413) continue;
            var page = providerReply(bounded,200);
            largestBytes = bounded.body().getBytes(StandardCharsets.UTF_8).length;
            largestRows = page.getAsJsonArray("items").size();
            if (largestBytes>limit || largestRows!=Math.min(count,boundedSize))
                throw new AssertionError("Expected complete bounded page: "+largestBytes+" bytes, "+largestRows+" rows");
        }
        // A one-row page still constructs the same entire provider view, but
        // cannot reach the response ceiling. Its rejection identifies the work cap.
        var single = providerRequest(client,route,reader,"{\"pageSize\":1}");
        boolean workLimit = single.statusCode()==413;
        if (workLimit) assertProviderReadLimit(single);
        else {
            providerReply(single,200);
            var bounded = providerRequest(client,route,reader,"{\"pageSize\":"+boundedSize+"}");
            var page = providerReply(bounded,200);
            largestBytes = bounded.body().getBytes(StandardCharsets.UTF_8).length;
            largestRows = page.getAsJsonArray("items").size();
            if (largestBytes < limit-rowBytes-1024 || largestBytes>limit || largestRows!=boundedSize
                    || page.get("nextCursor").isJsonNull())
                throw new AssertionError("Expected a complete page near the serialization ceiling");
        }
        if (largestRows<8) throw new AssertionError("No substantial bounded detail response");
        for (int attempt=0;attempt<3;attempt++) {
            assertProviderReadLimit(providerRequest(client,route,reader,"{\"pageSize\":64}"));
        }
        var recovered = providerReply(providerRequest(client,base.resolve("native/capabilities/search"),reader,"{}"),200);
        if (!recovered.getAsJsonArray("items").asList().equals(capabilities))
            throw new AssertionError("Rejected responses changed later authorized detail");
        System.out.printf("R13B_RESPONSE_SIZE bytes=%d rows=%d fullPageRowBytes=%d guard=%s repeatedRejection=413 recovery=200%n",
                largestBytes,largestRows,rowBytes*32,workLimit ? "work" : "serialization");
    }

    private static void assertProviderReadLimit(HttpResponse<String> reply) {
        var rejected = providerReply(reply,413);
        if (!"PROVIDER_READ_LIMIT".equals(rejected.get("code").getAsString())
                || rejected.has("items") || rejected.has("nextCursor"))
            throw new AssertionError("Rejected page changed diagnostics or leaked data or a continuation");
    }

    private static void providersRest(Path dir) throws Exception {
        providersRest(dir,null);
    }

    /** Exercise the packaged HTTPS Providers routes on the governed successor store. */
    private static void d46SuccessorRest(Path dir) throws Exception {
        int port;
        try (var socket = new java.net.ServerSocket(0,1,InetAddress.getLoopbackAddress())) {
            port = socket.getLocalPort();
        }
        System.setProperty("javax.net.ssl.trustStore",System.getenv("SDK_CHECK_TRUST"));
        System.setProperty("javax.net.ssl.trustStorePassword",Files.readString(
                Path.of(System.getenv("KARABAKOM_TLS_PASSWORD_FILE"))));
        var server = startProvidersListener(dir,port,"org.karabakom.runtime.RuntimeHttp");
        try {
            var client = HttpClient.newHttpClient();
            var base = URI.create("https://127.0.0.1:"+port+"/api/v1/registry/providers/");
            var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
            String bearer = human(key);
            var all = waitForProviders(server,client,base,bearer);
            var ids = all.getAsJsonArray("items").asList().stream()
                    .map(row -> row.getAsJsonObject().get("providerId").getAsString()).toList();
            if (!ids.equals(List.of("equipment-diagnostics","industrial-asset-service",
                    "maintenance-management-api","maintenance-planning-agent")))
                throw new AssertionError("Successor collection order "+ids);
            var filtered = providerReply(providerRequest(client,base.resolve("search"),bearer,
                    "{\"query\":\"maintenance\",\"pageSize\":1}"),200);
            if (filtered.getAsJsonArray("items").size()!=1 || filtered.get("nextCursor").isJsonNull())
                throw new AssertionError("Successor filtered first page "+filtered);
            var next = new JsonObject();
            next.addProperty("query","maintenance");
            next.addProperty("pageSize",1);
            next.add("cursor",filtered.get("nextCursor"));
            var second = providerReply(providerRequest(client,base.resolve("search"),bearer,next.toString()),200);
            if (second.getAsJsonArray("items").size()!=1 || !second.get("nextCursor").isJsonNull())
                throw new AssertionError("Successor filtered second page "+second);
            for (String id : ids) {
                var header = providerReply(providerRequest(client,base.resolve(id),bearer,null),200);
                if (!id.equals(header.getAsJsonObject("provider").get("providerId").getAsString()))
                    throw new AssertionError("Successor detail header "+id);
                for (String section : List.of("capabilities","contracts","semantic-mapping","instances","history")) {
                    var page = providerReply(providerRequest(client,base.resolve(id+"/"+section+"/search"),
                            bearer,"{}"),200);
                    if (!section.equals("instances") && page.getAsJsonArray("items").isEmpty())
                        throw new AssertionError("Successor section empty "+id+" "+section);
                    if (id.equals("maintenance-management-api") && section.equals("capabilities")
                            && page.getAsJsonArray("items").asList().stream().noneMatch(item -> {
                                var label = item.getAsJsonObject().get("canonicalLabel");
                                return label != null && !label.isJsonNull();
                            })) throw new AssertionError("Successor capability labels lost semantic mapping");
                }
            }
            System.out.println("D46_SUCCESSOR_REST providers=4 filteredPages=2 sections=20 status=PASS");
        } finally { stopProvidersListener(server); }
    }

    private static void providersRest(Path dir,String retainedSector) throws Exception {
        String retainedComposition = retainedSector == null ? null : new Installation(dir).verify();
        WithdrawalFixture withdrawal = null;
        if ("1".equals(System.getenv("R13B_WITHDRAW"))) {
            try (var store = Tdb2KnowledgeStore.openOwned(new Installation(dir))) {
                UUID registration = registration(store,store,"OPENAPI");
                UUID snapshot = store.currentHead();
                withdrawal = new WithdrawalFixture(registration,snapshot,store.activePublicationMembers(registration,snapshot));
            }
        }
        if (retainedSector != null && retainedSector.endsWith("-historical")) {
            try (var store = Tdb2KnowledgeStore.openOwned(new Installation(dir))) {
                String sector = retainedSector.replace("-historical","");
                UUID registration = ((RegistrationInbox)store)
                        .retry("https://identity.example.org/machines",sector,"packaged").orElseThrow().id();
                UUID snapshot = store.currentHead();
                withdrawal = new WithdrawalFixture(registration,snapshot,store.activePublicationMembers(registration,snapshot));
            }
        }
        int port;
        try (var socket = new java.net.ServerSocket(0,1,InetAddress.getLoopbackAddress())) {
            port = socket.getLocalPort();
        }
        String origin = "https://127.0.0.1:"+port;
        var administrator = dir.resolve("initial-administrator");
        Files.createDirectory(administrator);
        protectFixtureDirectory(administrator);
        protectFixtureDirectory(dir);
        Files.writeString(administrator.resolve("karabakom.yaml"),"""
                karabakom:
                  setup: {version: 1}
                  administration: {version: 1, bootstrap: true, verifier-file: admin-verifier.json}
                """);
        org.karabakom.setup.LocalAdministrator.initialize(administrator);
        String secret = org.karabakom.setup.LocalAdministrator.takeSecret(administrator).strip();
        if ("1".equals(System.getenv("D40_STUDIO_DEMO"))) {
            var secretFile = dir.resolve("d40-studio-secret");
            Files.createFile(secretFile);
            protectFixtureDirectory(secretFile);
            Files.writeString(secretFile,secret,java.nio.file.StandardOpenOption.TRUNCATE_EXISTING);
        }
        System.setProperty("javax.net.ssl.trustStore",System.getenv("SDK_CHECK_TRUST"));
        System.setProperty("javax.net.ssl.trustStorePassword",Files.readString(
                Path.of(System.getenv("KARABAKOM_TLS_PASSWORD_FILE"))));
        if ("1".equals(System.getenv("R13B_LIMITS"))) verifyProvidersBootstrap(administrator,port);
        Files.move(administrator.resolve("admin-verifier.json"),dir.resolve("admin-verifier.json"));
        var config = dir.resolve("karabakom.yaml");
        String yaml = Files.readString(config);
        RSAKey limitedKey = null;
        if ("combined".equals(retainedSector) || "banking-module".equals(retainedSector)) {
            limitedKey = new com.nimbusds.jose.jwk.gen.RSAKeyGenerator(2048).keyID("sector-reader")
                    .algorithm(JWSAlgorithm.RS256).keyUse(com.nimbusds.jose.jwk.KeyUse.SIGNATURE).generate();
            Files.writeString(dir.resolve("public-keys.json"),new JWKSet(limitedKey.toPublicJWK()).toString());
        }
        Files.writeString(config,yaml + "\n  administration: {version: 1, bootstrap: false, "
                + "verifier-file: admin-verifier.json, web-origin: '" + origin + "'}\n");
        new Installation(dir).apply();
        if (retainedComposition != null && !retainedComposition.equals(new Installation(dir).verify()))
            throw new AssertionError("HTTPS setup changed retained semantic composition");
        var server = startProvidersListener(dir,port,"org.karabakom.runtime.RuntimeHttp");
        try {
            var client = HttpClient.newHttpClient();
            var base = URI.create("https://127.0.0.1:"+port+"/api/v1/registry/providers/");
            if (retainedSector != null) {
                checkRetainedProviderSector(server,client,base,secret,retainedSector,limitedKey,withdrawal);
                return;
            }
            if ("1".equals(System.getenv("R13B_SECTORS"))) {
                checkProvidersSectorContext(server,client,base,secret);
                return;
            }
            var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
            String bearer = human(key);
            if ("1".equals(System.getenv("R13B_RESPONSE_SIZE"))) {
                var rows = waitForProviders(server,client,base,bearer).getAsJsonArray("items");
                if (rows.size()!=1 || !"native".equals(rows.get(0).getAsJsonObject().get("providerId").getAsString())
                        || !rows.get(0).getAsJsonObject().getAsJsonArray("domains").isEmpty())
                    throw new AssertionError("Generic Native publication must remain unclassified");
                checkProviderResponseSize(dir,client,base,bearer,key);
                return;
            }
            if ("1".equals(System.getenv("R13B_EVICTION"))) {
                checkProvidersEviction(server,client,base,human(key,"limited"));
                return;
            }
            if ("1".equals(System.getenv("R13B_FANOUT"))) {
                String limited = human(key,"limited");
                var sparse = waitForProviders(server,client,base,limited).getAsJsonArray("items");
                if (sparse.size()!=1 || !sparse.get(0).getAsJsonObject().get("providerId").getAsString().equals("mcp"))
                    throw new AssertionError("Synthetic A2A fan-out affected the MCP scope");
                var login = client.send(HttpRequest.newBuilder(base.resolve("/api/v1/admin/login"))
                        .header("Content-Type","text/plain").POST(HttpRequest.BodyPublishers.ofString(secret)).build(),
                        HttpResponse.BodyHandlers.ofString());
                var administratorBearer = providerReply(login,200).get("session").getAsString();
                var rejected = providerReply(providerRequest(client,base.resolve("search"),administratorBearer,"{}"),413);
                if (rejected.has("items") || rejected.has("nextCursor"))
                    throw new AssertionError("Bounded read emitted partial items or continuation");
                providerReply(providerRequest(client,base.resolve("search"),limited,"{}"),200);
                System.out.println("R13B_PROVIDERS_FANOUT syntheticEdges=10001 broadBound=PASS sparseScope=PASS");
                return;
            }
            JsonObject all = waitForProviders(server,client,base,bearer);
            if ("1".equals(System.getenv("D40_NATIVE_DEMO"))) {
                var ids = all.getAsJsonArray("items").asList().stream()
                        .map(row -> row.getAsJsonObject().get("providerId").getAsString()).toList();
                if (!ids.equals(List.of("industrial-asset-service")))
                    throw new AssertionError("Native Web demo provider identity "+ids);
                System.out.println("D40_NATIVE_WEB_REST provider=industrial-asset-service");
                return;
            }
            boolean showcase = "showcase".equals(System.getenv("D40_INDUSTRIAL_REST"));
            if (showcase || "1".equals(System.getenv("D40_INDUSTRIAL_REST"))) {
                var ids = all.getAsJsonArray("items").asList().stream()
                        .map(row -> row.getAsJsonObject().get("providerId").getAsString()).sorted().toList();
                if (!ids.equals(List.of("equipment-diagnostics", "industrial-asset-service",
                        "maintenance-management-api", "maintenance-planning-agent")))
                    throw new AssertionError("Industrial provider identity "+ids);
                var revisions = new HashMap<String,String>();
                for (String id : ids) {
                    var contracts = providerReply(providerRequest(client,base.resolve(id+"/contracts/functional-search"),
                            bearer,"{}"),200).getAsJsonArray("items");
                    boolean nativeAsset = id.equals("industrial-asset-service");
                    if (contracts.size()!=(nativeAsset ? 2 : 1)) throw new AssertionError("Industrial contract grouping "+id+" "+contracts);
                    var described = new JsonObject();
                    var members = new com.google.gson.JsonArray();
                    var seen = new java.util.HashSet<String>();
                    var details = new com.google.gson.JsonArray();
                    for (var contract : contracts) {
                        var revision = contract.getAsJsonObject().get("contractRevisionIri").getAsString();
                        if (!seen.add(revision)) throw new AssertionError("Duplicate contract "+revision);
                        revisions.putIfAbsent(id,revision);
                        var selection = new JsonObject();
                        selection.addProperty("contractRevisionIri",revision);
                        var detail = providerReply(providerRequest(client,base.resolve(id+"/contracts/describe"),
                                bearer,selection.toString()),200);
                        if (nativeAsset && detail.getAsJsonArray("members").size()!=1)
                            throw new AssertionError("Expected one member per Native contract");
                        members.addAll(detail.getAsJsonArray("members"));
                        details.add(detail);
                    }
                    if (nativeAsset && !seen.equals(Set.of("urn:fixture:native:contract1","urn:fixture:native:listContract1")))
                        throw new AssertionError("Unexpected Native revisions "+seen);
                    described.add("members",members);
                    if (described.getAsJsonArray("members").size()!=2)
                        throw new AssertionError("Industrial member count "+id+" "+described);
                    String serialized = details.toString();
                    String expectedKind = id.equals("equipment-diagnostics") ? "TOOL"
                            : id.equals("maintenance-planning-agent") ? "SKILL" : "OPERATION";
                    String protocolKey = switch (id) {
                        case "maintenance-management-api" -> "method";
                        case "equipment-diagnostics" -> "name";
                        case "maintenance-planning-agent" -> "advertisedSkillId";
                        default -> "protocol";
                    };
                    for (var element : described.getAsJsonArray("members")) {
                        var member = element.getAsJsonObject();
                        if (!expectedKind.equals(member.get("kind").getAsString())
                                || !member.getAsJsonObject("protocol").has(protocolKey)
                                || member.getAsJsonArray("input").isEmpty()
                                || member.getAsJsonArray("output").isEmpty())
                            throw new AssertionError("Industrial functional member incomplete "+id+" "+member);
                    }
                    for (String field : switch (id) {
                        case "maintenance-management-api" -> List.of("equipmentId","workOrderId","REQUEST_BODY:","RESPONSE_BODY:","PARAMETER:path");
                        case "equipment-diagnostics" -> showcase
                                ? List.of("equipmentId","vibration","bearingTemperature","diagnosticSeverity",
                                        "diagnosticAssessmentText","recommendedAction")
                                : List.of("equipmentId","vibration","bearingTemperature","severity","recommendedAction");
                        case "maintenance-planning-agent" -> List.of("equipmentId","maintenanceWindow","maintenancePlanDescription");
                        default -> List.of("equipmentId","equipmentRecords","productionLineId","array");
                    }) if (!serialized.contains(field))
                        throw new AssertionError("Industrial field or structure missing "+id+" "+field);
                    if (serialized.contains("example.invalid") || serialized.contains("Authorization"))
                        throw new AssertionError("Private source metadata entered functional contract "+id);
                    System.out.println("D40_INDUSTRIAL_REST provider="+id+" contract="
                            +contracts+" members="+described.getAsJsonArray("members").size());
                    for (String section : List.of("capabilities","contracts","semantic-mapping","instances","history")) {
                        var page = providerReply(providerRequest(client,base.resolve(id+"/"+section+"/search"),
                                bearer,"{}"),200);
                        if (!Set.of("instances").contains(section) && page.getAsJsonArray("items").isEmpty())
                            throw new AssertionError("Industrial section empty "+id+" "+section);
                        if (section.equals("semantic-mapping")) {
                            boolean shared = page.toString().contains("EquipmentIdentifier");
                            for (int p = 0; !shared && p < 4 && page.has("nextCursor")
                                    && !page.get("nextCursor").isJsonNull(); p++) {
                                var next = new JsonObject();
                                next.add("cursor",page.get("nextCursor"));
                                page = providerReply(providerRequest(client,base.resolve(id+"/semantic-mapping/search"),
                                        bearer,next.toString()),200);
                                shared = page.toString().contains("EquipmentIdentifier");
                            }
                            if (!shared) throw new AssertionError("Shared equipment identifier meaning missing "+id);
                        }
                    }
                }
                System.out.println("D40_INDUSTRIAL_REST origins=4 contractMembers=8 views=PASS");
                if ("1".equals(System.getenv("D40_OWNER_HTTP"))) {
                    String mcpReader = human(key,"d40-mcp");
                    var mcpContracts = providerReply(providerRequest(client,
                            base.resolve("equipment-diagnostics/contracts/functional-search"),mcpReader,"{}"),200)
                            .getAsJsonArray("items");
                    if (mcpContracts.size()!=1) throw new AssertionError("MCP reader lost its authorized contract");
                    var selected = new JsonObject();
                    selected.add("contractRevisionIri",mcpContracts.get(0).getAsJsonObject().get("contractRevisionIri"));
                    if (providerReply(providerRequest(client,base.resolve("equipment-diagnostics/contracts/describe"),
                            mcpReader,selected.toString()),200).getAsJsonArray("members").size()!=2)
                        throw new AssertionError("MCP reader lost authorized selected detail");
                    for (String id : List.of("industrial-asset-service","maintenance-management-api",
                            "maintenance-planning-agent")) {
                        var denied = providerRequest(client,base.resolve(id+"/contracts/functional-search"),mcpReader,"{}");
                        if (!Set.of(200,403,404).contains(denied.statusCode())
                                || denied.statusCode()==200 && JsonParser.parseString(denied.body()).getAsJsonObject()
                                .getAsJsonArray("items").size()!=0 || denied.body().contains("equipmentId"))
                            throw new AssertionError("Cross-provider detail disclosed to MCP reader: "+id);
                        selected.addProperty("contractRevisionIri",revisions.get(id));
                        var direct = providerRequest(client,base.resolve(id+"/contracts/describe"),
                                mcpReader,selected.toString());
                        if (!Set.of(403,404).contains(direct.statusCode()) || direct.body().contains("equipmentId"))
                            throw new AssertionError("Cross-provider selected detail disclosed: "+id);
                    }
                    String foreignReader = human(key,"d40-foreign");
                    for (String id : ids) {
                        var denied = providerRequest(client,base.resolve(id+"/contracts/functional-search"),
                                foreignReader,"{}");
                        if (!Set.of(200,403,404).contains(denied.statusCode())
                                || denied.statusCode()==200 && JsonParser.parseString(denied.body()).getAsJsonObject()
                                .getAsJsonArray("items").size()!=0 || denied.body().contains("equipmentId"))
                            throw new AssertionError("Cross-namespace detail disclosed: "+id);
                        selected.addProperty("contractRevisionIri",revisions.get(id));
                        var direct = providerRequest(client,base.resolve(id+"/contracts/describe"),
                                foreignReader,selected.toString());
                        if (!Set.of(403,404).contains(direct.statusCode()) || direct.body().contains("equipmentId"))
                            throw new AssertionError("Cross-namespace selected detail disclosed: "+id);
                    }
                    System.out.println("D40_OWNER_HTTP mcpAuthorized=true crossProviderDenied=3 crossNamespaceDenied=4");
                }
                return;
            }
            if ("1".equals(System.getenv("D36B_DIGEST_ONLY"))) {
                for (String provider : List.of("api","mcp","a2a")) {
                    var capability = providerReply(providerRequest(client,base.resolve(provider+"/capabilities/search"),
                            bearer,"{}"),200).getAsJsonArray("items").get(0).getAsJsonObject();
                    var contract = providerReply(providerRequest(client,base.resolve(provider+"/contracts/search"),
                            bearer,"{}"),200).getAsJsonArray("items").get(0).getAsJsonObject();
                    var history = providerReply(providerRequest(client,base.resolve(provider+"/history/search"),
                            bearer,"{}"),200).getAsJsonArray("items");
                    if (capability.has("offeringName") || capability.has("offeringDescription")
                            || capability.has("technicalName") || contract.has("title")
                            || contract.has("description") || contract.has("version")
                            || history.asList().stream().map(JsonElement::getAsJsonObject)
                                .flatMap(event -> event.getAsJsonArray("revisions").asList().stream())
                                .map(JsonElement::getAsJsonObject).anyMatch(revision -> revision.has("name")))
                        throw new AssertionError("Digest-only original evidence donated source text: "+provider);
                }
                System.out.println("D36B_DIGEST_ONLY origins=3 sourceText=ABSENT historyText=ABSENT exactRows=PASS");
                return;
            }
            if ("1".equals(System.getenv("R13B_MULTI"))) {
                var items = all.getAsJsonArray("items");
                if (items.size()!=1) throw new AssertionError("Multiple origins did not aggregate under one provider");
                var row = items.get(0).getAsJsonObject();
                if (!row.get("providerId").getAsString().equals("native") || !row.getAsJsonArray("origins").asList()
                        .stream().map(JsonElement::getAsString).toList().equals(ORIGINS))
                    throw new AssertionError("Incorrect combined origin projection");
                var partial = providerReply(providerRequest(client,base.resolve("search"),human(key,"limited"),"{}"),200)
                        .getAsJsonArray("items");
                if (partial.size()!=1 || !partial.get(0).getAsJsonObject().getAsJsonArray("origins").asList()
                        .stream().map(JsonElement::getAsString).toList().equals(List.of("MCP")))
                    throw new AssertionError("The combined row exposed an unauthorized origin");
                if ("1".equals(System.getenv("D36B_MEASURE"))) {
                    benchmarkProviderPage(client,base,"native/capabilities/search",bearer,"cold");
                    benchmarkProviderPage(client,base,"native/capabilities/search",bearer,"warm");
                    benchmarkProviderPage(client,base,"native/contracts/search",bearer,"cold");
                    benchmarkProviderPage(client,base,"native/contracts/search",bearer,"warm");
                }
                System.out.println("R13B_PROVIDERS_MULTIPROTOCOL origins=4 rows=1 partialVisibility=PASS");
                return;
            }
            var origins = new TreeMap<String,String>();
            for (var item : all.getAsJsonArray("items")) {
                var row = item.getAsJsonObject();
                origins.put(row.get("providerId").getAsString(),row.getAsJsonArray("origins").get(0).getAsString());
                if (!row.get("leaseStatus").getAsString().equals("UNKNOWN") || row.get("lastUpdated").isJsonNull()
                        || !row.getAsJsonArray("domains").isEmpty())
                    throw new AssertionError("Unexpected provider lease or publication evidence");
            }
            if (!origins.equals(Map.of("native","NATIVE","api","OPENAPI","mcp","MCP","a2a","A2A")))
                throw new AssertionError("Unexpected Providers view "+origins);
            if ("1".equals(System.getenv("D36B_MEASURE"))) {
                for (String id : List.of("native","api","mcp","a2a")) {
                    benchmarkProviderPage(client,base,id+"/capabilities/search",bearer,"cold");
                    benchmarkProviderPage(client,base,id+"/capabilities/search",bearer,"warm");
                    benchmarkProviderPage(client,base,id+"/contracts/search",bearer,"cold");
                    benchmarkProviderPage(client,base,id+"/contracts/search",bearer,"warm");
                }
            }
            String limited = human(key,"limited");
            var limitedPage = providerReply(providerRequest(client,base.resolve("search"),limited,"{}"),200);
            var limitedItems = limitedPage.getAsJsonArray("items");
            if (limitedItems.size()!=1 || !limitedItems.get(0).getAsJsonObject().get("providerId").getAsString().equals("mcp"))
                throw new AssertionError("Unexpected limited Providers jurisdiction");
            var limitedMcp = providerReply(providerRequest(client,base.resolve("mcp/capabilities/search"),limited,"{}"),200)
                    .getAsJsonArray("items").get(0).getAsJsonObject();
            if (!"Coordinate a governed internal work sequence.".equals(displayValue(limitedMcp,"offeringDescription")))
                throw new AssertionError("Sparse authorized tool text missing: "+limitedMcp);
            providerReply(providerRequest(client,base.resolve("api/capabilities/search"),limited,"{}"),404);
            var missing = providerReply(providerRequest(client,base.resolve("does-not-exist"),limited,null),404);
            if (!missing.equals(providerReply(providerRequest(client,base.resolve("api"),limited,null),404)))
                throw new AssertionError("Hidden provider existence differed from absent");
            for (String id : origins.keySet()) {
                var detail = providerReply(providerRequest(client,base.resolve(id),bearer,null),200);
                if (!detail.getAsJsonObject("provider").get("providerId").getAsString().equals(id))
                    throw new AssertionError("Unexpected detail identity");
            }
            for (String section : List.of("capabilities","contracts","semantic-mapping","instances","history")) {
                var detail = providerReply(providerRequest(client,base.resolve("api/"+section+"/search"),bearer,"{}"),200);
                if (!Set.of("instances","semantic-mapping").contains(section) && detail.getAsJsonArray("items").isEmpty())
                    throw new AssertionError("Missing "+section+" evidence");
            }
            var page = providerReply(providerRequest(client,base.resolve("search"),bearer,"{\"pageSize\":1}"),200);
            var continuation = new JsonObject();
            continuation.addProperty("pageSize",1);
            continuation.add("cursor",page.get("nextCursor"));
            var next = providerReply(providerRequest(client,base.resolve("search"),bearer,continuation.toString()),200);
            if (!next.getAsJsonArray("items").get(0).getAsJsonObject().get("providerId").getAsString().equals("api"))
                throw new AssertionError("Expected exact provider keyset continuation");
            continuation.addProperty("query","mcp");
            providerReply(providerRequest(client,base.resolve("search"),bearer,continuation.toString()),422);
            continuation.remove("query");
            String intactCursor = continuation.get("cursor").getAsString();
            continuation.addProperty("cursor",(intactCursor.startsWith("A") ? "B" : "A")+intactCursor.substring(1));
            providerReply(providerRequest(client,base.resolve("search"),bearer,continuation.toString()),422);
            continuation.addProperty("cursor",intactCursor);
            if (providerReply(providerRequest(client,base.resolve("search"),bearer,"{\"pageSize\":64}"),200)
                    .getAsJsonArray("items").size()!=4) throw new AssertionError("Maximum page size was rejected");
            providerReply(providerRequest(client,base.resolve("search"),bearer,"{\"pageSize\":65}"),400);
            providerReply(providerRequest(client,base.resolve("search"),bearer,"{\"domain\":\"UNCLASSIFIED\"}"),422);
            var refresh = new JsonObject();
            refresh.add("leaseRefreshToken",page.get("leaseRefreshToken"));
            providerReply(providerRequest(client,base.resolve("search"),limited,continuation.toString()),422);
            providerReply(providerRequest(client,base.resolve("lease-status"),limited,refresh.toString()),422);
            var badge = providerReply(providerRequest(client,base.resolve("lease-status"),bearer,refresh.toString()),200);
            if (badge.getAsJsonArray("items").size()!=1) throw new AssertionError("Lease refresh escaped its page");
            var apiPage = providerReply(providerRequest(client,base.resolve("search"),bearer,"{\"query\":\"API\",\"origin\":\"OPENAPI\"}"),200);
            if (apiPage.getAsJsonArray("items").size()!=1) throw new AssertionError("Unexpected literal or origin filter");
            var capability = providerReply(providerRequest(client,base.resolve("api/capabilities/search"),bearer,"{}"),200)
                    .getAsJsonArray("items").get(0).getAsJsonObject();
            var contract = providerReply(providerRequest(client,base.resolve("api/contracts/search"),bearer,"{}"),200)
                    .getAsJsonArray("items").get(0).getAsJsonObject();
            var functionalContracts = providerReply(providerRequest(client,
                    base.resolve("api/contracts/functional-search"),bearer,"{}"),200).getAsJsonArray("items");
            if (functionalContracts.size() != 1 || !functionalContracts.get(0).getAsJsonObject()
                    .get("bindingRevisionIri").isJsonNull())
                throw new AssertionError("Functional contract rows were not grouped by published contract");
            if (!"Orchestrate internal work".equals(displayValue(capability,"offeringName"))
                    || !"Coordinate a governed internal work sequence.".equals(displayValue(capability,"offeringDescription"))
                    || !"OrchestrateInternalWork".equals(displayValue(capability,"technicalName"))
                    || !"Internal Work".equals(displayValue(contract,"title"))
                    || !"1".equals(displayValue(contract,"version")))
                throw new AssertionError("Pinned OpenAPI descriptive fields missing: "+capability+" "+contract);
            var mcpCapability = providerReply(providerRequest(client,base.resolve("mcp/capabilities/search"),bearer,"{}"),200)
                    .getAsJsonArray("items").get(0).getAsJsonObject();
            var nativeCapability = providerReply(providerRequest(client,base.resolve("native/capabilities/search"),bearer,"{}"),200)
                    .getAsJsonArray("items").get(0).getAsJsonObject();
            var nativeItalian = providerReply(providerRequest(client,base.resolve("native/capabilities/search"),bearer,
                    "{\"language\":\"it-IT\"}"),200).getAsJsonArray("items").get(0).getAsJsonObject();
            var nativeContract = providerReply(providerRequest(client,base.resolve("native/contracts/search"),bearer,"{}"),200)
                    .getAsJsonArray("items").get(0).getAsJsonObject();
            var a2aCapability = providerReply(providerRequest(client,base.resolve("a2a/capabilities/search"),bearer,"{}"),200)
                    .getAsJsonArray("items").get(0).getAsJsonObject();
            var a2aContract = providerReply(providerRequest(client,base.resolve("a2a/contracts/search"),bearer,"{}"),200)
                    .getAsJsonArray("items").get(0).getAsJsonObject();
            if (!"Coordinate a governed internal work sequence.".equals(displayValue(mcpCapability,"offeringDescription"))
                    || !"Coordinate a governed internal work sequence.".equals(displayValue(a2aCapability,"offeringDescription"))
                    || !"Agent".equals(displayValue(a2aContract,"agentName"))
                    || !"Coordinate governed work".equals(displayValue(a2aContract,"agentDescription"))
                    || !"7".equals(displayValue(a2aContract,"version")))
                throw new AssertionError("Pinned MCP/A2A descriptive fields missing: "+mcpCapability+" "+a2aCapability+" "+a2aContract);
            var mcpContract = providerReply(providerRequest(client,base.resolve("mcp/contracts/search"),bearer,"{}"),200)
                    .getAsJsonArray("items").get(0).getAsJsonObject();
            var mcpFunctional = providerReply(providerRequest(client,
                    base.resolve("mcp/contracts/functional-search"),bearer,"{}"),200)
                    .getAsJsonArray("items").get(0).getAsJsonObject();
            var a2aFunctional = providerReply(providerRequest(client,
                    base.resolve("a2a/contracts/functional-search"),bearer,"{}"),200)
                    .getAsJsonArray("items").get(0).getAsJsonObject();
            if (mcpFunctional.has("title") || !"Agent".equals(displayValue(a2aFunctional,"title")))
                throw new AssertionError("Imported functional contract titles misattribute member text: "
                        +mcpFunctional+" "+a2aFunctional);
            for (var entry : Map.of("native",nativeContract,"api",contract,"mcp",mcpContract,
                    "a2a",a2aContract).entrySet()) {
                var selection = new JsonObject();
                selection.add("contractRevisionIri",entry.getValue().get("contractRevisionIri"));
                if (entry.getValue().has("bindingRevisionIri") && !entry.getValue().get("bindingRevisionIri").isJsonNull())
                    selection.add("bindingRevisionIri",entry.getValue().get("bindingRevisionIri"));
                var detail = providerReply(providerRequest(client,
                        base.resolve(entry.getKey()+"/contracts/describe"),bearer,selection.toString()),200);
                if (detail.getAsJsonArray("members").isEmpty())
                    throw new AssertionError("Missing published functional contract members: "+entry.getKey());
                if (detail.toString().contains("https://provider.example") || detail.toString().contains("Authorization"))
                    throw new AssertionError("Private endpoint or credential metadata escaped functional detail");
            }
            var wholeApi = new JsonObject();
            wholeApi.add("contractRevisionIri",contract.get("contractRevisionIri"));
            if (providerReply(providerRequest(client,base.resolve("api/contracts/describe"),bearer,
                    wholeApi.toString()),200).getAsJsonArray("members").isEmpty())
                throw new AssertionError("Whole published API contract lost its operation");
            if (mcpContract.has("version") || mcpContract.has("agentName") || nativeCapability.has("technicalName"))
                throw new AssertionError("Missing source text was manufactured");
            if (!"Orchestrate internal work".equals(displayValue(nativeCapability,"canonicalLabel"))
                    || !"Orchestrate internal work".equals(displayValue(nativeItalian,"canonicalLabel"))
                    || !"en".equals(nativeItalian.getAsJsonObject("canonicalLabel").get("language").getAsString())
                    || !nativeCapability.getAsJsonObject("canonicalLabel").get("edition").getAsString()
                            .equals(nativeItalian.getAsJsonObject("canonicalLabel").get("edition").getAsString())
                    || !"Internal work offering".equals(displayValue(nativeCapability,"offeringName"))
                    || !"Internal work contract".equals(displayValue(nativeContract,"title"))
                    || !"1".equals(displayValue(nativeContract,"version")))
                throw new AssertionError("Native descriptive fields or language fallback missing: "+nativeCapability
                        +" "+nativeItalian+" "+nativeContract);
            var nativeHistory = providerReply(providerRequest(client,base.resolve("native/history/search"),bearer,"{}"),200)
                    .getAsJsonArray("items");
            boolean originalName = false;
            for (var event : nativeHistory) for (var revision : event.getAsJsonObject().getAsJsonArray("revisions")) {
                var part = revision.getAsJsonObject();
                if ("Internal work offering".equals(displayValue(part,"name"))) originalName = true;
            }
            if (!originalName) throw new AssertionError("Exact Native historical title missing: "+nativeHistory);
            var apiMappings = providerReply(providerRequest(client,base.resolve("api/semantic-mapping/search"),bearer,"{}"),200)
                    .getAsJsonArray("items");
            var capabilityMapping = apiMappings.asList().stream().map(JsonElement::getAsJsonObject)
                    .filter(item -> "CAPABILITY".equals(item.get("category").getAsString())).findFirst().orElseThrow();
            if (!"Orchestrate internal work".equals(displayValue(capabilityMapping,"conceptLabel"))
                    || !"Coordinate a governed internal work sequence.".equals(displayValue(capabilityMapping,"conceptDescription"))
                    || !capabilityMapping.getAsJsonObject("conceptLabel").get("edition").getAsString()
                            .equals(capabilityMapping.get("edition").getAsString()))
                throw new AssertionError("Confirmed concept metadata or edition missing: "+capabilityMapping);
            String providerToken = RegistrationCheck.token(key,"api-client","api","runtime:register");
            String composition = new Installation(dir).verify();
            var pins = new Gson().toJson(Map.of("instanceId","providers-check","composition",composition,
                    "asset",capability.get("assetRevisionIri").getAsString(),
                    "offerings",List.of(capability.get("offeringRevisionIri").getAsString()),
                    "bindings",List.of(contract.get("bindingRevisionIri").getAsString())));
            providerReply(providerRequest(client,base.resolve("/api/v1/runtime/instances"),providerToken,pins),200);
            var apiRefresh = new JsonObject();
            apiRefresh.add("leaseRefreshToken",apiPage.get("leaseRefreshToken"));
            var active = providerReply(providerRequest(client,base.resolve("lease-status"),bearer,apiRefresh.toString()),200)
                    .getAsJsonArray("items").get(0).getAsJsonObject();
            if (!active.get("leaseStatus").getAsString().equals("ACTIVE"))
                throw new AssertionError("Eligible registered lease missing from page refresh");
            if (!providerReply(providerRequest(client,base.resolve("search"),bearer,"{\"leaseStatus\":\"ACTIVE\"}"),200)
                    .getAsJsonArray("items").get(0).getAsJsonObject().get("providerId").getAsString().equals("api"))
                throw new AssertionError("Active lease filter missed the observed provider");
            var instances = providerReply(providerRequest(client,base.resolve("api/instances/search"),bearer,"{}"),200)
                    .getAsJsonArray("items");
            if (instances.size()!=1 || instances.get(0).getAsJsonObject().has("generation"))
                throw new AssertionError("Unexpected instance projection");
            var adminLogin = client.send(HttpRequest.newBuilder(base.resolve("/api/v1/admin/login"))
                    .header("Content-Type","text/plain").POST(HttpRequest.BodyPublishers.ofString(secret)).build(),
                    HttpResponse.BodyHandlers.ofString());
            String adminBearer = providerReply(adminLogin,200).get("session").getAsString();
            var adminPage = providerReply(providerRequest(client,base.resolve("search"),adminBearer,"{}"),200);
            if (adminPage.getAsJsonArray("items").size()!=4) throw new AssertionError("Administrator ALL missed published providers");
            var adminCapability = providerReply(providerRequest(client,base.resolve("native/capabilities/search"),
                    adminBearer,"{}"),200).getAsJsonArray("items").get(0).getAsJsonObject();
            if (!"Orchestrate internal work".equals(displayValue(adminCapability,"canonicalLabel")))
                throw new AssertionError("Administrator ALL missed authorized canonical metadata");
            var cookieLogin = client.send(HttpRequest.newBuilder(base.resolve("/api/v1/admin/login"))
                    .header("Content-Type","text/plain").header("Origin",origin)
                    .POST(HttpRequest.BodyPublishers.ofString(secret)).build(),HttpResponse.BodyHandlers.discarding());
            if (cookieLogin.statusCode()!=204) throw new AssertionError("Web administrator login failed");
            String cookie = cookieLogin.headers().firstValue("Set-Cookie").orElseThrow().split(";",2)[0];
            String csrf = cookieLogin.headers().firstValue("X-CSRF-Token").orElseThrow();
            var webSearch = client.send(HttpRequest.newBuilder(base.resolve("search"))
                    .header("Content-Type","application/json").header("Origin",origin).header("Cookie",cookie)
                    .header("X-CSRF-Token",csrf).POST(HttpRequest.BodyPublishers.ofString("{}")).build(),
                    HttpResponse.BodyHandlers.ofString());
            var webRefresh = new JsonObject();
            webRefresh.add("leaseRefreshToken",providerReply(webSearch,200).get("leaseRefreshToken"));
            for (boolean includeCsrf : List.of(false,true)) {
                var poll = HttpRequest.newBuilder(base.resolve("lease-status")).header("Content-Type","application/json")
                        .header("Origin",origin).header("Cookie",cookie)
                        .POST(HttpRequest.BodyPublishers.ofString(webRefresh.toString()));
                if (includeCsrf) poll.header("X-CSRF-Token",csrf);
                providerReply(client.send(poll.build(),HttpResponse.BodyHandlers.ofString()),includeCsrf ? 200 : 401);
            }
            var users = providerReply(providerRequest(client,base.resolve("/api/v1/admin/users"),adminBearer,null),200);
            var account = users.getAsJsonArray("users").asList().stream().map(JsonElement::getAsJsonObject)
                    .filter(item -> item.has("subject") && item.get("subject").getAsString().equals("independent-limited"))
                    .findFirst().orElseThrow();
            var change = new Gson().toJson(Map.of("version",account.get("version").getAsLong(),"disabled",true));
            var disable = HttpRequest.newBuilder(base.resolve("/api/v1/admin/users/"+account.get("id").getAsString()))
                    .header("Authorization","Bearer "+adminBearer).header("Content-Type","application/json")
                    .method("PATCH",HttpRequest.BodyPublishers.ofString(change)).build();
            providerReply(client.send(disable,HttpResponse.BodyHandlers.ofString()),200);
            providerReply(providerRequest(client,base.resolve("search"),limited,"{}"),403);
            providerReply(providerRequest(client,base.resolve("lease-status"),limited,refresh.toString()),403);
            providerReply(providerRequest(client,base.resolve("does-not-exist"),bearer,null),404);
            providerReply(providerRequest(client,base.resolve("search"),bearer,"{\"pageSize\":1,\"pageSize\":2}"),400);
            providerReply(providerRequest(client,base.resolve("search"),bearer," ".repeat(8193)),413);
            if (withdrawal != null) checkProvidersWithdrawal(client,base,adminBearer,apiRefresh,withdrawal,bearer);
            if ("1".equals(System.getenv("R13B_LIMITS"))) {
                checkProvidersDeadline(client,base,bearer);
                var expires = new JsonObject();
                expires.add("leaseRefreshToken",waitForProviders(server,client,base,bearer).get("leaseRefreshToken"));
                long issued = System.nanoTime();
                awaitSeconds(issued,121);
                providerReply(providerRequest(client,base.resolve("lease-status"),bearer,expires.toString()),409);
                var expiredLimited = new JsonObject();
                expiredLimited.add("leaseRefreshToken",limitedPage.get("leaseRefreshToken"));
                providerReply(providerRequest(client,base.resolve("lease-status"),limited,expiredLimited.toString()),403);
                var restart = new JsonObject();
                restart.add("leaseRefreshToken",waitForProviders(server,client,base,bearer).get("leaseRefreshToken"));
                stopProvidersListener(server);
                var registryOnly = startProvidersListener(dir,port,"org.karabakom.registration.RegistrationHttp");
                try {
                    var disabled = waitForProviders(registryOnly,HttpClient.newHttpClient(),base,bearer);
                    if (!disabled.get("leaseRefreshToken").isJsonNull() || disabled.getAsJsonArray("items").size()!=4
                            || disabled.getAsJsonArray("items").asList().stream().map(JsonElement::getAsJsonObject)
                                .anyMatch(item -> !item.get("leaseStatus").getAsString().equals("UNKNOWN")))
                        throw new AssertionError("Registry-only listener projected runtime state");
                    providerReply(providerRequest(client,base.resolve("lease-status"),bearer,restart.toString()),422);
                    var view = providerReply(providerRequest(client,base.resolve("api/instances/search"),bearer,"{}"),200);
                    if (!view.get("observation").getAsString().equals("UNAVAILABLE")
                            || !view.getAsJsonArray("items").isEmpty())
                        throw new AssertionError("Registry-only Instances should be unavailable");
                } finally { stopProvidersListener(registryOnly); }
                System.out.println("R13B_PROVIDERS_LIMITS admission=PASS deadline=PASS idleAnchor=PASS registryOnly=PASS restart=PASS");
            }
            if ("1".equals(System.getenv("R13B_REAL_IDLE"))) {
                var login = client.send(HttpRequest.newBuilder(base.resolve("/api/v1/admin/login"))
                        .header("Content-Type","text/plain").POST(HttpRequest.BodyPublishers.ofString(secret)).build(),
                        HttpResponse.BodyHandlers.ofString());
                String idle = providerReply(login,200).get("session").getAsString();
                var idlePage = providerReply(providerRequest(client,base.resolve("search"),idle,"{\"pageSize\":1}"),200);
                var poll = new JsonObject();
                poll.add("leaseRefreshToken",idlePage.get("leaseRefreshToken"));
                long started = System.nanoTime();
                for (int seconds = 30; seconds < 900; seconds += 30) {
                    awaitSeconds(started,seconds);
                    providerReply(providerRequest(client,base.resolve("lease-status"),idle,poll.toString()),200);
                    if (seconds % 120 == 0) System.out.println("R13B_PROVIDERS_IDLE pollSeconds="+seconds);
                }
                awaitSeconds(started,905);
                providerReply(providerRequest(client,base.resolve("lease-status"),idle,poll.toString()),401);
                System.out.println("R13B_PROVIDERS_IDLE PASS real idle expiration with passive refresh");
            }
            System.out.println("R13B_PROVIDERS_HTTPS origins=4 routes=4 sections=5 sparse=PASS cursor=PASS refresh=PASS "
                    +"activeLease=PASS adminWeb=PASS adminDesktop=PASS immediateDisable=PASS requestLimit=PASS");
        } finally {
            stopProvidersListener(server);
        }
    }

    private static String displayValue(JsonObject row,String field) {
        return row.has(field) ? row.getAsJsonObject(field).get("value").getAsString() : null;
    }

    private static void benchmarkProviderPage(HttpClient client,URI base,String route,String bearer,String temperature)
            throws Exception {
        long start = System.nanoTime();
        var response = providerRequest(client,base.resolve(route),bearer,"{}");
        var body = providerReply(response,200);
        System.out.printf("D36B_HTTPS route=%s temperature=%s millis=%.3f bytes=%d rows=%d%n",route,
                temperature,(System.nanoTime()-start)/1_000_000.0,
                response.body().getBytes(StandardCharsets.UTF_8).length,body.getAsJsonArray("items").size());
    }

    private static Process startProvidersListener(Path dir,int port,String entryPoint) throws Exception {
        return new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                "-Xmx3g","-cp",System.getProperty("java.class.path"),entryPoint,
                dir.toString(),Integer.toString(port),"https").inheritIO().start();
    }

    private static void stopProvidersListener(Process server) throws InterruptedException {
        server.destroy();
        if (!server.waitFor(20,java.util.concurrent.TimeUnit.SECONDS)) server.destroyForcibly();
    }

    private static String providersAdministrator(Process server,HttpClient client,URI base,String secret) throws Exception {
        var login = HttpRequest.newBuilder(base.resolve("/api/v1/admin/login")).header("Content-Type","text/plain")
                .POST(HttpRequest.BodyPublishers.ofString(secret)).build();
        HttpResponse<String> reply = null;
        for (int attempt=0;attempt<400 && server.isAlive() && reply == null;attempt++) {
            try { reply = client.send(login,HttpResponse.BodyHandlers.ofString()); }
            catch (java.io.IOException starting) { Thread.sleep(100); }
        }
        if (reply == null) throw new AssertionError("Providers listener not available");
        return providerReply(reply,200).get("session").getAsString();
    }

    private static void checkRetainedProviderSector(Process server,HttpClient client,URI base,String secret,String sector,
            RSAKey limitedKey,WithdrawalFixture withdrawal) throws Exception {
        String bearer = providersAdministrator(server,client,base,secret);
        var all = waitForProviders(server,client,base,bearer);
        if ("banking-module".equals(sector)) {
            var rows=all.getAsJsonArray("items");
            if (!all.getAsJsonObject("composition").get("installedSectors")
                    .equals(new Gson().toJsonTree(List.of("BANKING","INSURANCE"))) || rows.size()!=1)
                throw new AssertionError("Missing Banking provider or verified composition");
            var row=rows.get(0).getAsJsonObject();
            if (!"banking".equals(row.get("providerId").getAsString())
                    || !row.get("domains").equals(new Gson().toJsonTree(List.of("BANKING"))))
                throw new AssertionError("Missing positive Banking domain: "+row);
            var mappings=providerReply(providerRequest(client,base.resolve("banking/semantic-mapping/search"),
                    bearer,"{}"),200).getAsJsonArray("items");
            if (mappings.asList().stream().map(JsonElement::getAsJsonObject)
                    .filter(item -> "https://example.org/independent-banking/vocab/BusinessScenario".equals(
                            item.get("targetIri").getAsString()) && "urn:bian:available-1:vocabulary".equals(
                            item.get("edition").getAsString())).count()!=1)
                throw new AssertionError("Missing exact BIAN module mapping");
            for (var filter:Map.of("BANKING",1,"UNCLASSIFIED",0).entrySet())
                if (providerReply(providerRequest(client,base.resolve("search"),bearer,
                        new Gson().toJson(Map.of("domain",filter.getKey()))),200)
                        .getAsJsonArray("items").size()!=filter.getValue())
                    throw new AssertionError("Incorrect Banking filter: "+filter.getKey());
            String limited=human(limitedKey,"limited");
            var hidden=providerReply(providerRequest(client,base.resolve("search"),limited,
                    "{\"domain\":\"UNCLASSIFIED\"}"),200).getAsJsonArray("items");
            if (hidden.size()!=1 || !hidden.get(0).getAsJsonObject().getAsJsonArray("domains").isEmpty()
                    || !providerReply(providerRequest(client,base.resolve("search"),limited,
                            "{\"domain\":\"BANKING\"}"),200).getAsJsonArray("items").isEmpty())
                throw new AssertionError("Banking domain disclosed without catalog authority");
            System.out.println("R13B_BANKING_MODULE HTTPS attribution=PASS filters=PASS deniedCatalogEvidence=PASS");
            return;
        }
        if ("combined".equals(sector)) {
            var actual = new TreeMap<String,List<String>>();
            for (var item : all.getAsJsonArray("items")) {
                var row = item.getAsJsonObject();
                actual.put(row.get("providerId").getAsString(),
                        row.getAsJsonArray("domains").asList().stream().map(JsonElement::getAsString).toList());
            }
            if (!actual.equals(Map.of("insurance",List.of("INSURANCE")))
                    || !all.getAsJsonObject("composition").get("installedSectors").equals(
                            new Gson().toJsonTree(List.of("BANKING","INSURANCE"))))
                throw new AssertionError("Unexpected combined-sector attribution: "+actual);
            for (var filter : Map.of("BANKING",List.<String>of(),"INSURANCE",List.of("insurance"),
                    "UNCLASSIFIED",List.<String>of()).entrySet()) {
                var filtered = providerReply(providerRequest(client,base.resolve("search"),bearer,
                        new Gson().toJson(Map.of("domain",filter.getKey()))),200).getAsJsonArray("items");
                var ids = filtered.asList().stream().map(row -> row.getAsJsonObject().get("providerId").getAsString()).toList();
                if (!ids.equals(filter.getValue())) throw new AssertionError("Incorrect domain filter "+filter.getKey());
            }
            String limited = human(limitedKey,"limited");
            var unclassified = providerReply(providerRequest(client,base.resolve("search"),limited,
                    "{\"domain\":\"UNCLASSIFIED\"}"),200).getAsJsonArray("items");
            if (unclassified.size()!=1 || !"insurance".equals(
                    unclassified.get(0).getAsJsonObject().get("providerId").getAsString()))
                throw new AssertionError("Reader lost access to the authorized Insurance offering");
            if (!providerReply(providerRequest(client,base.resolve("search"),limited,
                    "{\"domain\":\"INSURANCE\"}"),200).getAsJsonArray("items").isEmpty())
                throw new AssertionError("Reader without catalog authority received an Insurance classification");
            var limitedMappings = providerReply(providerRequest(client,base.resolve("insurance/semantic-mapping/search"),
                    limited,"{}"),200).getAsJsonArray("items");
            if (limitedMappings.asList().stream().map(JsonElement::getAsJsonObject).anyMatch(item ->
                    item.get("edition").getAsString().startsWith("urn:karabakom:graph:ontology:")))
                throw new AssertionError("Reader without catalog authority received an installed reference");
            var reviewerRows = providerReply(providerRequest(client,base.resolve("search"),human(limitedKey),
                    "{\"domain\":\"INSURANCE\"}"),200).getAsJsonArray("items");
            if (reviewerRows.size()!=1) throw new AssertionError("Granted catalog reader lost the confirmed Insurance domain");
            System.out.println("R13B_COMBINED "+actual+" filters=PASS signedCatalogRead=PASS deniedCatalogEvidence=PASS");
            return;
        }
        boolean historical = sector.endsWith("-historical");
        sector = sector.replace("-historical","");
        var expected = new Gson().toJsonTree(List.of(sector.toUpperCase(Locale.ROOT)));
        var rows = all.getAsJsonArray("items");
        if (!all.getAsJsonObject("composition").get("installedSectors").equals(expected)
                || rows.size()!=1 || !sector.equals(rows.get(0).getAsJsonObject().get("providerId").getAsString()))
            throw new AssertionError("Missing retained sector publication: "+rows);
        var mappings = providerReply(providerRequest(client,base.resolve(sector+"/semantic-mapping/search"),bearer,"{}"),200)
                .getAsJsonArray("items");
        String term = sector.equals("insurance") ? "https://gov.tesseract.academy/def/insurance#InsuranceUndertaking"
                : "https://saref.etsi.org/saref4inma/ProductionEquipment";
        String edition = "urn:karabakom:graph:ontology:"+(sector.equals("insurance") ? "insurance" : "saref4inma");
        var witnesses = mappings.asList().stream().map(JsonElement::getAsJsonObject)
                .filter(row -> term.equals(row.get("targetIri").getAsString())
                        && edition.equals(row.get("edition").getAsString())).toList();
        var row = rows.get(0).getAsJsonObject();
        if (!row.get("domains").equals(historical ? new JsonArray() : expected) || witnesses.size()!=1)
            throw new AssertionError("Unexpected domain or edition evidence: "+row+" mappings="+mappings);
        var witness = witnesses.getFirst();
        var history = providerReply(providerRequest(client,base.resolve(sector+"/history/search"),bearer,"{}"),200)
                .getAsJsonArray("items");
        if (history.size()!=1 || !"PUBLICATION".equals(history.get(0).getAsJsonObject().get("type").getAsString())
                || !history.get(0).getAsJsonObject().getAsJsonArray("revisions").asList().stream()
                        .anyMatch(entry -> entry.getAsJsonObject().get("revisionIri").equals(witness.get("offeringRevisionIri"))))
            throw new AssertionError("Provider history lost the exact published revision");
        System.out.println("R13B_RETAINED_SECTOR sector="+sector+" historicalComposition="+historical+
                " domains="+row.get("domains")+" witness="+witness+" event="+
                history.get(0).getAsJsonObject().get("eventId"));
        if (historical) {
            withdrawProviderFixture(client,base,bearer,withdrawal);
            providerReply(providerRequest(client,base.resolve(sector),bearer,null),404);
            var withdrawn = providerReply(providerRequest(client,base.resolve("search"),bearer,
                    "{\"visibility\":\"WITHDRAWN\"}"),200).getAsJsonArray("items");
            if (withdrawn.size()!=1 || !withdrawn.get(0).getAsJsonObject().getAsJsonArray("domains").isEmpty())
                throw new AssertionError("Historical-only publication contributed a domain");
            var events = providerReply(providerRequest(client,base.resolve(sector+"/history/search"),bearer,
                    "{\"visibility\":\"WITHDRAWN\"}"),200).getAsJsonArray("items");
            if (events.size()!=2 || !events.asList().contains(history.get(0))
                    || !"WITHDRAWAL".equals(events.get(0).getAsJsonObject().get("type").getAsString()))
                throw new AssertionError("Withdrawal replaced the original publication history");
            providerReply(providerRequest(client,base.resolve(sector+"/semantic-mapping/search"),bearer,
                    "{\"visibility\":\"WITHDRAWN\"}"),404);
            System.out.println("R13B_EDITION_WITHDRAWAL historicalOnly=unclassified current=404 originalEvent=preserved");
        }
    }

    private static void checkProvidersSectorContext(Process server,HttpClient client,URI base,String secret) throws Exception {
        String bearer = providersAdministrator(server,client,base,secret);
        var all = waitForProviders(server,client,base,bearer);
        var sectors = all.getAsJsonObject("composition").getAsJsonArray("installedSectors").asList()
                .stream().map(JsonElement::getAsString).toList();
        if (!sectors.equals(List.of("INSURANCE","MANUFACTURING")) || !all.getAsJsonArray("items").isEmpty())
            throw new AssertionError("Unexpected combined-sector composition or visible inventory");
        for (String domain : List.of("INSURANCE","MANUFACTURING","UNCLASSIFIED")) {
            var filtered = providerReply(providerRequest(client,base.resolve("search"),bearer,
                    new Gson().toJson(Map.of("domain",domain))),200);
            if (!filtered.getAsJsonArray("items").isEmpty() || !filtered.get("nextCursor").isJsonNull())
                throw new AssertionError("An empty sector result emitted Providers evidence");
        }
        providerReply(providerRequest(client,base.resolve("search"),bearer,"{\"domain\":\"BANKING\"}"),422);
        System.out.println("R13B_PROVIDERS_SECTORS installed=INSURANCE,MANUFACTURING filters=PASS");
    }

    private static void verifyProvidersBootstrap(Path dir,int port) throws Exception {
        new Installation(dir).apply();
        var bootstrap = startProvidersListener(dir,port,"org.karabakom.registration.RegistrationHttp");
        try {
            var client = HttpClient.newHttpClient();
            var origin = URI.create("https://127.0.0.1:"+port);
            boolean ready = false;
            for (int attempt=0;attempt<400 && bootstrap.isAlive() && !ready;attempt++) {
                try {
                    var config = HttpRequest.newBuilder(origin.resolve("/api/v1/auth/configuration")).GET().build();
                    ready = client.send(config,HttpResponse.BodyHandlers.discarding()).statusCode()==200;
                } catch (java.io.IOException starting) { /* Listener not yet available. */ }
                if (!ready) Thread.sleep(100);
            }
            if (!ready) throw new AssertionError("Restricted bootstrap listener not available");
            var base = origin.resolve("/api/v1/registry/providers/");
            for (String route : List.of("search","lease-status","api","api/capabilities/search")) {
                if (providerRequest(client,base.resolve(route),"unused",route.equals("api") ? null : "{}").statusCode()!=404)
                    throw new AssertionError("Restricted bootstrap exposed Providers route "+route);
            }
            System.out.println("R13B_PROVIDERS_BOOTSTRAP routes=4 PASS");
        } finally { stopProvidersListener(bootstrap); }
    }

    private static JsonObject waitForProviders(Process server,HttpClient client,URI base,String bearer) throws Exception {
        for (int attempt=0;attempt<400 && server.isAlive();attempt++) {
            try {
                var response = providerRequest(client,base.resolve("search"),bearer,"{}");
                if (response.statusCode() != 503) return providerReply(response,200);
            } catch (java.io.IOException starting) { /* Listener not yet available. */ }
            Thread.sleep(100);
        }
        throw new AssertionError("Providers listener not available");
    }

    private static void checkProvidersEviction(Process server,HttpClient client,URI base,String bearer) throws Exception {
        var original = new JsonObject();
        original.add("leaseRefreshToken",waitForProviders(server,client,base,bearer).get("leaseRefreshToken"));
        long start = System.nanoTime();
        long renewed = 0;
        var newest = new JsonObject();
        boolean limited = false;
        for (int issued=0;issued<256;) {
            if (System.nanoTime()-start > java.time.Duration.ofSeconds(165).toNanos())
                throw new AssertionError("Listener rate windows did not permit fixture progress");
            var response = providerRequest(client,base.resolve("search"),bearer,"{}");
            if (response.statusCode()==429) {
                providerReply(response,429);
                limited = true;
                Thread.sleep(1000);
                continue;
            }
            newest.add("leaseRefreshToken",providerReply(response,200).get("leaseRefreshToken"));
            issued++;
            if (limited && renewed == 0) {
                providerReply(providerRequest(client,base.resolve("lease-status"),bearer,original.toString()),200);
                renewed = System.nanoTime();
            }
        }
        if (renewed == 0 || System.nanoTime()-renewed >= java.time.Duration.ofMinutes(2).toNanos())
            throw new AssertionError("Fixture lost the distinction between anchor expiry and eviction");
        providerReply(providerRequest(client,base.resolve("lease-status"),bearer,original.toString()),409);
        providerReply(providerRequest(client,base.resolve("lease-status"),bearer,newest.toString()),200);
        System.out.println("R13B_PROVIDERS_EVICTION listenerRate=PASS pageAnchors=256 eviction=PASS latest=PASS");
    }

    private static void checkProvidersDeadline(HttpClient client,URI base,String bearer) throws Exception {
        var factory = (javax.net.ssl.SSLSocketFactory)javax.net.ssl.SSLSocketFactory.getDefault();
        try (var first = (javax.net.ssl.SSLSocket)factory.createSocket(base.getHost(),base.getPort());
             var second = (javax.net.ssl.SSLSocket)factory.createSocket(base.getHost(),base.getPort())) {
            for (var socket : List.of(first,second)) {
                var ssl = socket.getSSLParameters();
                ssl.setEndpointIdentificationAlgorithm("HTTPS");
                socket.setSSLParameters(ssl);
                socket.setSoTimeout(3500);
                socket.startHandshake();
            }
            var search = base.resolve("search");
            var message = ("POST "+search.getPath()+" HTTP/1.1\r\nHost: "+base.getAuthority()
                    +"\r\nAuthorization: Bearer "+bearer+"\r\nContent-Type: application/json"
                    +"\r\nContent-Length: 2\r\nConnection: close\r\n\r\n{")
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            for (var socket : List.of(first,second)) {
                socket.getOutputStream().write(message);
                socket.getOutputStream().flush();
            }
            boolean limited = false;
            for (int attempt=0;attempt<5 && !limited;attempt++) {
                Thread.sleep(75);
                var response = providerRequest(client,search,bearer,"{}");
                if (response.statusCode()==429) { providerReply(response,429); limited = true; }
                else providerReply(response,200);
            }
            if (!limited) throw new AssertionError("Shared Registry workload admits a third concurrent request");
            for (var socket : List.of(first,second)) {
                if (socket.getInputStream().read()!=-1) throw new AssertionError("Stalled request was not cancelled");
            }
            providerReply(providerRequest(client,search,bearer,"{}"),200);
        }
    }

    private static void withdrawProviderFixture(HttpClient client,URI base,String administrator,
            WithdrawalFixture withdrawal) throws Exception {
        var uri = base.resolve("/api/v1/registry/registrations/"+withdrawal.registration()+"/withdraw");
        var request = HttpRequest.newBuilder(uri).header("Authorization","Bearer "+administrator)
                .header("Withdrawal-Base",withdrawal.snapshot().toString())
                .header("Withdrawal-Members",String.join(",",new TreeSet<>(withdrawal.members())))
                .header("Withdrawal-Reason","Disposable Providers fixture")
                .POST(HttpRequest.BodyPublishers.noBody()).build();
        providerReply(client.send(request,HttpResponse.BodyHandlers.ofString()),200);
    }

    private static void checkProvidersWithdrawal(HttpClient client,URI base,String administrator,JsonObject refresh,
            WithdrawalFixture withdrawal,String reader) throws Exception {
        withdrawProviderFixture(client,base,administrator,withdrawal);
        providerReply(providerRequest(client,base.resolve("lease-status"),reader,refresh.toString()),409);
        providerReply(providerRequest(client,base.resolve("api"),reader,null),404);
        var withdrawn = providerReply(providerRequest(client,base.resolve("search"),reader,
                "{\"visibility\":\"WITHDRAWN\",\"origin\":\"OPENAPI\"}"),200);
        var rows = withdrawn.getAsJsonArray("items");
        if (rows.size()!=1 || !rows.get(0).getAsJsonObject().get("providerId").getAsString().equals("api")
                || !rows.get(0).getAsJsonObject().get("leaseStatus").getAsString().equals("UNKNOWN")
                || !withdrawn.get("leaseRefreshToken").isJsonNull())
            throw new AssertionError("Unexpected withdrawn provider projection");
        var detail = HttpRequest.newBuilder(base.resolve("api")).header("Authorization","Bearer "+reader)
                .header("Provider-Visibility","WITHDRAWN").GET().build();
        var sections = providerReply(client.send(detail,HttpResponse.BodyHandlers.ofString()),200)
                .getAsJsonArray("availableSections");
        if (!sections.asList().stream().map(JsonElement::getAsString).toList().equals(List.of("history")))
            throw new AssertionError("Withdrawn provider exposed current sections");
        var history = providerReply(providerRequest(client,base.resolve("api/history/search"),reader,
                "{\"visibility\":\"WITHDRAWN\",\"pageSize\":1}"),200);
        if (history.getAsJsonArray("items").size()!=1 || history.get("nextCursor").isJsonNull()
                || !history.getAsJsonArray("items").get(0).getAsJsonObject().get("type").getAsString().equals("WITHDRAWAL"))
            throw new AssertionError("Withdrawn provider history omitted the latest committed effect");
        System.out.println("R13B_PROVIDERS_WITHDRAWAL visibility=PASS history=PASS pageConflict=PASS");
    }

    private static void protectFixtureDirectory(Path directory) throws Exception {
        var posix = Files.getFileAttributeView(directory,java.nio.file.attribute.PosixFileAttributeView.class);
        if (posix != null) {
            Files.setPosixFilePermissions(directory,java.nio.file.attribute.PosixFilePermissions.fromString(
                    Files.isDirectory(directory) ? "rwx------" : "rw-------"));
        } else {
            var acl = Files.getFileAttributeView(directory,java.nio.file.attribute.AclFileAttributeView.class);
            var entry = java.nio.file.attribute.AclEntry.newBuilder().setType(java.nio.file.attribute.AclEntryType.ALLOW)
                    .setPrincipal(acl.getOwner()).setPermissions(java.nio.file.attribute.AclEntryPermission.values()).build();
            acl.setAcl(List.of(entry));
        }
    }

    private static void awaitSeconds(long started,int seconds) throws InterruptedException {
        long remaining = started + java.time.Duration.ofSeconds(seconds).toNanos() - System.nanoTime();
        if (remaining > 0) Thread.sleep(java.time.Duration.ofNanos(remaining));
    }

    private static HttpResponse<String> providerRequest(HttpClient client,URI route,String bearer,String json) throws Exception {
        var request = HttpRequest.newBuilder(route).timeout(java.time.Duration.ofSeconds(10))
                .header("Authorization","Bearer "+bearer);
        if (json == null) request.GET();
        else request.header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(json));
        return client.send(request.build(),HttpResponse.BodyHandlers.ofString());
    }

    private static JsonObject providerReply(HttpResponse<String> response,int expected) {
        if (response.statusCode()!=expected || !response.headers().firstValue("Cache-Control").orElse("").equals("no-store"))
            throw new AssertionError("Unexpected Providers HTTP status "+response.statusCode()+" expected "+expected+": "+response.body());
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args[1]);
        if (args[0].equals("providers-rest")) { providersRest(dir); return; }
        if (args[0].equals("d46-successor-rest")) { d46SuccessorRest(dir); return; }
        if (args[0].equals("retained-sector-rest")) { providersRest(dir,args[2]); return; }
        if (args[0].equals("prepare-response-size")) { prepareResponseSize(dir); return; }
        if (args[0].equals("publish-response-size")) { publishResponseSize(dir); return; }
        if (args[0].equals("cp8-populate")) { checkpoint8Populate(dir,Integer.parseInt(args[2]),Integer.parseInt(args[3])); return; }
        if (args[0].equals("cp8-measure")) { checkpoint8Measure(dir,Integer.parseInt(args[2])); return; }
        if (args[0].equals("cp8-providers")) { checkpoint8Providers(dir); return; }
        if (args[0].equals("cp8-race")) { checkpoint8SnapshotRace(dir); return; }
        if (args[0].equals("prepare")) { prepare(dir); return; }
        if (args[0].equals("verify")) { verify(dir); return; }
        if (args[0].equals("negative")) { negative(dir); return; }
        if (args[0].equals("unchanged")) { unchanged(dir); return; }
        if (args[0].equals("availability")) { availability(dir); return; }
        if (args[0].equals("batch-a")) { replay(dir,false); return; }
        if (args[0].equals("exact-replay")) { replay(dir,true); return; }
        if (args[0].equals("batch-b")) { batchB(dir); return; }
        if (args[0].equals("native-successors")) { nativeSuccessors(dir); return; }
        if (args[0].equals("batch-c")) { batchC(dir); return; }
        if (args[0].equals("batch-e")) { batchE(dir); return; }
        if (args[0].equals("batch-e-one")) { batchE(dir,List.of(args[2])); return; }
        if (args[0].equals("batch-h")) { batchH(dir,args[2]); return; }
        if (args[0].equals("batch-f")) { batchF(dir); return; }
        if (args[0].equals("d40-projection-revocation")) { d40ProjectionRevocation(dir); return; }
        if (args[0].equals("d40-projection-publication-change")) { d40ProjectionPublicationChange(dir); return; }
        if (args[0].equals("batch-aggregate")) { batchAggregate(dir,args[2]); return; }
        if (args[0].equals("batch-g")) { batchG(dir); return; }
        if (args[0].equals("batch-l")) { batchL(dir); return; }
        if (args[0].equals("batch-g-confirm")) { batchGConfirm(dir); return; }
        if (args[0].equals("batch-g-confirm-openapi")) { batchGConfirmOpenApi(dir); return; }
        if (args[0].equals("batch-d")) { batchD(dir); return; }
        if (args[0].equals("cp5-policy")) { checkpoint5Policy(dir); return; }
        if (args[0].equals("cp5-catalog")) { checkpoint5Catalog(dir); return; }
        if (args[0].equals("cp5-technical")) { checkpoint5Technical(dir); return; }
        if (args[0].equals("cp5-isolation")) { checkpoint5Isolation(dir); return; }
        if (args[0].equals("cp5-index-audit")) { checkpoint5IndexAudit(dir); return; }
        if (args[0].equals("cp7-index")) { checkpoint7Index(dir); return; }
        if (args[0].equals("cp7-pending")) { checkpoint7Pending(dir); return; }
        if (args[0].equals("cp7-state-capture")) { checkpoint7State(dir,true); return; }
        if (args[0].equals("cp7-state-verify")) { checkpoint7State(dir,false); return; }
        if (args[0].equals("cp7-complete")) { checkpoint7Complete(dir); return; }
        if (args[0].equals("cp7-lease-start")) { checkpoint7Lease(dir,false); return; }
        if (args[0].equals("cp7-lease-restart")) { checkpoint7Lease(dir,true); return; }
        if (args[0].equals("cp7-interrupt")) { checkpoint7Interrupt(dir); return; }
        if (args[0].equals("cp7-reconcile")) { checkpoint7Reconcile(dir); return; }
        check(dir,args[0],args[2],Integer.parseInt(args[3]));
    }
}
