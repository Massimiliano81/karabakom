// SPDX-License-Identifier: Apache-2.0
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.google.gson.JsonParser;
import com.nimbusds.jose.jwk.JWKSet;
import org.karabakom.provider.SemanticDescriptionBuilder;
import org.karabakom.registration.RegistrationService;
import org.karabakom.registration.HumanAuthorizationBinding;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.persistence.RegistryJournal;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** SDK-authored, disposable industrial asset provider with two Native operations. */
public final class D40NativeFixture {
    private static final String P = "urn:fixture:native:";
    private static final String ROOT = "https://karabakom.org/karabakom/ontology/";
    private static final SemanticDescriptionBuilder.Graph G = SemanticDescriptionBuilder.Graph.ASSERTIONS;
    private D40NativeFixture() {}

    static List<String> resourceIds() {
        var names = new ArrayList<>(List.of("asset","asset1","role","contract","contract1","listContract","listContract1",
                "iface","iface1","listIface","listIface1","endpoint","spec","spec1"));
        for (int i=1;i<=2;i++) for (String part : List.of("cap","offer","offer1","op",
                "binding","binding1","in","out","inputSelector","outputSelector"))
            names.add(part+i);
        for (String field : List.of("equipmentName","equipmentType","plantId","productionLineName",
                "manufacturerName")) { names.add("slot1"+field); names.add("selector1"+field); }
        names.add("container2");
        for (String field : List.of("productionLineId","equipmentId","equipmentName","equipmentType")) {
            names.add("slot2"+field); names.add("selector2"+field);
        }
        return names.stream().map(name -> P+name).toList();
    }

