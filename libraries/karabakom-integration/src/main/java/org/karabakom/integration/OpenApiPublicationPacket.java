// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.apache.jena.datatypes.xsd.XSDDatatype;
import org.apache.jena.graph.*;
import org.apache.jena.riot.out.NodeFmtLib;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Projects the qualified scalar GET contract or a bounded MCP tool contract and their
 * explicitly selected semantic positions. Every subject comes from the owner's assignment. */
final class OpenApiPublicationPacket {
    private static final String ROOT = "https://karabakom.org/karabakom/ontology/";
    private static final Set<String> ROLES = Set.of("app","app1","role","cap","offer","offer1","contract","contract1",
            "key","value","interface","interface1","read","endpoint","spec","spec1","binding","binding1","keyField",
            "valueField","capRef","keyRef","valueRef");
    private final Map<String,String> ids;
    private final TreeSet<String> lines = new TreeSet<>();
    private final Map<String,String> schemaDefinitions = new TreeMap<>();
    private final List<Row> rows = new ArrayList<>();
    private record Row(SemanticMappingService.SelectedEntry assertion, String member, String enclosing,
            String correspondence, String reference, List<String> wirePath) {}
    record Packet(Map<String,String> ids, byte[] bytes, String evidence) {}
    private record Evidence(String converter, String operation, ImportPublication.Contract contract,
            Map<String,String> identities, List<Row> rows, Map<String,String> schemaDefinitions,
            SupplementProvenance supplement) {
        Evidence(String converter,String operation,ImportPublication.Contract contract,Map<String,String> identities,
                List<Row> rows,Map<String,String> schemaDefinitions) {
            this(converter,operation,contract,identities,rows,schemaDefinitions,null);
        }
    }
    private record SupplementProvenance(UUID id,String fingerprint,UUID source,String draft,String content,
            String composition,String tool,String issuer,String client,String subject,String schemaJson) {}

    private OpenApiPublicationPacket(Map<String,String> identities, boolean grouped) {
        this(identities,grouped,Set.of());
    }

    private OpenApiPublicationPacket(Map<String,String> identities, boolean grouped, Set<String> additionalRoles) {
        ids = Collections.unmodifiableSortedMap(new TreeMap<>(identities));
        var required = new HashSet<>(ROLES);
        if (grouped) required.addAll(List.of("schema","schema1","element","container","schemaPin","elementPin","schema1Ref","elementRef"));
        required.addAll(additionalRoles);
        require(ids.keySet().equals(required) && new HashSet<>(ids.values()).size() == required.size());
        for (String id : ids.values()) require(id.length() <= 512 && id.matches("urn:[a-z0-9][a-z0-9-]{0,30}[a-z0-9]:(?:[A-Za-z0-9_-]+:)*[A-Za-z0-9_-]+")
                && !id.startsWith("urn:karabakom:"));
    }

