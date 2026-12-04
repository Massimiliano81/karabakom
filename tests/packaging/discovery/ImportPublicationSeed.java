// SPDX-License-Identifier: Apache-2.0
import com.google.gson.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import org.karabakom.integration.*;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registration.RegistrationService;
import org.karabakom.setup.Installation;

/** Creates two independent, pending imports for a packaged discovery rehearsal.
 * The private pipe carries the owner credential. The output contains receipt identities only. */
class ImportPublicationSeed {
    public static void main(String[] args) throws Exception {
        Path directory = Path.of(args[0]), fixture = Path.of(args[1]);
        var oracle = JsonParser.parseString(Files.readString(fixture.resolve("oracle.json"))).getAsJsonObject();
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
            var adapter = new OpenApiAdapter();
            var source = new ImportWorkspace.Source(UUID.fromString(oracle.get("source").getAsString()),"parity",
                    new IntegrationAdapter.Format("openapi","application/json","3.2.0"),adapter.identity());
            var publication = ImportPublication.attach(service,List.of(new ImportWorkspace.Assignment("owner",source)),List.of(adapter));
            var workspace = publication.workspace();
            workspace.create(owner,source);
            var grant = new AcquisitionGrant(source,URI.create("https://fixture.test/doc"),
                    Set.of(InetAddress.ofLiteral("10.13.4.5")),null,null);
            ImportWorkspace.Draft draft;
            try (var acquisition = new SecureAcquisition(workspace,List.of(grant),SecureAcquisition.Limits.defaults(),event -> {})) {
                UUID member = UUID.randomUUID();
                var input = acquisition.supplied(owner,source.id(),member,Files.readAllBytes(fixture.resolve("openapi.json")));
                draft = workspace.submitAcquired(owner,source,null,UUID.randomUUID(),"root",Map.of("root",member),Map.of("root",input));
            }
            var gson = new Gson();
            var entries = new ArrayList<SemanticMappingManifest.Entry>();
            var declarations = new EnumMap<SemanticMappingManifest.Target,ImportPublication.Declaration>(SemanticMappingManifest.Target.class);
            var ids = new TreeMap<String,String>();
            oracle.getAsJsonObject("assignments").entrySet().forEach(e -> ids.put(e.getKey(),e.getValue().getAsString()));
            for (var position : oracle.getAsJsonArray("positions")) {
                var row = position.getAsJsonObject();
                var selector = gson.fromJson(row.get("selector"),SemanticMappingManifest.Selector.class);
                entries.add(new SemanticMappingManifest.Entry(UUID.randomUUID(),selector,SemanticMappingManifest.Meaning.DENOTES,
                        row.get("concept").getAsString(),row.get("edition").getAsString()));
                declarations.put(selector.target(),new ImportPublication.Declaration(row.get("termKind").getAsString(),
                        row.get("ontology").getAsString(),row.get("sourceDocumentDigest").getAsString()));
            }
            var contract = new ImportPublication.Contract("REQUEST_RESPONSE","READ","HTTP/1.1",true,
                    oracle.getAsJsonObject("supplements").get("artifactLocation").getAsString(),"Application","1","lookup value","entity IRI");
            var registrations = new ArrayList<UUID>();
            for (int i=0;i<2;i++) {
                var manifest = new SemanticMappingManifest("1",UUID.randomUUID(),1,source.id(),draft.revision(),
                        draft.contentFingerprint(),composition,entries);
                var assertion = workspace.mappings().manual(owner,manifest);
                var selected = entries.stream().map(entry -> new SemanticMappingService.Selection(
                        new SemanticMappingService.Citation(manifest.id(),1,entry.id()),assertion.fingerprint())).toList();
                var digest = publication.prepare(owner,source.id(),draft.revision(),base,composition,oracle.get("operationKey").getAsString(),
                        selected,ids,contract,declarations);
                var receipt = publication.submit(owner,source.id(),digest).receipt();
                if (!receipt.digest().equals(oracle.get("packetSha256").getAsString())) throw new AssertionError("Oracle packet digest");
                registrations.add(receipt.registrationId());
            }
            System.out.println(gson.toJson(Map.of("base",base,"registrations",registrations,"composition",composition)));
        }
    }
}
