// SPDX-License-Identifier: Apache-2.0
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import javax.net.ssl.*;
import com.sun.net.httpserver.*;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nimbusds.jwt.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import org.apache.jena.query.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.*;
import org.karabakom.setup.Installation;
import org.karabakom.persistence.*;
import org.karabakom.registry.EnterpriseSemanticCatalog;

/** Controller for synthetic packaged registration and authenticated replay. It provisions
 * exact identities, starts the listener under a separate store owner, and launches SDK
 * consumers on a provider-only classpath. SDK verification uses direct loopback TLS.
 * The legacy recovery path retains its original local-reference transport. */
class RegistrationCheck {
    // Only the isolated showcase sets this JVM property, before provider admission.
    static final String SHOWCASE_ID = System.getProperty("karabakom.showcase.reviewer");
    static final String ISSUER = SHOWCASE_ID == null ? "https://identity.example.org/machines"
            : "https://localhost:19443/realms/karabakom-demo";
    static final String REVIEWER = SHOWCASE_ID == null ? "independent-reviewer"
            : "independent-reviewer-" + UUID.fromString(SHOWCASE_ID);
    static final String REVIEW_CLIENT = SHOWCASE_ID == null ? "studio-review" : "karabakom-studio-desktop";

    static String token(RSAKey key, String client, String subject, String scopes) throws Exception {
        return token(key,client,subject,scopes,ISSUER,"karabakom");
    }