    static Packet convert(ImportWorkspace.Draft draft, String operation, List<SemanticMappingService.SelectedEntry> selected,
            Map<String,String> identities, ImportPublication.Contract contract,
            Map<Target,ImportPublication.Declaration> declarations) {
        org.apache.jena.sys.JenaSystem.init();
        boolean grouped = contract.observation() != null;
        require(draft.result().diagnostics().stream().noneMatch(d -> d.pointer().equals(operation) || d.pointer().equals("source")));
        require(draft.source().format().sourceType().equals("openapi") && selected.size() == (grouped ? 5 : 3));
        var document = JsonParser.parseString(draft.result().candidate().contractJson()).getAsJsonObject();
        var operations = document.getAsJsonObject("operations");
        require(operations != null);
        require(operations.has(operation));
        var op = operations.getAsJsonObject(operation);
        require(op != null && op.has("complete") && op.get("complete").getAsBoolean() && !op.has("requestBody") && "get".equals(string(op,"method"))
                && (!op.has("security") || op.getAsJsonArray("security").isEmpty())
                && !string(op,"path").contains("{") && op.has("operationId"));
        require("REQUEST_RESPONSE".equals(contract.mode()) && "READ".equals(contract.operationKind())
                && Set.of("HTTP/1.1","HTTP/2","HTTP/3").contains(contract.protocolVersion())
                && Set.of("Application","SoftwareService","AIAgent").contains(contract.assetKind()));
        for (String value : List.of(contract.versionIdentifier(),contract.inputLabel(),contract.outputLabel()))
            require(!value.isBlank() && value.length() <= 128 && !OpenApiAdapter.sensitiveIdentifier(value)
                    && value.chars().noneMatch(Character::isISOControl));
        var servers = op.getAsJsonArray("servers");
        require(servers != null && servers.size() == 1);
        var server = servers.get(0).getAsJsonObject();
        require(!server.has("variables"));
        String endpoint = safeLocation(string(server,"url"));
        String artifact = safeLocation(contract.artifactLocation());
        var params = op.getAsJsonObject("parameters");
        require(params != null && params.size() == 1);
        String paramKey = params.keySet().iterator().next();
        var param = params.getAsJsonObject(paramKey);
        String name = string(param,"name");
        require(paramKey.equals("query/"+name) && Set.of("name","in","required","description","schema").containsAll(param.keySet()));
        var inputSchema = resolveSchema(document,param.getAsJsonObject("schema"));
        scalar(inputSchema.body());
        var responses = op.getAsJsonObject("responses");
        require(responses != null && responses.keySet().equals(Set.of("200")));
        var response = responses.getAsJsonObject("200");
        require(Set.of("description","content","annotationDigests").containsAll(response.keySet()));
        var content = response.getAsJsonObject("content");
        require(content != null && content.keySet().equals(Set.of("application/json")));
        var outputSchema = resolveSchema(document,content.getAsJsonObject("application/json").getAsJsonObject("schema"));
        if (!grouped) scalar(outputSchema.body());
        var packet = new OpenApiPublicationPacket(identities,grouped);
        if (inputSchema.definition() != null) packet.schemaDefinitions.put("key",inputSchema.definition());
        if (outputSchema.definition() != null) packet.schemaDefinitions.put("value",outputSchema.definition());
        packet.revision("app","asset/"+contract.assetKind(),contract.versionIdentifier());
        packet.type("role","asset/ProviderRole");
        packet.link("app1","asset/hasProviderRole","role");
        packet.type("cap","capability/Capability");
        packet.revision("offer","capability/CapabilityOffering",contract.versionIdentifier());
        packet.revision("contract","capability/CapabilityContract",contract.versionIdentifier());
        packet.link("offer1","capability/providerDeclaration","role");
        packet.link("offer1","capability/realizesCapability","cap");
        packet.link("offer1","capability/commitsToContractRevision","contract1");
        packet.term("contract1","capability/hasOperationKind","capability/READ");
        packet.revision("interface","interface/TechnicalInterface",contract.versionIdentifier());
        packet.revision("binding","interface/ProtocolBinding",contract.versionIdentifier());
        packet.revision("spec","interface/InterfaceSpecification",contract.versionIdentifier());
        packet.type("read","interface/InterfaceOperation");
        packet.type("endpoint","interface/Endpoint");
        packet.link("interface1","interface/hasOperation","read");
        packet.link("read","interface/usesEndpoint","endpoint");
        packet.link("read","interface/specifiedBy","spec1");
        packet.term("read","interface/protocol","interface/REST");
        packet.literal("read","interface/protocolVersion",contract.protocolVersion());
        packet.literal("read","interface/operationIdentifier",string(op,"operationId"));
        packet.literal("read","interface/httpMethod","GET");
        packet.literal("read","interface/routeTemplate",string(op,"path"));
        packet.literal("read","interface/outputMediaType","application/json");
        packet.literal("endpoint","interface/transport","HTTPS");
        packet.typed("endpoint","interface/accessLocation",endpoint,XSDDatatype.XSDanyURI);
        packet.literal("spec1","interface/artifactKind","OpenAPI");
        packet.literal("spec1","interface/dialectVersion",draft.source().format().version());
        packet.typed("spec1","interface/artifactLocation",artifact,XSDDatatype.XSDanyURI);
        packet.link("binding1","interface/usesOperation","read");
        packet.link("binding1","interface/implementsContractRevision","contract1");
        packet.link("binding1","interface/exposesOfferingRevision","offer1");
        packet.term("binding1","interface/interactionMode","interface/REQUEST_RESPONSE");
        var byTarget = new EnumMap<Target,SemanticMappingService.SelectedEntry>(Target.class);
        for (var choice : selected) {
            require(choice.entry().meaning() == Meaning.DENOTES && byTarget.put(choice.entry().selector().target(),choice) == null);
        }
        var cap = List.of("operations",operation);
        var key = List.of("operations",operation,"parameters",paramKey);
        var value = List.of("operations",operation,"responses","200");
        packet.position(byTarget.get(Target.CAPABILITY),cap,cap,"cap","offer1",null,declarations.get(Target.CAPABILITY));
        packet.slot("key","INPUT","QUERY","OpenAPI query parameter",name,contract.inputLabel(),
                param.has("required") && param.get("required").getAsBoolean());
        var keyWire = append(key,"schema");
        packet.position(byTarget.get(Target.PARAMETER),key,keyWire,"key","contract1","keyField",declarations.get(Target.PARAMETER));
        var outputWire = append(value,"content","application/json","schema");
        if (grouped) packet.observations(contract,outputSchema,outputWire,byTarget,declarations);
        else packet.slot("value","OUTPUT","RESULT","JSONPath","$",contract.outputLabel(),contract.successBodyRequired());
        packet.position(byTarget.get(Target.OUTPUT),value,outputWire,
                "value","contract1","valueField",declarations.get(Target.OUTPUT));
        packet.verifyRows();
        byte[] bytes = (String.join("\n",packet.lines)+"\n").getBytes(StandardCharsets.UTF_8);
        require(bytes.length <= 131072 && packet.lines.size() <= 512);
        return new Packet(packet.ids,bytes,new Gson().toJson(new Evidence("openapi-scalar-get-1",operation,contract,packet.ids,packet.rows,packet.schemaDefinitions)));
    }