    private static String detailInput() { return """
            {"type":"object","additionalProperties":false,"properties":{
              "equipmentId":{"type":"string","title":"Equipment ID","description":"A unique identifier assigned to an industrial equipment asset."}},
              "required":["equipmentId"]}
            """; }
    private static String detailOutput() { return """
            {"type":"object","additionalProperties":false,"properties":{
              "equipmentId":{"type":"string","title":"Equipment ID","description":"A unique identifier assigned to an industrial equipment asset."},
              "equipmentName":{"type":"string","description":"The human-readable name assigned to industrial equipment."},
              "equipmentType":{"type":"string","description":"The designated kind of industrial equipment asset."},
              "plantId":{"type":"string","title":"Plant identifier","description":"The unique identifier assigned to a manufacturing plant."},
              "productionLineName":{"type":"string","description":"The human-readable name assigned to a manufacturing production line."},
              "manufacturerName":{"type":"string","description":"The recorded name of the company that built the asset."}},
              "required":["equipmentId","equipmentName","equipmentType","plantId"]}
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

    private static SemanticDescriptionBuilder builder(Path sources) throws Exception {
        var schemas = sources == null ? null : JsonParser.parseString(
                Files.readString(sources.resolve("equipment-native.json"))).getAsJsonObject();
        if (schemas != null) {
            for (String key : List.of("detailInput","detailOutput","listInput","listOutput"))
                if (!schemas.has(key) || !schemas.get(key).isJsonObject())
                    throw new IllegalArgumentException("Missing showcase schema: " + key);
        }
        var detail = schemas == null ? null : schemas.getAsJsonObject("detailOutput");
        var line = schemas == null ? null : schemas.getAsJsonObject("listInput");
        var listing = schemas == null ? null : schemas.getAsJsonObject("listOutput");
        var item = listing == null ? null : listing.getAsJsonObject("properties")
                .getAsJsonObject("equipmentRecords").getAsJsonObject("items");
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
                .label(G,P+"contract1","Equipment details","en")
                .comment(G,P+"contract1","Equipment lookup by identifier.")
                .link(G,P+"contract1","core/isVersionOf",P+"contract")
                .literal(G,P+"contract1","core/versionIdentifier","1.4.0","string")
                .type(G,P+"listContract","capability/CapabilityContract")
                .type(G,P+"listContract1","core/ResourceVersion")
                .label(G,P+"listContract1","Production line equipment listing","en")
                .link(G,P+"listContract1","core/isVersionOf",P+"listContract")
                .literal(G,P+"listContract1","core/versionIdentifier","1.4.0","string")
                .type(G,P+"iface","interface/TechnicalInterface")
                .type(G,P+"iface1","core/ResourceVersion")
                .link(G,P+"iface1","core/isVersionOf",P+"iface")
                .literal(G,P+"iface1","core/versionIdentifier","1.4.0","string")
                .type(G,P+"listIface","interface/TechnicalInterface")
                .type(G,P+"listIface1","core/ResourceVersion")
                .link(G,P+"listIface1","core/isVersionOf",P+"listIface")
                .literal(G,P+"listIface1","core/versionIdentifier","1.4.0","string")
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
                "GET","/equipment/{equipmentId}",schemas == null ? detailInput() : schemas.get("detailInput").toString(),
                schemas == null ? detailOutput() : detail.toString(),
                "equipmentId","equipmentId");
        operation(b,2,"ListProductionLineEquipment","List production line equipment",
                "Identifies equipment associated with a production line.",
                "GET","/plants/{plantId}/production-lines/{productionLineId}/equipment",
                schemas == null ? listInput() : line.toString(),
                schemas == null ? listOutput() : listing.toString(),"plantId","equipmentRecords");
        for (String field : List.of("equipmentName","equipmentType","plantId","productionLineName",
                "manufacturerName")) additionalField(b,1,field,false,false,detail);
        additionalField(b,2,"productionLineId",true,false,line);
        b.technicalContainer(P+"binding12",P+"container2","RESULT","/equipmentRecords","JSON Pointer");
        for (String field : List.of("equipmentId","equipmentName","equipmentType"))
            additionalField(b,2,field,false,true,item);
        return b;
    }

    private static void additionalField(SemanticDescriptionBuilder b,int n,String field,
            boolean input,boolean withinCollection,com.google.gson.JsonObject schema) {
        // Historical D40 slots stay optional. For lists, required applies to each member.
        boolean required = schema != null && schema.getAsJsonArray("required")
                .contains(new com.google.gson.JsonPrimitive(field));
        String s = Integer.toString(n);
        String slot = P+"slot"+s+field;
        String selector = P+"selector"+s+field;
        b.type(G,slot,"capability/ContractParameter")
                .label(G,slot,field,"")
                .link(G,slot,"capability/direction",ROOT+"capability/"+(input?"INPUT":"OUTPUT"))
                .literal(G,slot,"capability/minimumCardinality",required ? "1" : "0","integer")
                .literal(G,slot,"capability/valueDatatype","http://www.w3.org/2001/XMLSchema#string","anyURI")
                .link(G,P+(n == 1 ? "contract1" : "listContract1"),"capability/hasParameter",slot);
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
                .link(G,P+"offer1"+s,"capability/commitsToContractRevision",P+(n == 1 ? "contract1" : "listContract1"))
                .type(G,P+"in"+s,"capability/ContractParameter")
                .label(G,P+"in"+s,firstInput,"")
                .link(G,P+"in"+s,"capability/direction",ROOT+"capability/INPUT")
                .literal(G,P+"in"+s,"capability/minimumCardinality","1","integer")
                .literal(G,P+"in"+s,"capability/valueDatatype","http://www.w3.org/2001/XMLSchema#string","anyURI")
                .link(G,P+(n == 1 ? "contract1" : "listContract1"),"capability/hasParameter",P+"in"+s)
                .type(G,P+"out"+s,"capability/ContractParameter")
                .label(G,P+"out"+s,firstOutput,"")
                .link(G,P+"out"+s,"capability/direction",ROOT+"capability/OUTPUT")
                .literal(G,P+"out"+s,"capability/minimumCardinality","1","integer")
                .link(G,P+(n == 1 ? "contract1" : "listContract1"),"capability/hasParameter",P+"out"+s)
                .type(G,P+"op"+s,"interface/InterfaceOperation")
                .label(G,P+"op"+s,name,"en")
                .link(G,P+(n == 1 ? "iface1" : "listIface1"),"interface/hasOperation",P+"op"+s)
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
                .link(G,P+"binding1"+s,"interface/implementsContractRevision",P+(n == 1 ? "contract1" : "listContract1"))
                .link(G,P+"binding1"+s,"interface/usesOperation",P+"op"+s)
                .link(G,P+"binding1"+s,"interface/interactionMode",ROOT+"interface/REQUEST_RESPONSE")
                .technicalSchema(P+"binding1"+s,true,"json-schema-2020-12",input)
                .technicalSchema(P+"binding1"+s,false,"json-schema-2020-12",output)
                .technicalCorrespondence(P+"binding1"+s,P+"inputSelector"+s,P+"in"+s,
                        "ARGUMENT","/"+firstInput,"JSON Pointer")
                .technicalCorrespondence(P+"binding1"+s,P+"outputSelector"+s,P+"out"+s,
                        "RESULT","/"+firstOutput,"JSON Pointer");
    }

    static void publish(Path dir,Path sources) throws Exception {
        var installation = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        UUID registration;
        String state;
        try (var service = RegistrationService.open(dir)) {
            var principal = service.authenticate(RegistrationCheck.token(key,
                    "industrial-asset-service-client","industrial-asset-service",
                    "registration:submit registration:read registration:context:read"),UUID.randomUUID());
            String composition = service.context(principal,UUID.randomUUID()).get("composition").getAsString();
            var bytes = builder(sources).prepare(composition,"d40").payload();
            registration = service.submit(principal,"1",composition,
                    "d40-industrial-native",bytes,UUID.randomUUID()).receipt().registrationId();
            state = ((SemanticRegistry)service.attach(SemanticRegistry::new))
                    .qualifyNative(principal,registration,UUID.randomUUID());
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var page = journal.offeringPage(registration,null,0);
            if (!"OFFERING_RESULTS".equals(state) || page.total()!=2 || page.items().size()!=2)
                throw new AssertionError("Native qualification " + state + " " + page);
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            var reviewer = security.authenticate(D40IndustrialFixture.reviewerToken(key),UUID.randomUUID());
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            for (var link : page.items()) {
                if (!"ACCEPTANCE".equals(link.outcome()) || link.reviewId()==null)
                    throw new AssertionError("Native offering " + link.selector() + " " + link.reason());
                var qualification = journal.qualification(link.reviewId()).orElseThrow();
                var evidence = JsonParser.parseString(qualification.evidence()).getAsJsonObject();
                var result = (RegistryJournal.Decision)registry.confirmNative(reviewer,link.reviewId(),
                        qualification.id(),evidence.get("digest").getAsString(),UUID.randomUUID());
                if (!"PUBLISHED".equals(result.state())) throw new AssertionError("Native publication "+result.state());
            }
        }
        Files.writeString(dir.resolve("d40-native-registration"),registration.toString());
        System.out.println("D40_INDUSTRIAL_PUBLISHED origin=native registration="+registration);
    }

    public static void main(String[] args) throws Exception {
        if (!"publish".equals(args[0])) throw new IllegalArgumentException(args[0]);
        publish(Path.of(args[1]),args.length == 3 ? Path.of(args[2]) : null);
    }
}
