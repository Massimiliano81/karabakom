// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.registration.RegistrationService;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.security.ResourceServer.Principal;

/** Bounded HTTP-facing adapter for the existing owner-authorized import application services.
 * It owns the acquisition transport but no source, mapping or publication state. */
public final class IntegrationManagement implements RegistrationService.IntegrationRoutes {
    private static final Gson JSON = new Gson();
    private static final String PREFIX = "/api/v1/integrations/sources";
    private final Map<UUID,ImportWorkspace.Source> sources;
    private final Map<UUID,AcquisitionView> acquisitionViews;
    private final ImportPublication publication;
    private final SecureAcquisition acquisition;

    private IntegrationManagement(RegistrationService service, IntegrationProfile profile) {
        publication = ImportPublication.attach(service,profile.assignments(),profile.adapters());
        sources = profile.assignments().stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                assignment -> assignment.source().id(), ImportWorkspace.Assignment::source));
        acquisitionViews = profile.grants().stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                grant -> grant.source.id(), grant -> new AcquisitionView(switch (grant.source.format().sourceType()) {
                    case "mcp" -> "MCP_CATALOG";
                    case "a2a" -> "A2A_AGENT_CARD";
                    default -> "OPENAPI_DOCUMENT";
                }, grant.destination.peers.size(), grant.credential != null)));
        acquisition = new SecureAcquisition(publication.workspace(),profile.grants(),
                SecureAcquisition.Limits.defaults(),event -> {});
    }

    /** Attach the static profile to the same verifier and store as registration. */
    public static IntegrationManagement attach(RegistrationService service, IntegrationProfile profile) {
        return new IntegrationManagement(Objects.requireNonNull(service),Objects.requireNonNull(profile));
    }

    @Override public Object execute(Principal actor, String method, String path, byte[] body) {
        try { return dispatch(actor,method,path,body); }
        catch (ImportWorkspace.Rejected rejected) {
            throw new RegistrationService.IntegrationDiagnostics("NORMALIZATION_REJECTED",rejected.diagnostics());
        }
        catch (SemanticMappingService.Rejected rejected) {
            throw new RegistrationService.IntegrationDiagnostics("INVALID_SEMANTIC_ASSERTION",
                    List.of(rejected.diagnostic()));
        }
    }

    private Object dispatch(Principal actor, String method, String path, byte[] body) {
        if (path.equals(PREFIX) && method.equals("GET")) {
            var result = new ArrayList<Object>();
            for (var source : sources.values().stream().sorted(java.util.Comparator.comparing(s -> s.id().toString())).toList()) {
                try { result.add(inspect(actor,source)); }
                catch (SecurityException denied) { /* Another provider's source is not listed. */ }
            }
            return result;
        }
        if (!path.startsWith(PREFIX + "/")) throw new NoSuchElementException();
        String[] parts = path.substring(PREFIX.length()+1).split("/",-1);
        UUID id;
        try { id = UUID.fromString(parts[0]); }
        catch (IllegalArgumentException invalid) { throw new NoSuchElementException(); }
        var source = sources.get(id);
        if (source == null) throw new NoSuchElementException();
        var workspace = publication.workspace();
        if (parts.length == 1 && method.equals("GET")) return inspect(actor,source);
        if (parts.length == 2 && parts[1].equals("provision") && method.equals("POST")) {
            empty(body);
            return Map.of("created",workspace.create(actor,source).toString());
        }
        if (parts.length == 2 && parts[1].equals("acquire") && method.equals("POST")) {
            var request = parse(body,AcquisitionRequest.class);
            required(request.attempt());
            ImportWorkspace.Draft draft;
            if (source.format().sourceType().equals("mcp"))
                draft = new McpCatalogAcquisition(acquisition,workspace).acquire(actor,source,request.expected(),request.attempt());
            else if (source.format().sourceType().equals("a2a"))
                draft = new A2aCardAcquisition(acquisition,workspace).acquire(actor,source,request.expected(),request.attempt());
            else {
                UUID receipt = UUID.randomUUID();
                var document = acquisition.fetch(actor,id,receipt);
                draft = workspace.submitAcquired(actor,source,request.expected(),request.attempt(),"root",
                        Map.of("root",receipt),Map.of("root",document));
            }
            return Map.of("attempt",request.attempt(),"revision",draft.revision(),
                    "diagnostics",draft.result().diagnostics());
        }
        if (parts.length == 3 && parts[1].equals("drafts") && method.equals("GET")) {
            digest(parts[2]);
            var draft = workspace.read(actor,id,parts[2]);
            return Map.of("source",id,"revision",draft.revision(),"contentFingerprint",draft.contentFingerprint(),
                    "recorded",draft.recorded(),"metadata",draft.result().candidate(),
                    "diagnostics",draft.result().diagnostics());
        }
        if (parts.length == 3 && parts[1].equals("receipts") && method.equals("GET")) {
            UUID attempt;
            try { attempt = UUID.fromString(parts[2]); }
            catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("INVALID_REFERENCE"); }
            var receipt = workspace.receipt(actor,id,attempt);
            return new ReceiptView(receipt.attempt(),receipt.revision(),receipt.contentFingerprint(),
                    receipt.diagnostics(),receipt.members(),receipt.acquisitionAttempts(),
                    receipt.acquisition() == null ? Map.of() : Map.of(
                            "operation",receipt.acquisition().operation(),"recorded",receipt.acquisition().recorded(),
                            "evidence",receipt.acquisition().evidence()));
        }
        if (parts.length == 3 && parts[1].equals("mappings") && parts[2].equals("proposals") && method.equals("POST")) {
            var request = parse(body,ProposalRequest.class);
            digest(request.revision());
            var selectors = copyList(request.selectors(),"INVALID_SELECTOR");
            if (selectors.isEmpty() || selectors.size() > 6) throw new IllegalArgumentException("INVALID_SELECTOR");
            var result = workspace.mappings().match(actor,id,request.revision(),selectors);
            return new ProposalView(result.policy(),result.composition(),result.decisions(),result.summary(),
                    result.artifact() == null ? null : mapping(result.artifact()));
        }
        if (parts.length == 3 && parts[1].equals("mappings") && parts[2].equals("assertions") && method.equals("POST")) {
            var manifest = SemanticMappingManifest.parse("application/json",utf8(body));
            if (!id.equals(manifest.source())) throw new SecurityException("RESOURCE_DENIED");
            return mapping(workspace.mappings().manual(actor,manifest));
        }
        if (parts.length == 2 && parts[1].equals("intents") && method.equals("POST")) {
            var request = parse(body,PrepareRequest.class);
            required(request.revision()); required(request.base()); required(request.composition());
            required(request.operation()); required(request.selections()); required(request.identities());
            required(request.contract()); required(request.declarations());
            String digest = publication.prepare(actor,id,request.revision(),request.base(),request.composition(),
                    request.operation(),copyList(request.selections(),"MALFORMED_REQUEST"),
                    copyMap(request.identities()),request.contract(),copyMap(request.declarations()));
            return Map.of("intent",digest);
        }
        if (parts.length == 3 && parts[1].equals("intents") && method.equals("GET"))
            return publication.status(actor,id,digest(parts[2])).orElseThrow(NoSuchElementException::new);
        if (parts.length == 4 && parts[1].equals("intents") && parts[3].equals("submit") && method.equals("POST")) {
            empty(body);
            return publication.submit(actor,id,digest(parts[2]));
        }
        throw new NoSuchElementException();
    }

    private Object inspect(Principal actor, ImportWorkspace.Source source) {
        var workspace = publication.workspace();
        workspace.owner(actor,Operation.IMPORT_READ,source.id()).get();
        ImportStorage.SourceState state;
        try { state = workspace.state(actor,source.id()); }
        catch (NoSuchElementException absent) { state = null; }
        return new SourceView(source.id(),source.configuration(),source.format(),source.adapter(),
                acquisitionViews.get(source.id()),
                state == null ? null : state.created(), state == null ? null : state.head());
    }

    /** Bounded public view of installation-approved private source metadata. */
    public record SourceView(UUID id, String configuration, IntegrationAdapter.Format format,
            IntegrationAdapter.Identity adapter, AcquisitionView acquisition, String created, String head) {}
    /** Safe acquisition profile facts, without origin, peer addresses or credential reference. */
    public record AcquisitionView(String operation, int allowedPeerCount, boolean credentialConfigured) {}
    /** Safe receipt projection with member receipt identities for acquired bundles. */
    public record ReceiptView(UUID attempt, String revision, String contentFingerprint,
            List<IntegrationAdapter.Diagnostic> diagnostics, Map<String,String> members,
            Map<String,UUID> acquisitionAttempts, Object acquisition) {}
    /** Owner-visible mapping facts without persistence or principal internals. */
    public record MappingView(SemanticMappingManifest manifest, String fingerprint,
            SemanticMappingService.Origin origin, List<SemanticMappingService.Finding> findings) {}
    /** Deterministic proposal evidence for one exact source revision. */
    public record ProposalView(String policy, String composition, List<DeterministicMatching.Decision> decisions,
            DeterministicMatching.Summary summary, MappingView artifact) {}
    private record AcquisitionRequest(String expected, UUID attempt) {}
    private record ProposalRequest(String revision, List<SemanticMappingManifest.Selector> selectors) {}
    private record PrepareRequest(String revision, UUID base, String composition, String operation,
            List<SemanticMappingService.Selection> selections, Map<String,String> identities,
            ImportPublication.Contract contract, Map<SemanticMappingManifest.Target,ImportPublication.Declaration> declarations) {}

    private static <T> T parse(byte[] body, Class<T> type) {
        if (body.length == 0) throw new IllegalArgumentException("MALFORMED_REQUEST");
        try {
            JsonObject object = JSON.toJsonTree(new OpenApiInput().read("application/json",utf8(body))).getAsJsonObject();
            Set<String> allowed = switch (type.getSimpleName()) {
                case "AcquisitionRequest" -> Set.of("expected","attempt");
                case "ProposalRequest" -> Set.of("revision","selectors");
                default -> Set.of("revision","base","composition","operation","selections","identities","contract","declarations");
            };
            if (!allowed.containsAll(object.keySet())) throw new IllegalArgumentException();
            return Objects.requireNonNull(JSON.fromJson(object,type));
        } catch (RuntimeException invalid) { throw new IllegalArgumentException("MALFORMED_REQUEST"); }
    }

    private static void empty(byte[] body) {
        if (body.length != 0 && !"{}".equals(utf8(body)))
            throw new IllegalArgumentException("MALFORMED_REQUEST");
    }

    private static String utf8(byte[] body) {
        try { return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString(); }
        catch (CharacterCodingException invalid) { throw new IllegalArgumentException("MALFORMED_REQUEST"); }
    }

    private static String digest(String value) {
        if (value == null || !value.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("INVALID_REVISION");
        return value;
    }

    private static <T> T required(T value) {
        if (value == null) throw new IllegalArgumentException("MALFORMED_REQUEST");
        return value;
    }

    private static <T> List<T> copyList(List<T> value, String code) {
        if (value == null) throw new IllegalArgumentException(code);
        try { return List.copyOf(value); }
        catch (NullPointerException invalid) { throw new IllegalArgumentException(code); }
    }

    private static <K,V> Map<K,V> copyMap(Map<K,V> value) {
        if (value == null) throw new IllegalArgumentException("MALFORMED_REQUEST");
        try { return Map.copyOf(value); }
        catch (NullPointerException invalid) { throw new IllegalArgumentException("MALFORMED_REQUEST"); }
    }

    private static MappingView mapping(SemanticMappingService.Candidate candidate) {
        return new MappingView(candidate.manifest(),candidate.fingerprint(),candidate.origin(),candidate.findings());
    }

    @Override public void close() { acquisition.close(); }
}
