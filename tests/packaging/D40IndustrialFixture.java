// SPDX-License-Identifier: Apache-2.0
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import com.google.gson.Gson;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.karabakom.integration.ContractSource;
import org.karabakom.integration.IntegrationAdapter;
import org.karabakom.persistence.RegistryJournal;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registration.HumanAuthorizationBinding;
import org.karabakom.registration.RegistrationService;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** Disposable four-origin industrial source installation and governed submission. */
public final class D40IndustrialFixture {
    private static final List<String> ORIGINS = List.of("openapi","mcp","a2a");
    private static final Map<String,String> PROVIDERS = Map.of(
            "openapi","maintenance-management-api", "mcp","equipment-diagnostics",
            "a2a","maintenance-planning-agent");
    private static final Map<String,String> SOURCES = Map.of(
            "openapi","urn:fixture:openapi:industrial-source",
            "mcp","urn:fixture:mcp:industrial-source",
            "a2a","urn:fixture:a2a:industrial-source");

    private static ContractSource source(String origin) {
        return new ContractSource(UUID.nameUUIDFromBytes(("d40-"+origin).getBytes(StandardCharsets.UTF_8)),
                switch (origin) {
                    case "mcp" -> "https://diagnostics.example.invalid/mcp";
                    case "a2a" -> "https://planning.example.invalid/a2a";
                    default -> "https://maintenance.example.invalid/openapi.json";
                },new IntegrationAdapter.Format(origin,"application/json",
                    switch (origin) { case "openapi" -> "3.1.1"; case "mcp" -> "2026-07-28";
                        default -> "1.0.1"; }),new IntegrationAdapter.Identity(origin,
                        origin.equals("openapi") ? "2" : "1"));
    }

    private static String addResources(String yaml,String client,List<String> additions) {
        String marker = "        "+client+": {";
        int start = yaml.indexOf(marker);
        if (start < 0) throw new IllegalStateException("Missing fixture grant "+client);
        int end = yaml.indexOf('\n',start);
        String line = yaml.substring(start,end);
        int left = line.indexOf('[',line.indexOf("resources:"));
        int right = line.indexOf(']',left);
        var resources = new TreeSet<>(List.of(new Gson().fromJson(line.substring(left,right+1),String[].class)));
        resources.addAll(additions);
        return yaml.substring(0,start)+line.substring(0,left)+new Gson().toJson(resources)
                +line.substring(right+1)+yaml.substring(end);
    }