    static String token(RSAKey key, String client, String subject, String scopes,
                        String issuer, String audience) throws Exception {
        if ("1".equals(System.getenv("R13B_MULTI")) && Set.of("api-client","mcp-client","a2a-client").contains(client)) {
            client = "native-client";
            subject = "native";
        }
        var now = Instant.now();
        var claims = new JWTClaimsSet.Builder().issuer(issuer).audience(audience)
                .subject(subject).claim("client_id",client).claim("gty","client_credentials").claim("scope",scopes)
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID(key.getKeyID()).build(),claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static HttpsServer localTlsListener() throws Exception {
        var password = Files.readString(Path.of(System.getenv("KARABAKOM_TLS_PASSWORD_FILE"))).toCharArray();
        var keys = java.security.KeyStore.getInstance(new File(System.getenv("KARABAKOM_TLS_KEYSTORE")),password);
        var factory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        factory.init(keys,password);
        Arrays.fill(password,'\0');
        var tls = SSLContext.getInstance("TLS");
        tls.init(factory.getKeyManagers(),null,null);
        var endpoint = HttpsServer.create(new InetSocketAddress("127.0.0.1",0),1);
        endpoint.setHttpsConfigurator(new HttpsConfigurator(tls));
        return endpoint;
    }

    /** A disposable token endpoint returns one preissued synthetic access token only to
     * the assigned machine client. Its key and listener live outside the SDK process. */
    private static HttpsServer tokenEndpoint(String client, String secret, String token) throws Exception {
        var endpoint = localTlsListener();
        String basic = "Basic "+Base64.getEncoder().encodeToString((client+":"+secret).getBytes(StandardCharsets.US_ASCII));
        endpoint.createContext("/token", exchange -> {
            try (exchange) {
                if (!basic.equals(exchange.getRequestHeaders().getFirst("Authorization")) ||
                        !"POST".equals(exchange.getRequestMethod()) ||
                        !new String(exchange.getRequestBody().readNBytes(1024),StandardCharsets.US_ASCII).equals(
                        "grant_type=client_credentials&scope=registration%3Asubmit+registration%3Aread+registration%3Acontext%3Aread")) {
                    exchange.sendResponseHeaders(401,-1);
                    return;
                }
                byte[] body = ("{\"token_type\":\"Bearer\",\"expires_in\":180,\"access_token\":\""+token+"\"}")
                        .getBytes(StandardCharsets.US_ASCII);
                exchange.getResponseHeaders().set("Content-Type","application/json");
                exchange.sendResponseHeaders(200,body.length);
                exchange.getResponseBody().write(body);
            }
        });
        endpoint.start();
        return endpoint;
    }

    /** Return the durable commit to the controller but close the provider connection once.
     * This fixture forwards only the three registration routes to its own loopback server. */
    private static HttpsServer lostReply(URI origin, HttpClient http, List<UUID> commits) throws Exception {
        var listener = localTlsListener();
        listener.createContext("/api/v1/", exchange -> {
            try (exchange) {
                String path = exchange.getRequestURI().getPath();
                if (!path.matches("/api/v1/(registration-context|registrations(/[a-f0-9-]{36})?)")) {
                    exchange.sendResponseHeaders(404,-1);
                    return;
                }
                var request = HttpRequest.newBuilder(origin.resolve(path));
                for (String name : List.of("Authorization","Idempotency-Key","Registration-Version","Ontology-Composition","Content-Type")) {
                    String value = exchange.getRequestHeaders().getFirst(name);
                    if (value != null) request.header(name,value);
                }
                boolean post = exchange.getRequestMethod().equals("POST");
                if (post) request.POST(HttpRequest.BodyPublishers.ofByteArray(exchange.getRequestBody().readNBytes(131073)));
                var response = http.send(request.build(),HttpResponse.BodyHandlers.ofByteArray());
                if (post && Set.of(200,202).contains(response.statusCode())) {
                    var receipt = JsonParser.parseString(new String(response.body(),StandardCharsets.UTF_8)).getAsJsonObject();
                    commits.add(UUID.fromString(receipt.get("registrationId").getAsString()));
                    if (commits.size()==1 && response.statusCode()==202) return;
                }
                exchange.getResponseHeaders().set("Content-Type","application/json");
                exchange.sendResponseHeaders(response.statusCode(),response.body().length);
                exchange.getResponseBody().write(response.body());
            } catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
        });
        listener.start();
        return listener;
    }

    private static String body(String domain, Set<String> assignments, boolean sectorContracts) throws IOException {
        var model = ModelFactory.createDefaultModel();
        var integration = Path.of("libraries/karabakom-engine/src/test/resources/integration");
        var packets = Path.of("tests/packaging");
        var files = new ArrayList<Path>();
        if (Set.of("banking","closing","operational").contains(domain)) files.add(packets.resolve("banking-registration.ttl"));
        else {
            if (!sectorContracts || !Set.of("insurance","manufacturing").contains(domain))
                files.add(integration.resolve("machine-temperature.ttl"));
            if (Set.of("manufacturing","insurance").contains(domain)) {
                files.add(integration.resolve(domain+"-providers.ttl"));
                files.add(packets.resolve(domain+"-persistence.ttl"));
            }
        }
        var dataset = DatasetFactory.create();
        try {
            for (var file : files) RDFDataMgr.read(model,file.toUri().toString());
            // These older semantic fixtures include governance assertions. The packaged
            // provider submits technical declarations; governance is tested separately.
            String governance = "https://karabakom.org/karabakom/ontology/governance/";
            var asserted = model.listStatements(null,org.apache.jena.vocabulary.RDF.type,
                    (org.apache.jena.rdf.model.RDFNode)null).toList().stream()
                    .filter(row -> row.getObject().isURIResource()
                            && row.getResource().getURI().startsWith(governance))
                    .map(org.apache.jena.rdf.model.Statement::getSubject).toList();
            var removed = new HashSet<org.apache.jena.rdf.model.Resource>(asserted);
            for (var subject : asserted) model.listSubjectsWithProperty(
                    model.getProperty("https://karabakom.org/karabakom/ontology/core/isVersionOf"), subject)
                    .forEachRemaining(removed::add);
            for (var subject : removed) {
                model.removeAll(subject,null,null);
                model.removeAll(null,null,subject);
            }
            if (System.getenv("SDK_CHECK_CP") != null && Set.of("banking","closing","operational").contains(domain)) {
                var value = model.getResource("urn:fixture:banking:value");
                String capability = "https://karabakom.org/karabakom/ontology/capability/";
                value.addProperty(model.getProperty(capability+"unit"),model.getResource("urn:fixture:banking:loanCurrency"));
                if (domain.equals("banking"))
                    value.addProperty(model.getProperty(capability+"temporalBasis"),model.getResource("urn:fixture:banking:asOf"));
            }
            if (Set.of("closing","operational").contains(domain)) {
                boolean historical = domain.equals("closing");
                String root = "https://karabakom.org/karabakom/ontology/";
                var protocol = model.getProperty(root + "interface/protocol");
                model.getResource("urn:fixture:banking:read").removeAll(protocol)
                        .addProperty(protocol,model.getResource(root + "interface/" + (historical ? "MCP" : "A2A")));
                model.getResource("urn:fixture:banking:value").addProperty(model.getProperty(root + "capability/temporalBasis"),
                        model.getResource("urn:fixture:banking:" + (historical ? "historicalClosing" : "operational")));
            }
            // Supply the missing REST paths and input selectors in the synthetic
            // provider's packet before submission. Discovery never completes a binding.
            String iface="https://karabakom.org/karabakom/ontology/interface/";
            if (model.containsResource(model.getResource("urn:fixture:factory:panelRead"))) {
                model.getResource("urn:fixture:factory:panelRead").addLiteral(model.getProperty(iface+"httpMethod"),"GET")
                        .addLiteral(model.getProperty(iface+"routeTemplate"),"/temperature");
            }
            if (sectorContracts && domain.equals("banking")) {
                model.getResource("urn:fixture:banking:read")
                        .addLiteral(model.getProperty(iface+"httpMethod"),"GET")
                        .addLiteral(model.getProperty(iface+"routeTemplate"),"/principal")
                        .addLiteral(org.apache.jena.vocabulary.RDFS.comment,
                                "Retrieve a business scenario for a selected loan.");
            }
            if (sectorContracts && Set.of("insurance","manufacturing").contains(domain)) {
                String prefix="urn:fixture:"+domain+":";
                var names=domain.equals("insurance") ? List.of("policy","coverage","claimStatus","undertaking") : List.of("machine","batch");
                for (String name : names) {
                    var operation=model.getResource(prefix+name+"Read");
                    if (!operation.hasProperty(model.getProperty(iface+"protocol"),model.getResource(iface+"REST"))) continue;
                    String description=switch (name) {
                        case "machine" -> "Retrieve production equipment by its plant identifier.";
                        case "batch" -> "Retrieve a batch using its lot number.";
                        case "policy" -> "Retrieve an insurance contract by contract number.";
                        case "coverage" -> "Retrieve insurance coverage by coverage code.";
                        case "claimStatus" -> "Retrieve a claim status by claim number.";
                        case "undertaking" -> "Retrieve a registered insurance organization by register identifier.";
                        default -> throw new IllegalStateException(name);
                    };
                    operation.addLiteral(model.getProperty(iface+"httpMethod"),"GET")
                            .addLiteral(model.getProperty(iface+"routeTemplate"),"/"+name)
                            .addLiteral(org.apache.jena.vocabulary.RDFS.comment,description);
                    var field=model.createResource(prefix+name+"InputField",model.getResource(iface+"ParameterCorrespondence"));
                    field.addProperty(model.getProperty(iface+"contractSlot"),model.getResource(prefix+name+"Key"))
                            .addProperty(model.getProperty(iface+"location"),model.getResource(iface+"QUERY"))
                            .addLiteral(model.getProperty(iface+"selectorNotation"),"field name")
                            .addLiteral(model.getProperty(iface+"selector"),"textValue");
                    model.getResource(prefix+name+"Binding1").addProperty(model.getProperty(iface+"hasCorrespondence"),field);
                }
            }
            // Current Native qualification needs exact technical evidence for every
            // correspondence. The older semantic examples used field names alone.
            var schemaProperty = model.getProperty(iface + "technicalInputSchema");
            var outputSchema = model.getProperty(iface + "technicalOutputSchema");
            var schemaDialect = model.getProperty(iface + "technicalSchemaDialect");
            var hasCorrespondence = model.getProperty(iface + "hasCorrespondence");
            var location = model.getProperty(iface + "location");
            var notation = model.getProperty(iface + "selectorNotation");
            var selector = model.getProperty(iface + "selector");
            for (var binding : model.listSubjectsWithProperty(model.getProperty(iface + "usesOperation")).toList()) {
                var input = new JsonObject();
                var output = new JsonObject();
                input.addProperty("type", "object");
                output.addProperty("type", "object");
                input.addProperty("additionalProperties", false);
                output.addProperty("additionalProperties", false);
                var inputProperties = new JsonObject();
                var outputProperties = new JsonObject();
                input.add("properties", inputProperties);
                output.add("properties", outputProperties);
                for (var link : binding.listProperties(hasCorrespondence).toList()) {
                    var correspondence = link.getResource();
                    String field = correspondence.getRequiredProperty(selector).getString();
                    String place = correspondence.getRequiredProperty(location).getResource().getURI();
                    var properties = Set.of("PATH", "QUERY", "ARGUMENT", "MESSAGE_INPUT").stream()
                            .anyMatch(kind -> place.equals(iface + kind)) ? inputProperties : outputProperties;
                    var definition = new JsonObject();
                    boolean sector=sectorContracts && Set.of("banking","insurance","manufacturing").contains(domain);
                    if (sector && properties==inputProperties) {
                        definition.addProperty("type","string");
                        definition.addProperty("title",domain.equals("manufacturing")
                                ? "has text value" : "identifier text value");
                        definition.addProperty("description",domain.equals("manufacturing")
                                ? "A textual string assigned to an information entity."
                                : "Stores serialized alphanumeric characters in a string.");
                        if (domain.equals("insurance")) {
                            var digests=new JsonArray();
                            digests.add(org.karabakom.engine.matching.SemanticDigest.digest(
                                    "https://example.org/karabakom/fixtures/sector-insurance/identifierTextValue"));
                            definition.add("annotationDigests",digests);
                        }
                    } else if (sector && domain.equals("banking")) {
                        definition.addProperty("type","object");
                        definition.addProperty("additionalProperties",false);
                        definition.addProperty("title","business scenario");
                        definition.addProperty("description",
                                "Illustrative sequence of domain interactions in response to a business event.");
                        var digests=new JsonArray();
                        digests.add(org.karabakom.engine.matching.SemanticDigest.digest(
                                "https://example.org/independent-banking/vocab/BusinessScenario"));
                        definition.add("annotationDigests",digests);
                    } else if (sector && domain.equals("manufacturing")) {
                        definition.addProperty("type","object");
                        definition.addProperty("additionalProperties",false);
                        String operation=binding.getRequiredProperty(model.getProperty(iface+"usesOperation"))
                                .getResource().getRequiredProperty(model.getProperty(iface+"operationIdentifier")).getString();
                        String title=field.equals("cargo") ? "cargo" : operation.equals("read-batch")
                                ? "item batch" : "production equipment";
                        definition.addProperty("title",title);
                        definition.addProperty("description",field.equals("cargo")
                                ? "Material entity carried by a carrier."
                                : operation.equals("read-batch")
                                ? "A uniform collection of tangible objects used in production; individual items can be traced by identifier."
                                : "Individual production equipment device that produces items in a manufacturing process.");
                        if (operation.equals("read-batch") && field.equals("result")) {
                            String core="https://karabakom.org/karabakom/ontology/core/";
                            var slot=correspondence.getRequiredProperty(model.getProperty(iface+"contractSlot"))
                                    .getResource();
                            var reference=slot.getRequiredProperty(model.getProperty(core+"hasSemanticReference"))
                                    .getResource();
                            var digests=new JsonArray();
                            digests.add(org.karabakom.engine.matching.SemanticDigest.digest(
                                    reference.getRequiredProperty(model.getProperty(core+"referencedTermIRI")).getString()));
                            definition.add("annotationDigests",digests);
                        }
                    } else if (sector) {
                        String operation=binding.getRequiredProperty(model.getProperty(iface+"usesOperation"))
                                .getResource().getRequiredProperty(model.getProperty(iface+"operationIdentifier")).getString();
                        String term=switch(operation) {
                            case "read-policy" -> "https://spec.edmcouncil.org/fibo/ontology/FBC/DebtAndEquities/Guaranty/InsurancePolicy";
                            case "read-coverage" -> "https://example.org/karabakom/fixtures/sector-insurance/coverageDescription";
                            case "read-claimStatus" -> "https://example.org/karabakom/fixtures/sector-insurance/claimStatusCode";
                            case "read-undertaking" -> "https://gov.tesseract.academy/def/insurance#InsuranceUndertaking";
                            default -> throw new IllegalStateException(operation);
                        };
                        boolean entity=operation.equals("read-policy") || operation.equals("read-undertaking");
                        definition.addProperty("type",entity ? "object" : "string");
                        if (entity) definition.addProperty("additionalProperties",false);
                        definition.addProperty("title",switch(operation) {
                            case "read-policy" -> "insurance policy";
                            case "read-coverage" -> "coverage description";
                            case "read-claimStatus" -> "claim status code";
                            default -> "insurance undertaking";
                        });
                        definition.addProperty("description",switch(operation) {
                            case "read-policy" -> "A contract of insurance.";
                            case "read-coverage" -> "Enterprise-local coverage description for an insured risk.";
                            case "read-claimStatus" -> "Stores a textual insurance claim status code.";
                            default -> "An organization that provides insurance.";
                        });
                        var digests=new JsonArray();
                        digests.add(org.karabakom.engine.matching.SemanticDigest.digest(term));
                        definition.add("annotationDigests",digests);
                    } else definition.addProperty("type", "string");
                    properties.add(field, definition);
                    correspondence.removeAll(notation).addLiteral(notation, "JSON Pointer");
                    correspondence.removeAll(selector).addLiteral(selector, "/" + field.replace("~", "~0").replace("/", "~1"));
                }
                binding.addLiteral(schemaProperty, input.toString());
                binding.addLiteral(outputSchema, output.toString());
                binding.addLiteral(schemaDialect, "json-schema-2020-12");
            }
            dataset.addNamedModel("urn:registration:assertions",model);
            var output = new ByteArrayOutputStream();
            RDFDataMgr.write(output,dataset,Lang.NQUADS);
            // Give the synthetic descriptions fresh identities relative to the already published examples.
            // Rebase the local citation literals along with the named resources when authoring this fixture.
            String prefix = "urn:fixture:"+domain+":intake:";
            for (var row : model.listStatements().toList()) {
                for (var node : List.of(row.getSubject(),row.getObject()))
                    if (node.isURIResource() && node.asResource().getURI().startsWith("urn:fixture:"))
                        assignments.add(node.asResource().getURI().replace("urn:fixture:",prefix));
            }
            return output.toString(StandardCharsets.UTF_8).replace("urn:fixture:",prefix);
        } finally { dataset.close(); model.close(); }
    }

    private static String extendOperatorResources(String yaml, String operator, Set<String> additions) {
        String marker = "        " + operator + ": {permissions:";
        int start = yaml.indexOf(marker);
        if (start < 0) throw new IllegalStateException("Missing packaged operator " + operator);
        int end = yaml.indexOf('\n', start);
        String line = yaml.substring(start, end);
        int opening = line.indexOf('[', line.indexOf("resources:"));
        int closing = line.lastIndexOf(']') + 1;
        var resources = new TreeSet<>(List.of(new com.google.gson.Gson().fromJson(
                line.substring(opening, closing), String[].class)));
        resources.addAll(additions);
        return yaml.substring(0, start) + line.substring(0, opening)
                + new com.google.gson.Gson().toJson(resources) + line.substring(closing) + yaml.substring(end);
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("--serve")) {
            var serverArgs = Arrays.copyOfRange(args,1,args.length);
            if (new Installation(Path.of(serverArgs[0])).discoveryEnabled())
                Class.forName("org.karabakom.discovery.DiscoveryHttp").getMethod("main",String[].class).invoke(null,(Object)serverArgs);
            else if (new Installation(Path.of(serverArgs[0])).runtimePolicy().filter(p -> p.enabled()).isPresent())
                Class.forName("org.karabakom.runtime.RuntimeHttp").getMethod("main",String[].class).invoke(null,(Object)serverArgs);
            else org.karabakom.registration.RegistrationHttp.main(serverArgs);
            // The parent's private pipe closes after the last response. Normal JVM shutdown
            // runs the production listener and TDB2 shutdown hook on Windows as well.
            System.in.transferTo(OutputStream.nullOutputStream());
            System.exit(0);
        }
        boolean sectorPublished = args[0].equals("--sector-published");
        boolean observed = args[0].startsWith("--sdk-") || sectorPublished;
        boolean staged = args[0].equals("--stage") || args[0].equals("--native-packaged");
        boolean nativePackaged = args[0].equals("--native-packaged");
        boolean disabled = args[0].equals("--disabled-replay");
        boolean replay = disabled || observed || args[0].equals("--replay");
        boolean sdk = System.getenv("SDK_CHECK_CP") != null;
        boolean extend = args[0].equals("--extend");
        boolean sectorContracts = args[0].equals("--sector-contracts");
        String expectedState = sectorPublished ? "PUBLISHED" : observed ? args[0].substring(6).toUpperCase(Locale.ROOT)
                : nativePackaged || sdk && !replay && !staged ? "PRIVATE_QUALIFICATION" : "ADMITTED";
        if (replay || extend || staged || sectorContracts) args = Arrays.copyOfRange(args,1,args.length);
        Path directory = Path.of(args[0]);
        var installation = new Installation(directory);
        var config = directory.resolve("karabakom.yaml");
        var domains = List.of(Arrays.copyOfRange(args,1,args.length));
        var bodies = new LinkedHashMap<String,String>();
        var owners = new StringBuilder(extend ? "" : "  registration:\n    version: 1\n    assignments:\n");
        var resources = new TreeSet<String>();
        for (String domain : domains) {
            if (replay) continue;
            if (staged) {
                bodies.put(domain,Files.readString(directory.resolve(domain+".nq")));
                continue;
            }
            var ids = new TreeSet<String>();
            bodies.put(domain,body(domain,ids,sectorContracts));
            ids.forEach(id -> {
                resources.add(id);
                owners.append("      '").append(id).append("': ").append(domain).append("\n");
            });
        }
        if (!replay && !staged) {
            Files.writeString(config,owners,StandardOpenOption.APPEND);
            if (!extend) {
                var assessorResources = new ArrayList<>(resources);
                assessorResources.add("urn:karabakom:catalog:standard-read");
                if (sectorContracts) for (String domain : domains)
                    assessorResources.add(EnterpriseSemanticCatalog.namespaceGrant(
                            "urn:fixture:" + domain + ":qualification:"));
                String scope = new com.google.gson.Gson().toJson(sectorContracts ? assessorResources : resources);
                String operators = "        application-assessor: {permissions: ['registry:read','registry:validate'], resources: "
                        + new com.google.gson.Gson().toJson(assessorResources) + "}\n"
                        + "        application-uniqueness: {permissions: ['registry:read'], resources: "
                        + (sectorContracts ? scope : "['urn:karabakom:catalog:standard-read']") + "}\n"
                        + "        application-publisher: {permissions: ['registry:publish'], resources: " + scope + "}\n";
                var configured=Files.readString(config);
                int existing=configured.indexOf("      operators:");
                if (existing>=0) {
                    int end=configured.indexOf('\n',existing);
                    configured=configured.substring(0,end+1)+operators+configured.substring(end+1);
                } else configured=configured.replace("      providers:","      operators:\n"+operators+"      providers:");
                if (sectorContracts && "1".equals(System.getenv("R13B_COMBINED"))) {
                    var limited = new ArrayList<>(assessorResources);
                    limited.remove("urn:karabakom:catalog:standard-read");
                    configured=configured.replace("\r\n","\n").replace("      jwks-file: public-keys.json\n",
                            "      jwks-file: public-keys.json\n      desktop-public-client-id: studio-review\n"
                                    + "      required-scopes: [openid]\n")
                            .replace("      providers:\n","      human-operators:\n"
                                    + "        independent-reviewer: {permissions: ['registry:read','registry:approve'], resources: "
                                    + scope + "}\n"
                                    + "        independent-limited: {permissions: ['registry:read'], resources: "
                                    + new com.google.gson.Gson().toJson(limited) + "}\n      providers:\n");
                }
                Files.writeString(config,configured);
            } else {
                String policy = Files.readString(config);
                policy = extendOperatorResources(policy,"application-assessor",resources);
                policy = extendOperatorResources(policy,"application-publisher",resources);
                Files.writeString(config,policy);
            }
        }
        var key = new RSAKeyGenerator(2048).keyID("registration").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        if (nativePackaged) Files.writeString(directory.resolve("reviewer-key.json"),new JWKSet(key).toString(false));
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        EnterpriseKnowledgeStore.Snapshot base;
        var previousIds = new HashMap<String,UUID>();
        try (var store=Tdb2KnowledgeStore.open(installation)) {
            base=store.current();
            if (replay) for (String domain : domains) {
                var old=((RegistrationInbox)store).retry("https://identity.example.org/machines",domain,"packaged").orElseThrow();
                byte[] original=Base64.getDecoder().decode(old.packet().payloadBase64());
                if (!HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(original))
                        .equals(old.packet().digest())) throw new AssertionError("Original payload digest changed");
                previousIds.put(domain,old.id());
                bodies.put(domain,new String(original,StandardCharsets.UTF_8));
            }
        }
        int port;
        try (var socket = new ServerSocket(0,1,InetAddress.getLoopbackAddress())) { port=socket.getLocalPort(); }
        var serverProcess = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),"-Xmx3g",
                "-cp",System.getProperty("java.class.path"),"tests/packaging/RegistrationCheck.java","--serve",directory.toString(),
                String.valueOf(port),sdk ? "https" : "local-reference").redirectOutput(ProcessBuilder.Redirect.INHERIT)
                .redirectError(ProcessBuilder.Redirect.INHERIT);
        var process = serverProcess.start();
        if (sdk) System.setProperty("javax.net.ssl.trustStore", System.getenv("SDK_CHECK_TRUST"));
        if (sdk) System.setProperty("javax.net.ssl.trustStorePassword", Files.readString(Path.of(System.getenv("KARABAKOM_TLS_PASSWORD_FILE"))));
        var http = HttpClient.newHttpClient();
        var origin = URI.create((sdk ? "https" : "http")+"://127.0.0.1:"+port);
        String restartGeneration = null;
        try {
            boolean ready = false;
            for (int attempt=0; attempt<1200 && process.isAlive(); attempt++) {
                try {
                    var r=http.send(HttpRequest.newBuilder(origin.resolve("/api/v1/registration-context")).GET().build(),
                            HttpResponse.BodyHandlers.discarding());
                    if (r.statusCode()==401) { ready=true; break; }
                } catch (IOException starting) { Thread.sleep(100); }
            }
            if (!ready) throw new AssertionError("Listener unavailable");
            for (String domain : domains) {
                String scopes = "registration:submit registration:read registration:context:read";
                String jwt = token(key,domain+"-client",domain,scopes);
                UUID sdkId = null;
                if (sdk) {
                    Path document = Files.createTempFile("provider-example-", ".nq");
                    String secret = UUID.randomUUID().toString();
                    var endpoint = tokenEndpoint(domain+"-client",secret,jwt);
                    var commits = new java.util.concurrent.CopyOnWriteArrayList<UUID>();
                    var loss = staged && domain.equals("one") ? lostReply(origin,http,commits) : null;
                    try {
                        Files.writeString(document,bodies.get(domain));
                        var consumer = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                                "-Djavax.net.ssl.trustStore="+System.getenv("SDK_CHECK_TRUST"),
                                "-cp",System.getenv("SDK_CHECK_CP"),"examples/provider-sdk/RegisterProvider.java",
                                loss == null ? origin.toString() : "https://127.0.0.1:"+loss.getAddress().getPort(),
                                base.metadata().composition(),"packaged",document.toString(),domain)
                                .redirectError(ProcessBuilder.Redirect.INHERIT);
                        consumer.environment().remove("PROVIDER_ACCESS_TOKEN");
                        consumer.environment().put("PROVIDER_TOKEN_ENDPOINT","https://127.0.0.1:"+endpoint.getAddress().getPort()+"/token");
                        consumer.environment().put("PROVIDER_CLIENT_ID",domain+"-client");
                        consumer.environment().put("PROVIDER_CLIENT_SECRET",secret);
                        consumer.environment().remove("KARABAKOM_TLS_PASSWORD_FILE");
                        consumer.environment().remove("KARABAKOM_TLS_KEYSTORE");
                        if (disabled) {
                            accessCheck(consumer,document,previousIds.get(domain),"DISABLED",key,domain,scopes);
                            if (installation.runtimePolicy().isPresent())
                                runtimeCheck(consumer,origin,document,key,domain,base.metadata().composition(),"DISABLED");
                            continue;
                        }
                        sdkId = observedReceipt(consumer,expectedState);
                        if (!nativePackaged && installation.runtimePolicy().isPresent())
                            runtimeCheck(consumer,origin,document,key,domain,base.metadata().composition(),expectedState);
                        if (loss != null && !commits.equals(List.of(sdkId,sdkId)))
                            throw new AssertionError("Ambiguous commit replay failed");
                        if (staged && domain.equals("one") && !sdkId.equals(observedReceipt(consumer,expectedState)))
                            throw new AssertionError("Provider process restart changed the intake receipt");
                        if (staged && domain.equals("one"))
                            accessCheck(consumer,document,sdkId,"OWNER,FOREIGN,UNKNOWN,SCOPE,LOCAL",key,domain,scopes);
                        if (staged && domain.equals("four"))
                            accessCheck(consumer,document,sdkId,"CAPACITY",key,domain,scopes);
                    } finally {
                        if (loss != null) loss.stop(0);
                        endpoint.stop(0);
                        Files.deleteIfExists(document);
                    }
                }
                var request = HttpRequest.newBuilder(origin.resolve("/api/v1/registrations"))
                        .timeout(Duration.ofSeconds(115)).header("Authorization","Bearer "+jwt)
                        .header("Content-Type","application/n-quads").header("Ontology-Composition",base.metadata().composition())
                        .header("Registration-Version","1").header("Idempotency-Key","packaged")
                        .POST(HttpRequest.BodyPublishers.ofString(bodies.get(domain))).build();
                var response=http.send(request,HttpResponse.BodyHandlers.ofString());
                if (response.statusCode()!=(replay || sdk ? 200 : 202)) throw new AssertionError(domain+" "+response.statusCode()+" "+response.body());
                var receipt=JsonParser.parseString(response.body()).getAsJsonObject();
                if (!domain.equals(receipt.get("provider").getAsString())) throw new AssertionError("Receipt owner");
                if (sdk && !sdkId.toString().equals(receipt.get("registrationId").getAsString()))
                    throw new AssertionError("SDK and independent replay disagree");
                if (replay && !previousIds.get(domain).toString().equals(receipt.get("registrationId").getAsString()))
                    throw new AssertionError("Replay returned a different registration");
                if (replay) {
                    var changed = HttpRequest.newBuilder(origin.resolve("/api/v1/registrations"))
                            .header("Authorization","Bearer " + jwt)
                            .header("Content-Type","application/n-quads")
                            .header("Ontology-Composition",base.metadata().composition())
                            .header("Registration-Version","1").header("Idempotency-Key","packaged")
                            .POST(HttpRequest.BodyPublishers.ofString(bodies.get(domain) + "\n")).build();
                    if (http.send(changed,HttpResponse.BodyHandlers.ofString()).statusCode()!=409)
                        throw new AssertionError("Material revision reused the historical idempotency key");
                    var foreign = HttpRequest.newBuilder(origin.resolve("/api/v1/registrations"))
                            .header("Authorization","Bearer " + token(key,domain+"-other-client",domain,scopes))
                            .header("Content-Type","application/n-quads")
                            .header("Ontology-Composition",base.metadata().composition())
                            .header("Registration-Version","1").header("Idempotency-Key","packaged")
                            .POST(HttpRequest.BodyPublishers.ofString(bodies.get(domain))).build();
                    if (!Set.of(401,403).contains(http.send(foreign,HttpResponse.BodyHandlers.ofString()).statusCode()))
                        throw new AssertionError("Unauthorized historical replay was accepted");
                }
                System.out.println("REGISTRATION verified "+domain+" "+receipt.get("registrationId"));
                if (domain.equals("one") && expectedState.equals("PUBLISHED")) {
                    var r = runtimeRequest(http,origin,key,"POST","",null,base.metadata().composition());
                    if (r.statusCode()!=200) throw new AssertionError(r.body());
                    restartGeneration=JsonParser.parseString(r.body()).getAsJsonObject().get("generation").getAsString();
                }
            }
            if ("PUBLISHED".equals(expectedState) && installation.runtimePolicy().isPresent()) {
                if (installation.discoveryEnabled()) checkDiscovery(http,origin,key,base.metadata().composition(),domains,sectorPublished);
                var expires = new ArrayList<Instant>();
                for (String domain : domains) {
                    var r=http.send(HttpRequest.newBuilder(origin.resolve("/api/v1/runtime/instances/coexist"))
                            .header("Authorization","Bearer "+token(key,domain+"-client",domain,"runtime:read")).build(),
                            HttpResponse.BodyHandlers.ofString());
                    if (r.statusCode()!=200) throw new AssertionError("Missing simultaneous replica "+domain);
                    var status=JsonParser.parseString(r.body()).getAsJsonObject();
                    if (!domain.equals(status.get("provider").getAsString())) throw new AssertionError("Provider isolation");
                    expires.add(Instant.parse(status.get("expires").getAsString()));
                }
                if (expires.stream().anyMatch(t -> !Instant.now().isBefore(t))) throw new AssertionError("Expired replica");
                System.out.println("RUNTIME simultaneous providers "+domains);
                if (installation.discoveryEnabled()) {
                    for (String sector : domains) {
                        if (Set.of("native","manufacturing","insurance").contains(sector))
                            verifyEstablished(http,origin.resolve("/api/v1/discovery/search"),key,base.metadata().composition(),sector,
                                    sectorPublished);
                    }
                }
            }
        } finally {
            process.getOutputStream().close();
            if (!process.waitFor(45,java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly().waitFor();
                throw new AssertionError("Listener did not shut down cleanly");
            }
            if (process.exitValue()!=0) throw new AssertionError("Listener failed during startup or shutdown");
        }
        if (restartGeneration != null) {
            var restarted = serverProcess.start();
            try {
                boolean ready=false;
                for (int attempt=0;attempt<1200 && restarted.isAlive();attempt++) {
                    try {
                        var r=runtimeRequest(http,origin,key,"PUT","/restart/heartbeat",restartGeneration,base.metadata().composition());
                        if (r.statusCode()!=404) throw new AssertionError("Previous generation survived restart");
                        ready=true;
                        break;
                    } catch (IOException starting) { Thread.sleep(100); }
                }
                if (!ready) throw new AssertionError("Restart failed");
                var fresh=runtimeRequest(http,origin,key,"POST","",null,base.metadata().composition());
                if (fresh.statusCode()!=200 || restartGeneration.equals(JsonParser.parseString(fresh.body())
                        .getAsJsonObject().get("generation").getAsString())) throw new AssertionError("Fresh generation missing");
                var stale=runtimeRequest(http,origin,key,"PUT","/restart/heartbeat",restartGeneration,base.metadata().composition());
                if (stale.statusCode()!=409) throw new AssertionError("Old generation modified replacement");
                System.out.println("RUNTIME verified independent restart");
            } finally {
                restarted.getOutputStream().close();
                if (!restarted.waitFor(45,java.util.concurrent.TimeUnit.SECONDS)) restarted.destroyForcibly().waitFor();
                if (restarted.exitValue()!=0) throw new AssertionError("Restart shutdown failed");
            }
        }
        try (var store=Tdb2KnowledgeStore.open(installation)) {
            if (!base.equals(store.current())) throw new AssertionError("Published membership changed");
            for (String domain : domains) {
                var saved=((RegistrationInbox)store).retry("https://identity.example.org/machines",domain,"packaged").orElseThrow();
                if (!bodies.get(domain).equals(new String(Base64.getDecoder().decode(saved.packet().payloadBase64()),
                        StandardCharsets.UTF_8))) throw new AssertionError("Payload changed");
            }
        }
    }

    /** An independent HTTPS consumer knows a local capability identity and its composition.
     * Assertions check the exact projection, including the absence of sibling providers. */
    private static void sectorFields(JsonObject query,String domain,String root) {
        var input=new JsonObject();
        input.addProperty("identifierScheme",root+(domain.equals("insurance") ? "policyNumber" : "plantMachineKey"));
        input.addProperty("meaning",domain.equals("insurance")
                ? "https://example.org/karabakom/fixtures/sector-insurance/identifierTextValue"
                : "https://spec.industrialontologies.org/ontology/construct/hasTextValue");
        var inputs=new JsonArray(); inputs.add(input); query.add("inputs",inputs);
        var output=new JsonObject();
        output.addProperty("meaning",domain.equals("insurance")
                ? "https://spec.edmcouncil.org/fibo/ontology/FBC/DebtAndEquities/Guaranty/InsurancePolicy"
                : "https://saref.etsi.org/saref4inma/ProductionEquipment");
        var outputs=new JsonArray(); outputs.add(output); query.add("outputs",outputs);
    }

    private static void checkDiscovery(HttpClient http, URI origin, RSAKey key, String composition,
                                       List<String> domains,boolean sectorPublished) throws Exception {
        String domain = domains.contains("insurance") ? "insurance" : domains.getFirst();
        String root = "urn:fixture:"+domain+":intake:"+(domain.equals("native") ? "factory" : domain)+":";
        String capability = switch(domain) {
            case "insurance" -> "policy";
            case "manufacturing" -> "machine";
            case "native" -> "temperature";
            default -> "principal";
        };
        var uri = origin.resolve("/api/v1/discovery/search");
        boolean sector = sectorPublished && Set.of("insurance","manufacturing").contains(domain);
        String jwt = token(key,sector ? domain+"-catalog" : "investigator",
                sector ? domain+"-catalog" : "investigator","discovery:read");
        String firstResult = null;
        for (String client : List.of("anonymous","provider","investigator","hidden","repeat","bad-composition","catalog","query")) {
            String meaning = client.equals("hidden") ? (domains.contains("manufacturing") && domains.contains("insurance")
                    ? "urn:fixture:manufacturing:intake:manufacturing:machine" : "urn:fixture:closing:intake:banking:principal") : root+capability;
            if (sector && !client.equals("hidden"))
                meaning="urn:fixture:"+domain+":qualification:read-"+capability;
            var query = new JsonObject();
            query.addProperty("composition",composition);
            query.addProperty("capability",meaning);
            if (sector && !Set.of("catalog","query").contains(client)) {
                query.addProperty("includeUnavailable",true);
                sectorFields(query,domain,root);
            }
            if (client.equals("bad-composition")) query.addProperty("composition","0".repeat(64));
            if (client.equals("catalog")) query.addProperty("includeUnavailable",true);
            if (client.equals("query")) query.addProperty("sparql","ASK {}");
            var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10)).header("Content-Type","application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(query.toString()));
            if (!client.equals("anonymous")) request.header("Authorization","Bearer "+(client.equals("provider")
                    ? token(key,"banking-client","banking","discovery:read")
                    : sector && client.equals("catalog")
                    ? token(key,"investigator","investigator","discovery:read") : jwt));
            long start = System.nanoTime();
            var response = search(http,request.build());
            int expected = switch (client) {
                case "anonymous" -> 401;
                case "provider","catalog" -> 403;
                case "bad-composition" -> 409;
                case "query" -> 422;
                default -> 200;
            };
            if (response.statusCode()!=expected) throw new AssertionError(response.statusCode()+" "+response.body());
            if (expected==200) {
                var rows = JsonParser.parseString(response.body()).getAsJsonObject()
                        .getAsJsonArray(sector ? "compatible" : "conditional");
                if (rows.size()!=(client.equals("hidden") ? 0 : 1)) throw new AssertionError(response.body());
                if (!rows.isEmpty() && !rows.get(0).getAsJsonObject().get("binding").getAsString().startsWith(root))
                    throw new AssertionError(response.body());
                if (client.equals("investigator")) firstResult = rows.toString();
                if (client.equals("repeat") && !rows.toString().equals(firstResult)) throw new AssertionError("Unstable search");
                System.out.printf("DISCOVERY_HTTPS domain=%s client=%s ns=%d%n",domain,client,System.nanoTime()-start);
            }
        }
        var query = new JsonObject();
        query.addProperty("composition",composition);
        query.addProperty("capability",sector ? "urn:fixture:"+domain+":qualification:read-"+capability
                : root+capability);
        if (sector) {
            query.addProperty("includeUnavailable",true);
            sectorFields(query,domain,root);
        }
        var concurrent = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10))
                .header("Content-Type","application/json").header("Authorization","Bearer "+jwt)
                .POST(HttpRequest.BodyPublishers.ofString(query.toString())).build();
        long started = System.nanoTime();
        var first = http.sendAsync(concurrent,HttpResponse.BodyHandlers.ofString());
        var second = http.sendAsync(concurrent,HttpResponse.BodyHandlers.ofString());
        int admitted = 0;
        for (var reply : List.of(first.join(),second.join())) {
            if (reply.statusCode()==429) continue;
            if (reply.statusCode()!=200 || !JsonParser.parseString(reply.body()).getAsJsonObject()
                    .getAsJsonArray(sector ? "compatible" : "conditional").toString().equals(firstResult)) throw new AssertionError(reply.body());
            admitted++;
        }
        if (admitted==0) throw new AssertionError("Neither concurrent request was admitted");
        System.out.printf("DISCOVERY_CONCURRENT domain=%s admitted=%d elapsedNs=%d%n",domain,admitted,System.nanoTime()-started);

    }

    /** Retry a read-only discovery request once if a pooled connection closed before any
     * response headers arrived. The new connection uses the original TLS trust context.
     * Application status codes and all other transport failures remain visible to the test. */
    private static HttpResponse<String> search(HttpClient client,HttpRequest request) throws Exception {
        try {
            return client.send(request,HttpResponse.BodyHandlers.ofString());
        } catch (IOException failure) {
            Throwable cause=failure;
            while (cause.getCause()!=null) cause=cause.getCause();
            if (!(cause instanceof EOFException)) throw failure;
            System.out.println("DISCOVERY_TRANSPORT closed connection, retrying one read");
            try (var fresh=HttpClient.newBuilder().sslContext(client.sslContext()).connectTimeout(Duration.ofSeconds(10)).build()) {
                return fresh.send(request,HttpResponse.BodyHandlers.ofString());
            }
        }
    }

    /** Check a complete authorized contract even when the SDK heartbeat rehearsal has
     * only registered a sibling asset. Catalog mode is explicitly granted to this client. */
    private static void verifyEstablished(HttpClient http,URI uri,RSAKey key,String composition,String sector,
                                          boolean sectorPublished) throws Exception {
        String prefix="urn:fixture:"+sector+":intake:"+(sector.equals("native") ? "factory" : sector)+":";
        String name=switch(sector) { case "insurance" -> "policy"; case "manufacturing" -> "machine"; default -> "temperature"; };
        var body=new JsonObject();
        body.addProperty("composition",composition);
        body.addProperty("capability",sectorPublished && Set.of("manufacturing","insurance").contains(sector)
                ? "urn:fixture:"+sector+":qualification:read-"+name : prefix+name);
        body.addProperty("includeUnavailable",true);
        var input=new JsonObject();
        var output=new JsonObject();
        if (sector.equals("native")) {
            input.addProperty("identifierScheme",prefix+"plantMachineKeys");
            input.addProperty("subjectKind",prefix+"machine");
            output.addProperty("meaning",prefix+"temperatureValue");
            output.addProperty("temporalBasis",prefix+"sampleTime");
            output.addProperty("datatype","http://www.w3.org/2001/XMLSchema#decimal");
            output.addProperty("unit",prefix+"degreeCelsius");
        } else if (sectorPublished) {
            input.addProperty("identifierScheme",prefix+(sector.equals("insurance") ? "policyNumber" : "plantMachineKey"));
            input.addProperty("meaning",sector.equals("insurance")
                    ? "https://example.org/karabakom/fixtures/sector-insurance/identifierTextValue"
                    : "https://spec.industrialontologies.org/ontology/construct/hasTextValue");
            output.addProperty("meaning",sector.equals("insurance")
                    ? "https://spec.edmcouncil.org/fibo/ontology/FBC/DebtAndEquities/Guaranty/InsurancePolicy"
                    : "https://saref.etsi.org/saref4inma/ProductionEquipment");
        } else {
            input.addProperty("identifierScheme",prefix+(sector.equals("insurance") ? "policyNumber" : "plantMachineKey"));
            output.addProperty("meaning",prefix+name+"Reference");
        }
        var inputs=new JsonArray(); inputs.add(input); body.add("inputs",inputs);
        var outputs=new JsonArray(); outputs.add(output); body.add("outputs",outputs);
        String client=sector+"-catalog";
        var request=HttpRequest.newBuilder(uri).header("Authorization","Bearer "+token(key,client,client,"discovery:read"))
                .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        var response=search(http,request);
        if (response.statusCode()==429) {
            Thread.sleep(61_000);
            response=search(http,request);
        }
        if (response.statusCode()!=200 || JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonArray("compatible").isEmpty())
            throw new AssertionError(sector+" contract "+response.body());
        System.out.println("ESTABLISHED_DOMAIN "+sector+" "+composition);
    }

    private static HttpResponse<String> runtimeRequest(HttpClient http,URI origin,RSAKey key,String method,String suffix,
            String generation,String composition) throws Exception {
        var request=HttpRequest.newBuilder(origin.resolve("/api/v1/runtime/instances"+suffix)).timeout(Duration.ofSeconds(10))
                .header("Authorization","Bearer "+token(key,"one-client","one","runtime:register runtime:heartbeat"));
        if (generation!=null) request.header("Runtime-Lease",generation);
        if (method.equals("POST")) request.header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(
                "{\"instanceId\":\"restart\",\"asset\":\"urn:fixture:one:app1\",\"composition\":\""+composition+"\"}"));
        else request.PUT(HttpRequest.BodyPublishers.noBody());
        return http.send(request.build(),HttpResponse.BodyHandlers.ofString());
    }

    /** Extract exact provider-scoped pins from the same external author's fixture. */
    private static void runtimeCheck(ProcessBuilder consumer,URI origin,Path document,RSAKey key,String domain,
            String composition,String state) throws Exception {
        var ds = DatasetFactory.create();
        try {
            RDFDataMgr.read(ds,document.toUri().toString());
            var model = ds.getNamedModel("urn:registration:assertions");
            var root = "https://karabakom.org/karabakom/ontology/";
            String asset = null,offering = "",binding = "";
            int selected = 0;
            for (var link : model.listStatements(null,model.getProperty(root+"asset/hasProviderRole"),
                    (org.apache.jena.rdf.model.RDFNode)null).toList()) {
                var offers = model.listSubjectsWithProperty(model.getProperty(root+"capability/providerDeclaration"),link.getObject()).toList();
                if (offers.size() <= selected) continue;
                selected = offers.size();
                asset = link.getSubject().getURI();
                var offeringIds = new TreeSet<String>();
                var bindingIds = new TreeSet<String>();
                for (var offer : offers) {
                    offeringIds.add(offer.getURI());
                    model.listSubjectsWithProperty(model.getProperty(root+"interface/exposesOfferingRevision"),offer)
                            .forEachRemaining(b -> bindingIds.add(b.getURI()));
                }
                offering = String.join(",",offeringIds);
                binding = String.join(",",bindingIds);
            }
            if (asset == null) asset="urn:fixture:"+domain+":app1";
            var command = new ArrayList<>(consumer.command());
            int source = command.indexOf("examples/provider-sdk/RegisterProvider.java");
            command.subList(source,command.size()).clear();
            command.addAll(List.of("tests/packaging/RuntimeCheck.java",origin.toString(),composition,asset,offering,binding,state,domain));
            var check = new ProcessBuilder(command).inheritIO();
            check.environment().remove("KARABAKOM_TLS_PASSWORD_FILE");
            check.environment().remove("KARABAKOM_TLS_KEYSTORE");
            if (domain.equals("one")) {
                String scopes = "runtime:register runtime:heartbeat runtime:deregister runtime:read";
                for (String client : List.of("unknown","two","reader"))
                    check.environment().put("TEST_"+client,token(key,client+"-client",client,scopes));
                check.environment().put("TEST_scope",token(key,"one-client","one","registration:submit"));
            }
            check.environment().put("RUNTIME_TOKEN",token(key,domain+"-client",domain,
                    "runtime:register runtime:heartbeat runtime:deregister runtime:read"));
            if (check.start().waitFor()!=0) throw new AssertionError("Runtime SDK scenario failed");
        } finally { ds.close(); }
    }

    private static UUID observedReceipt(ProcessBuilder consumer, String expectedState) throws Exception {
        var child = consumer.start();
        String result = new String(child.getInputStream().readAllBytes(),StandardCharsets.UTF_8).strip();
        if (child.waitFor()!=0 || !result.endsWith(" "+expectedState))
            throw new AssertionError("Unexpected SDK workflow result");
        return UUID.fromString(result.split(" ")[0]);
    }

    private static void accessCheck(ProcessBuilder consumer, Path document, UUID id, String cases, RSAKey key,
            String domain, String scopes) throws Exception {
        var command = new ArrayList<>(consumer.command());
        var access = new ProcessBuilder(command);
        access.environment().clear();
        access.environment().putAll(consumer.environment());
        int source = command.indexOf("examples/provider-sdk/RegisterProvider.java");
        command.set(source,"tests/packaging/SdkAccessCheck.java");
        command.set(source+3,document.toString());
        command.set(source+4,id.toString());
        command.set(source+5,cases);
        for (String identity : cases.split(",")) {
            String client = switch (identity) {
                case "FOREIGN" -> "two-client";
                case "UNKNOWN" -> "unknown-client";
                case "LOCAL" -> "reader-client";
                default -> domain+"-client";
            };
            access.environment().put("SDK_TOKEN_"+identity,token(key,client,domain,
                    identity.equals("SCOPE") ? "registration:read" : scopes));
        }
        if (access.inheritIO().start().waitFor()!=0) throw new AssertionError("SDK access check failed");
    }
}
