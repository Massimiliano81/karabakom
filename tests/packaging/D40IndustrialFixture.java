// SPDX-License-Identifier: Apache-2.0
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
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
import org.karabakom.discovery.DiscoveryService;
import org.karabakom.runtime.RuntimeRegistry;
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

    private static String removeResource(String yaml,String client,String denied) {
        String marker = "        "+client+": {";
        int start = yaml.indexOf(marker);
        if (start < 0) throw new IllegalStateException("Missing fixture grant "+client);
        int end = yaml.indexOf('\n',start);
        String line = yaml.substring(start,end);
        int left = line.indexOf('[',line.indexOf("resources:"));
        int right = line.indexOf(']',left);
        var resources = new TreeSet<>(List.of(new Gson().fromJson(line.substring(left,right+1),String[].class)));
        if (!resources.remove(denied)) throw new IllegalStateException("Missing exact field owner grant");
        return yaml.substring(0,start)+line.substring(0,left)+new Gson().toJson(resources)
                +line.substring(right+1)+yaml.substring(end);
    }

    private static void prepare(Path dir,Path sources,boolean showcase) throws Exception {
        String yaml = Files.readString(dir.resolve("karabakom.yaml"));
        yaml = yaml.replace("native: {principal: native-client",
                "industrial-asset-service: {principal: industrial-asset-service-client")
                .replace(": native\n",": industrial-asset-service\n")
                .replace("'registration:context:read'], allowed-resource-namespaces: ['urn:fixture:native:']",
                        "'registration:context:read','runtime:register','runtime:heartbeat','runtime:deregister','runtime:read'], allowed-resource-namespaces: ['urn:fixture:native:']")
                .replace("runtime: {version: 1, enabled: true, registrations-per-minute: 30, heartbeats-per-minute: 60}",
                        "runtime: {version: 1, enabled: true, lease-seconds: 600, heartbeat-seconds: 120, registrations-per-minute: 30, heartbeats-per-minute: 60}")
                .replace("jwks-file: public-keys.json}",
                        "jwks-file: public-keys.json, desktop-public-client-id: studio-review, required-scopes: [openid]}");
        if (showcase) {
            if (RegistrationCheck.SHOWCASE_ID == null) throw new IllegalStateException("Missing showcase identity");
            yaml = yaml.replace("issuer-uri: https://identity.example.org/machines","issuer-uri: "+RegistrationCheck.ISSUER)
                    .replace("desktop-public-client-id: studio-review","desktop-public-client-id: "+RegistrationCheck.REVIEW_CLIENT);
        }
        var sourceIds = ORIGINS.stream().map(SOURCES::get).toList();
        for (String client : List.of("application-assessor","application-publisher","reviewer","search")) {
            yaml = addResources(yaml,client,sourceIds);
            yaml = addResources(yaml,client,D40NativeFixture.resourceIds());
        }
        String reviewer = yaml.lines().filter(line -> line.startsWith("        reviewer: {")).findFirst().orElseThrow();
        yaml = yaml.replace("      consumers:\n","      human-operators:\n"
                +reviewer.replace("reviewer:",RegistrationCheck.REVIEWER+":")+"\n      consumers:\n");
        yaml = addResources(yaml,RegistrationCheck.REVIEWER,D40NativeFixture.resourceIds());
        if ("1".equals(System.getenv("D40_OWNER_HTTP"))) {
            String common = org.karabakom.registry.EnterpriseSemanticCatalog.namespaceGrant("urn:fixture:work:");
            yaml = yaml.replace("      consumers:\n", "        d40-mcp-reader: {permissions: ['registry:read'], resources: "
                    +new Gson().toJson(List.of(SOURCES.get("mcp"),common,"urn:karabakom:catalog:standard-read"))
                    +"}\n        d40-foreign-reader: {permissions: ['registry:read'], resources: "
                    +new Gson().toJson(List.of("urn:fixture:foreign:slot"))+"}\n      consumers:\n");
        }
        if ("1".equals(System.getenv("R14_APPROVALS_DEMO")))
            yaml = yaml.replace("independent-reviewer: {permissions: ['registry:read','registry:approve']",
                    "independent-reviewer: {permissions: ['registry:read','registry:approve','registry:reject']");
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
                    .append("['registration:submit','registration:read','integration:write','integration:read'")
                    .append(showcase ? ",'runtime:register','runtime:heartbeat','runtime:deregister'" : "")
                    .append("], ")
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
        return studioToken(key,RegistrationCheck.REVIEW_CLIENT,RegistrationCheck.REVIEWER,"1".equals(System.getenv("R14_APPROVALS_DEMO"))
                ? "openid registry:read registry:approve registry:reject" : "openid registry:read registry:approve");
    }

    static String studioToken(RSAKey key,String client,String subject,String scope) throws Exception {
        var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer(RegistrationCheck.ISSUER)
                        .audience("karabakom").subject(subject)
                        .claim("client_id",client).claim("azp",client)
                        .claim("gty","authorization_code")
                        .claim("scope",scope)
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
                var reviews = new ArrayList<UUID>();
                if ("OFFERING_RESULTS".equals(state)) {
                    var page = journal.offeringPage(registration,null,0);
                    if (page.total()!=page.items().size() || page.total()==0) throw new AssertionError(origin);
                    for (var link : page.items()) {
                        if (!"ACCEPTANCE".equals(link.outcome()) || link.reviewId()==null)
                            throw new AssertionError(origin+" "+link.selector()+" "+link.reason());
                        reviews.add(link.reviewId());
                    }
                } else reviews.add(registration);
                for (var review : reviews) {
                    var qualification = journal.qualification(review).orElseThrow();
                    if (!"PENDING_CONFIRMATION".equals(qualification.state())) {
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
                            installation.registrationAssignments()).confirmNative(reviewer,review,
                            qualification.id(),evidence.get("digest").getAsString(),UUID.randomUUID());
                    if (!"PUBLISHED".equals(result.state())) throw new AssertionError(origin+" publication "+result.state());
                }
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
        UUID predecessor = UUID.fromString(Files.readString(dir.resolve("d40-openapi-registration")));
        UUID published;
        try (var store = Tdb2KnowledgeStore.openOwned(new Installation(dir))) {
            published = store.latest(predecessor).orElseThrow().id();
        }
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
            service.declare(provider,registration,"REPLACE",predecessor,published,null,UUID.randomUUID());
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
            var predecessorRegistration = UUID.fromString(Files.readString(
                    dir.resolve("d40-openapi-registration")));
            var predecessorPublication = ((RegistryJournal)store).latest(predecessorRegistration)
                    .orElseThrow().id();
            var registry = SemanticRegistry.fromStorage(security,store,
                    installation.registrationAssignments());
            try {
                registry.confirmReplacing(reviewer,registration,qualification.id(),
                        evidence.get("digest").getAsString(),predecessorRegistration,UUID.randomUUID(),UUID.randomUUID());
                throw new AssertionError("Stale predecessor publication was confirmed");
            } catch (IllegalStateException expected) {
                if (!"STALE_PREDECESSOR_PUBLICATION".equals(expected.getMessage())) throw expected;
            }
            try {
                registry.confirmReplacing(reviewer,registration,qualification.id(),
                        evidence.get("digest").getAsString(),registration,predecessorPublication,UUID.randomUUID());
                throw new AssertionError("Self supersession was confirmed");
            } catch (IllegalArgumentException expected) {
                if (!"SELF_SUPERSESSION".equals(expected.getMessage())) throw expected;
            }
            var unauthorized = security.authenticate(RegistrationCheck.token(key,
                    "maintenance-management-api-client","maintenance-management-api",
                    "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
            try {
                registry.confirmReplacing(unauthorized,registration,qualification.id(),
                        evidence.get("digest").getAsString(),predecessorRegistration,
                        predecessorPublication,UUID.randomUUID());
                throw new AssertionError("Provider supersession confirmation was authorized");
            } catch (SecurityException expected) {
                if (!"HUMAN_CONFIRMATION_REQUIRED".equals(expected.getMessage())) throw expected;
            }
            if (((RegistryJournal)store).confirmation(registration).isPresent()
                    || ((RegistryJournal)store).superseded(predecessorRegistration))
                throw new AssertionError("Rejected supersession changed publication state");
            System.out.println("D40_SUPERSESSION_NEGATIVE stale=PASS self=PASS unauthorized=PASS atomic=PASS");
            var changes = (Map<?,?>)registry.approvals(reviewer,Map.of("registration",registration.toString(),
                    "qualificationRevision",qualification.id().toString(),"associationDigest",evidence.get("digest").getAsString(),
                    "section","changes"),UUID.randomUUID(),new org.karabakom.persistence.ProviderReadBudget());
            if (!"REPLACE".equals(changes.get("effect")) || ((List<?>)changes.get("items")).isEmpty())
                throw new AssertionError("Missing version comparison");
            long publishStarted = System.nanoTime();
            var result = (RegistryJournal.Decision)registry.confirmReplacing(reviewer,registration,
                    qualification.id(),evidence.get("digest").getAsString(), predecessorRegistration,
                    predecessorPublication, UUID.randomUUID());
            System.out.println("D46_SUCCESSOR_WRITE millis="+(System.nanoTime()-publishStarted)/1_000_000);
            if (!"PUBLISHED".equals(result.state())) throw new AssertionError("OpenAPI successor "+result.state());
            if (!((RegistryJournal)store).superseded(predecessorRegistration))
                throw new AssertionError("OpenAPI predecessor remained eligible");
        }
        Files.writeString(dir.resolve("d40-openapi-successor-registration"),registration.toString());
        System.out.println("D40_INDUSTRIAL_SUCCESSOR origin=openapi version=2.2.0 registration="+registration);
    }

    private static void approvalsDemo(Path dir, Path sources) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var predecessor = UUID.fromString(Files.readString(dir.resolve("d40-openapi-successor-registration")));
        UUID published;
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            published = store.latest(predecessor).orElseThrow().id();
        }
        var original = Files.readString(sources.resolve("maintenance-management-openapi-v2.json"));
        UUID rejected = null;
        for (int i = 0; i < 10; i++) {
            var version = "2." + (3 + i) + ".0";
            String detail = List.of("Proposed scheduling update.", "Distinguish planned start from recommended start.",
                    "Preserve the previous version for existing consumers.", "Clarify equipment identification.").get(Math.min(3,i));
            var revised = original.replace("2.2.0",version).replace("with clarified planned scheduling information.",
                    "for manufacturing. " + detail);
            UUID id;
            try (var service = RegistrationService.open(dir)) {
                var provider = service.authenticate(RegistrationCheck.token(key,"maintenance-management-api-client",
                        "maintenance-management-api","registration:submit registration:read integration:write integration:read"),
                        UUID.randomUUID());
                if (rejected != null && !"Specify whether the start time is planned or recommended.".equals(
                        service.status(provider,rejected,UUID.randomUUID()).orElseThrow().remediationReason()))
                    throw new AssertionError("Owner remediation unavailable after restart");
                id = service.submitTechnical(provider,source("openapi"),UUID.randomUUID(),version,"r14-"+i,
                        revised.getBytes(StandardCharsets.UTF_8),UUID.randomUUID()).receipt().registrationId();
                service.declare(provider,id,i == 2 ? "COEXIST" : "REPLACE",predecessor,published,i == 1 ? rejected : null,UUID.randomUUID());
                var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
                var state = registry.qualifyTechnical(provider,id,UUID.randomUUID());
                if (!"PENDING_CONFIRMATION".equals(state)) throw new AssertionError("R14 qualification "+state);
            }
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
                HumanAuthorizationBinding.bind(security,store);
                var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var q = store.qualification(id).orElseThrow();
                var digest = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
                if (i == 0) {
                    registry.rejectQualification(reviewer,id,q.id(),digest,
                            "Specify whether the start time is planned or recommended.",UUID.randomUUID());
                    rejected = id;
                } else {
                    var detailView = (Map<?,?>)registry.approvals(reviewer,Map.of("registration",id.toString(),
                            "qualificationRevision",q.id().toString(),"associationDigest",digest,"section","changes"),
                            UUID.randomUUID(),new org.karabakom.persistence.ProviderReadBudget());
                    if (i == 1 && !detailView.containsKey("reason")) throw new AssertionError("Missing rejection history");
                    if (!Boolean.TRUE.equals(detailView.get("canApprove")) || !Boolean.TRUE.equals(detailView.get("canReject")))
                        throw new AssertionError("Expected independent reviewer access");
                }
                if (i <= 2) Files.writeString(dir.resolve("r14-registration-"+i),id.toString());
                if (!store.activePredecessor(predecessor,published)) throw new AssertionError("Lost prior publication");
                System.out.println("R14_APPROVALS version="+version+" state="+(i == 0 ? "REJECTED" : "PENDING"));
            }
        }
    }

    private static void verifyRestoredApprovals(Path dir) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var rejected = UUID.fromString(Files.readString(dir.resolve("r14-registration-0")));
        var correction = UUID.fromString(Files.readString(dir.resolve("r14-registration-1")));
        var concurrent = UUID.fromString(Files.readString(dir.resolve("r14-registration-2")));
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            if (!store.remediation(rejected).orElseThrow().equals("Specify whether the start time is planned or recommended.")
                    || !store.latest(rejected).orElseThrow().state().equals("REJECTED"))
                throw new AssertionError("Rejection lost on restore");
            var seen = new TreeSet<UUID>();
            var filter = new java.util.HashMap<>(Map.of("pageSize","4","origin","OPENAPI","query","maintenance"));
            while (true) {
                var page = (Map<?,?>)registry.approvals(reviewer,filter,UUID.randomUUID(),
                        new org.karabakom.persistence.ProviderReadBudget());
                for (var item : (List<?>)page.get("items"))
                    if (!seen.add((UUID)((Map<?,?>)item).get("registration"))) throw new AssertionError("Duplicate pending row");
                if (!Boolean.TRUE.equals(page.get("more"))) break;
                filter.put("after",seen.last().toString());
                filter.put("head",page.get("head").toString());
            }
            if (seen.size() != 9 || seen.contains(rejected)) throw new AssertionError("Incomplete pending queue");
            for (var id : List.of(concurrent,correction)) {
                var q = store.qualification(id).orElseThrow();
                var digest = com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
                var effect = store.intent(id).orElseThrow();
                boolean replace = effect.effect().equals("REPLACE");
                var published = (RegistryJournal.Decision)registry.confirmReplacing(reviewer,id,q.id(),digest,
                        replace ? effect.predecessorRegistration() : null,replace ? effect.predecessorPublication() : null,UUID.randomUUID());
                if (!published.state().equals("PUBLISHED") || store.superseded(effect.predecessorRegistration()) != replace)
                    throw new AssertionError("Wrong publication effect");
                try {
                    registry.rejectQualification(reviewer,id,q.id(),digest,"Conflicting decision",UUID.randomUUID());
                    throw new AssertionError("Confirmed revision was rejected");
                } catch (IllegalStateException conflict) {
                    if (!"TERMINAL_REGISTRATION".equals(conflict.getMessage())) throw conflict;
                }
            }
            System.out.println("R14_RESTORED rejection=PASS pending=9 pages=3 coexist=PASS correction=PASS");
        }
    }

    private static void verifyDiscovery(Path dir, boolean successor) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60),registry)) {
                while (!store.backfillJournalEffects(256)) { /* bounded startup verification */ }
                var reviewer=security.authenticate(reviewerToken(key),UUID.randomUUID());
                var reader=new org.karabakom.registry.ProviderRegistry(store,registry,security,
                        installation.registrationAssignments(),runtime);
                String provider="maintenance-management-api";
                var current=reader.publications(reviewer,provider,null,16,null,UUID.randomUUID(),
                        new org.karabakom.persistence.ProviderReadBudget());
                var history=new java.util.ArrayList<org.karabakom.registry.ProviderRegistry.LightHistoryIdentity>();
                String cursor=null;
                do {
                    var page=reader.lightHistoryPage(reviewer,provider,cursor,1,current.snapshot(),UUID.randomUUID(),
                            new org.karabakom.persistence.ProviderReadBudget());
                    history.addAll(page.items());
                    cursor=page.next();
                } while (cursor!=null);
                System.out.println("R14_EVENTS "+history.stream().map(row -> row.type()).toList());
                var beforeId=UUID.fromString(Files.readString(dir.resolve("d40-openapi-registration")));
                if (!successor && "1".equals(System.getenv("D40_INDUSTRIAL_SKIP_SUCCESSOR"))) {
                    var links = ((RegistryJournal)store).offeringPage(beforeId,null,0);
                    var active = current.items().stream().map(row -> row.publicationId())
                            .collect(java.util.stream.Collectors.toSet());
                    if (links.total()!=2 || links.items().size()!=2 || active.size()!=2 || current.items().size()!=2)
                        throw new AssertionError("Expected two independent OpenAPI publications");
                    for (var link : links.items()) {
                        var event = history.stream().filter(row -> row.type().equals("PUBLICATION")
                                && row.registrationId().equals(link.reviewId())).findFirst().orElseThrow();
                        if (!active.remove(event.eventId())) throw new AssertionError("Publication mismatch");
                        var pins = store.journalProviderPhysicalEvent(provider,event.eventId(),
                                new org.karabakom.persistence.ProviderReadBudget()).revisions().get(event.eventId());
                        if (pins.isEmpty() || pins.stream().anyMatch(pin ->
                                !registry.nativePublicationEligible(pin,current.snapshot())))
                            throw new AssertionError("Ineligible offering revision");
                    }
                } else {
                    var original=history.stream().filter(row -> beforeId.equals(row.registrationId())
                            && !row.type().equals("SUPERSESSION")).findFirst().orElseThrow();
                    if (current.items().size()!=1 || current.items().getFirst().publicationId().equals(original.eventId())==successor)
                        throw new AssertionError("Wrong published version");
                    var originalPins=store.journalProviderPhysicalEvent(provider,original.eventId(),
                            new org.karabakom.persistence.ProviderReadBudget()).revisions().get(original.eventId());
                    var activeId=current.items().getFirst().publicationId();
                    var activePins=store.journalProviderPhysicalEvent(provider,activeId,
                            new org.karabakom.persistence.ProviderReadBudget()).revisions().get(activeId);
                    if (originalPins.isEmpty() || activePins.isEmpty()
                            || originalPins.stream().anyMatch(pin -> registry.nativePublicationEligible(pin,current.snapshot())==successor)
                            || activePins.stream().anyMatch(pin -> !registry.nativePublicationEligible(pin,current.snapshot())))
                        throw new AssertionError("Wrong runtime publication eligibility");
                    if (successor && history.stream().noneMatch(row -> row.type().equals("SUPERSESSION")
                            && row.registrationId().equals(beforeId) && activeId.equals(row.successorPublicationId())))
                        throw new AssertionError("Missing authorized replacement edge");
                    System.out.println("R14_SUPERSESSION successor="+successor+" visible="+history.size()
                            +" runtimePins="+activePins.size()+" version="+current.items().getFirst().declaredVersion());
                }
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                String composition = store.current().metadata().composition();
                String capability = "urn:fixture:work:CreateMaintenanceWorkOrder";
                var response = discovery.search(consumer,new DiscoveryService.Request(composition,capability,
                        16,List.of(),List.of(),Set.of(),true,null),UUID.randomUUID());
                var matches = new java.util.ArrayList<DiscoveryService.Candidate>();
                matches.addAll(response.compatible());
                matches.addAll(response.conditional());
                var openapi = matches.stream().filter(row -> "maintenance-management-api".equals(row.provider()))
                        .map(DiscoveryService.Candidate::offering).collect(java.util.stream.Collectors.toSet());
                Path pin = dir.resolve("d40-openapi-discovery-before.json");
                if (!successor) {
                    if (openapi.isEmpty()) throw new AssertionError("OpenAPI predecessor absent from agent discovery");
                    Files.writeString(pin,new Gson().toJson(openapi));
                } else {
                    var before = Set.of(new Gson().fromJson(Files.readString(pin),String[].class));
                    if (openapi.isEmpty() || !java.util.Collections.disjoint(before,openapi))
                        throw new AssertionError("Supersession did not replace agent discovery eligibility: "+openapi);
                }
                System.out.println("D40_AGENT_DISCOVERY phase="+(successor ? "superseded" : "concurrent")
                        +" openapiOfferings="+openapi.size()+" rejected="+response.rejected().size());
            }
        }
    }

    private static void verifyFieldOwnerDenial(Path dir) throws Exception {
        String slot = "urn:fixture:native:slot2equipmentId";
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* bounded startup verification */ }
            var fullSecurity = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var fullCaller = fullSecurity.authenticate(RegistrationCheck.token(key,"reviewer","reviewer",
                    "registry:read"),UUID.randomUUID());
            var fullRegistry = SemanticRegistry.fromStorage(fullSecurity,store,installation.registrationAssignments());
            var fullReader = new org.karabakom.registry.ProviderRegistry(store,fullRegistry,fullSecurity,
                    installation.registrationAssignments(),null);
            var full = fullReader.read(fullCaller,"industrial-asset-service",java.util.Optional.empty(),false,false,
                    UUID.randomUUID(),new org.karabakom.persistence.ProviderReadBudget());
            var contracts = full.providers().get("industrial-asset-service").contracts().stream()
                    .filter(item -> item.origin()==org.karabakom.registry.ProviderRegistry.Origin.NATIVE)
                    .toList();
            if (contracts.size()!=2) throw new AssertionError("Expected two Native contract bindings");
            var detail = fullReader.projectDetail(fullCaller,"industrial-asset-service",false,false,"en",
                    UUID.randomUUID(),new org.karabakom.persistence.ProviderReadBudget(),
                    (visible,metadata) -> metadata.contractDetail(contracts));
            if (detail.members().size()!=2)
                throw new AssertionError("Authorized selected Native contract detail is unavailable");
            for (String owner : List.of("urn:fixture:native:selector2equipmentId",
                    "urn:fixture:native:container2")) {
                String yaml = removeResource(Files.readString(dir.resolve("karabakom.yaml")),"reviewer",owner);
                if (!yaml.lines().filter(line -> line.startsWith("        reviewer: {")).findFirst().orElseThrow()
                        .contains(slot)) throw new AssertionError("Semantic slot grant was removed");
                Path restricted = dir.resolve("d40-field-owner-negative.yaml");
                Files.writeString(restricted,yaml);
                var security = ResourceServer.open(restricted);
                var caller = security.authenticate(RegistrationCheck.token(key,"reviewer","reviewer",
                        "registry:read"),UUID.randomUUID());
                security.govern(caller,ResourceServer.Operation.READ,Set.of(slot),UUID.randomUUID());
                try {
                    security.govern(caller,ResourceServer.Operation.READ,Set.of(owner),UUID.randomUUID());
                    throw new AssertionError("Restricted caller retained exact field-owner READ");
                } catch (SecurityException denied) {
                    if (!"RESOURCE_DENIED".equals(denied.getMessage())) throw denied;
                }
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var reader = new org.karabakom.registry.ProviderRegistry(store,registry,security,
                        installation.registrationAssignments(),null);
                var view = reader.read(caller,"industrial-asset-service",java.util.Optional.empty(),false,false,
                        UUID.randomUUID(),new org.karabakom.persistence.ProviderReadBudget());
                if (new Gson().toJson(view).contains(owner))
                    throw new AssertionError("Protected Native field owner entered Registry projection");
                String selected="urn:fixture:native:offer12";
                var visibleProvider=view.providers().get("industrial-asset-service");
                var expectedMappings=visibleProvider==null ? List.<String>of()
                        : visibleProvider.semanticMapping().stream()
                                .filter(item -> selected.equals(item.offeringRevisionIri()))
                                .map(item -> new Gson().toJson(item)).sorted().toList();
                var selectedMappings=new ArrayList<String>();
                String after=null;
                try {
                    do {
                        var page=reader.lightSectionPage(caller,"industrial-asset-service",selected,"MAPPING",
                                after,1,null,"en",UUID.randomUUID(),
                                new org.karabakom.persistence.ProviderReadBudget());
                        for (var item:page.items()) selectedMappings.add(new Gson().toJson(item.item()));
                        after=page.next();
                    } while (after!=null);
                } catch (SecurityException | java.util.NoSuchElementException denied) {
                    if (visibleProvider!=null) throw denied;
                }
                selectedMappings.sort(String::compareTo);
                if (!expectedMappings.equals(selectedMappings))
                    throw new AssertionError("Selective mapping page differs from authorized projection");
                try {
                    var restrictedDetail = reader.projectDetail(caller,"industrial-asset-service",false,false,"en",UUID.randomUUID(),
                            new org.karabakom.persistence.ProviderReadBudget(),
                            (visible,metadata) -> metadata.contractDetail(contracts));
                    if (!restrictedDetail.members().isEmpty()
                            || new Gson().toJson(restrictedDetail).contains(owner))
                        throw new AssertionError("Protected field metadata entered selected contract projection");
                } catch (SecurityException denied) {
                    if (!"RESOURCE_DENIED".equals(denied.getMessage())) throw denied;
                }
                System.out.println("D40_FIELD_OWNER_DENIAL slotGranted=true denied="+owner+" metadata=false");
            }
        }
    }

    private static void writeRuntimePins(Path dir) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* bounded startup verification */ }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reader = new org.karabakom.registry.ProviderRegistry(store,registry,security,
                    installation.registrationAssignments(),null);
            var provider = reader.read(reviewer,"industrial-asset-service",java.util.Optional.empty(),false,false,
                    UUID.randomUUID(),new org.karabakom.persistence.ProviderReadBudget()).providers()
                    .get("industrial-asset-service");
            if (provider == null || provider.capabilities().size()!=2)
                throw new AssertionError("Expected two published Native capabilities for runtime demo");
            var assets = provider.capabilities().stream().map(
                    org.karabakom.registry.ProviderRegistry.Capability::assetRevisionIri).distinct().toList();
            if (assets.size()!=1) throw new AssertionError("Runtime demo capabilities lack one asset");
            var pins = Map.of("composition",store.current().metadata().composition(),"asset",assets.getFirst(),
                    "offerings",provider.capabilities().stream().map(
                            org.karabakom.registry.ProviderRegistry.Capability::offeringRevisionIri).sorted().toList());
            Files.writeString(dir.getParent().resolve("runtime-pins.json"),new Gson().toJson(pins));
            System.out.println("D40_RUNTIME_PINS provider=industrial-asset-service capabilities=2");
        }
    }

    private static void prepareRuntimeDemo(Path dir) throws Exception {
        String config = Files.readString(dir.resolve("karabakom.yaml"));
        if (!config.contains("'runtime:register','runtime:heartbeat','runtime:deregister','runtime:read'")
                || !config.contains("lease-seconds: 600"))
            throw new IllegalStateException("Runtime demo policy must precede governed publication");
        writeRuntimePins(dir);
    }


    private static void measureCollection(Path dir,boolean detail) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            long verificationStart = System.nanoTime();
            int verificationBatches = 0;
            while (!store.backfillJournalEffects(256)) {
                if (++verificationBatches > 1_000) throw new AssertionError("Effect verification did not complete");
            }
            System.out.println("D46_EFFECT_RESTART_VERIFY batches="+(verificationBatches+1)
                    +" millis="+(System.nanoTime()-verificationStart)/1_000_000);
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var budget = new org.karabakom.persistence.ProviderReadBudget();
            long start = System.nanoTime();
            try {
                var reader = new org.karabakom.registry.ProviderRegistry(store,registry,security,
                        installation.registrationAssignments(),null);
                boolean history = !"false".equals(System.getenv("D46_HISTORY"));
                var result = detail ? "true".equals(System.getenv("D46_SUMMARY"))
                        ? reader.summary(reviewer,"maintenance-management-api",false,UUID.randomUUID(),budget)
                        : "true".equals(System.getenv("D46_CORE"))
                            ? reader.projectCoreDetail(reviewer,"maintenance-management-api",false,"en",
                                    UUID.randomUUID(),budget,(view,metadata) -> view)
                        : reader.read(reviewer,"maintenance-management-api",
                                java.util.Optional.empty(),history,false,UUID.randomUUID(),budget)
                        : reader.search(reviewer,
                        new org.karabakom.registry.ProviderRegistry.SearchCriteria(
                                System.getenv().getOrDefault("D46_QUERY",""),
                                org.karabakom.registry.ProviderRegistry.Visibility.CURRENT,
                                null,null,null,System.getenv("D46_AFTER"),16),UUID.randomUUID(),budget);
                System.out.println("D40_COLLECTION_MEASURE rows="+result.providers().size()
                        +" detail="+detail+" work="+budget.examined()
                        +" millis="+(System.nanoTime()-start)/1_000_000
                        +" sectorRoots="+store.sectorOntologyRoots().size()
                        +" providerIds="+result.providers().keySet());
                if (detail) {
                    boolean projected = "true".equals(System.getenv("D46_SUMMARY"))
                            || "true".equals(System.getenv("D46_CORE"));
                    var provider = result.providers().get("maintenance-management-api");
                    var revisions = provider == null ? Set.<String>of()
                            : provider.contracts().stream().map(row -> row.sourceRevision())
                                    .collect(java.util.stream.Collectors.toSet());
                    if (provider == null || !(projected ? Set.of("2.2.0").equals(revisions)
                            : Set.of(Set.of("2.1.0"),Set.of("2.1.0","2.2.0")).contains(revisions))
                            || provider.contracts().size()!=2*revisions.size()
                            || provider.history().size()!=(!projected && history ? revisions.size() : 0))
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

    private static void measureHistory(Path dir) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* bounded startup verification */ }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reader = new org.karabakom.registry.ProviderRegistry(store,registry,security,
                    installation.registrationAssignments(),null);
            var budget = new org.karabakom.persistence.ProviderReadBudget();
            long start = System.nanoTime();
            try {
                var result = reader.projectHistory(reviewer,"maintenance-management-api","en",UUID.randomUUID(),
                        budget,(view,metadata) -> view.providers().get("maintenance-management-api")
                                .history().stream().limit(16).map(metadata::history).toList());
                System.out.println("D46_HISTORY_MEASURE events="+result.size()+" work="+budget.examined()
                        +" millis="+(System.nanoTime()-start)/1_000_000);
            } catch (RuntimeException failure) {
                System.out.println("D46_HISTORY_MEASURE failure="+failure+" work="+budget.examined()
                        +" millis="+(System.nanoTime()-start)/1_000_000);
                throw failure;
            }
        }
    }

    private static void measureMapping(Path dir) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* bounded startup verification */ }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reader = new org.karabakom.registry.ProviderRegistry(store,registry,security,
                    installation.registrationAssignments(),null);
            var budget = new org.karabakom.persistence.ProviderReadBudget();
            long start = System.nanoTime();
            try {
                var result = reader.projectDetail(reviewer,"maintenance-management-api",false,false,"en",
                        UUID.randomUUID(),budget,(view,metadata) -> view.providers()
                                .get("maintenance-management-api").semanticMapping().stream()
                                .limit(16).map(metadata::mapping).toList());
                System.out.println("D46_MAPPING_MEASURE items="+result.size()+" work="+budget.examined()
                        +" millis="+(System.nanoTime()-start)/1_000_000);
            } catch (RuntimeException failure) {
                System.out.println("D46_MAPPING_MEASURE failure="+failure+" work="+budget.examined()
                        +" millis="+(System.nanoTime()-start)/1_000_000);
                throw failure;
            }
        }
    }

    private static void verifySectionMappings(Path dir) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* verified cold migration */ }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reader = new org.karabakom.registry.ProviderRegistry(store,registry,security,
                    installation.registrationAssignments(),null);
            for (String provider : List.of("api","a2a")) {
                var full = reader.read(reviewer,provider,java.util.Optional.empty(),false,false,
                        UUID.randomUUID(),new org.karabakom.persistence.ProviderReadBudget())
                        .providers().get(provider);
                if (full == null || full.capabilities().isEmpty())
                    throw new AssertionError("No authorized imported offering for "+provider);
                var current = reader.lightCapabilityPage(reviewer,provider,null,16,null,
                        UUID.randomUUID(),new org.karabakom.persistence.ProviderReadBudget());
                if (current.next()!=null) throw new AssertionError("Oracle needs another capability page: "+provider);
                int compared = 0;
                for (var capability : current.items()) {
                    String revision = capability.offeringRevisionIri();
                    var expected = full.semanticMapping().stream().filter(item ->
                            revision.equals(item.offeringRevisionIri()))
                            .map(item -> new Gson().toJson(item)).sorted().toList();
                    var actual = new ArrayList<String>();
                    var work = new ArrayList<Long>();
                    String after = null;
                    do {
                        var budget = new org.karabakom.persistence.ProviderReadBudget();
                        var page = reader.lightSectionPage(reviewer,provider,revision,"MAPPING",after,1,
                                null,"en",UUID.randomUUID(),budget);
                        work.add(budget.examined());
                        for (var row : page.items()) actual.add(new Gson().toJson(row.item()));
                        after = page.next();
                    } while (after != null);
                    actual.sort(String::compareTo);
                    if (!expected.equals(actual))
                        throw new AssertionError("Imported section differs from qualified projection: "+provider
                                +" expected="+expected.size()+" actual="+actual.size());
                    compared += actual.size();
                    System.out.println("D46_IMPORTED_MAPPING_ORACLE provider="+provider
                            +" rows="+actual.size()+" pages="+work.size()+" work="+work);
                }
                if (compared == 0) throw new AssertionError("Imported mapping oracle is empty: "+provider);
            }
        }
    }

    private static void measureSectionMappingPages(Path dir) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* verified cold migration */ }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reader = new org.karabakom.registry.ProviderRegistry(store,registry,security,
                    installation.registrationAssignments(),null);
            var capabilities = reader.lightCapabilityPage(reviewer,"mcp",null,1,null,UUID.randomUUID(),
                    new org.karabakom.persistence.ProviderReadBudget());
            String revision = capabilities.items().getFirst().offeringRevisionIri();
            var keys = new java.util.HashSet<String>();
            var work = new ArrayList<Long>();
            String after = null;
            do {
                var budget = new org.karabakom.persistence.ProviderReadBudget();
                var page = reader.lightSectionPage(reviewer,"mcp",revision,"MAPPING",after,1,null,"en",
                        UUID.randomUUID(),budget);
                work.add(budget.examined());
                for (var row : page.items())
                    if (!keys.add(new Gson().toJson(row.item())))
                        throw new AssertionError("Duplicate selected mapping row");
                after = page.next();
            } while (after != null);
            if (keys.size() <= 16 || work.size() != keys.size())
                throw new AssertionError("MCP section did not traverse beyond one default page");
            System.out.println("D46_MCP_MAPPING_PAGES rows="+keys.size()+" pages="+work.size()
                    +" firstWork="+work.getFirst()+" middleWork="+work.get(work.size()/2)
                    +" finalWork="+work.getLast());
        }
    }

    private static void measureCoreSection(Path dir,String section) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* bounded startup verification */ }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reader = new org.karabakom.registry.ProviderRegistry(store,registry,security,
                    installation.registrationAssignments(),null);
            var budget = new org.karabakom.persistence.ProviderReadBudget();
            long start = System.nanoTime();
            try {
                java.util.function.BiFunction<org.karabakom.registry.ProviderRegistry.View,
                        org.karabakom.registry.ProviderRegistry.DetailMetadata,List<?>> projection = (view,metadata) -> {
                            var provider = view.providers().get("maintenance-management-api");
                            return switch (section) {
                                case "capabilities" -> provider.capabilities().stream().limit(16)
                                        .map(metadata::capability).toList();
                                case "contracts" -> provider.contracts().stream().limit(16)
                                        .map(metadata::contract).toList();
                                case "contracts-functional" -> provider.contracts().stream().limit(16)
                                        .map(metadata::functionalContract).toList();
                                case "instances" -> provider.instances().stream().limit(16).toList();
                                default -> throw new IllegalArgumentException(section);
                            };
                        };
                var result = section.equals("capabilities") || section.equals("instances")
                        ? reader.projectDetail(reviewer,"maintenance-management-api",false,
                                section.equals("instances"),"en",UUID.randomUUID(),budget,projection)
                        : reader.projectCoreDetail(reviewer,"maintenance-management-api",false,"en",
                                UUID.randomUUID(),budget,projection);
                System.out.println("D46_CORE_SECTION section="+section+" items="+result.size()
                        +" work="+budget.examined()+" millis="+(System.nanoTime()-start)/1_000_000);
            } catch (RuntimeException failure) {
                System.out.println("D46_CORE_SECTION section="+section+" failure="+failure
                        +" work="+budget.examined()+" millis="+(System.nanoTime()-start)/1_000_000);
                throw failure;
            }
        }
    }

    private static void verifySuccessorText(Path dir) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* bounded startup verification */ }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(reviewerToken(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var budget = new org.karabakom.persistence.ProviderReadBudget();
            var reader = new org.karabakom.registry.ProviderRegistry(store,registry,security,
                    installation.registrationAssignments(),null);
            reader.projectCoreDetail(reviewer,
                    "maintenance-management-api",false,"en",UUID.randomUUID(),budget,(view,metadata) -> {
                        var provider = view.providers().get("maintenance-management-api");
                        var sourceRevisions = new java.util.TreeMap<String,String>();
                        for (var contract : provider.contracts()) {
                            var enriched = metadata.contract(contract);
                            if (enriched.description()==null || enriched.version()==null)
                                throw new AssertionError("Missing exact source description for "+contract.sourceRevision());
                            sourceRevisions.put(enriched.sourceRevision(),enriched.description().value());
                        }
                        if (!sourceRevisions.equals(Map.of(
                                "2.2.0","Creates and retrieves industrial maintenance work orders with clarified planned scheduling information.")))
                            throw new AssertionError("Successor descriptions lost exact source binding "+sourceRevisions);
                        return null;
                    });
            var historyBudget = new org.karabakom.persistence.ProviderReadBudget();
            reader.projectHistory(reviewer,"maintenance-management-api","en",UUID.randomUUID(),historyBudget,
                    (view,metadata) -> {
                        var history = view.providers().get("maintenance-management-api").history();
                        if (history.size()<2 || history.stream()
                                .map(org.karabakom.registry.ProviderRegistry.History::registrationId)
                                .distinct().count()!=2)
                            throw new AssertionError("Original or successor history event missing");
                        for (var event : history) metadata.history(event);
                        return null;
                    });
            System.out.println("D40_SUCCESSOR_TEXT currentDescriptions=1 distinctHistory=2 coreWork="+budget.examined()
                    +" historyWork="+historyBudget.examined());
        }
    }

    private static void inspectMappings(Path dir) throws Exception {
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* bounded startup verification */ }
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

    private static String studioIssuer(Path dir) throws Exception {
        // Only the disposable fixture uses its own signing material. Bind the new
        // revision to the destination policy before admission, never edit evidence.
        String issuer = "https://localhost:19443/realms/karabakom-demo";
        Path config = dir.resolve("karabakom.yaml");
        String yaml = Files.readString(config);
        if (!yaml.contains("issuer-uri: https://identity.example.org/machines"))
            throw new IllegalStateException("Expected disposable fixture policy");
        Files.writeString(config,yaml.replace("issuer-uri: https://identity.example.org/machines",
                "issuer-uri: " + issuer));
        new Installation(dir).apply();
        return issuer;
    }

    private static void historicalPaths(com.google.gson.JsonObject doc, boolean walkthrough) {
        var operation = doc.getAsJsonObject("paths").getAsJsonObject("/maintenance/work-orders/{workOrderId}")
                .getAsJsonObject("get");
        if (walkthrough) {
            var paths = doc.getAsJsonObject("paths");
            var template = paths.getAsJsonObject("/maintenance/work-orders/{workOrderId}");
            var compact = template.getAsJsonObject("get");
            compact.keySet().retainAll(Set.of("operationId","summary","description"));
            template.keySet().retainAll(Set.of("get"));
            compact.add("responses",com.google.gson.JsonParser.parseString("{\"204\":{\"description\":\"Done\"}}"));
            paths.remove("/maintenance/work-orders");
            paths.remove("/maintenance/work-orders/{workOrderId}");
            for (int i=0;i<100;i++) {
                var path = template.deepCopy();
                var get = path.getAsJsonObject("get");
                if (i==3 || i==37 || i==99) {
                    get.addProperty("operationId","locateFixture"+i);
                    get.remove("summary");
                    get.addProperty("description","Locate fixture "+i);
                } else {
                    String[] separators = {"-", "_", "--", "__", "-_"};
                    get.addProperty("operationId","Get"+separators[i%5]+"Maintenance"
                            +separators[(i/5)%5]+"Work"+separators[i/25]+"Order");
                }
                paths.add("/inspection/"+i,path);
            }
        }
        if (!walkthrough) {
            operation.addProperty("operationId","locateFixture");
            operation.remove("summary");
            operation.addProperty("description","Locate fixture");
        }
    }

    private static Map<String,String> showcasePaths(com.google.gson.JsonObject doc, Path sources) throws Exception {
        var paths = doc.getAsJsonObject("paths");
        var additions = com.google.gson.JsonParser.parseString(
                Files.readString(sources.resolve("review-paths.json"))).getAsJsonObject();
        for (var entry : additions.entrySet()) {
            if (paths.has(entry.getKey())) throw new IllegalArgumentException("Duplicate maintenance path");
            paths.add(entry.getKey(),entry.getValue());
        }
        var contract = new org.karabakom.integration.OpenApiAdapter(true).normalizeContract(
                source("openapi"),"2.2.0",doc.toString().getBytes(StandardCharsets.UTF_8));
        var names = new java.util.HashMap<String,String>();
        for (var operation : contract.operations())
            names.put(operation.identity(),operation.attributes().get("operationId"));
        return names;
    }

    private static void verifyShowcase(RegistryJournal journal, UUID receipt, Map<String,String> results,
                                       Set<UUID> reviews) {
        var expected = Map.of(
                "createMaintenanceWorkOrder","PENDING_CONFIRMATION",
                "getMaintenanceWorkOrder","PENDING_CONFIRMATION",
                "getMaintenanceStatus","UNRESOLVED_SEMANTIC_TARGET",
                "getEquipmentMaintenancePriority","UNRESOLVED_SEMANTIC_TARGET",
                "recordMaintenanceCompletion","INCOMPLETE_TECHNICAL_CONTRACT");
        if (!expected.equals(results) || reviews.size()!=2)
            throw new AssertionError("Unexpected showcase results "+results);
        var pending = journal.pendingPage("PENDING_CONFIRMATION",null,3,id -> true,
                new org.karabakom.persistence.ProviderReadBudget());
        // The raw Triage index also contains fully resolved multi-operation submissions.
        var group = journal.qualification(receipt).orElseThrow();
        var summary = com.google.gson.JsonParser.parseString(group.evidence()).getAsJsonObject();
        if (!reviews.equals(Set.copyOf(pending)) || !"OFFERING_RESULTS".equals(group.state())
                || summary.get("triage").getAsInt()!=3 || summary.get("acceptance").getAsInt()!=2
                || journal.confirmation(receipt).isPresent() || journal.latest(receipt).isPresent())
            throw new AssertionError("Expected two reviews and one grouped Triage registration");
        System.out.println("SHOWCASE_REVIEW "+new java.util.TreeMap<>(results));
    }

    private static void studioQueues(Path dir, Path sources, boolean showcase) throws Exception {
        String issuer = showcase ? RegistrationCheck.ISSUER : studioIssuer(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var doc = com.google.gson.JsonParser.parseString(Files.readString(
                sources.resolve("maintenance-management-openapi-v2.json"))).getAsJsonObject();
        boolean walkthrough = !showcase && "1".equals(System.getenv("AR1012_WALKTHROUGH"));
        Map<String,String> names = showcase ? showcasePaths(doc,sources) : Map.of();
        if (!showcase) historicalPaths(doc,walkthrough);
        UUID receipt;
        try (var service = RegistrationService.open(dir)) {
            var provider = service.authenticate(RegistrationCheck.token(key,"maintenance-management-api-client",
                    "maintenance-management-api","registration:submit registration:read integration:write integration:read",issuer,"karabakom"),
                    UUID.randomUUID());
            receipt = service.submitTechnical(provider,source("openapi"),UUID.randomUUID(),"2.2.0","studio-mixed",
                    doc.toString().getBytes(StandardCharsets.UTF_8),UUID.randomUUID()).receipt().registrationId();
            var registry = (SemanticRegistry)service.attach(SemanticRegistry::new);
            registry.qualifyTechnical(provider,receipt,UUID.randomUUID());
        }
        try (var store = Tdb2KnowledgeStore.openOwned(new Installation(dir))) {
            var journal = (RegistryJournal)store;
            var page = journal.offeringPage(receipt,null,0);
            var generation = page.generation();
            int pending = 0, triage = 0;
            var ids = new TreeSet<String>();
            var results = new java.util.HashMap<String,String>();
            var reviews = new TreeSet<UUID>();
            do {
                for (var item : page.items()) {
                    if (!ids.add(item.offeringId())) throw new AssertionError("Repeated offering");
                    String result;
                    if ("TRIAGE".equals(item.outcome()) && item.reviewId()==null
                            && ("UNRESOLVED_SEMANTIC_TARGET".equals(item.reason())
                            || showcase && "INCOMPLETE_TECHNICAL_CONTRACT".equals(item.reason()))) {
                        triage++;
                        result = item.reason();
                    } else if ("ACCEPTANCE".equals(item.outcome()) && item.reviewId()!=null
                            && "PENDING_CONFIRMATION".equals(journal.qualification(item.reviewId()).orElseThrow().state())
                            && journal.confirmation(item.reviewId()).isEmpty() && journal.latest(item.reviewId()).isEmpty()) {
                        pending++;
                        reviews.add(item.reviewId());
                        result = "PENDING_CONFIRMATION";
                    } else throw new AssertionError("Unexpected offering state "+item.reason());
                    if (showcase && results.put(names.get(item.selector()),result)!=null)
                        throw new AssertionError("Repeated showcase operation");
                }
                page = page.nextOffset()==null ? null : journal.offeringPage(receipt,generation,page.nextOffset());
            } while (page!=null);
            if (journal.approvalPolicy().automaticApprovals())
                throw new AssertionError("Expected manual confirmation");
            if (showcase) verifyShowcase(journal,receipt,results,reviews);
            else if (pending!=(walkthrough ? 97 : 1) || triage!=(walkthrough ? 3 : 1))
                throw new AssertionError("Unexpected queues pending="+pending+" triage="+triage);
            System.out.println("STUDIO_QUEUES pending="+pending+" triage="+triage+" receipt="+receipt);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("showcase-queues")) { studioQueues(Path.of(args[1]),Path.of(args[2]),true); return; }
        if (args[0].equals("studio-queues")) { studioQueues(Path.of(args[1]),Path.of(args[2]),false); return; }
        var dir = Path.of(args[1]);
        var sources = args.length > 2 ? Path.of(args[2]) : null;
        if (args[0].equals("prepare")) prepare(dir,sources,false);
        else if (args[0].equals("prepare-showcase")) prepare(dir,sources,true);
        else if (args[0].equals("publish-imported")) publishImported(dir,sources);
        else if (args[0].equals("verify-evidence")) verifyEvidence(dir);
        else if (args[0].equals("publish-successor")) publishOpenApiSuccessor(dir,sources);
        else if (args[0].equals("verify-approvals")) verifyRestoredApprovals(dir);
        else if (args[0].equals("approvals-demo")) approvalsDemo(dir,sources);
        else if (args[0].equals("verify-discovery-before")) verifyDiscovery(dir,false);
        else if (args[0].equals("verify-discovery-after")) verifyDiscovery(dir,true);
        else if (args[0].equals("verify-field-owner-denial")) verifyFieldOwnerDenial(dir);
        else if (args[0].equals("write-runtime-pins")) writeRuntimePins(dir);
        else if (args[0].equals("prepare-runtime-demo")) prepareRuntimeDemo(dir);
        else if (args[0].equals("measure-collection")) measureCollection(dir,false);
        else if (args[0].equals("measure-detail")) measureCollection(dir,true);
        else if (args[0].equals("measure-history")) measureHistory(dir);
        else if (args[0].equals("measure-mapping")) measureMapping(dir);
        else if (args[0].equals("verify-section-mapping")) verifySectionMappings(dir);
        else if (args[0].equals("measure-section-mapping-pages")) measureSectionMappingPages(dir);
        else if (args[0].equals("measure-core-section")) measureCoreSection(dir,args[2]);
        else if (args[0].equals("backfill-effects")) {
            var installation = new Installation(dir);
            long openedAt = System.nanoTime();
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                long verifiedAt = System.nanoTime();
                int batches = 0;
                while (!store.backfillJournalEffects(256)) {
                    if (++batches > 1_000) throw new AssertionError("Effect backfill did not complete");
                }
                System.out.println("D46_EFFECT_SUBJECT_BACKFILL batches="+(batches+1)
                        +" openMillis="+(verifiedAt-openedAt)/1_000_000
                        +" verifyMillis="+(System.nanoTime()-verifiedAt)/1_000_000);
            }
        }
        else if (args[0].equals("measure-witness-input")) {
            try (var store = Tdb2KnowledgeStore.openOwned(new Installation(dir))) {
                while (!store.backfillJournalEffects(256)) { /* bounded startup verification */ }
                var journal = (RegistryJournal)store;
                long evidenceBytes = 0;
                int registrations = 0;
                int publicationSubjects = 0;
                int scopeSubjects = 0;
                int commonSubjects = 0;
                java.util.Optional<UUID> cursor = java.util.Optional.empty();
                while (true) {
                    var page = journal.list(cursor,ignored -> true);
                    for (var id : page) {
                        var qualification = journal.qualification(id);
                        if (qualification.isEmpty()) continue;
                        registrations++;
                        String evidence = qualification.get().evidence();
                        evidenceBytes += evidence.getBytes(StandardCharsets.UTF_8).length;
                        var source = com.google.gson.JsonParser.parseString(evidence).getAsJsonObject();
                        if (!source.has("publication") || source.get("publication").isJsonNull()) continue;
                        String triples = source.getAsJsonObject("publication").get("triples").getAsString();
                        var subjects = new java.util.HashSet<String>();
                        org.apache.jena.riot.RDFParser.fromString(triples,org.apache.jena.riot.Lang.NTRIPLES)
                                .parse(new org.apache.jena.riot.system.StreamRDFBase() {
                                    @Override public void triple(org.apache.jena.graph.Triple triple) {
                                        if (triple.getSubject().isURI()) subjects.add(triple.getSubject().getURI());
                                    }
                                });
                        publicationSubjects += subjects.size();
                        int registrationScope = 0;
                        int registrationCommon = 0;
                        for (var event : store.providerPublicationEvents(id,new org.karabakom.persistence.ProviderReadBudget())) {
                            var scope = store.journalEffectSubjects(event.id(),
                                    new org.karabakom.persistence.ProviderReadBudget());
                            scopeSubjects += scope.size();
                            registrationScope += scope.size();
                            for (String subject : subjects) if (scope.contains(subject)) {
                                commonSubjects++;
                                registrationCommon++;
                            }
                        }
                        System.out.println("D46_WITNESS_INPUT_REG origin="+store.envelope(id).orElseThrow().origin()
                                +" compiled="+subjects.size()+" effectScope="+registrationScope
                                +" common="+registrationCommon);
                    }
                    if (page.size() < 16) break;
                    cursor = java.util.Optional.of(page.getLast());
                }
                System.out.println("D46_WITNESS_INPUT registrations="+registrations
                        +" evidenceBytes="+evidenceBytes+" publicationSubjects="+publicationSubjects
                        +" effectScopeSubjects="+scopeSubjects+" commonSubjects="+commonSubjects);
            }
        }
        else if (args[0].equals("verify-successor-text")) verifySuccessorText(dir);
        else if (args[0].equals("inspect-mapping")) inspectMappings(dir);
        else if (args[0].equals("inspect-matcher")) inspectMatcher(dir,sources);
        else throw new IllegalArgumentException(args[0]);
    }
}
