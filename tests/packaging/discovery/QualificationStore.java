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
        } else if (args.length==2 && (args[1].equals("work-catalog") || args[1].equals("banking-catalog"))) {
            var security=ResourceServer.open(Path.of(args[0],"karabakom.yaml"));
            var credential=new java.io.BufferedReader(new java.io.InputStreamReader(System.in)).readLine();
            var steward=security.authenticate(credential,UUID.randomUUID());
            try (var store=Tdb2KnowledgeStore.open(installation)) {
                var catalog=new EnterpriseSemanticCatalog(store,security);
                var definitions = args[1].equals("banking-catalog") ? List.of(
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
                    catalog.resolve(steward,base,definition,new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,null,null,Set.of(),
                            banking ? "Steward confirms a provider operation, distinct from a loan or requester." : "Steward confirms the distinct work fixture meaning.",
                            new EnterpriseSemanticCatalog.NoveltyEvidence(base,definition,
                                    banking ? "Represent the provider operation: "+definition.label()+"." : "Represent governed internal work.",
                                    banking ? definition.description() : "Record the requested outcome.",
                                    banking ? "Banking Gold Set provider capability." : "Internal work fixture.",
                                    banking ? "An operation, distinct from Loan and Requester classes." : "Distinct work result meaning.",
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
