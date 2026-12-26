// SPDX-License-Identifier: Apache-2.0
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.util.Date;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registry.EnterpriseSemanticCatalog;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** Governed, disposable enterprise vocabulary for the fictional D40 scenario. */
public final class D40IndustrialCatalog {
    public static final String NAMESPACE = "urn:fixture:work:";
    private record Concept(String local,String label,String definition,EnterpriseSemanticCatalog.Kind kind) {}
    private static final java.util.Map<String,Set<String>> FIELD_LABELS = java.util.Map.of(
            "EquipmentIdentifier",Set.of("Equipment ID"),
            "EstimatedMaintenanceDuration",Set.of("Estimated duration minutes"),
            "MaintenancePriority",Set.of("Priority"),
            "MaintenanceRecommendation",Set.of("Recommended action"),
            "VibrationMeasurement",Set.of("Vibration"),
            "DiagnosticSeverity",Set.of("Severity"),
            "DiagnosticAssessmentText",Set.of("Diagnostic assessment"),
            "AllocatedMaintenanceWindow",Set.of("Maintenance window"));
    private record Related(String candidate,String difference) {}
    private record Vocabulary(List<Concept> concepts,java.util.Map<String,Set<String>> labels,
                              java.util.Map<String,Related> related) {}

    private static String humanToken(com.nimbusds.jose.jwk.RSAKey key, String subject) throws Exception {
        var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer("https://identity.example.org/machines").audience("karabakom")
                        .subject(subject).claim("client_id", "studio-review").claim("azp", "studio-review")
                        .claim("gty", "authorization_code")
                        .claim("scope", "openid registry:read registry:declaration registry:approve")
                        .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }
    private static final java.util.Map<String,Related> RELATED = java.util.Map.ofEntries(
            java.util.Map.entry("EquipmentRecords",new Related("IndustrialEquipment",
                    "Equipment records are a collection of master data entries, whereas industrial equipment is a physical asset.")),
            java.util.Map.entry("DiagnosticAssessment",new Related("IndustrialEquipment",
                    "A diagnostic assessment is an evidence-based evaluation, whereas industrial equipment is the physical asset being evaluated.")),
            java.util.Map.entry("DiagnosticSeverity",new Related("EquipmentCondition",
                    "Diagnostic severity rates seriousness, whereas equipment condition identifies the assessed operational state.")),
            java.util.Map.entry("ListProductionLineEquipment",new Related("ProductionLine",
                    "This capability lists assets associated with a line, whereas a production line is the manufacturing arrangement.")),
            java.util.Map.entry("GetMaintenanceWorkOrder",new Related("MaintenanceWorkOrder",
                    "This capability retrieves an authorized record, whereas a maintenance work order is the record itself.")),
            java.util.Map.entry("RecommendMaintenanceAction",new Related("DiagnosticAssessment",
                    "This capability determines a recommended action, whereas a diagnostic assessment is the evaluation considered by that decision.")),
            java.util.Map.entry("CoordinateCorrectiveMaintenance",new Related("IndustrialEquipment",
                    "This capability coordinates corrective work, whereas industrial equipment is the physical asset receiving work.")));
    private static final List<Concept> CONCEPTS = List.of(
            new Concept("IndustrialEquipment","Industrial equipment",
                    "A physical asset used to perform an industrial production or support function.",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS),
            new Concept("EquipmentIdentifier","Equipment identifier",
                    "A unique identifier assigned to an industrial equipment asset.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("EquipmentName","Equipment name",
                    "The human-readable name assigned to industrial equipment.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("EquipmentType","Equipment type",
                    "The designated kind of industrial equipment asset.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("PlantIdentifier","Plant identifier",
                    "The unique identifier assigned to a manufacturing plant.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("ManufacturerName","Manufacturer name",
                    "The recorded name of the company that built the asset.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("EquipmentRecords","Equipment records",
                    "A collection of industrial equipment master data records.",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS),
            new Concept("ProductionLine","Production line",
                    "A coordinated arrangement of equipment used to perform a manufacturing process.",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS),
            new Concept("ProductionLineIdentifier","Production line identifier",
                    "The unique identifier assigned to a manufacturing production line.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("ProductionLineName","Production line name",
                    "The human-readable name assigned to a manufacturing production line.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("EquipmentCondition","Equipment condition",
                    "The assessed physical or operational condition of industrial equipment.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("VibrationMeasurement","Vibration measurement",
                    "A measured vibration value associated with industrial equipment.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("BearingTemperature","Bearing temperature",
                    "The measured temperature of an equipment bearing.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("DiagnosticAssessment","Diagnostic assessment",
                    "An evaluation of industrial equipment condition based on diagnostic measurements.",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS),
            new Concept("DiagnosticAssessmentText","Diagnostic assessment text",
                    "A written description of a diagnostic assessment for industrial equipment.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("DiagnosticSeverity","Diagnostic severity",
                    "The assessed seriousness of an identified equipment condition.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("MaintenanceRecommendation","Maintenance recommendation",
                    "A proposed maintenance action intended to preserve or restore equipment functionality.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("MaintenanceWorkOrder","Maintenance work order",
                    "An authorized record describing maintenance work to be performed.",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS),
            new Concept("MaintenancePriority","Maintenance priority",
                    "The relative urgency assigned to a maintenance activity.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("MaintenanceWindow","Maintenance window",
                    "A time interval allocated for maintenance activities.",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS),
            new Concept("AllocatedMaintenanceWindow","Allocated maintenance window",
                    "The allocated time interval associated with a maintenance plan.",
                    EnterpriseSemanticCatalog.Kind.OBJECT_PROPERTY),
            new Concept("MaintenancePlan","Maintenance plan",
                    "A coordinated set of proposed maintenance activities and their scheduling information.",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS),
            new Concept("MaintenancePlanDescription","Maintenance plan description",
                    "A written description of a proposed maintenance plan.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("EstimatedMaintenanceDuration","Estimated maintenance duration",
                    "The expected time required to complete a maintenance activity.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("MaintenanceDescription","Maintenance description",
                    "A description of the maintenance work requested or authorized for an asset.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("PlannedMaintenanceStart","Planned start",
                    "The proposed start time for a maintenance activity.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("MaintenanceWorkOrderIdentifier","Work order ID",
                    "The unique identifier of an authorized maintenance work order.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("MaintenanceWorkOrderStatus","Work order status",
                    "The current lifecycle state of an authorized maintenance work order.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("MaintenanceWorkOrderCreatedAt","Created at",
                    "The time at which a maintenance work order was created.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("MaintenanceValidationError","Validation error",
                    "A description of a rejected maintenance request validation condition.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("DiagnosticDescription","Diagnostic description",
                    "A written explanation of the industrial equipment diagnosis.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("AvailableFrom","Available from",
                    "The UTC start timestamp of an allocated interval.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("AvailableUntil","Available until",
                    "The UTC end timestamp of an allocated interval.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("RecommendedStartAt","Recommended start at",
                    "The UTC start timestamp recommended for planned maintenance.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("MaintenanceWorkOrderReference","Maintenance work order reference",
                    "A reference to an applicable authorized maintenance work order.",
                    EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY),
            new Concept("GetEquipmentDetails","Get equipment details",
                    "Retrieves equipment master data using its unique identifier.",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY),
            new Concept("ListProductionLineEquipment","List production line equipment",
                    "Identifies equipment associated with a production line.",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY),
            new Concept("CreateMaintenanceWorkOrder","Create maintenance work order",
                    "Creates an authorized maintenance work order for industrial equipment.",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY),
            new Concept("GetMaintenanceWorkOrder","Get maintenance work order",
                    "Retrieves a maintenance work order by its identifier.",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY),
            new Concept("AnalyzeEquipmentCondition","Analyze equipment condition",
                    "Evaluates equipment condition using available diagnostic measurements.",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY),
            new Concept("RecommendMaintenanceAction","Recommend maintenance action",
                    "Determines an appropriate maintenance recommendation from a diagnostic assessment.",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY),
            new Concept("PlanPreventiveMaintenance","Plan preventive maintenance",
                    "Produces a proposed maintenance plan based on equipment condition, diagnostic severity and available maintenance windows.",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY),
            new Concept("CoordinateCorrectiveMaintenance","Coordinate corrective maintenance",
                    "Coordinates the information required to organize corrective maintenance activities for degraded industrial equipment.",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY));