    /** MCP-specific projection reuses the same reviewed identity map, assertion rows and
     * registration packet semantics without changing the qualified OpenAPI projection. */
    static Packet convertMcp(ImportWorkspace.Draft draft, String composition, String operation,
            List<SemanticMappingService.SelectedEntry> selected, Map<String,String> identities,
            ImportPublication.Contract contract, Map<Target,ImportPublication.Declaration> declarations) {
        org.apache.jena.sys.JenaSystem.init();
        require(draft.source().format().equals(McpCatalogAdapter.FORMAT) && selected.size()==3);
        var outputChoice=selected.stream().filter(s -> s.entry().selector().target()==Target.OUTPUT).findFirst().orElseThrow();
        var candidate=outputChoice.candidate();
        var supplement=candidate==null?null:candidate.supplement();
        require(draft.result().diagnostics().stream().noneMatch(d -> d.pointer().equals("source")
                || d.pointer().equals(operation) && !(supplement!=null && d.code().equals("MISSING_OUTPUT_SCHEMA"))));
        var document = SemanticMappingService.effectiveContract(draft,composition,supplement,null,candidate);
        var operations = document.getAsJsonObject("operations");
        require(operations != null && operations.has(operation));
        var tool = operations.getAsJsonObject(operation);
        require(tool != null && operation.equals(string(tool,"name")));
        require("REQUEST_RESPONSE".equals(contract.mode()) && "READ".equals(contract.operationKind())
                && "2026-07-28".equals(contract.protocolVersion()) && contract.successBodyRequired()
                && contract.observation()==null
                && Set.of("Application","SoftwareService","AIAgent").contains(contract.assetKind()));
        for (String value : List.of(contract.versionIdentifier(),contract.inputLabel(),contract.outputLabel()))
            require(!value.isBlank() && value.length()<=128 && !OpenApiAdapter.sensitiveIdentifier(value)
                    && value.chars().noneMatch(Character::isISOControl));
        var input = tool.getAsJsonObject("inputSchema");
        var output = tool.getAsJsonObject("outputSchema");
        require(input != null && output != null);
        var inputField = singleRequiredString(input);
        var outputField = singleRequiredString(output);
        String endpoint = safeLocation(contract.artifactLocation());
        var packet = new OpenApiPublicationPacket(identities,false);
        packet.revision("app","asset/"+contract.assetKind(),contract.versionIdentifier());
        packet.type("role","asset/ProviderRole");
        packet.link("app1","asset/hasProviderRole","role");
        packet.type("cap","capability/Capability");
        packet.revision("offer","capability/CapabilityOffering",contract.versionIdentifier());
        packet.revision("contract","capability/CapabilityContract",contract.versionIdentifier());
        packet.link("offer1","capability/providerDeclaration","role");
        packet.link("offer1","capability/realizesCapability","cap");
        packet.link("offer1","capability/commitsToContractRevision","contract1");
        packet.term("contract1","capability/hasOperationKind","capability/READ");
        packet.revision("interface","interface/TechnicalInterface",contract.versionIdentifier());
        packet.revision("binding","interface/ProtocolBinding",contract.versionIdentifier());
        packet.revision("spec","interface/InterfaceSpecification",contract.versionIdentifier());
        packet.type("read","interface/InterfaceOperation");
        packet.type("endpoint","interface/Endpoint");
        packet.link("interface1","interface/hasOperation","read");
        packet.link("read","interface/usesEndpoint","endpoint");
        packet.link("read","interface/specifiedBy","spec1");
        packet.term("read","interface/protocol","interface/MCP");
        packet.literal("read","interface/protocolVersion",contract.protocolVersion());
        packet.literal("read","interface/operationIdentifier",operation);
        packet.literal("endpoint","interface/transport","HTTPS");
        packet.typed("endpoint","interface/accessLocation",endpoint,XSDDatatype.XSDanyURI);
        packet.literal("spec1","interface/artifactKind","MCP");
        packet.literal("spec1","interface/dialectVersion",contract.protocolVersion());
        packet.typed("spec1","interface/artifactLocation",endpoint,XSDDatatype.XSDanyURI);
        packet.link("binding1","interface/usesOperation","read");
        packet.link("binding1","interface/implementsContractRevision","contract1");
        packet.link("binding1","interface/exposesOfferingRevision","offer1");
        packet.term("binding1","interface/interactionMode","interface/REQUEST_RESPONSE");
        var byTarget = new EnumMap<Target,SemanticMappingService.SelectedEntry>(Target.class);
        for (var choice:selected) require(choice.entry().meaning()==Meaning.DENOTES
                && byTarget.put(choice.entry().selector().target(),choice)==null);
        var cap = List.of("operations",operation);
        var key = List.of("operations",operation,"inputSchema","properties",inputField);
        var value = List.of("operations",operation,"outputSchema","properties",outputField);
        packet.position(byTarget.get(Target.CAPABILITY),cap,cap,"cap","offer1",null,declarations.get(Target.CAPABILITY));
        packet.slot("key","INPUT","ARGUMENT","JSON Pointer","/"+inputField,contract.inputLabel(),true);
        packet.position(byTarget.get(Target.PARAMETER),key,key,"key","contract1","keyField",declarations.get(Target.PARAMETER));
        packet.slot("value","OUTPUT","RESULT","JSON Pointer","/structuredContent/"+outputField,
                contract.outputLabel(),true);
        packet.position(byTarget.get(Target.OUTPUT),value,value,"value","contract1","valueField",declarations.get(Target.OUTPUT));
        packet.verifyRows();
        byte[] bytes=(String.join("\n",packet.lines)+"\n").getBytes(StandardCharsets.UTF_8);
        require(bytes.length<=131072 && packet.lines.size()<=512);
        var provenance=supplement==null?null:new SupplementProvenance(supplement.id(),supplement.fingerprint(),
                supplement.source(),supplement.draft(),supplement.content(),supplement.composition(),
                supplement.tool(),candidate.issuer(),candidate.client(),candidate.subject(),supplement.schemaJson());
        return new Packet(packet.ids,bytes,new Gson().toJson(new Evidence("mcp-scalar-tool-1",operation,
                contract,packet.ids,packet.rows,packet.schemaDefinitions,provenance)));
    }

