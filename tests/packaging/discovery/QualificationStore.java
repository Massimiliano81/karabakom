// SPDX-License-Identifier: Apache-2.0
import java.nio.file.*;
import java.util.*;
import org.karabakom.setup.Installation;
import org.karabakom.registry.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.engine.query.*;
import org.karabakom.persistence.Tdb2KnowledgeStore;

/** Offline installation bootstrap and read-only historical membership verification.
 * Provider descriptions enter through the secured APIs while this process is closed. */
class QualificationStore {
    public static void main(String[] args) throws Exception {
        var installation=new Installation(Path.of(args[0]));
        if (args.length==1) {
            installation.apply();
            try (var store=Tdb2KnowledgeStore.create(installation)) {
                System.out.println(store.current().metadata().composition());
            }
        } else if (args.length==2 && (args[1].equals("work-catalog") || args[1].equals("banking-catalog")
                || args[1].startsWith("authority-catalog:") || args[1].startsWith("duration-catalog:")
                || args[1].startsWith("review-catalog:") || args[1].startsWith("sector-catalog:"))) {
            var security=ResourceServer.open(Path.of(args[0],"karabakom.yaml"));
            var credential=new java.io.BufferedReader(new java.io.InputStreamReader(System.in)).readLine();
            var steward=security.authenticate(credential,UUID.randomUUID());
            try (var store=Tdb2KnowledgeStore.open(installation)) {
                var catalog=new EnterpriseSemanticCatalog(store,security);
                String sector=args[1].startsWith("authority-catalog:") ? args[1].substring("authority-catalog:".length()) : null;
                String durationSector=args[1].startsWith("duration-catalog:") ? args[1].substring("duration-catalog:".length()) : null;
                String reviewSector=args[1].startsWith("review-catalog:") ? args[1].substring("review-catalog:".length()) : null;
                String contractSector=args[1].startsWith("sector-catalog:") ? args[1].substring("sector-catalog:".length()) : null;
                String namespace="urn:fixture:"+contractSector+":qualification:";
                var definitions = contractSector!=null ? switch (contractSector) {
                    case "banking" -> List.of(new EnterpriseSemanticCatalog.Definition(namespace,"read-principal",
                            EnterpriseSemanticCatalog.Kind.CAPABILITY,"read principal",
                            "Retrieve a business scenario for a selected loan.",null,null));
                    case "manufacturing" -> List.of(
                        new EnterpriseSemanticCatalog.Definition(namespace,"read-machine",
                                EnterpriseSemanticCatalog.Kind.CAPABILITY,"read machine",
                                "Retrieve production equipment by its plant identifier.",null,null),
                        new EnterpriseSemanticCatalog.Definition(namespace,"read-batch",
                                EnterpriseSemanticCatalog.Kind.CAPABILITY,"read batch",
                                "Retrieve an item batch by its lot number.",null,null));
                    case "insurance" -> List.of(
                        new EnterpriseSemanticCatalog.Definition(namespace,"read-policy",
                                EnterpriseSemanticCatalog.Kind.CAPABILITY,"read policy",
                                "Retrieve an insurance policy by policy number.",null,null),
                        new EnterpriseSemanticCatalog.Definition(namespace,"read-coverage",
                                EnterpriseSemanticCatalog.Kind.CAPABILITY,"read coverage",
                                "Retrieve insurance coverage by coverage code.",null,null),
                        new EnterpriseSemanticCatalog.Definition(namespace,"read-claimStatus",
                                EnterpriseSemanticCatalog.Kind.CAPABILITY,"read claim status",
                                "Retrieve a claim status by claim number.",null,null),
                        new EnterpriseSemanticCatalog.Definition(namespace,"read-undertaking",
                                EnterpriseSemanticCatalog.Kind.CAPABILITY,"read undertaking",
                                "Retrieve an insurance undertaking by register identifier.",null,null));
                    default -> throw new IllegalArgumentException("Unknown sector catalog");
                } : reviewSector!=null ? List.of(switch (reviewSector) {
                    case "inventory" -> new EnterpriseSemanticCatalog.Definition("urn:fixture:review-inventory:qualification:",
                            "ReadItemMeasure",EnterpriseSemanticCatalog.Kind.CAPABILITY,"read item measure",
                            "Retrieve the measure for a selected inventory item.",null,null);
                    case "banking" -> new EnterpriseSemanticCatalog.Definition("urn:fixture:review-banking:qualification:",
                            "ReadNominalPrincipal",EnterpriseSemanticCatalog.Kind.CAPABILITY,"read nominal principal",
                            "Retrieve the nominal principal for a selected loan.",null,null);
                    case "insurance" -> new EnterpriseSemanticCatalog.Definition("urn:fixture:review-insurance:qualification:",
                            "ReadClaimSettlement",EnterpriseSemanticCatalog.Kind.CAPABILITY,"read claim settlement",
                            "Retrieve the settlement amount for a selected claim.",null,null);
                    case "manufacturing" -> new EnterpriseSemanticCatalog.Definition("urn:fixture:review-manufacturing:qualification:",
                            "ReadMachineTemperature",EnterpriseSemanticCatalog.Kind.CAPABILITY,"read machine temperature",
                            "Retrieve the temperature for a selected machine.",null,null);
                    default -> throw new IllegalArgumentException("Unknown review catalog sector");
                }) : durationSector!=null ? List.of(switch (durationSector) {
                    case "native", "banking" -> new EnterpriseSemanticCatalog.Definition(
                            "urn:fixture:duration-"+durationSector+":qualification:","ReadTotalPaymentVolume",
                            EnterpriseSemanticCatalog.Kind.CAPABILITY,"read total payment volume",
                            "Retrieve the total volume of payments in a settlement window.",null,null);
                    case "insurance" -> new EnterpriseSemanticCatalog.Definition(
                            "urn:fixture:duration-insurance:qualification:","ReadTotalSettledClaims",
                            EnterpriseSemanticCatalog.Kind.CAPABILITY,"read total settled claims",
                            "Retrieve the total settled claims in a portfolio window.",null,null);
                    case "manufacturing", "cross-domain" -> new EnterpriseSemanticCatalog.Definition(
                            "urn:fixture:duration-"+durationSector+":qualification:","ReadMeanTemperature",
                            EnterpriseSemanticCatalog.Kind.CAPABILITY,"read mean temperature",
                            "Retrieve the mean machine temperature in a measurement window.",null,null);
                    default -> throw new IllegalArgumentException("Unknown duration catalog sector");
                }) : sector!=null ? List.of(switch (sector) {
                    case "inventory" -> new EnterpriseSemanticCatalog.Definition("urn:fixture:inventory:qualification:",
                            "ReadItemCount",EnterpriseSemanticCatalog.Kind.CAPABILITY,"read item count",
                            "Retrieve the current count for an inventory item.",null,null);
                    case "insurance" -> new EnterpriseSemanticCatalog.Definition("urn:fixture:insurance:qualification:",
                            "ReadClaimStatus",EnterpriseSemanticCatalog.Kind.CAPABILITY,"read claim status",
                            "Retrieve the current status code for a claim.",null,null);
                    case "manufacturing", "cross-domain" -> new EnterpriseSemanticCatalog.Definition(
                            "urn:fixture:"+sector+":qualification:","ReadEquipmentTemperature",
                            EnterpriseSemanticCatalog.Kind.CAPABILITY,"read equipment temperature",
                            "Retrieve the current equipment temperature.",null,null);
                    default -> throw new IllegalArgumentException("Unknown authority catalog sector");
                }) : args[1].equals("banking-catalog") ? List.of(
                        new EnterpriseSemanticCatalog.Definition("urn:fixture:banking:qualification:","ReadOutstandingPrincipal",
                                EnterpriseSemanticCatalog.Kind.CAPABILITY,"read outstanding loan principal",
                                "Retrieve the current outstanding principal amount for a specified loan.",null,null),
                        new EnterpriseSemanticCatalog.Definition("urn:fixture:banking:qualification:","ReadOriginalPrincipal",
                                EnterpriseSemanticCatalog.Kind.CAPABILITY,"read original loan principal",
                                "Retrieve the original principal amount recorded for a specified loan.",null,null),
                        new EnterpriseSemanticCatalog.Definition("urn:fixture:banking:qualification:","ReadClosingPrincipal",
                                EnterpriseSemanticCatalog.Kind.CAPABILITY,"read closing loan principal",
                                "Retrieve the outstanding principal amount at historical closing for a specified loan.",null,null),
                        new EnterpriseSemanticCatalog.Definition("urn:fixture:banking:qualification:","ReadAccountBalance",
                                EnterpriseSemanticCatalog.Kind.CAPABILITY,"read account balance",
                                "Retrieve the monetary balance of a specified account.",null,null),
                        new EnterpriseSemanticCatalog.Definition("urn:fixture:banking:qualification:","ReadPrincipalByCustomerKey",
                                EnterpriseSemanticCatalog.Kind.CAPABILITY,"read loan principal by customer key",
                                "Retrieve outstanding loan principal using a customer identifier as the input key.",null,null)) : List.of(
                        new EnterpriseSemanticCatalog.Definition("urn:fixture:work:","OrchestrateInternalWork",
                                EnterpriseSemanticCatalog.Kind.CAPABILITY,"Orchestrate internal work",
                                "Coordinate a governed internal work sequence.",null,null),
                        new EnterpriseSemanticCatalog.Definition("urn:fixture:work:","WorkReceipt",
                                EnterpriseSemanticCatalog.Kind.OWL_CLASS,"work receipt",
                                "Recorded completion of governed internal work.",null,null));
                for (var definition : definitions) {
                    var base=store.current().id();
                    boolean banking=args[1].equals("banking-catalog");
                    String subject=durationSector!=null ? switch (durationSector) {
                        case "native", "banking" -> "payment stream";
                        case "insurance" -> "claims portfolio";
                        case "manufacturing", "cross-domain" -> "machine";
                        default -> throw new IllegalArgumentException("Unknown duration catalog sector");
                    } : reviewSector!=null ? switch (reviewSector) {
                        case "inventory" -> "inventory item";
                        case "banking" -> "loan";
                        case "insurance" -> "insurance claim";
                        case "manufacturing" -> "machine";
                        default -> throw new IllegalArgumentException("Unknown review catalog sector");
                    } : contractSector!=null ? contractSector : sector==null ? "" : switch (sector) {
                        case "inventory" -> "inventory item";
                        case "insurance" -> "insurance claim";
                        case "manufacturing", "cross-domain" -> "equipment";
                        default -> throw new IllegalArgumentException("Unknown authority catalog sector");
                    };
                    catalog.resolve(steward,base,definition,new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,null,null,Set.of(),
                            banking ? "Steward confirms a provider operation, distinct from a loan or requester."
                                    : sector!=null || durationSector!=null || reviewSector!=null || contractSector!=null ? "Steward confirms a provider operation concerning a "+subject+"."
                                    : "Steward confirms the distinct work fixture meaning.",
                            new EnterpriseSemanticCatalog.NoveltyEvidence(base,definition,
                                    banking ? "Represent the provider operation: "+definition.label()+"."
                                            : sector!=null || durationSector!=null || reviewSector!=null || contractSector!=null ? "Represent the "+subject+" provider operation: "+definition.label()+"."
                                            : "Represent governed internal work.",
                                    banking || sector!=null || durationSector!=null || reviewSector!=null || contractSector!=null ? definition.description() : "Record the requested outcome.",
                                    banking ? "Banking Gold Set provider capability."
                                            : sector!=null || durationSector!=null || reviewSector!=null || contractSector!=null ? "Governed fixture capability for "+subject+"."
                                            : "Internal work fixture.",
                                    banking ? "An operation, distinct from Loan and Requester classes."
                                            : sector!=null || durationSector!=null || reviewSector!=null || contractSector!=null ? "An operation, distinct from its "+subject+" subject."
                                            : "Distinct work result meaning.",
                                    Set.of(),Set.of(),Set.of())),null,UUID.randomUUID());
                }
            }
        } else if (args.length==4 && args[1].equals("archive-schema") || args.length==2 && args[1].equals("archive-duration-schema")) {
            // Move already published, immutable schema definitions into reference membership.
            // Registry publication is additive. This administrative membership transition
            // changes neither a provider statement nor an authenticated review.
            try (var store=Tdb2KnowledgeStore.open(installation)) {
                var snapshot=store.current();
                var active=new HashSet<>(snapshot.active());
                var pins=new HashSet<>(snapshot.references());
                boolean duration=args[1].equals("archive-duration-schema");
                for (String id : duration ? List.of("schema1","volume") : List.of("schema1","nominalAmount",args[2],args[3],"observationDate","outstandingAmount")) {
                    var bytes=((duration ? "urn:demo:B:" : "urn:demo:first:")+id).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    String graph="urn:karabakom:enterprise:assertions:r-"+HexFormat.of().formatHex(
                            java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
                    if (active.remove(graph)) pins.add(graph);
                    else if (!Set.of("observationDate","outstandingAmount").contains(id)) throw new AssertionError(id);
                }
                store.commit(snapshot.id(),Map.of(),active,pins);
            }
        } else if (args.length==5) {
            var verifier = ResourceServer.open(Path.of(args[0],"karabakom.yaml"));
            String credential = new java.io.BufferedReader(new java.io.InputStreamReader(System.in)).readLine();
            var principal = verifier.authenticate(credential,UUID.randomUUID());
            try (var store = Tdb2KnowledgeStore.open(installation)) {
                EffectiveMappingReviews lookup = new SemanticRegistry(verifier,store,installation.registrationAssignments());
                var result = lookup.lookup(principal,args[2],args[1]);
                if (!result.snapshot().toString().equals(args[3]) || !result.outcome().equals(args[4]))
                    throw new AssertionError("Trusted restore outcome");
                for (var entry : result.history()) {
                    if (entry.published()==null) continue;
                    var r = entry.review();
                    String graph = "urn:karabakom:enterprise:governance:review-" + r.id();
                    if (store.snapshot(r.base()).active().contains(graph) || !store.snapshot(entry.published()).active().contains(graph))
                        throw new AssertionError("Historical review membership");
                    String target = r.target()==null ? "" : "; m:withdrawsApproval <urn:karabakom:review:"+r.target()+">";
                    String query = "PREFIX m: <https://karabakom.org/karabakom/ontology/mapping/> "
                            +"ASK { <urn:karabakom:review:"+r.id()+"> a m:MappingReview ; m:reviewedRevision <"+r.revision()
                            +"> ; m:policy <"+r.scope().policy()+"> ; m:evidence <"+r.evidence().getFirst()+"> ; m:outcome m:"
                            +r.decision()+target+" }";
                    try (var engine = store.view(entry.published(),false);
                         var answer = engine.sparql().execute(query,QueryScope.semanticUnion(),QueryOptions.defaults())) {
                        if (!((AskQueryResult)answer).answer()) throw new AssertionError("Published review assertions");
                    }
                }
            }
        } else try (var store=Tdb2KnowledgeStore.open(installation)) {
            var first=store.snapshot(UUID.fromString(args[1]));
            var last=store.current();
            if (!last.id().equals(UUID.fromString(args[2])) || first.active().isEmpty() || first.id().equals(last.id()) || !last.active().containsAll(first.active())
                    || first.active().size()>=last.active().size()) throw new AssertionError("Publication history");
        }
    }
}