    private static void prepare(Path dir,Path sources) throws Exception {
        String yaml = Files.readString(dir.resolve("karabakom.yaml"));
        yaml = yaml.replace("native: {principal: native-client",
                "industrial-asset-service: {principal: industrial-asset-service-client")
                .replace(": native\n",": industrial-asset-service\n")
                .replace("jwks-file: public-keys.json}",
                        "jwks-file: public-keys.json, desktop-public-client-id: studio-review, required-scopes: [openid]}");
        var sourceIds = ORIGINS.stream().map(SOURCES::get).toList();
        for (String client : List.of("application-assessor","application-publisher","reviewer","search")) {
            yaml = addResources(yaml,client,sourceIds);
            yaml = addResources(yaml,client,D40NativeFixture.resourceIds());
        }
        String reviewer = yaml.lines().filter(line -> line.startsWith("        reviewer: {")).findFirst().orElseThrow();
        yaml = yaml.replace("      consumers:\n","      human-operators:\n"
                +reviewer.replace("reviewer:","independent-reviewer:")+"\n      consumers:\n");
        yaml = addResources(yaml,"independent-reviewer",D40NativeFixture.resourceIds());
        var sourceMap = new StringBuilder("    import-sources: {");
        var pins = new StringBuilder("    import-configurations: {");
        var assignments = new StringBuilder();
        var providerRows = new StringBuilder();
        for (String origin : ORIGINS) {
            var source = source(origin);
            String json = new Gson().toJson(source);
            String pin = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(json.getBytes(StandardCharsets.UTF_8)));
            if (!origin.equals("openapi")) { sourceMap.append(", "); pins.append(", "); }
            sourceMap.append("'").append(SOURCES.get(origin)).append("': '").append(source.id()).append("'");
            pins.append("'").append(source.id()).append("': '").append(pin).append("'");
            assignments.append("      '").append(SOURCES.get(origin)).append("': ")
                    .append(PROVIDERS.get(origin)).append('\n');
            providerRows.append("        ").append(PROVIDERS.get(origin)).append(": {principal: ")
                    .append(PROVIDERS.get(origin)).append("-client, enabled: true, permissions: ")
                    .append("['registration:submit','registration:read','integration:write','integration:read'], ")
                    .append("allowed-resource-namespaces: ['urn:fixture:").append(origin).append(":']}\n");
            Files.writeString(dir.resolve(origin+"-source.json"),json);
        }
        yaml = yaml.replace("        industrial-asset-service: {principal:",
                providerRows+"        industrial-asset-service: {principal:");
        yaml = yaml.replace("  registration:\n    version: 1\n    assignments:\n",
                "  registration:\n    version: 1\n"+sourceMap+"}\n"+pins+"}\n    assignments:\n"
                        +assignments);
        for (String id : D40NativeFixture.resourceIds())
            if (!yaml.contains("      '"+id+"': industrial-asset-service\n"))
                yaml += "      '"+id+"': industrial-asset-service\n";
        Files.writeString(dir.resolve("karabakom.yaml"),yaml);
        new Installation(dir).apply();
        System.out.println("D40_INDUSTRIAL_PREPARED providers=4 sources=3");
    }

    private static byte[] document(String origin,Path sources) throws Exception {
        return switch (origin) {
            case "openapi" -> Files.readAllBytes(sources.resolve("maintenance-management-openapi.json"));
            case "a2a" -> Files.readAllBytes(sources.resolve("maintenance-planning-agent.json"));
            case "mcp" -> new Gson().toJson(Map.of("discover","""
                    {"jsonrpc":"2.0","id":1,"result":{"supportedVersions":["2026-07-28"],
                    "capabilities":{"tools":{}},"ttlMs":0,"cacheScope":"private","resultType":"complete"}}
                    ""","page0",Files.readString(sources.resolve("equipment-diagnostics-tools.json"))))
                    .getBytes(StandardCharsets.UTF_8);
            default -> throw new IllegalArgumentException(origin);
        };
    }

    static String reviewerToken(RSAKey key) throws Exception {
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

    private static void publishImported(Path dir,Path sources) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        for (String origin : ORIGINS) {
            var source = source(origin);
            UUID registration;
            String state;
            try (var service = RegistrationService.open(dir)) {
                String providerId = PROVIDERS.get(origin);
                var provider = service.authenticate(RegistrationCheck.token(key,providerId+"-client",providerId,
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                String revision = switch (origin) {
                    case "openapi" -> "2.1.0"; case "mcp" -> "2026-07-28";
                    default -> "1.2.0";
                };
                registration = service.submitTechnical(provider,source,UUID.randomUUID(),revision,
                        "d40-"+origin,document(origin,sources),UUID.randomUUID()).receipt().registrationId();
                if (origin.equals("a2a")) for (String skill : List.of("planPreventiveMaintenance",
                        "coordinateCorrectiveMaintenance"))
                    service.supplementA2a(provider,registration,skill,UUID.randomUUID(),Files.readAllBytes(
                            sources.resolve(skill.equals("planPreventiveMaintenance")
                                    ? "plan-preventive-maintenance-supplement.json"
                                    : "coordinate-corrective-maintenance-supplement.json")),UUID.randomUUID());
                state = ((SemanticRegistry)service.attach(SemanticRegistry::new))
                        .qualifyTechnical(provider,registration,UUID.randomUUID());
            }
            var installation = new Installation(dir);
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var journal = (RegistryJournal)store;
                var qualification = journal.qualification(registration).orElseThrow();
                if (!"PENDING_CONFIRMATION".equals(state)) {
                    if (origin.equals("openapi") || origin.equals("mcp") || origin.equals("a2a")) {
                        var diagnosticSecurity = ResourceServer.open(dir.resolve("karabakom.yaml"));
                        var assessor = diagnosticSecurity.authenticate(RegistrationCheck.token(key,
                                "application-assessor","application-assessor","registry:read registry:validate"),
                                UUID.randomUUID());
                        org.karabakom.integration.IntegrationAdapter adapter = origin.equals("openapi")
                                ? new org.karabakom.integration.OpenApiAdapter(true)
                                : origin.equals("mcp") ? new org.karabakom.integration.McpCatalogAdapter()
                                : new org.karabakom.integration.A2aCardAdapter();
                        var normalized = origin.equals("a2a")
                                ? org.karabakom.integration.StructuredSchemaSupplement.normalizeAll(source,"1.2.0",
                                document(origin,sources),Map.of(
                                        "planPreventiveMaintenance",Files.readAllBytes(sources.resolve("plan-preventive-maintenance-supplement.json")),
                                        "coordinateCorrectiveMaintenance",Files.readAllBytes(sources.resolve("coordinate-corrective-maintenance-supplement.json"))))
                                : adapter.normalizeContract(source,
                                origin.equals("openapi") ? "2.1.0" : "2026-07-28",document(origin,sources));
                        var diagnostic = new org.karabakom.registry.EnglishCatalogAssessment()
                                .assessTechnical(store,assessor,diagnosticSecurity,normalized,UUID.randomUUID());
                        System.out.println("D40_FIELD_ASSESSMENT "+diagnostic.decisions().stream()
                                .filter(decision -> decision.toString().contains(
                                        origin.equals("openapi") ? "workOrderId" : origin.equals("mcp")
                                                ? "diagnosticAssessment" : "maintenancePlanDescription"))
                                .toList());
                    }
                    throw new AssertionError(origin+" qualification "+state+" "+qualification.evidence());
                }
                var evidence = com.google.gson.JsonParser.parseString(qualification.evidence()).getAsJsonObject();
                if (origin.equals("openapi")) {
                    int identityChars = evidence.get("identity").toString().length();
                    int assessmentsChars = evidence.get("assessments").toString().length();
                    int publicationChars = evidence.has("publication")
                            ? evidence.get("publication").toString().length() : 0;
                    String serialized = qualification.evidence();
                    String marker = "createMaintenanceWorkOrder";
                    int mentions = serialized.split(marker,-1).length-1;
                    System.out.println("D40_EVIDENCE_SIZE raw="+serialized.length()
                            +" identity="+identityChars+" assessments="+assessmentsChars
                            +" publication="+publicationChars+" operationMentions="+mentions);
                }
                var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
                HumanAuthorizationBinding.bind(security,store);
                var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
                var result = (RegistryJournal.Decision)SemanticRegistry.fromStorage(security,store,
                        installation.registrationAssignments()).confirmNative(reviewer,registration,
                        qualification.id(),evidence.get("digest").getAsString(),UUID.randomUUID());
                if (!"PUBLISHED".equals(result.state())) throw new AssertionError(origin+" publication "+result.state());
            }
            Files.writeString(dir.resolve("d40-"+origin+"-registration"),registration.toString());
            System.out.println("D40_INDUSTRIAL_PUBLISHED origin="+origin+" registration="+registration);
        }
    }

    private static void verifyEvidence(Path dir) throws Exception {
        try (var store = Tdb2KnowledgeStore.openOwned(new Installation(dir))) {
            var journal = (RegistryJournal)store;
            for (String origin : List.of("native","openapi","mcp","a2a","openapi-successor")) {
                var id = UUID.fromString(Files.readString(dir.resolve("d40-"+origin+"-registration")));
                var evidence = journal.qualification(id).orElseThrow().evidence();
                if (!com.google.gson.JsonParser.parseString(evidence).getAsJsonObject().has("digest"))
                    throw new AssertionError("Qualification digest lost for "+origin);
                String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                        .digest(evidence.getBytes(StandardCharsets.UTF_8)));
                System.out.println("D40_EVIDENCE_INTEGRITY origin="+origin+" sha256="+sha
                        +" length="+evidence.length());
            }
        }
    }

    private static void publishOpenApiSuccessor(Path dir,Path sources) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var source = source("openapi");
        UUID registration;
        String state;
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,
                    "maintenance-management-api-client","maintenance-management-api",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            registration = service.submitTechnical(provider,source,UUID.randomUUID(),"2.2.0",
                    "d40-openapi-successor",Files.readAllBytes(sources.resolve(
                            "maintenance-management-openapi-v2.json")),UUID.randomUUID())
                    .receipt().registrationId();
            state = ((SemanticRegistry)service.attach(SemanticRegistry::new))
                    .qualifyTechnical(provider,registration,UUID.randomUUID());
        }
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var qualification = ((RegistryJournal)store).qualification(registration).orElseThrow();
            if (!"PENDING_CONFIRMATION".equals(state))
                throw new AssertionError("OpenAPI successor qualification "+state+" "+qualification.evidence());
            var evidence = com.google.gson.JsonParser.parseString(qualification.evidence()).getAsJsonObject();
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
            var result = (RegistryJournal.Decision)SemanticRegistry.fromStorage(security,store,
                    installation.registrationAssignments()).confirmNative(reviewer,registration,
                    qualification.id(),evidence.get("digest").getAsString(),UUID.randomUUID());
            if (!"PUBLISHED".equals(result.state())) throw new AssertionError("OpenAPI successor "+result.state());
        }
        Files.writeString(dir.resolve("d40-openapi-successor-registration"),registration.toString());
        System.out.println("D40_INDUSTRIAL_SUCCESSOR origin=openapi version=2.2.0 registration="+registration);
    }


    private static void measureCollection(Path dir,boolean detail) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var budget = new org.karabakom.persistence.ProviderReadBudget();
            long start = System.nanoTime();
            try {
                var reader = new org.karabakom.registry.ProviderRegistry(store,registry,security,
                        installation.registrationAssignments(),null);
                var result = detail ? reader.read(reviewer,"maintenance-management-api",
                        java.util.Optional.empty(),true,false,UUID.randomUUID(),budget)
                        : reader.search(reviewer,
                        new org.karabakom.registry.ProviderRegistry.SearchCriteria("",
                                org.karabakom.registry.ProviderRegistry.Visibility.CURRENT,
                                null,null,null,null,16),UUID.randomUUID(),budget);
                System.out.println("D40_COLLECTION_MEASURE rows="+result.providers().size()
                        +" detail="+detail+" work="+budget.examined()
                        +" millis="+(System.nanoTime()-start)/1_000_000);
                if (detail) {
                    var provider = result.providers().get("maintenance-management-api");
                    var revisions = provider == null ? Set.<String>of()
                            : provider.contracts().stream().map(row -> row.sourceRevision())
                                    .collect(java.util.stream.Collectors.toSet());
                    if (provider == null || !Set.of(Set.of("2.1.0"),Set.of("2.1.0","2.2.0"))
                            .contains(revisions) || provider.contracts().size()!=2*revisions.size()
                            || provider.history().size()!=revisions.size())
                        throw new AssertionError("Current and history boundary "+provider);
                    System.out.println("D40_DETAIL_REVISIONS current="+provider.contracts().stream()
                            .map(row -> row.sourceRevision()+":"+(row.description()==null
                                    ? "" : row.description().value())).toList()
                            +" history="+provider.history().size());
                }
            } catch (RuntimeException failure) {
                System.out.println("D40_COLLECTION_MEASURE failure="+failure+" work="+budget.examined()
                        +" millis="+(System.nanoTime()-start)/1_000_000);
                throw failure;
            }
        }
    }

    private static void verifySuccessorText(Path dir) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var budget = new org.karabakom.persistence.ProviderReadBudget();
            new org.karabakom.registry.ProviderRegistry(store,registry,security,
                    installation.registrationAssignments(),null).projectDetail(reviewer,
                    "maintenance-management-api",true,false,"en",UUID.randomUUID(),budget,(view,metadata) -> {
                        var provider = view.providers().get("maintenance-management-api");
                        var sourceRevisions = new java.util.TreeMap<String,String>();
                        for (var contract : provider.contracts()) {
                            var enriched = metadata.contract(contract);
                            if (enriched.description()==null || enriched.version()==null)
                                throw new AssertionError("Missing exact source description for "+contract.sourceRevision());
                            sourceRevisions.put(enriched.sourceRevision(),enriched.description().value());
                        }
                        if (!sourceRevisions.equals(Map.of(
                                "2.1.0","Creates, retrieves and manages industrial maintenance work orders.",
                                "2.2.0","Creates and retrieves industrial maintenance work orders with clarified planned scheduling information.")))
                            throw new AssertionError("Successor descriptions lost exact source binding "+sourceRevisions);
                        if (provider.history().size()!=2 || provider.history().stream()
                                .map(org.karabakom.registry.ProviderRegistry.History::registrationId)
                                .distinct().count()!=2)
                            throw new AssertionError("Original or successor history event missing");
                        System.out.println("D40_SUCCESSOR_TEXT descriptions=2 distinctHistory=2 work="+budget.examined());
                        return null;
                    });
        }
    }

    private static void inspectMappings(Path dir) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reader = new org.karabakom.registry.ProviderRegistry(store,registry,security,
                    installation.registrationAssignments(),null);
            for (String provider : List.of("industrial-asset-service","maintenance-management-api",
                    "equipment-diagnostics","maintenance-planning-agent")) {
                var budget = new org.karabakom.persistence.ProviderReadBudget();
                var result = reader.read(reviewer,provider,java.util.Optional.empty(),false,false,
                        UUID.randomUUID(),budget).providers().get(provider);
                System.out.println("D40_MAPPINGS "+provider+" "+result.semanticMapping().stream()
                        .map(row -> row.category()+":"+row.targetIri()+":"+row.targetSelector()).toList());
            }
        }
    }

    private static void inspectMatcher(Path dir,Path sources) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var assessor = security.authenticate(RegistrationCheck.token(key,"application-assessor",
                    "application-assessor","registry:read registry:validate"),UUID.randomUUID());
            for (String origin : ORIGINS) {
                var contractSource = source(origin);
                org.karabakom.integration.IntegrationAdapter adapter = origin.equals("openapi")
                        ? new org.karabakom.integration.OpenApiAdapter(true)
                        : origin.equals("mcp") ? new org.karabakom.integration.McpCatalogAdapter()
                        : new org.karabakom.integration.A2aCardAdapter();
                var normalized = origin.equals("a2a")
                        ? org.karabakom.integration.StructuredSchemaSupplement.normalizeAll(contractSource,"1.2.0",
                        document(origin,sources),Map.of(
                                "planPreventiveMaintenance",Files.readAllBytes(sources.resolve("plan-preventive-maintenance-supplement.json")),
                                "coordinateCorrectiveMaintenance",Files.readAllBytes(sources.resolve("coordinate-corrective-maintenance-supplement.json"))))
                        : adapter.normalizeContract(contractSource,origin.equals("openapi") ? "2.1.0" : "2026-07-28",
                        document(origin,sources));
                var decisions = new org.karabakom.registry.EnglishCatalogAssessment()
                        .assessTechnical(store,assessor,security,normalized,UUID.randomUUID());
                System.out.println("D40_MATCHER "+origin+" "+decisions.decisions().stream()
                        .filter(row -> row.selector().path().toString().contains("equipmentId"))
                        .toList());
            }
        }
    }

    public static void main(String[] args) throws Exception {
        var dir = Path.of(args[1]);
        var sources = args.length > 2 ? Path.of(args[2]) : null;
        if (args[0].equals("prepare")) prepare(dir,sources);
        else if (args[0].equals("publish-imported")) publishImported(dir,sources);
        else if (args[0].equals("verify-evidence")) verifyEvidence(dir);
        else if (args[0].equals("publish-successor")) publishOpenApiSuccessor(dir,sources);
        else if (args[0].equals("measure-collection")) measureCollection(dir,false);
        else if (args[0].equals("measure-detail")) measureCollection(dir,true);
        else if (args[0].equals("verify-successor-text")) verifySuccessorText(dir);
        else if (args[0].equals("inspect-mapping")) inspectMappings(dir);
        else if (args[0].equals("inspect-matcher")) inspectMatcher(dir,sources);
        else throw new IllegalArgumentException(args[0]);
    }
}