    /** A declared direct-message A2A interaction. The card advertises the skill and interface;
     * the owner supplies schemas and exact message-field correspondences. No remote call occurs. */
    static Packet convertA2a(ImportWorkspace.Draft draft, String composition, String operation,
            List<SemanticMappingService.SelectedEntry> selected, Map<String,String> identities,
            ImportPublication.Contract contract, Map<Target,ImportPublication.Declaration> declarations) {
        org.apache.jena.sys.JenaSystem.init();
        require(draft.source().format().equals(A2aCardAdapter.FORMAT));
        require(draft.result().diagnostics().stream().allMatch(d -> d.code().equals("MISSING_STRUCTURED_CONTRACT")
                || d.code().equals("UNSUPPORTED_INTERFACE") && !d.pointer().equals("supportedInterfaces.0")));
        var byPath=new HashMap<List<String>,SemanticMappingService.SelectedEntry>();
        for (var choice:selected) require(choice.entry().meaning()==Meaning.DENOTES
                && byPath.put(choice.entry().selector().path(),choice)==null);
        var owner=selected.stream().filter(s -> s.entry().selector().target()==Target.OUTPUT)
                .findFirst().orElseThrow().candidate();
        require(owner!=null && owner.supplement()!=null);
        var supplement=owner.supplement();
        for (var choice:selected) require(choice.candidate()!=null
                && supplement.equals(choice.candidate().supplement())
                && owner.issuer().equals(choice.candidate().issuer())
                && owner.client().equals(choice.candidate().client())
                && owner.subject().equals(choice.candidate().subject()));
        var card=SemanticMappingService.effectiveContract(draft,composition,supplement,null,owner);
        var skill=card.getAsJsonObject("operations").getAsJsonObject(operation);
        require(skill!=null && operation.equals(supplement.tool())
                && operation.equals("skill-"+OpenApiAdapter.fingerprint(string(skill,"advertisedSkillId").getBytes(StandardCharsets.UTF_8)))
                && !"UNVERIFIED".equals(string(card,"signatureStatus")));
        String interfaceSelector=string(skill,"selectedInterface");
        var interfaces=card.getAsJsonArray("supportedInterfaces").asList().stream()
                .map(JsonElement::getAsJsonObject).filter(i -> interfaceSelector.equals(string(i,"selector"))).toList();
        require(interfaces.size()==1 && "JSONRPC".equals(string(interfaces.getFirst(),"protocolBinding"))
                && "1.0".equals(string(interfaces.getFirst(),"protocolVersion"))
                && !interfaces.getFirst().has("tenant"));
        require(draft.result().diagnostics().stream().noneMatch(d -> d.pointer().equals(interfaceSelector)));
        require(supportedDirectMessageProfile(card,skill));
        require("REQUEST_RESPONSE".equals(contract.mode()) && "READ".equals(contract.operationKind())
                && "1.0".equals(contract.protocolVersion()) && contract.successBodyRequired()
                && contract.observation()==null && "AIAgent".equals(contract.assetKind()));
        for (String value:List.of(contract.versionIdentifier(),contract.inputLabel(),contract.outputLabel()))
            require(!value.isBlank() && value.length()<=128 && !OpenApiAdapter.sensitiveIdentifier(value)
                    && value.chars().noneMatch(Character::isISOControl));
        String endpoint=safeLocation(string(interfaces.getFirst(),"url"));
        require(endpoint.equals(safeLocation(contract.artifactLocation())));
        var inputs=structuredFields(skill.getAsJsonObject("inputSchema"));
        var outputs=structuredFields(skill.getAsJsonObject("outputSchema"));
        var requests=messageSelectors(skill,"requestSelector","requestSelectors",inputs,
                "/params/message/parts/0/data/");
        var responses=messageSelectors(skill,"responseSelector","responseSelectors",outputs,
                "/result/message/parts/0/data/");
        boolean legacy=skill.has("requestSelector");
        require(selected.size()==1+inputs.size()+outputs.size());
        var extraRoles=new HashSet<String>();
        for (int i=1;i<inputs.size();i++) Collections.addAll(extraRoles,"key"+(i+1),"key"+(i+1)+"Field","key"+(i+1)+"Ref");
        for (int i=1;i<outputs.size();i++) Collections.addAll(extraRoles,"value"+(i+1),"value"+(i+1)+"Field","value"+(i+1)+"Ref");
        var packet=new OpenApiPublicationPacket(identities,false,extraRoles);
        packet.revision("app","asset/AIAgent",contract.versionIdentifier());
        packet.type("role","asset/ProviderRole");
        packet.link("app1","asset/hasProviderRole","role");
        packet.type("cap","capability/Capability");
        packet.revision("offer","capability/CapabilityOffering",contract.versionIdentifier());
        packet.revision("contract","capability/CapabilityContract",contract.versionIdentifier());
        packet.link("offer1","capability/providerDeclaration","role");
        packet.link("offer1","capability/realizesCapability","cap");
        packet.link("offer1","capability/commitsToContractRevision","contract1");
        packet.term("contract1","capability/hasOperationKind","capability/READ");
        packet.revision("interface","interface/TechnicalInterface",contract.versionIdentifier());
        packet.revision("binding","interface/ProtocolBinding",contract.versionIdentifier());
        packet.revision("spec","interface/InterfaceSpecification",contract.versionIdentifier());
        packet.type("read","interface/InterfaceOperation");
        packet.type("endpoint","interface/Endpoint");
        packet.link("interface1","interface/hasOperation","read");
        packet.link("read","interface/usesEndpoint","endpoint");
        packet.link("read","interface/specifiedBy","spec1");
        packet.term("read","interface/protocol","interface/A2A");
        packet.literal("read","interface/protocolVersion","1.0");
        packet.literal("read","interface/operationIdentifier","SendMessage");
        packet.literal("read","interface/advertisedSkill",string(skill,"advertisedSkillId"));
        packet.literal("read","interface/inputMediaType","application/json");
        packet.literal("read","interface/outputMediaType","application/json");
        String security=securityDeclaration(card,skill);
        if (security!=null) packet.literal("read","interface/securityMetadata",security);
        packet.literal("endpoint","interface/transport","HTTPS JSON-RPC");
        packet.typed("endpoint","interface/accessLocation",endpoint,XSDDatatype.XSDanyURI);
        packet.literal("spec1","interface/artifactKind","Owner-declared A2A interaction");
        packet.add("spec1",RDFS.label.getURI(),NodeFactory.createLiteralString(string(card,"name")));
        packet.literal("spec1","interface/dialectVersion","1.0.1");
        packet.typed("spec1","interface/artifactLocation",endpoint,XSDDatatype.XSDanyURI);
        packet.link("binding1","interface/usesOperation","read");
        packet.link("binding1","interface/implementsContractRevision","contract1");
        packet.link("binding1","interface/exposesOfferingRevision","offer1");
        packet.term("binding1","interface/interactionMode","interface/REQUEST_RESPONSE");
        var cap=List.of("operations",operation);
        packet.position(byPath.get(cap),cap,cap,"cap","offer1",null,declarations.get(Target.CAPABILITY));
        int index=0;
        for (var entry:inputs.entrySet()) {
            String member=index++==0 ? "key" : "key"+index;
            var path=List.of("operations",operation,"inputSchema","properties",entry.getKey());
            packet.slot(member,"INPUT","MESSAGE_INPUT","JSON Pointer",requests.get(entry.getKey()),
                    legacy ? contract.inputLabel() : entry.getKey(),entry.getValue().required());
            if (!legacy) packet.typed(member,"capability/valueDatatype",entry.getValue().datatype(),XSDDatatype.XSDanyURI);
            packet.position(byPath.get(path),path,path,member,"contract1",member+"Field",declarations.get(Target.PARAMETER));
        }
        index=0;
        for (var entry:outputs.entrySet()) {
            String member=index++==0 ? "value" : "value"+index;
            var path=List.of("operations",operation,"outputSchema","properties",entry.getKey());
            packet.slot(member,"OUTPUT","MESSAGE_OUTPUT","JSON Pointer",responses.get(entry.getKey()),
                    legacy ? contract.outputLabel() : entry.getKey(),entry.getValue().required());
            if (!legacy) packet.typed(member,"capability/valueDatatype",entry.getValue().datatype(),XSDDatatype.XSDanyURI);
            packet.position(byPath.get(path),path,path,member,"contract1",member+"Field",declarations.get(Target.OUTPUT));
        }
        packet.verifyRows();
        byte[] bytes=(String.join("\n",packet.lines)+"\n").getBytes(StandardCharsets.UTF_8);
        require(bytes.length<=131072 && packet.lines.size()<=512);
        var provenance=new SupplementProvenance(supplement.id(),supplement.fingerprint(),supplement.source(),
                supplement.draft(),supplement.content(),supplement.composition(),supplement.tool(),
                owner.issuer(),owner.client(),owner.subject(),supplement.schemaJson());
        return new Packet(packet.ids,bytes,new Gson().toJson(new Evidence("a2a-direct-message-1",operation,
                contract,packet.ids,packet.rows,packet.schemaDefinitions,provenance)));
    }

