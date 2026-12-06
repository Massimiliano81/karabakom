// SPDX-License-Identifier: Apache-2.0
import com.google.gson.*;
import java.net.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;
import org.karabakom.integration.*;
import org.karabakom.persistence.EnterpriseKnowledgeStore;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registration.RegistrationService;
import org.karabakom.setup.Installation;

/** Creates two independent, pending imports for a packaged discovery rehearsal.
 * The private pipe carries the owner credential. Inspection emits original bytes only to the local
 * qualification process, which captures output and reports digests rather than payloads. */
class ImportPublicationSeed {
    public static void main(String[] args) throws Exception {
        Path directory = Path.of(args[0]), fixture = Path.of(args[1]);
        var oracle = JsonParser.parseString(Files.readString(fixture.resolve("oracle.json"))).getAsJsonObject();
        if (args.length > 2 && args[2].equals("inspect")) {
            inspect(directory,oracle,UUID.fromString(args[3]),args.length > 4 && args[4].equals("openapi"));
            return;
        }
        var installation = new Installation(directory);
        installation.apply();
        UUID base;
        String composition;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            base = store.current().id();
            composition = store.current().metadata().composition();
        }
        try (var service = RegistrationService.open(directory)) {
            var owner = service.authenticate(new java.io.BufferedReader(new java.io.InputStreamReader(System.in)).readLine(),
                    UUID.randomUUID());
            boolean mcp = args.length > 2 && args[2].equals("mcp");
            IntegrationAdapter adapter = mcp ? new McpCatalogAdapter() : new OpenApiAdapter();
            var source = new ImportWorkspace.Source(UUID.fromString(oracle.get("source").getAsString()),"parity",
                    new IntegrationAdapter.Format(mcp ? "mcp" : "openapi","application/json",mcp ? "2026-07-28" : "3.2.0"),adapter.identity());
            var publication = ImportPublication.attach(service,List.of(new ImportWorkspace.Assignment("owner",source)),List.of(adapter));
            var workspace = publication.workspace();
            workspace.create(owner,source);
            ImportWorkspace.Draft draft;
            UUID acquisitionAttempt=UUID.randomUUID();
            if (mcp) {
                var address=InetAddress.ofLiteral(args[3]);
                char[] password=Files.readString(Path.of(args[6])).trim().toCharArray();
                var keys=KeyStore.getInstance(Path.of(args[4]).toFile(),password);
                var trust=KeyStore.getInstance(Path.of(args[5]).toFile(),password);
                var managers=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
                managers.init(keys,password);
                var tls=SSLContext.getInstance("TLS");
                tls.init(managers.getKeyManagers(),null,null);
                Files.writeString(directory.resolve("acquisition-token"),"metadata-only-fixture");
                try (var listener=(SSLServerSocket)tls.getServerSocketFactory().createServerSocket(0,3,address)) {
                    var grant=new AcquisitionGrant(source,URI.create("https://"+args[3]+":"+listener.getLocalPort()+"/mcp"),
                            Set.of(address),new CredentialReference.Mounted(directory,"acquisition-token"),trust);
                    var served=Executors.newVirtualThreadPerTaskExecutor();
                    try {
                        var server=served.submit(()->serveCatalog(listener,fixture.getFileName().toString().equals("banking")));
                        try (var acquisition=new SecureAcquisition(workspace,List.of(grant),SecureAcquisition.Limits.defaults(),event->{})) {
                            draft=new McpCatalogAcquisition(acquisition,workspace).acquire(owner,source,null,acquisitionAttempt);
                        }
                        server.get(10,TimeUnit.SECONDS);
                    } finally { served.shutdownNow(); }
                }
                if (fixture.getFileName().toString().equals("banking")
                        && draft.result().diagnostics().stream().noneMatch(d->d.code().equals("MISSING_OUTPUT_SCHEMA")))
                    throw new AssertionError("Expected schema-less Banking tool");
            } else {
                var grant = new AcquisitionGrant(source,URI.create("https://fixture.test/doc"),
                        Set.of(InetAddress.ofLiteral("10.13.4.5")),null,null);
                try (var acquisition = new SecureAcquisition(workspace,List.of(grant),SecureAcquisition.Limits.defaults(),event -> {})) {
                    UUID member = UUID.randomUUID();
                    var input = acquisition.supplied(owner,source.id(),member,Files.readAllBytes(fixture.resolve("openapi.json")));
                    draft = workspace.submitAcquired(owner,source,null,acquisitionAttempt,"root",Map.of("root",member),Map.of("root",input));
                }
            }
            var gson = new Gson();
            var entries = new ArrayList<SemanticMappingManifest.Entry>();
            var declarations = new EnumMap<SemanticMappingManifest.Target,ImportPublication.Declaration>(SemanticMappingManifest.Target.class);
            var ids = new TreeMap<String,String>();
            oracle.getAsJsonObject("assignments").entrySet().forEach(e -> ids.put(e.getKey(),e.getValue().getAsString()));
            int positionIndex=0;
            for (var position : oracle.getAsJsonArray("positions")) {
                var row = position.getAsJsonObject();
                var selector = mcp ? switch(positionIndex) {
                    case 0 -> new SemanticMappingManifest.Selector(SemanticMappingManifest.Target.CAPABILITY,List.of("operations","lookupEntity"));
                    case 1 -> new SemanticMappingManifest.Selector(SemanticMappingManifest.Target.PARAMETER,List.of("operations","lookupEntity","inputSchema","properties","value"));
                    default -> new SemanticMappingManifest.Selector(SemanticMappingManifest.Target.OUTPUT,List.of("operations","lookupEntity","outputSchema","properties","entity"));
                } : gson.fromJson(row.get("selector"),SemanticMappingManifest.Selector.class);
                positionIndex++;
                entries.add(new SemanticMappingManifest.Entry(UUID.randomUUID(),selector,SemanticMappingManifest.Meaning.DENOTES,
                        row.get("concept").getAsString(),row.get("edition").getAsString()));
                declarations.put(selector.target(),new ImportPublication.Declaration(row.get("termKind").getAsString(),
                        row.get("ontology").getAsString(),row.get("sourceDocumentDigest").getAsString()));
            }
            var contract = new ImportPublication.Contract("REQUEST_RESPONSE","READ",mcp ? "2026-07-28" : "HTTP/1.1",true,
                    mcp ? "https://provider.example/mcp" : oracle.getAsJsonObject("supplements").get("artifactLocation").getAsString(),
                    "Application","1","lookup value","entity IRI");
            var registrations = new ArrayList<UUID>();
            for (int i=0;i<2;i++) {
                var manifest = new SemanticMappingManifest("1",UUID.randomUUID(),1,source.id(),draft.revision(),
                        draft.contentFingerprint(),composition,entries);
                var assertion = mcp && fixture.getFileName().toString().equals("banking")
                        ? workspace.mappings().manual(owner,manifest,new SemanticMappingService.OutputSupplement(
                                UUID.randomUUID(),source.id(),draft.revision(),draft.contentFingerprint(),composition,"lookupEntity",
                                "{\"type\":\"object\",\"properties\":{\"entity\":{\"type\":\"string\"}},\"required\":[\"entity\"]}"))
                        : workspace.mappings().manual(owner,manifest);
                var selected = entries.stream().map(entry -> new SemanticMappingService.Selection(
                        new SemanticMappingService.Citation(manifest.id(),1,entry.id()),assertion.fingerprint())).toList();
                var digest = publication.prepare(owner,source.id(),draft.revision(),base,composition,mcp ? "lookupEntity" : oracle.get("operationKey").getAsString(),
                        selected,ids,contract,declarations);
                var receipt = publication.submit(owner,source.id(),digest).receipt();
                if (!mcp && !receipt.digest().equals(oracle.get("packetSha256").getAsString())) throw new AssertionError("Oracle packet digest");
                registrations.add(receipt.registrationId());
            }
            System.out.println(gson.toJson(Map.of("base",base,"registrations",registrations,"composition",composition,
                    "sourceRevision",draft.revision(),"contentFingerprint",draft.contentFingerprint(),
                    "acquisitionAttempt",acquisitionAttempt)));
        }
    }

    private static void inspect(Path directory,JsonObject oracle,UUID attempt,boolean openapi) throws Exception {
        IntegrationAdapter adapter=openapi ? new OpenApiAdapter() : new McpCatalogAdapter();
        var source=new ImportWorkspace.Source(UUID.fromString(oracle.get("source").getAsString()),"parity",
                new IntegrationAdapter.Format(openapi ? "openapi" : "mcp","application/json",
                        openapi ? "3.2.0" : "2026-07-28"),adapter.identity());
        try (var service=RegistrationService.open(directory)) {
            var input=new BufferedReader(new InputStreamReader(System.in));
            var owner=service.authenticate(input.readLine(),UUID.randomUUID());
            var outsider=service.authenticate(input.readLine(),UUID.randomUUID());
            var store=service.attachImportWorkspace((security,storage)->(EnterpriseKnowledgeStore)storage);
            var workspace=ImportPublication.attach(service,List.of(new ImportWorkspace.Assignment("owner",source)),
                    List.of(adapter)).workspace();
            var receipt=workspace.receipt(owner,source.id(),attempt);
            var draft=workspace.read(owner,source.id(),receipt.revision());
            var acquisitions=new TreeMap<String,ImportWorkspace.Receipt>();
            var originals=new TreeMap<String,String>();
            for (var entry:receipt.acquisitionAttempts().entrySet())
                { acquisitions.put(entry.getKey(),workspace.receipt(owner,source.id(),entry.getValue()));
                  originals.put(entry.getKey(),Base64.getEncoder().encodeToString(
                          workspace.originalEvidence(owner,source.id(),entry.getValue()))); }
            try { workspace.read(outsider,source.id(),receipt.revision()); throw new AssertionError("Cross-owner read"); }
            catch (SecurityException expected) { }
            try { workspace.receipt(outsider,source.id(),attempt); throw new AssertionError("Cross-owner receipt"); }
            catch (SecurityException expected) { }
            System.out.println(new Gson().toJson(Map.of("draft",draft,"receipt",receipt,"acquisitions",acquisitions,
                    "originals",originals,
                    "sourceState",workspace.state(owner,source.id()),
                    "composition",store.current().metadata().composition())));
        }
    }

    private static Void serveCatalog(SSLServerSocket listener,boolean missingOutput) throws Exception {
        String tool="{\"name\":\"lookupEntity\",\"description\":\"Look up a sector entity\","
                +"\"inputSchema\":{\"type\":\"object\",\"properties\":{\"value\":{\"type\":\"string\"}},\"required\":[\"value\"]}"
                +(missingOutput ? "" : ",\"outputSchema\":{\"type\":\"object\",\"properties\":{\"entity\":{\"type\":\"string\"}},\"required\":[\"entity\"]}") +"}";
        String[] methods={"server/discover","tools/list","tools/list"};
        String[] results={"{\"supportedVersions\":[\"2026-07-28\"],\"capabilities\":{\"tools\":{}},\"ttlMs\":0,\"cacheScope\":\"private\",\"resultType\":\"complete\"}",
                "{\"tools\":[],\"nextCursor\":\"next-page\",\"ttlMs\":0,\"cacheScope\":\"private\",\"resultType\":\"complete\"}",
                "{\"tools\":["+tool+"],\"ttlMs\":0,\"cacheScope\":\"private\",\"resultType\":\"complete\"}"};
        for (int i=0;i<methods.length;i++) try (var peer=(SSLSocket)listener.accept()) {
            peer.setSoTimeout(5000);
            var input=new BufferedReader(new InputStreamReader(peer.getInputStream(),StandardCharsets.US_ASCII));
            var headers=new ArrayList<String>();
            for (String line;(line=input.readLine())!=null && !line.isEmpty();) headers.add(line);
            if (!headers.getFirst().equals("POST /mcp HTTP/1.1") || !headers.contains("Mcp-Method: "+methods[i])
                    || !headers.contains("Authorization: Bearer metadata-only-fixture")) throw new AssertionError("Unexpected acquisition request");
            int length=headers.stream().filter(h->h.startsWith("Content-Length: ")).mapToInt(h->Integer.parseInt(h.substring(16))).findFirst().orElseThrow();
            char[] body=new char[length];
            for (int count=0;count<length;) { int n=input.read(body,count,length-count); if(n<0) throw new EOFException(); count+=n; }
            var request=JsonParser.parseString(new String(body)).getAsJsonObject();
            if (!request.get("method").getAsString().equals(methods[i]) || new String(body).contains("tools/call"))
                throw new AssertionError("External tool invocation denied");
            if (i==2 && !request.getAsJsonObject("params").get("cursor").getAsString().equals("next-page"))
                throw new AssertionError("Missing bounded cursor");
            String response="{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":"+results[i]+"}";
            byte[] bytes=response.getBytes(StandardCharsets.US_ASCII);
            peer.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "+bytes.length
                    +"\r\n\r\n"+response).getBytes(StandardCharsets.US_ASCII));
        }
        return null;
    }
}
