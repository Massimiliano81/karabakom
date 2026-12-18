// SPDX-License-Identifier: Apache-2.0
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.time.Instant;
import com.google.gson.JsonParser;
import com.nimbusds.jose.jwk.JWKSet;
import org.karabakom.provider.SemanticDescriptionBuilder;
import org.karabakom.registration.RegistrationService;
import org.karabakom.registration.HumanAuthorizationBinding;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.persistence.RegistryJournal;
import org.karabakom.persistence.HumanUser;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** SDK-authored, disposable 17-binding-revision Native offering for D46 sections. */
public final class D46LargeSectionFixture {
    private static final int BINDINGS=17;
    private static final String P = "urn:fixture:large:";
    private static final String ROOT = "https://karabakom.org/karabakom/ontology/";
    private static final SemanticDescriptionBuilder.Graph G = SemanticDescriptionBuilder.Graph.ASSERTIONS;
    private D46LargeSectionFixture() {}

    static List<String> resourceIds() {
        var names = new ArrayList<>(List.of("asset","asset1","role","contract","contract1",
                "iface","iface1","endpoint","spec","spec1"));
        for (int i=1;i<=2;i++) for (String part : List.of("cap","offer","offer1","op",
                "binding","binding1","in","out","inputSelector","outputSelector"))
            names.add(part+i);
        for (String field : List.of("equipmentName","equipmentType","plantId","productionLineName",
                "manufacturerName")) { names.add("slot1"+field); names.add("selector1"+field); }
        names.add("container2");
        for (String field : List.of("productionLineId","equipmentId","equipmentName","equipmentType")) {
            names.add("slot2"+field); names.add("selector2"+field);
        }
        for (int j=2;j<=BINDINGS;j++) {
            names.add("bindingEntity"+j);
            names.add("bindingRevision"+j);
        }
        for (int j=2;j<=33;j++) names.add("extraInputSelector"+j);
        return names.stream().map(name -> P+name).toList();
    }

    private static String detailInput(int first,int last) {
        var fields=new ArrayList<String>();
        if (first==2) fields.add("\"equipmentId\":{\"type\":\"string\",\"title\":\"Equipment ID\","
                +"\"description\":\"A unique identifier assigned to an industrial equipment asset.\"}");
        for (int j=first;j<=last;j++) fields.add("\"field"+j+"\":{\"type\":\"string\","
                +"\"title\":\"Equipment ID\","
                +"\"description\":\"A unique identifier assigned to an industrial equipment asset.\"}");
        return "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{"
                +String.join(",",fields)+"}}";
    }
    private static String detailOutput() { return """
            {"type":"object","additionalProperties":false,"properties":{
              "equipmentId":{"type":"string","title":"Equipment ID","description":"A unique identifier assigned to an industrial equipment asset."}},
              "required":["equipmentId"]}
            """; }
    private static String listInput() { return """
            {"type":"object","additionalProperties":false,"properties":{
              "plantId":{"type":"string","title":"Plant identifier","description":"The unique identifier assigned to a manufacturing plant."},
              "productionLineId":{"type":"string","title":"Production line identifier","description":"The unique identifier assigned to a manufacturing production line."}},
              "required":["plantId","productionLineId"]}
            """; }
    private static String listOutput() { return """
            {"type":"object","additionalProperties":false,"properties":{
              "equipmentRecords":{"type":"array","description":"A collection of industrial equipment master data records.",
                "items":{"type":"object","additionalProperties":false,"properties":{
                  "equipmentId":{"type":"string","title":"Equipment ID","description":"A unique identifier assigned to an industrial equipment asset."},
                  "equipmentName":{"type":"string","description":"The human-readable name assigned to industrial equipment."},
                  "equipmentType":{"type":"string","description":"The designated kind of industrial equipment asset."}},
                  "required":["equipmentId","equipmentName"]}}},
              "required":["equipmentRecords"]}
            """; }