    /** The published declaration describes one JSON data part in each direction. */
    static boolean supportedDirectMessageProfile(JsonObject card,JsonObject skill) {
        var input=skill.getAsJsonArray("effectiveInputModes");
        var output=skill.getAsJsonArray("effectiveOutputModes");
        if (input==null || output==null || !input.contains(new com.google.gson.JsonPrimitive("application/json"))
                || !output.contains(new com.google.gson.JsonPrimitive("application/json"))) return false;
        try { securityDeclaration(card,skill); return true; }
        catch (RuntimeException unsupported) { return false; }
    }

    /** Bounded public-card security facts, never credentials or remote verification. */
    static String securityDeclaration(JsonObject card,JsonObject skill) {
        var requirements=skill.has("securityRequirements") ? skill.getAsJsonArray("securityRequirements")
                : card.getAsJsonArray("securityRequirements");
        if (requirements==null || requirements.isEmpty()) return null;
        require(requirements.size()<=16);
        var schemes=card.getAsJsonObject("securitySchemes");
        var used=new JsonObject();
        for (var alternative:requirements) {
            require(alternative.isJsonObject());
            var requirement=alternative.getAsJsonObject();
            require(requirement.keySet().stream().allMatch("schemes"::equals));
            var entries=requirement.has("schemes") ? requirement.getAsJsonObject("schemes") : new JsonObject();
            require(entries!=null);
            for (var item:entries.entrySet()) {
                require(item.getValue().isJsonObject());
                var scopes=item.getValue().getAsJsonObject();
                require(item.getKey().matches("[A-Za-z][A-Za-z0-9_-]{0,63}")
                        && scopes.keySet().stream().allMatch("list"::equals)
                        && (!scopes.has("list") || scopes.getAsJsonArray("list").isEmpty())
                        && schemes!=null && schemes.has(item.getKey()));
                var definition=schemes.getAsJsonObject(item.getKey());
                require(definition!=null && definition.keySet().equals(Set.of("httpAuthSecurityScheme")));
                var http=definition.getAsJsonObject("httpAuthSecurityScheme");
                require(http!=null && http.keySet().equals(Set.of("scheme"))
                        && "bearer".equalsIgnoreCase(string(http,"scheme")));
                used.add(item.getKey(),definition.deepCopy());
            }
        }
        var declaration=new JsonObject();
        declaration.add("requirements",requirements.deepCopy());
        declaration.add("schemes",used);
        String json=declaration.toString();
        require(json.length()<=4096);
        return json;
    }