    public static void main(String[] args) throws Exception {
        var installation = new Installation(Path.of(args[0]));
        var keyFile = Path.of(args[0],"reviewer-key.json");
        if (!java.nio.file.Files.exists(keyFile)) {
            var generated = new RSAKeyGenerator(2048).keyID("d40-disposable")
                    .algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
            java.nio.file.Files.writeString(keyFile,new JWKSet(generated).toString(false));
            java.nio.file.Files.writeString(Path.of(args[0],"public-keys.json"),
                    new JWKSet(generated.toPublicJWK()).toString());
        }
        var configuration = Path.of(args[0],"karabakom.yaml");
        var yaml = java.nio.file.Files.readString(configuration);
        yaml = yaml.replace("jwks-file: public-keys.json}",
                "jwks-file: public-keys.json, desktop-public-client-id: studio-review, required-scopes: [openid]}");
        java.nio.file.Files.writeString(configuration,yaml);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var security = ResourceServer.open(Path.of(args[0],"karabakom.yaml"));
            var key = JWKSet.parse(java.nio.file.Files.readString(keyFile))
                    .getKeys().getFirst().toRSAKey();
            var steward = security.authenticate(RegistrationCheck.token(key,"steward","steward",
                    "registry:read registry:declaration"),UUID.randomUUID());
            var namespaceGrant = EnterpriseSemanticCatalog.namespaceGrant(NAMESPACE);
            security.installHumanLookup(subject -> java.util.Optional.of(new ResourceServer.HumanGrant(
                    false, Set.of(), Set.of("registry:read","registry:declaration","registry:approve"),
                    Set.of(namespaceGrant,"urn:karabakom:catalog:standard-read"), Set.of(),
                    java.util.Map.of(), false, null, null, Set.of())));
            var humanSteward = security.authenticate(humanToken(key,"catalog-steward"),UUID.randomUUID());
            var humanApprover = security.authenticate(humanToken(key,"catalog-approver"),UUID.randomUUID());
            var catalog = new EnterpriseSemanticCatalog(store,security);
            var vocabulary = args.length == 1 ? new Vocabulary(CONCEPTS,FIELD_LABELS,RELATED)
                    : new com.google.gson.Gson().fromJson(
                            java.nio.file.Files.readString(Path.of(args[1],"catalog.json")),Vocabulary.class);
            for (var concept : vocabulary.concepts()) {
                System.out.println("D40_ENTERPRISE_CATALOG assessing="+concept.local());
                var definition = new EnterpriseSemanticCatalog.Definition(NAMESPACE,concept.local(),concept.kind(),
                        concept.label(),concept.definition(),null,null,
                        vocabulary.labels().getOrDefault(concept.local(),Set.of()),
                        Set.of(),Set.of());
                var base = store.current().id();
                var comparison = new org.karabakom.registry.EnglishCatalogAssessment().assess(
                        store,steward,security,base,definition,UUID.randomUUID());
                System.out.println("D40_ENTERPRISE_CATALOG comparison="+comparison.outcome()
                        +" candidates="+comparison.comparisons().stream()
                        .flatMap(result -> result.candidates().stream()).map(candidate -> candidate.iri()).toList());
                var candidates = comparison.comparisons().stream()
                        .flatMap(result -> result.candidates().stream()).distinct().toList();
                var related = comparison.outcome() ==
                        org.karabakom.registry.CatalogSemanticAssessment.Outcome.COMPETING
                        && candidates.size() == 1;
                var candidate = related ? candidates.getFirst() : null;
                var distinction = vocabulary.related().get(concept.local());
                if (!related && distinction != null)
                    throw new AssertionError("Expected exact related comparison changed: "+concept.local());
                if (related && (distinction == null
                        || !candidate.iri().equals(distinction.candidate().startsWith("https://")
                                ? distinction.candidate() : NAMESPACE+distinction.candidate())))
                    throw new AssertionError("Related concept needs exact steward differentiation: "+concept.local());
                String difference = distinction == null
                        ? "The stated business meaning differs from existing reviewed meanings."
                        : distinction.difference();
                var support = candidate == null ? Set.<String>of() : candidate.evidence().stream()
                        .filter(observation -> "POSITIVE_EVIDENCE".equals(observation.status()))
                        .map(org.karabakom.registry.CatalogSemanticAssessment.Evidence::code)
                        .collect(java.util.stream.Collectors.toSet());
                if (related) {
                    try {
                        catalog.resolve(humanSteward,base,definition,new EnterpriseSemanticCatalog.Adjudication(
                                EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_RELATED_DISTINCT,
                                null,null,support,"Unpinned candidate must not authorize activation.",
                                new EnterpriseSemanticCatalog.NoveltyEvidence(base,definition,
                                        concept.definition(),"Use in the fictional industrial maintenance scenario.",
                                        "Manufacturing maintenance business context.",
                                        difference,
                                        Set.of(),Set.of(),Set.of())),null,UUID.randomUUID());
                        throw new AssertionError("Unpinned related meaning was activated");
                    } catch (IllegalStateException expected) {
                        if (!"AFFIRMATIVE_SEMANTIC_EVIDENCE_REQUIRED".equals(expected.getMessage())) throw expected;
                    }
                    if (!base.equals(store.current().id()))
                        throw new AssertionError("Denied related decision changed catalog head");
                }
                var proposalId = UUID.randomUUID();
                var decided = catalog.resolve(related ? humanSteward : steward,base,definition,
                        new EnterpriseSemanticCatalog.Adjudication(
                        related ? EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_RELATED_DISTINCT
                                : EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                        candidate == null ? null : candidate.iri(),
                        candidate == null ? null : candidate.revision(),support,
                        "Enterprise steward confirms the distinct industrial maintenance business meaning.",
                        new EnterpriseSemanticCatalog.NoveltyEvidence(base,definition,
                                concept.definition(),"Use in the fictional industrial maintenance scenario.",
                                "Manufacturing maintenance business context.",
                                        difference,
                                Set.of(),Set.of(),Set.of())),null,proposalId);
                if (related) {
                    if (decided.commit() != null || !base.equals(store.current().id()))
                        throw new AssertionError("Related proposal activated before independent approval");
                    catalog.approveRelatedDistinct(humanApprover,NAMESPACE,base,proposalId,UUID.randomUUID());
                }
            }
            System.out.println("D40_ENTERPRISE_CATALOG activated="+vocabulary.concepts().size());
        }
    }
}