    private static SemanticDescriptionBuilder builder() {
        var b = new SemanticDescriptionBuilder()
                .type(G,P+"asset","asset/Application")
                .label(G,P+"asset","Industrial Asset Service","en")
                .comment(G,P+"asset","Provides equipment master data and technical characteristics for manufacturing assets.")
                .type(G,P+"asset1","core/ResourceVersion")
                .link(G,P+"asset1","core/isVersionOf",P+"asset")
                .literal(G,P+"asset1","core/versionIdentifier","1.4.0","string")
                .type(G,P+"role","asset/ProviderRole")
                .link(G,P+"asset1","asset/hasProviderRole",P+"role")
                .type(G,P+"contract","capability/CapabilityContract")
                .type(G,P+"contract1","core/ResourceVersion")
                .label(G,P+"contract1","Industrial Asset Management","en")
                .comment(G,P+"contract1","Equipment lookup and production line equipment listing.")
                .link(G,P+"contract1","core/isVersionOf",P+"contract")
                .literal(G,P+"contract1","core/versionIdentifier","1.4.0","string")
                .type(G,P+"iface","interface/TechnicalInterface")
                .type(G,P+"iface1","core/ResourceVersion")
                .link(G,P+"iface1","core/isVersionOf",P+"iface")
                .literal(G,P+"iface1","core/versionIdentifier","1.4.0","string")
                .type(G,P+"endpoint","interface/Endpoint")
                .literal(G,P+"endpoint","interface/accessLocation","https://assets.example.invalid","anyURI")
                .literal(G,P+"endpoint","interface/transport","HTTPS","string")
                .type(G,P+"spec","interface/InterfaceSpecification")
                .type(G,P+"spec1","core/ResourceVersion")
                .link(G,P+"spec1","core/isVersionOf",P+"spec")
                .literal(G,P+"spec1","core/versionIdentifier","1.4.0","string")
                .literal(G,P+"spec1","interface/artifactLocation","https://assets.example.invalid/schema","anyURI")
                .literal(G,P+"spec1","interface/artifactKind","Native","string")
                .literal(G,P+"spec1","interface/dialectVersion","json-schema-2020-12","string");
        operation(b,1,"GetEquipmentDetails","Get equipment details",
                "Retrieves equipment master data using its unique identifier.",
                "GET","/equipment/{equipmentId}",detailInput(2,9),detailOutput(),
                "equipmentId","equipmentId");
        for (int j=2;j<=33;j++) {
            String binding=j<=9?P+"binding11":P+"bindingRevision"+(2+(j-10)/8);
            b.technicalCorrespondence(binding,P+"extraInputSelector"+j,P+"in1",
                    "ARGUMENT","/field"+j,"JSON Pointer");
        }
        for (int j=2;j<=BINDINGS;j++) {
            String suffix=Integer.toString(j);
            String binding=P+"bindingRevision"+suffix;
            b.type(G,binding,"core/ResourceVersion")
                    .link(G,binding,"core/isVersionOf",P+"binding1")
                    .literal(G,binding,"core/versionIdentifier","1.4."+suffix,"string")
                    .link(G,binding,"interface/exposesOfferingRevision",P+"offer11")
                    .link(G,binding,"interface/implementsContractRevision",P+"contract1")
                    .link(G,binding,"interface/usesOperation",P+"op1")
                    .link(G,binding,"interface/interactionMode",ROOT+"interface/REQUEST_RESPONSE");
            if (j<=4) b.technicalSchema(binding,true,"json-schema-2020-12",
                    detailInput(10+(j-2)*8,17+(j-2)*8)).emptyTechnicalDirection(binding,false);
            else b.emptyTechnicalDirection(binding,true).emptyTechnicalDirection(binding,false);
        }
        return b;
    }