    static String singleRequiredString(JsonObject schema) {
        require(schema.keySet().stream().allMatch(Set.of("type","properties","required","description","title")::contains)
                && "object".equals(string(schema,"type")));
        var properties = schema.getAsJsonObject("properties");
        var required = schema.getAsJsonArray("required");
        require(properties != null && properties.size()==1 && required != null && required.size()==1);
        String name=properties.keySet().iterator().next();
        require(name.matches("[A-Za-z][A-Za-z0-9_-]{0,63}") && required.get(0).getAsString().equals(name));
        scalar(properties.getAsJsonObject(name));
        return name;
    }

    record StructuredField(String datatype, boolean required) {}

    /** Bounded scalar object schema. Every material constraint must be represented or rejected. */
    static Map<String,StructuredField> structuredFields(JsonObject schema) {
        require(schema!=null && schema.keySet().stream().allMatch(Set.of("type","properties","required","description","title")::contains)
                && "object".equals(string(schema,"type")));
        var properties=schema.getAsJsonObject("properties");
        require(properties!=null && !properties.isEmpty() && properties.size()<=16);
        var required=schema.getAsJsonArray("required");
        var mandatory=new HashSet<String>();
        if (required!=null) for (var item:required) {
            require(item.isJsonPrimitive() && item.getAsJsonPrimitive().isString() && mandatory.add(item.getAsString()));
        }
        require(properties.keySet().containsAll(mandatory));
        var fields=new LinkedHashMap<String,StructuredField>();
        for (var property:properties.entrySet()) {
            String name=property.getKey();
            require(name.matches("[A-Za-z][A-Za-z0-9_-]{0,63}") && property.getValue().isJsonObject());
            var value=property.getValue().getAsJsonObject();
            require(value.keySet().stream().allMatch(Set.of("type","format","description","title")::contains));
            String type=string(value,"type");
            String format=value.has("format") ? string(value,"format") : null;
            String datatype=switch (type) {
                case "string" -> format==null ? XSDDatatype.XSDstring.getURI() : switch (format) {
                    case "date" -> XSDDatatype.XSDdate.getURI();
                    case "date-time" -> XSDDatatype.XSDdateTime.getURI();
                    default -> throw new IllegalArgumentException("UNSUPPORTED_IMPORT_CONTRACT");
                };
                case "integer" -> { require(format==null); yield XSDDatatype.XSDinteger.getURI(); }
                case "number" -> { require(format==null); yield XSDDatatype.XSDdecimal.getURI(); }
                case "boolean" -> { require(format==null); yield XSDDatatype.XSDboolean.getURI(); }
                default -> throw new IllegalArgumentException("UNSUPPORTED_IMPORT_CONTRACT");
            };
            fields.put(name,new StructuredField(datatype,mandatory.contains(name)));
        }
        return fields;
    }

    static Map<String,String> messageSelectors(JsonObject skill,String singular,String plural,
            Map<String,StructuredField> fields,String prefix) {
        var result=new LinkedHashMap<String,String>();
        if (skill.has(singular)) {
            require(fields.size()==1 && !skill.has(plural));
            result.put(fields.keySet().iterator().next(),string(skill,singular));
        } else {
            var selectors=skill.getAsJsonObject(plural);
            require(selectors!=null && selectors.keySet().equals(fields.keySet()));
            for (String name:fields.keySet()) result.put(name,string(selectors,name));
        }
        for (var entry:result.entrySet()) require(entry.getValue().equals(prefix+entry.getKey()));
        return result;
    }

    private void slot(String slot,String direction,String location,String notation,String selector,String label,boolean required) {
        parameter(slot,direction,label,required);
        String field = slot+"Field";
        field(slot,location,notation,selector,field);
    }

    private void parameter(String slot,String direction,String label,boolean required) {
        type(slot,"capability/ContractParameter");
        link("contract1","capability/hasParameter",slot);
        term(slot,"capability/direction","capability/"+direction);
        add(slot,RDFS.label.getURI(),NodeFactory.createLiteralString(label));
        typed(slot,"capability/minimumCardinality",required ? "1" : "0",XSDDatatype.XSDinteger);
        typed(slot,"capability/maximumCardinality","1",XSDDatatype.XSDinteger);
    }