    private static void additionalField(SemanticDescriptionBuilder b,int n,String field,
            boolean input,boolean withinCollection) {
        String s = Integer.toString(n);
        String slot = P+"slot"+s+field;
        String selector = P+"selector"+s+field;
        b.type(G,slot,"capability/ContractParameter")
                .label(G,slot,field,"")
                .link(G,slot,"capability/direction",ROOT+"capability/"+(input?"INPUT":"OUTPUT"))
                // This revision covers two operations. The shared semantic slot is
                // optional across bindings; operation-specific requiredness lives
                // in each authoritative technical JSON schema above.
                .literal(G,slot,"capability/minimumCardinality","0","integer")
                .literal(G,slot,"capability/valueDatatype","http://www.w3.org/2001/XMLSchema#string","anyURI")
                .link(G,P+"contract1","capability/hasParameter",slot);
        if (withinCollection) b.technicalCorrespondenceWithinContainer(P+"binding1"+s,
                selector,slot,P+"container2","RESULT","/"+field,"JSON Pointer");
        else b.technicalCorrespondence(P+"binding1"+s,selector,slot,
                input?"ARGUMENT":"RESULT","/"+field,"JSON Pointer");
    }

    private static void operation(SemanticDescriptionBuilder b,int n,String id,String name,String description,
            String method,String path,String input,String output,String firstInput,String firstOutput) {
        String s = Integer.toString(n);
        b.type(G,P+"cap"+s,"capability/Capability")
                .label(G,P+"cap"+s,name,"en")
                .comment(G,P+"cap"+s,description)
                .type(G,P+"offer"+s,"capability/CapabilityOffering")
                .type(G,P+"offer1"+s,"core/ResourceVersion")
                .label(G,P+"offer1"+s,name,"en")
                .link(G,P+"offer1"+s,"core/isVersionOf",P+"offer"+s)
                .literal(G,P+"offer1"+s,"core/versionIdentifier","1.4.0","string")
                .link(G,P+"offer1"+s,"capability/providerDeclaration",P+"role")
                .link(G,P+"offer1"+s,"capability/realizesCapability",P+"cap"+s)
                .link(G,P+"offer1"+s,"capability/commitsToContractRevision",P+"contract1")
                .type(G,P+"in"+s,"capability/ContractParameter")
                .label(G,P+"in"+s,firstInput,"")
                .link(G,P+"in"+s,"capability/direction",ROOT+"capability/INPUT")
                .literal(G,P+"in"+s,"capability/minimumCardinality","0","integer")
                .literal(G,P+"in"+s,"capability/valueDatatype","http://www.w3.org/2001/XMLSchema#string","anyURI")
                .link(G,P+"contract1","capability/hasParameter",P+"in"+s)
                .type(G,P+"out"+s,"capability/ContractParameter")
                .label(G,P+"out"+s,firstOutput,"")
                .link(G,P+"out"+s,"capability/direction",ROOT+"capability/OUTPUT")
                .literal(G,P+"out"+s,"capability/minimumCardinality","0","integer")
                .link(G,P+"contract1","capability/hasParameter",P+"out"+s)
                .type(G,P+"op"+s,"interface/InterfaceOperation")
                .label(G,P+"op"+s,name,"en")
                .link(G,P+"iface1","interface/hasOperation",P+"op"+s)
                .literal(G,P+"op"+s,"interface/operationIdentifier",id,"string")
                .comment(G,P+"op"+s,description)
                .link(G,P+"op"+s,"interface/protocol",ROOT+"interface/REST")
                .literal(G,P+"op"+s,"interface/protocolVersion","1.4.0","string")
                .link(G,P+"op"+s,"interface/usesEndpoint",P+"endpoint")
                .link(G,P+"op"+s,"interface/specifiedBy",P+"spec1")
                .literal(G,P+"op"+s,"interface/httpMethod",method,"string")
                .literal(G,P+"op"+s,"interface/routeTemplate",path,"string")
                .literal(G,P+"op"+s,"interface/outputMediaType","application/json","string")
                .type(G,P+"binding"+s,"interface/ProtocolBinding")
                .type(G,P+"binding1"+s,"core/ResourceVersion")
                .link(G,P+"binding1"+s,"core/isVersionOf",P+"binding"+s)
                .literal(G,P+"binding1"+s,"core/versionIdentifier","1.4.0","string")
                .link(G,P+"binding1"+s,"interface/exposesOfferingRevision",P+"offer1"+s)
                .link(G,P+"binding1"+s,"interface/implementsContractRevision",P+"contract1")
                .link(G,P+"binding1"+s,"interface/usesOperation",P+"op"+s)
                .link(G,P+"binding1"+s,"interface/interactionMode",ROOT+"interface/REQUEST_RESPONSE")
                .technicalSchema(P+"binding1"+s,true,"json-schema-2020-12",input)
                .technicalSchema(P+"binding1"+s,false,"json-schema-2020-12",output)
                .technicalCorrespondence(P+"binding1"+s,P+"inputSelector"+s,P+"in"+s,
                        "ARGUMENT","/"+firstInput,"JSON Pointer")
                .technicalCorrespondence(P+"binding1"+s,P+"outputSelector"+s,P+"out"+s,
                        "RESULT","/"+firstOutput,"JSON Pointer");
    }

    static void publish(Path dir) throws Exception {
        var installation = new Installation(dir);
        installation.apply();
        try (var seed = Tdb2KnowledgeStore.openOwned(installation)) { /* fresh governed fixture */ }
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        UUID registration;
        String state;
        try (var service = RegistrationService.open(dir)) {
            var principal = service.authenticate(RegistrationCheck.token(key,
                    "large-section-service-client","large-section-service",
                    "registration:submit registration:read registration:context:read"),UUID.randomUUID());
            String composition = service.context(principal,UUID.randomUUID()).get("composition").getAsString();
            var bytes = builder().prepare(composition,"d46-large-r2").payload();
            registration = service.submit(principal,"1",composition,
                    "d46-large-section-native-v6",bytes,UUID.randomUUID()).receipt().registrationId();
            state = ((SemanticRegistry)service.attach(SemanticRegistry::new))
                    .qualifyNative(principal,registration,UUID.randomUUID());
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var qualification = ((RegistryJournal)store).qualification(registration).orElseThrow();
            if (!"PENDING_CONFIRMATION".equals(state))
                throw new AssertionError("Native qualification "+state+" "+qualification.evidence());
            var evidence = JsonParser.parseString(qualification.evidence()).getAsJsonObject();
            var existing=store.humanUser("https://identity.example.org/machines","independent-reviewer")
                    .orElseThrow();
            var resources=new HashSet<>(existing.managed().registryResources());
            resources.addAll(resourceIds());
            for (var item:evidence.getAsJsonObject("identity").getAsJsonArray("scope"))
                resources.add(item.getAsString());
            var roles=new HashSet<>(existing.roles());
            roles.add("SEMANTIC_STEWARD");
            var managed=new HumanUser.ManagedJurisdiction(resources,
                    existing.managed().discoveryResources(),existing.managed().reviewRevisions(),
                    existing.managed().allowUnavailable(),existing.managed().organization(),
                    existing.managed().category(),existing.managed().mappingReviewRevisions());
            var updated=new HumanUser(existing.id(),existing.issuer(),existing.subject(),
                    existing.displayName(),existing.email(),existing.disabled(),roles,
                    existing.directPermissions(),existing.registryResources(),existing.discoveryResources(),
                    existing.reviewRevisions(),existing.allowUnavailable(),existing.organization(),
                    existing.category(),existing.mappingReviewRevisions(),existing.registeredAt(),
                    existing.lastLoginAt(),Instant.now(),"d46-fixture",existing.version()+1,
                    managed);
            store.updateHuman(updated,existing.version());
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(D40IndustrialFixture.reviewerToken(key),UUID.randomUUID());
            var result = (RegistryJournal.Decision)SemanticRegistry.fromStorage(security,store,
                    installation.registrationAssignments()).confirmNative(reviewer,registration,
                    qualification.id(),evidence.get("digest").getAsString(),UUID.randomUUID());
            if (!"PUBLISHED".equals(result.state())) throw new AssertionError("Native publication "+result.state());
        }
        Files.writeString(dir.resolve("d46-large-registration"),registration.toString());
        System.out.println("D46_LARGE_PUBLISHED registration="+registration);
    }

    public static void main(String[] args) throws Exception {
        if (!"publish".equals(args[0])) throw new IllegalArgumentException(args[0]);
        publish(Path.of(args[1]));
    }
}