    private void field(String slot,String location,String notation,String selector,String field) {
        type(field,"interface/ParameterCorrespondence");
        link("binding1","interface/hasCorrespondence",field);
        link(field,"interface/contractSlot",slot);
        term(field,"interface/location","interface/"+location);
        literal(field,"interface/selectorNotation",notation);
        literal(field,"interface/selector",selector);
    }

    private void position(SemanticMappingService.SelectedEntry choice,List<String> selector,List<String> wirePath,
            String member,String enclosing,String field,ImportPublication.Declaration declaration) {
        require(choice != null && choice.entry().selector().path().equals(selector) && declaration != null);
        boolean enterprise = choice.entry().vocabularySnapshot() != null;
        require((enterprise ? Set.of("CLASS","SKOS_CONCEPT","CAPABILITY")
                : Set.of("CLASS","DATATYPE_PROPERTY","OBJECT_PROPERTY","NAMED_INDIVIDUAL","DATATYPE"))
                .contains(declaration.termKind()));
        if (enterprise) require(choice.entry().edition().startsWith("urn:karabakom:enterprise:vocabulary:v-"));
        else require(declaration.sourceDocumentDigest() != null
                && declaration.sourceDocumentDigest().matches("[0-9a-f]{64}")
                && declaration.ontology() != null && URI.create(declaration.ontology()).isAbsolute());
        String ref = member+"Ref";
        link(member,"core/hasSemanticReference",ref);
        type(ref,"core/SemanticReference");
        term(ref,"core/referencedTermKind","core/"+declaration.termKind());
        typed(ref,"core/referencedTermIRI",choice.entry().concept(),XSDDatatype.XSDanyURI);
        if (enterprise) {
            typed(ref,"core/referencedVocabularyGraphIRI",choice.entry().edition(),XSDDatatype.XSDanyURI);
            typed(ref,"core/referencedVocabularySnapshotIRI",
                    "urn:karabakom:enterprise:snapshot:"+choice.entry().vocabularySnapshot(),XSDDatatype.XSDanyURI);
        } else {
            typed(ref,"core/referencedOntologyIRI",declaration.ontology(),XSDDatatype.XSDanyURI);
            literal(ref,"core/sourceDocumentDigest",declaration.sourceDocumentDigest());
        }
        rows.add(new Row(choice,ids.get(member),ids.get(enclosing),field == null ? null : ids.get(field),ids.get(ref),wirePath));
    }

    private void verifyRows() {
        for (Row row : rows) {
            var choice = row.assertion().entry();
            expect(row.member(),"core/hasSemanticReference",NodeFactory.createURI(row.reference()));
            expect(row.reference(),"core/referencedTermIRI",NodeFactory.createLiteralDT(choice.concept(),XSDDatatype.XSDanyURI));
            switch (choice.selector().target()) {
                case CAPABILITY -> expect(row.enclosing(),"capability/realizesCapability",NodeFactory.createURI(row.member()));
                case PARAMETER, OUTPUT -> {
                    expect(row.enclosing(),"capability/hasParameter",NodeFactory.createURI(row.member()));
                    expect(ids.get("binding1"),"interface/hasCorrespondence",NodeFactory.createURI(row.correspondence()));
                    expect(row.correspondence(),"interface/contractSlot",NodeFactory.createURI(row.member()));
                    String direction = choice.selector().target() == Target.PARAMETER ? "INPUT" : "OUTPUT";
                    expect(row.member(),"capability/direction",NodeFactory.createURI(ROOT+"capability/"+direction));
                }
                case SCHEMA -> {
                    expect(row.enclosing(),"interface/hasContainer",NodeFactory.createURI(row.correspondence()));
                    expect(ids.get("schemaPin"),"core/referencedTermIRI",NodeFactory.createLiteralDT(row.member(),XSDDatatype.XSDanyURI));
                }
                case PROPERTY -> {
                    expect(row.enclosing(),"data/hasElement",NodeFactory.createURI(row.member()));
                    expect(row.correspondence(),"interface/withinContainer",NodeFactory.createURI(ids.get("container")));
                    expect(ids.get("elementPin"),"core/referencedTermIRI",NodeFactory.createLiteralDT(row.member(),XSDDatatype.XSDanyURI));
                }
                default -> throw new IllegalArgumentException("UNSUPPORTED_IMPORT_POSITION");
            }
        }
    }

    private void expect(String subject,String predicate,Node object) {
        if (!lines.contains(line(subject,ROOT+predicate,object))) throw new IllegalStateException("IMPORT_ROW_MISMATCH");
    }

    private record Schema(JsonObject body,String definition) {}

    private static Schema resolveSchema(JsonObject inventory,JsonObject schema) {
        require(schema != null);
        if (!schema.has("$ref")) return new Schema(schema,null);
        require(schema.size() == 1);
        String definition = string(schema,"$ref");
        var definitions = inventory.getAsJsonObject("schemas");
        require(definitions != null && definitions.has(definition) && definitions.get(definition).isJsonObject());
        return new Schema(definitions.getAsJsonObject(definition),definition);
    }

    private static List<String> append(List<String> path,String... segments) {
        var result = new ArrayList<>(path);
        Collections.addAll(result,segments);
        return List.copyOf(result);
    }

    private void observations(ImportPublication.Contract contract,Schema schema,List<String> wire,
            Map<Target,SemanticMappingService.SelectedEntry> selections, Map<Target,ImportPublication.Declaration> declarations) {
        var array = schema.body();
        require(Set.of("type","items","description","title").containsAll(array.keySet()) && "array".equals(string(array,"type")));
        var item = array.getAsJsonObject("items");
        require(item != null && "object".equals(string(item,"type")) && Set.of("type","properties","required","title","description")
                .containsAll(item.keySet()));
        var fields = item.getAsJsonObject("properties");
        require(fields != null && fields.size() == 1);
        String property = fields.keySet().iterator().next();
        // Keep relative JSON Pointer rendering and labels unambiguous in this bounded profile.
        require(property.matches("[A-Za-z][A-Za-z0-9_-]{0,63}"));
        scalar(fields.getAsJsonObject(property));
        var required = item.getAsJsonArray("required");
        boolean mandatory = required != null && !required.isEmpty();
        require(!mandatory || required.size() == 1 && required.get(0).getAsString().equals(property));
        var definition = schema.definition() == null ? wire : List.of("schemas",schema.definition());
        var schemaPosition = append(definition,"items");
        var observation = contract.observation();
        revision("schema","data/DataSchema",contract.versionIdentifier());
        for (String value : List.of(observation.observedSubject(),observation.observationGrain(),observation.elementRole()))
            require(value.matches("urn:[a-z0-9-]+:(?:[A-Za-z0-9_-]+:)*[A-Za-z0-9_-]+") && value.length() <= 512);
        add("schema1",ROOT+"data/observedSubject",NodeFactory.createURI(observation.observedSubject()));
        add("schema1",ROOT+"data/observationGrain",NodeFactory.createURI(observation.observationGrain()));
        link("schema1","data/hasElement","element");
        type("element","data/DataElement");
        add("element",RDFS.label.getURI(),NodeFactory.createLiteralString(property));
        add("element",ROOT+"data/elementRole",NodeFactory.createURI(observation.elementRole()));
        typed("element","data/logicalDatatype",XSDDatatype.XSDstring.getURI(),XSDDatatype.XSDanyURI);
        typed("element","data/minimumOccurrences",mandatory ? "1" : "0",XSDDatatype.XSDinteger);
        typed("element","data/maximumOccurrences","1",XSDDatatype.XSDinteger);
        parameter("value","OUTPUT",contract.outputLabel(),contract.successBodyRequired());
        type("container","interface/ObservationContainer");
        link("binding1","interface/hasContainer","container");
        term("container","interface/location","interface/RESULT");
        literal("container","interface/selectorNotation","JSONPath");
        literal("container","interface/selector","$");
        field("value","RESULT","JSON Pointer","/"+property,"valueField");
        link("valueField","interface/withinContainer","container");
        localReference("container","schemaPin","schema1");
        localReference("valueField","elementPin","element");
        position(selections.get(Target.SCHEMA),schemaPosition,append(wire,"items"),"schema1","binding1","container",declarations.get(Target.SCHEMA));
        position(selections.get(Target.PROPERTY),append(schemaPosition,"properties",property),append(wire,"items","properties",property),
                "element","schema1","valueField",declarations.get(Target.PROPERTY));
    }

    private void localReference(String owner,String ref,String exact) {
        type(ref,"core/SemanticReference");
        link(owner,"core/hasSemanticReference",ref);
        term(ref,"core/referencedTermKind","core/NAMED_INDIVIDUAL");
        typed(ref,"core/referencedTermIRI",ids.get(exact),XSDDatatype.XSDanyURI);
    }

    private static String safeLocation(String value) {
        var uri = URI.create(value);
        require("https".equals(uri.getScheme()) && uri.getHost() != null && uri.getRawUserInfo() == null
                && uri.getRawQuery() == null && uri.getRawFragment() == null && !OpenApiAdapter.sensitiveIdentifier(value));
        return value;
    }
    private static String string(JsonObject object,String key) { require(object != null && object.has(key) && object.get(key).isJsonPrimitive()); return object.get(key).getAsString(); }
    private static void scalar(JsonObject schema) {
        require(schema != null && Set.of("type","description","title","annotationDigests").containsAll(schema.keySet())
                && "string".equals(string(schema,"type")));
    }
    private static void require(boolean valid) { if (!valid) throw new IllegalArgumentException("UNSUPPORTED_IMPORT_CONTRACT"); }

    private void revision(String stable,String kind,String version) {
        type(stable,kind);
        type(stable+"1","core/ResourceVersion");
        link(stable+"1","core/isVersionOf",stable);
        literal(stable+"1","core/versionIdentifier",version);
    }
    private void type(String s,String type) { add(s,RDF.type.getURI(),NodeFactory.createURI(ROOT+type)); }
    private void link(String s,String p,String target) { add(s,ROOT+p,NodeFactory.createURI(ids.get(target))); }
    private void term(String s,String p,String term) { add(s,ROOT+p,NodeFactory.createURI(ROOT+term)); }
    private void literal(String s,String p,String value) { add(s,ROOT+p,NodeFactory.createLiteralString(value)); }
    private void typed(String s,String p,String value,XSDDatatype type) { add(s,ROOT+p,NodeFactory.createLiteralDT(value,type)); }
    private void add(String s,String p,Node value) {
        lines.add(line(ids.get(s),p,value));
    }
    private static String line(String subject,String predicate,Node value) {
        return "<"+subject+"> <"+predicate+"> "+NodeFmtLib.strNT(value)+" <urn:registration:assertions> .";
    }
}
