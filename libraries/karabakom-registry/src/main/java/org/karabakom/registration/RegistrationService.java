// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Files;
import java.net.URI;
import java.net.InetAddress;
import java.security.*;
import java.util.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.riot.RiotException;
import org.karabakom.engine.validation.ValidationOptions;
import org.karabakom.persistence.*;
import org.karabakom.integration.*;
import org.karabakom.registry.acquisition.AuthorizedAcquisition;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.setup.Installation;

/** Transport-independent service for an explicitly opened, administrator-owned installation.
 * The verified caller and original byte array are bound to a private request copy. Local
 * assignments are immutable until restart. The store compares the inspected snapshot in
 * its write transaction and the verifier checks principal lifetime again before commit. */
public final class RegistrationService implements AutoCloseable {
    private final ResourceServer security;
    private final EnterpriseKnowledgeStore store;
    private final RegistrationInbox inbox;
    private final RegistryJournal journal;
    private final Map<String,String> owners;
    private final SubmissionPolicy policy;
    private final String registryPolicy;
    private final JsonObject context;
    private final boolean ownsStore;
    private final Map<UUID,String> technicalOwners;
    private final Map<UUID,String> technicalResources;
    private final Map<UUID,String> technicalPins;
    private final Map<UUID,AcquisitionGrant> acquisitionGrants;

    /** Safe receipt projection. Raw bytes and principal metadata remain internal. */
    public record Receipt(UUID registrationId, String status, String provider, String composition,
            String digest, String received, String location, String remediationReason, UUID publicationDecision) {
        /** Ordinary receipts contain no remediation text. */
        public Receipt(UUID registrationId, String status, String provider, String composition,
                String digest, String received, String location) {
            this(registrationId, status, provider, composition, digest, received, location, null, null);
        }
    }
    /** Bind owner-authored publication intent to an admitted receipt without granting reviewer authority. */
    public void declare(ResourceServer.Principal principal, UUID id, String effect, UUID predecessorRegistration,
            UUID predecessorPublication, UUID correctionOf, UUID correlation) {
        var intent = new RegistryJournal.Intent(effect,predecessorRegistration,predecessorPublication,correctionOf,
                principal.issuer()+" "+principal.client()+" "+principal.subject());
        String owner = provider(principal,Operation.CREATE,correlation);
        var admitted = inbox.envelope(id).filter(e -> owner.equals(e.provider())
                && principal.issuer().equals(e.issuer()) && principal.client().equals(e.client())).orElseThrow();
        Runnable authorize = () -> {
            if (!provider(principal, Operation.CREATE, correlation).equals(admitted.provider()))
                throw new SecurityException("RESOURCE_DENIED");
            if (!"NATIVE".equals(admitted.origin())) provider(principal, Operation.IMPORT_WRITE, correlation);
        };
        authorize.run();
        journal.declare(id, intent, authorize);
    }

    /** Result of an initial submit or an authenticated retry. */
    public record Submission(boolean created, Receipt receipt) {}
    /** Open an existing verified installation without creating or publishing knowledge. */
    public static RegistrationService open(Path directory) throws IOException {
        var installation = new Installation(directory);
        var security = ResourceServer.open(directory.resolve("karabakom.yaml"));
        security.requireVerificationKeys();
        var owners = installation.registrationAssignments();
        var store = Tdb2KnowledgeStore.openOwned(installation);
        try {
            HumanAuthorizationBinding.bind(security, store);
            return new RegistrationService(installation, security, store, store, store, owners, true);
        }
        catch (IOException | RuntimeException | Error failure) {
            try {
                while (true) {
                    try { store.close(); break; }
                    catch (IOException pending) {
                        if (!"PERSISTENCE_CLOSE_TIMEOUT".equals(pending.getMessage())) throw pending;
                    }
                }
            } catch (IOException | RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    /** Borrows verified application capabilities; the caller retains sole store ownership. */
    public RegistrationService(Installation installation, ResourceServer security, EnterpriseKnowledgeStore store,
            RegistrationInbox inbox, RegistryJournal journal, Map<String,String> owners) throws IOException {
        this(installation, security, store, inbox, journal, owners, false);
    }

    private RegistrationService(Installation installation, ResourceServer security, EnterpriseKnowledgeStore store,
            RegistrationInbox inbox, RegistryJournal journal, Map<String,String> owners, boolean ownsStore) throws IOException {
        this(security, store, inbox, journal, Map.copyOf(owners), new SubmissionPolicy(),
                registrationContext(installation,store), ownsStore, installation.technicalSourceOwners(),
                installation.technicalSourceResources(), installation.technicalSourcePins(), acquisitionGrants(installation));
        if (!store.current().metadata().composition().equals(context.get("composition").getAsString()))
            throw new IllegalStateException("COMPOSITION_MISMATCH");
    }

    private static JsonObject registrationContext(Installation installation,EnterpriseKnowledgeStore store) throws IOException {
        var lock = JsonParser.parseString(store.registrationLock(installation.show())).getAsJsonObject();
        var context = new JsonObject();
        context.addProperty("contractVersion", "1");
        context.addProperty("composition", lock.get("compositionIdentity").getAsString());
        context.add("entryPoints", lock.get("entryPoints").deepCopy());
        var releases = new JsonObject();
        lock.getAsJsonObject("distributions").entrySet().forEach(entry ->
                releases.add(entry.getKey(), entry.getValue().getAsJsonObject().get("coordinates").deepCopy()));
        context.add("coordinates", releases);
        context.addProperty("mediaType", SubmissionPolicy.MEDIA);
        context.addProperty("maxBytes", SubmissionPolicy.MAX_BYTES);
        context.addProperty("maxQuads", SubmissionPolicy.MAX_QUADS);
        context.addProperty("description", "Closed named-graph description with explicit resource types and a resource revision");
        return context;
    }

    ResourceServer verifier() { return security; }

    private RegistrationService(ResourceServer security, EnterpriseKnowledgeStore store, RegistrationInbox inbox,
            RegistryJournal journal, Map<String,String> owners,
            SubmissionPolicy policy, JsonObject context, boolean ownsStore,
            Map<UUID,String> technicalOwners, Map<UUID,String> technicalResources, Map<UUID,String> technicalPins,
            Map<UUID,AcquisitionGrant> acquisitionGrants) {
        this.security = security;
        this.store = store;
        this.inbox = inbox;
        this.journal = journal;
        this.owners = owners;
        this.registryPolicy = installationPolicyIdentity(security, owners, store.validationOptions());
        this.policy = policy;
        this.context = context;
        this.ownsStore = ownsStore;
        this.technicalOwners = Map.copyOf(technicalOwners);
        this.technicalResources = Map.copyOf(technicalResources);
        this.technicalPins = Map.copyOf(technicalPins);
        this.acquisitionGrants = Map.copyOf(acquisitionGrants);
    }

    private static Map<UUID,AcquisitionGrant> acquisitionGrants(Installation installation) throws IOException {
        Path config = installation.acquisitionSourcesFile();
        if (!Files.exists(config)) return Map.of();
        var root = JsonParser.parseString(Files.readString(config)).getAsJsonObject();
        if (!root.keySet().equals(Set.of("sources"))) throw new IllegalArgumentException("INVALID_ACQUISITION_CONFIGURATION");
        var grants = new HashMap<UUID,AcquisitionGrant>();
        for (var item : root.getAsJsonArray("sources")) {
            var entry = item.getAsJsonObject();
            if (!Set.of("source", "destination", "peers", "trustCertificate", "credentialEnvironment")
                    .containsAll(entry.keySet()) || !entry.has("source") || !entry.has("destination")
                    || !entry.has("peers")) throw new IllegalArgumentException("INVALID_ACQUISITION_CONFIGURATION");
            var source = new com.google.gson.Gson().fromJson(entry.get("source"), ContractSource.class);
            if ("a2a".equals(source.format().sourceType())
                    && !"/.well-known/agent-card.json".equals(
                            URI.create(entry.get("destination").getAsString()).getRawPath()))
                throw new IllegalArgumentException("INVALID_ACQUISITION_CONFIGURATION");
            var peers = new HashSet<InetAddress>();
            for (var peer : entry.getAsJsonArray("peers")) peers.add(InetAddress.ofLiteral(peer.getAsString()));
            java.security.KeyStore trust = null;
            String certificateDigest = "platform";
            if (entry.has("trustCertificate")) {
                Path directory = config.toAbsolutePath().normalize().getParent();
                Path file = directory.resolve(entry.get("trustCertificate").getAsString()).normalize();
                if (!file.startsWith(directory))
                    throw new IllegalArgumentException("INVALID_ACQUISITION_CONFIGURATION");
                certificateDigest = sha256(Files.readAllBytes(file));
                try (var input = Files.newInputStream(file)) {
                    var certificate = java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(input);
                    trust = java.security.KeyStore.getInstance(java.security.KeyStore.getDefaultType());
                    trust.load(null, null);
                    trust.setCertificateEntry("source", certificate);
                } catch (java.security.GeneralSecurityException invalid) {
                    throw new IOException("Invalid acquisition trust certificate", invalid);
                }
            }
            CredentialReference credential = entry.has("credentialEnvironment")
                    ? new CredentialReference.Environment(entry.get("credentialEnvironment").getAsString()) : null;
            String destination = entry.get("destination").getAsString();
            String peerIdentity = peers.stream().map(InetAddress::getHostAddress).sorted()
                    .collect(java.util.stream.Collectors.joining(","));
            String policyIdentity = sha256(String.join("\n", destination, peerIdentity, certificateDigest,
                    credential == null ? "" : ((CredentialReference.Environment) credential).name())
                    .getBytes(StandardCharsets.UTF_8));
            if (!policyIdentity.equals(source.acquisitionPolicyDigest()))
                throw new IllegalArgumentException("ACQUISITION_POLICY_MISMATCH");
            var grant = new AcquisitionGrant(source, URI.create(destination),
                    peers, credential, trust);
            if (grants.putIfAbsent(source.id(), grant) != null)
                throw new IllegalArgumentException("DUPLICATE_ACQUISITION_SOURCE");
        }
        return Map.copyOf(grants);
    }

    /** Bind administrative grants to the pinned validator implementation and its processing limits.
     * Each plan separately binds the installation lock, including the selected profile resources. */
    public static String publicationPolicyIdentity(ResourceServer verifier, Map<String,String> owners) {
        return installationPolicyIdentity(verifier, owners, ValidationOptions.defaults());
    }

    /** Global policy for the verified installation. */
    public static String installationPolicyIdentity(ResourceServer verifier, Map<String,String> owners,
            ValidationOptions options) {
        return validatorIdentity(verifier.registryPolicyIdentity(owners), options);
    }

    /** Qualification identity scoped to its submitting provider and shared application policy. */
    public static String publicationPolicyIdentity(ResourceServer verifier, Map<String,String> owners,
            String providerClient) {
        return publicationPolicyIdentity(verifier, owners, providerClient, ValidationOptions.defaults());
    }

    /** Provider-scoped policy for the verified installation. */
    public static String publicationPolicyIdentity(ResourceServer verifier, Map<String,String> owners,
            String providerClient, ValidationOptions options) {
        return validatorIdentity(verifier.registryPublicationPolicyIdentity(owners, providerClient), options);
    }

    private static String validatorIdentity(String policy, ValidationOptions options) {
        String context = String.join("\n", policy, org.apache.jena.Jena.VERSION, options.toString());
        return sha256(context.getBytes(StandardCharsets.UTF_8));
    }

    /** Trusted assembly hook. The registration process retains sole ownership of the store. */
    public Management attach(ManagementFactory factory) {
        return factory.create(security, store, owners);
    }

    /** Attach a runtime adapter to the same process-owned persistence and security context. */
    RuntimeRoutes attach(RuntimeFactory factory) { return factory.create(security,store,owners); }

    /** Trusted assembly callback invoked only for direct HTTPS deployments. */
    public interface RuntimeFactory {
        RuntimeRoutes create(ResourceServer verifier, EnterpriseKnowledgeStore store, Map<String,String> owners);
    }

    /** Authenticated operational extension of the shared bounded listener. */
    public interface RuntimeRoutes extends AutoCloseable {
        /** Maximum registration envelope size. */
        int requestBytes();
        /** Reject when the runtime workload budget is exhausted. */
        boolean admit(String method,boolean newWindow);
        /** Dispatch one bounded request. */
        Object execute(ResourceServer.Principal caller,String method,String path,String generation,byte[] body,UUID correlation);
        @Override void close();
    }

    /** Optional consumer search extension on the same HTTPS assembly. Requests have a
     * separate concurrency and rate budget. Implementations authorize resource visibility. */
    public interface DiscoveryRoutes {
        /** Maximum simultaneous discovery handlers. */
        int concurrency();
        /** Maximum UTF-8 bytes accepted by the structured request decoder. */
        int discoveryBytes();
        /** Independently authorized semantic inspection using the same workload controls. */
        default Object explore(String operation, ResourceServer.Principal caller, byte[] body, UUID correlation) {
            throw new UnsupportedOperationException();
        }
        /** Search authorized published descriptions using a bounded structured request. */
        Object search(ResourceServer.Principal caller, byte[] body, UUID correlation);
    }

    /** Construct a management adapter over the same verified installation and startup grants. */
    public interface ManagementFactory {
        Management create(ResourceServer verifier, EnterpriseKnowledgeStore store, Map<String,String> owners);
    }

    /** Dispatch a bounded management request after transport authentication. */
    public interface Management {
        /** Check for recoverable work without changing a replayed receipt. */
        default void resumeNative(ResourceServer.Principal provider, UUID registration, UUID correlation) {}

        /** Resume private Native qualification after authenticated intake or exact replay. */
        default String qualifyNative(ResourceServer.Principal provider, UUID registration, UUID correlation) {
            return "ADMITTED";
        }
        /** Resume qualification of an admitted technical registration. */
        default String qualifyTechnical(ResourceServer.Principal provider, UUID registration, UUID correlation) {
            return "ADMITTED";
        }
        /** Read a bounded pending page or one selected private section. */
        default Object approvals(ResourceServer.Principal caller, Map<String,String> request, UUID correlation,
                ProviderReadBudget budget) {
            throw new java.util.NoSuchElementException();
        }
        default Object editCatalog(ResourceServer.Principal caller, Map<String,String> request, UUID correlation) {
            throw new java.util.NoSuchElementException();
        }
        default Object synonyms(ResourceServer.Principal caller, Map<String,String> request, UUID correlation) {
            throw new java.util.NoSuchElementException();
        }
        default Object triage(ResourceServer.Principal caller, UUID receipt, Map<String,String> request, UUID correlation) {
            throw new java.util.NoSuchElementException();
        }
        /** Independently reject one complete, pinned proposal. */
        default Object rejectQualification(ResourceServer.Principal caller, UUID registration, UUID revision,
                String digest, String reason, UUID correlation) {
            throw new java.util.NoSuchElementException();
        }
        /** Confirm one complete Native association under an independent human identity. */
        default Object confirmNative(ResourceServer.Principal reviewer, UUID registration,
                UUID qualification, String associationDigest, UUID correlation) {
            throw new java.util.NoSuchElementException();
        }
        /** Confirm after a complete, pinned assisted proposal traversal by this reviewer.
         * Implementations lacking provenance support must refuse the command. */
        default Object confirmAssisted(ResourceServer.Principal reviewer, UUID registration,
                UUID qualification, String associationDigest, UUID predecessorRegistration,
                UUID predecessorPublication, UUID inspection, UUID correlation) {
            throw new java.util.NoSuchElementException();
        }
        /** Confirm an explicit predecessor together with the successor association. */
        default Object confirmReplacing(ResourceServer.Principal reviewer, UUID registration,
                UUID qualification, String associationDigest, UUID predecessorRegistration,
                UUID predecessorPublication, UUID correlation) {
            throw new java.util.NoSuchElementException();
        }
        /** Dispatch authenticated semantic review requests when installed by the registry. */
        default Object review(ResourceServer.Principal principal, String action, Map<String,String> request, UUID correlation) {
            throw new java.util.NoSuchElementException();
        }
        /** Dispatch authenticated authority operations within the registry owner. */
        default Object authority(ResourceServer.Principal principal,String action,Map<String,String> request,UUID correlation) {
            throw new java.util.NoSuchElementException();
        }
        /** Handle a targeted resource withdrawal with its explicit rationale. */
        Object withdraw(ResourceServer.Principal principal, UUID registration, String offering, String reason, UUID correlation);
        /** Confirm the complete imported binding membership to withdraw from one pinned snapshot. */
        default Object withdrawImported(ResourceServer.Principal principal, UUID registration, UUID base,
                Set<String> confirmed, String reason, UUID correlation) { throw new NoSuchElementException(); }

        /** Dispatch registration inspection and plan-bound actions. */
        Object execute(ResourceServer.Principal principal, Operation operation, UUID registration, String plan, UUID correlation);
    }

    /** Authenticate one bearer credential without retaining it. */
    public ResourceServer.Principal authenticate(String token, UUID correlation) {
        return security.authenticate(token, correlation);
    }

    ResourceServer.Principal authenticate(String token, UUID correlation, boolean auditSuccess) {
        return security.authenticate(token,correlation,auditSuccess);
    }

    String provider(ResourceServer.Principal principal, Operation operation, UUID correlation) {
        return security.provider(principal, operation, correlation).orElseThrow(() -> new SecurityException("INSUFFICIENT_PERMISSION"));
    }

    /** Inspect the safe installation-specific contract after checking current permissions. */
    public JsonObject context(ResourceServer.Principal principal, UUID correlation) {
        provider(principal, Operation.READ_CONTEXT, correlation);
        store.current();
        return context.deepCopy();
    }

    private String privateStatus(RegistryJournal.Qualification qualification) {
        return "PENDING_CONFIRMATION".equals(qualification.state())
                && journal.previouslyRejected(qualification,new ProviderReadBudget())
                ? "REJECTED_DUPLICATE" : "PRIVATE_QUALIFICATION";
    }

    /** Read historical offering identities for the exact submitting principal. The view
     * is paged without loading assessment evidence and never conveys publication rights. */
    public RegistryJournal.Remediation remediation(ResourceServer.Principal principal, UUID id, UUID generation,
            int offset, String offering, UUID correlation) {
        var page = offerings(principal,id,offset == 0 ? null : generation,offset,correlation);
        if (!generation.equals(page.generation())) throw new IllegalStateException("REFRESH_REQUIRED");
        var item = page.items().stream().filter(m -> m.offeringId().equals(offering)).findFirst().orElseThrow();
        return journal.changeRequest(new RegistryJournal.TriagePin(id,generation,offset,offering,
                item.revisionId(),item.assessmentId())).orElseThrow();
    }

    public RegistryJournal.OfferingPage offerings(ResourceServer.Principal principal, UUID id,
            UUID generation, int offset, UUID correlation) {
        String owner = provider(principal, Operation.READ_RECEIPT, correlation);
        var receipt = inbox.envelope(id).orElseThrow();
        if (!owner.equals(receipt.provider()) || !principal.issuer().equals(receipt.issuer())
                || !principal.client().equals(receipt.client()) || !principal.subject().equals(receipt.subject()))
            throw new NoSuchElementException();
        boolean nativeReceipt = "NATIVE".equals(receipt.origin());
        if (!nativeReceipt) {
            var entry = inbox.technical(id).orElseThrow().registration();
            if (!owner.equals(technicalOwners.get(entry.source())) || !owner.equals(owners.get(entry.resource()))
                    || !entry.resource().equals(technicalResources.get(entry.source()))
                    || !sha256(entry.configuration().getBytes(StandardCharsets.UTF_8)).equals(technicalPins.get(entry.source())))
                throw new NoSuchElementException();
            provider(principal, Operation.IMPORT_READ, correlation);
            security.requireImporter(receipt.issuer(), receipt.client(), owner, Set.of(entry.resource()));
        }
        var page = journal.offeringPage(id, generation, offset);
        if (nativeReceipt) {
            var scope = new TreeSet<String>();
            for (var item : page.items()) {
                if (!owner.equals(owners.get(item.selector()))) throw new NoSuchElementException();
                scope.add(item.selector());
            }
            security.requireSubmitter(receipt.issuer(), receipt.client(), owner, scope);
        }
        return page;
    }

    /** Return the same absence result for a missing receipt or another provider's receipt. */
    public Optional<Receipt> status(ResourceServer.Principal principal, UUID id, UUID correlation) {
        return receiptStatus(principal,id,correlation).map(receipt -> {
            if (receipt.publicationDecision() == null || journal.reviewSelector(id).isEmpty()
                    || journal.publicationCurrent(id,receipt.publicationDecision(),
                            System.nanoTime() + java.time.Duration.ofSeconds(2).toNanos())) return receipt;
            return new Receipt(id,journal.superseded(id) ? "SUPERSEDED" : "WITHDRAWN",receipt.provider(),
                    receipt.composition(),receipt.digest(),receipt.received(),receipt.location(),null,null);
        });
    }

    private Optional<Receipt> receiptStatus(ResourceServer.Principal principal, UUID id, UUID correlation) {
        String provider = provider(principal, Operation.READ_RECEIPT, correlation);
        var technical = inbox.technical(id);
        if (technical.isPresent()) {
            var admitted = technical.get();
            var entry = admitted.registration();
            if (!entry.provider().equals(provider) || !entry.issuer().equals(principal.issuer())
                    || !provider.equals(technicalOwners.get(entry.source()))) return Optional.empty();
            provider(principal, Operation.IMPORT_READ, correlation);
            var latest = journal.latest(id);
            var outcome = latest.filter(d -> Set.of("PUBLISHED","REJECTED").contains(d.state()))
                    .map(RegistryJournal.Decision::state).orElseGet(() -> journal.qualification(id)
                            .map(this::privateStatus).orElse("ADMITTED"));
            return Optional.of(new Receipt(id, outcome, provider, entry.composition(), entry.digest(),
                    admitted.received().toString(), "/api/v1/registrations/" + id,
                    outcome.equals("REJECTED") ? journal.remediation(id).orElse(null) : null,
                    latest.filter(d -> d.state().equals("PUBLISHED")).map(RegistryJournal.Decision::id).orElse(null)));
        }
        return inbox.pending(id).filter(p -> p.packet().provider().equals(provider) &&
                p.packet().issuer().equals(principal.issuer())).map(p -> {
            if (p.packet().intent() != null) {
                provider(principal,Operation.IMPORT_READ,correlation);
                inbox.requireImportAccess(inbox.importIntent(principal.issuer(),provider,p.packet().intent()));
            }
            var original = receipt(p);
            var history = journal.inspect(id);
            String state = history.latest().filter(decision -> Set.of("PUBLISHED", "REJECTED")
                            .contains(decision.state()))
                    .map(RegistryJournal.Decision::state)
                    .orElseGet(() -> journal.qualification(id).map(this::privateStatus)
                            // Manual Native decisions use the global registry policy, as on submit replay.
                            .orElseGet(() -> history.state(registryPolicy)));
            return new Receipt(id,state,provider,original.composition(),original.digest(),original.received(),original.location(),
                    state.equals("REJECTED") ? journal.remediation(id).orElse(null) : null,
                    history.latest().filter(d -> d.state().equals("PUBLISHED")).map(RegistryJournal.Decision::id).orElse(null));
        });
    }

    /** Admit original provider-supplied technical evidence under its installed source assignment. */
    public Submission submitTechnical(ResourceServer.Principal principal, ContractSource source,
            UUID attempt, String revision, String key, byte[] input, UUID correlation) {
        return admitTechnical(principal, source, attempt, revision, key, input, correlation, false);
    }

    /** Acquire only from an installation-pinned source, then admit its original retained evidence. */
    public Submission acquireTechnical(ResourceServer.Principal principal, ContractSource source,
            UUID attempt, String revision, String key, UUID correlation) {
        if (source == null || attempt == null || revision == null || revision.isBlank()
                || key == null || !key.matches("[A-Za-z0-9_-]{1,96}"))
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        var grant = acquisitionGrants.get(source.id());
        if (grant == null || !grant.source().equals(source)) throw new SecurityException("RESOURCE_DENIED");
        String owner = provider(principal, Operation.CREATE, correlation);
        if (!owner.equals(technicalOwners.get(source.id()))) throw new SecurityException("RESOURCE_DENIED");
        security.requireImporter(principal.issuer(), principal.client(), owner, Set.of(technicalResources.get(source.id())));
        if (!sha256(new com.google.gson.Gson().toJson(source).getBytes(StandardCharsets.UTF_8))
                .equals(technicalPins.get(source.id()))) throw new IllegalStateException("STALE_IMPORT_CONTEXT");
        var imports = (ImportStorage) store;
        var authority = new AuthorizedAcquisition(imports, security,
                List.of(new AuthorizedAcquisition.Assignment(owner, source)));
        var previous = inbox.technicalRetry(principal.issuer(), owner, key);
        if (previous.isPresent() && previous.get().registration().attempt().equals(attempt)
                && previous.get().registration().source().equals(source.id())
                && previous.get().registration().revision().equals(revision)) {
            String operation = authority.originalReceipt(principal, source.id(), attempt).acquisition().operation();
            if (!operation.equals("mcp".equals(source.format().sourceType())
                    ? "MCP_CATALOG" : "METADATA_GET"))
                throw new IllegalStateException("ACQUISITION_PROVENANCE_MISMATCH");
            byte[] original = authority.originalEvidence(principal, source.id(), attempt);
            return admitTechnical(principal, source, attempt, revision, key, original, correlation, true);
        }
        imports.createSource(authority.owner(principal, Operation.IMPORT_WRITE, source.id()),
                source.id(), new com.google.gson.Gson().toJson(source));
        byte[] bytes;
        try (var acquisition = new SecureAcquisition(authority, List.of(grant),
                SecureAcquisition.Limits.defaults(), event -> org.slf4j.LoggerFactory
                        .getLogger("org.karabakom.security.audit").atInfo()
                        .addKeyValue("attempt", event.attempt()).addKeyValue("code", event.outcome())
                        .log("Acquisition decision"))) {
            if ("mcp".equals(source.format().sourceType())) {
                var pages = new TreeMap<String,String>();
                var attempts = new TreeMap<String,UUID>();
                UUID discovery = UUID.randomUUID();
                pages.put("discover", new String(acquisition.mcp(principal, source.id(), discovery,
                        "server/discover", null).bytes(), StandardCharsets.UTF_8));
                attempts.put("discover", discovery);
                var negotiated = JsonParser.parseString(pages.get("discover")).getAsJsonObject()
                        .getAsJsonObject("result");
                if (negotiated == null || !negotiated.has("supportedVersions")
                        || negotiated.getAsJsonArray("supportedVersions").asList().stream()
                                .noneMatch(version -> source.format().version().equals(version.getAsString()))
                        || !negotiated.has("capabilities")
                        || !negotiated.getAsJsonObject("capabilities").has("tools")
                        || !negotiated.getAsJsonObject("capabilities").get("tools").isJsonObject())
                    throw new IllegalArgumentException("UNSUPPORTED_PROTOCOL");
                String cursor = null;
                var seen = new HashSet<String>();
                for (int page = 0; page < 8; page++) {
                    UUID pageAttempt = UUID.randomUUID();
                    var document = acquisition.mcp(principal, source.id(), pageAttempt, "tools/list", cursor);
                    var name = "page" + page;
                    var body = new String(document.bytes(), StandardCharsets.UTF_8);
                    pages.put(name, body);
                    attempts.put(name, pageAttempt);
                    var result = JsonParser.parseString(body).getAsJsonObject().getAsJsonObject("result");
                    if (result == null) throw new IllegalArgumentException("INVALID_CATALOG");
                    var next = result.get("nextCursor");
                    if (next == null || next.isJsonNull()) { cursor = null; break; }
                    cursor = next.getAsString();
                    if (!seen.add(cursor)) throw new IllegalArgumentException("REPEATED_CURSOR");
                }
                if (cursor != null) throw new IllegalArgumentException("CATALOG_LIMIT");
                bytes = new com.google.gson.Gson().toJson(pages).getBytes(StandardCharsets.UTF_8);
                if (bytes.length > 65536) throw new IllegalArgumentException("DOCUMENT_LIMIT");
                authority.recordCatalog(principal, source, attempt, bytes, attempts);
            } else {
                bytes = acquisition.fetch(principal, source.id(), attempt).bytes();
            }
        }
        return admitTechnical(principal, source, attempt, revision, key, bytes, correlation, true);
    }

    private Submission admitTechnical(ResourceServer.Principal principal, ContractSource source,
            UUID attempt, String revision, String key, byte[] input, UUID correlation, boolean acquired) {
        if (source == null || attempt == null || input == null)
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        String owner = provider(principal, Operation.CREATE, correlation);
        if (!owner.equals(technicalOwners.get(source.id()))) throw new SecurityException("RESOURCE_DENIED");
        security.requireImporter(principal.issuer(), principal.client(), owner, Set.of(technicalResources.get(source.id())));
        String configuration = new com.google.gson.Gson().toJson(source);
        if (!sha256(configuration.getBytes(StandardCharsets.UTF_8)).equals(technicalPins.get(source.id())))
            throw new IllegalStateException("STALE_IMPORT_CONTEXT");
        provider(principal, Operation.IMPORT_WRITE, correlation);
        String origin = source.format().sourceType();
        IntegrationAdapter adapter = switch (origin) {
            case "openapi" -> new OpenApiAdapter("2".equals(source.adapter().version()));
            case "mcp" -> new McpCatalogAdapter();
            case "a2a" -> new A2aCardAdapter();
            default -> throw new IllegalArgumentException("UNSUPPORTED_ORIGIN");
        };
        if (!adapter.identity().equals(source.adapter()) || !adapter.formats().contains(source.format())
                || key == null || !key.matches("[A-Za-z0-9_-]{1,96}") || revision == null || revision.isBlank()
                || input.length > 65536) throw new IllegalArgumentException("MALFORMED_REQUEST");
        byte[] bytes = input.clone();
        String digest = sha256(bytes);
        String fingerprint = sha256(String.join("\n", origin, source.id().toString(),
                source.configuration(), source.format().toString(), source.adapter().toString(),
                attempt.toString(), revision, digest, store.current().metadata().composition())
                .getBytes(StandardCharsets.UTF_8));
        var previous = inbox.technicalRetry(principal.issuer(), owner, key);
        if (previous.isPresent()) {
            if (!principal.client().equals(previous.get().registration().client())
                    || !principal.subject().equals(previous.get().registration().subject()))
                throw new SecurityException("RESOURCE_DENIED");
            if (!previous.get().registration().fingerprint().equals(fingerprint))
                throw new IllegalArgumentException("IDEMPOTENCY_CONFLICT");
            var imports = (ImportStorage) store;
            var authority = new AuthorizedAcquisition(imports, security,
                    List.of(new AuthorizedAcquisition.Assignment(owner, source)));
            inbox.admitTechnical(previous.get().registration(), () -> {
                provider(principal, Operation.CREATE, correlation);
                provider(principal, Operation.IMPORT_READ, correlation);
                authority.requireConfiguration(source);
                imports.requireConfiguration(authority.owner(principal, Operation.IMPORT_READ, source.id()),
                        source.id(), previous.get().registration().configuration());
            });
            return new Submission(false, new Receipt(previous.get().id(), "ADMITTED", owner,
                    previous.get().registration().composition(), digest, previous.get().received().toString(),
                    "/api/v1/registrations/" + previous.get().id()));
        }
        var imports = (ImportStorage) store;
        var authority = new AuthorizedAcquisition(imports, security,
                List.of(new AuthorizedAcquisition.Assignment(owner, source)));
        var grant = authority.owner(principal, Operation.IMPORT_WRITE, source.id());
        imports.createSource(grant, source.id(), configuration);
        if (acquired) {
            String operation = authority.originalReceipt(principal, source.id(), attempt).acquisition().operation();
            if (!operation.equals(origin.equals("mcp") ? "MCP_CATALOG" : "METADATA_GET"))
                throw new IllegalStateException("ACQUISITION_PROVENANCE_MISMATCH");
            if (!Arrays.equals(bytes, authority.originalEvidence(principal, source.id(), attempt)))
                throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
        } else authority.recordAcquisition(principal, source, attempt,
                new SecureAcquisition.Acquisition("SUPPLIED_DOCUMENT", java.time.Instant.EPOCH.toString(),
                        new SecureAcquisition.Evidence("supplied", 0, source.format().mediaType(),
                                bytes.length, bytes.length, digest)), bytes);
        var normalized = adapter.normalizeContract(source, revision, bytes);
        if (origin.equals("openapi")) {
            var declared = JsonParser.parseString(normalized.technical().contractJson()).getAsJsonObject()
                    .getAsJsonObject("info").get("version").getAsString();
            if (!revision.equals(declared)) throw new IllegalArgumentException("INVALID_REVISION");
        } else if (origin.equals("mcp") && !revision.equals(source.format().version())
                || origin.equals("a2a") && !revision.equals(JsonParser.parseString(
                        normalized.technical().contractJson()).getAsJsonObject().get("agentVersion").getAsString()))
            throw new IllegalArgumentException("INVALID_REVISION");
        UUID base = store.current().id();
        var registration = new RegistrationInbox.TechnicalRegistration(principal.issuer(), principal.client(),
                principal.subject(), owner, origin.toUpperCase(Locale.ROOT), source.id(), technicalResources.get(source.id()),
                configuration,
                attempt, revision, digest, store.current().metadata().composition(), key, fingerprint, base, correlation);
        var result = inbox.admitTechnical(registration, () -> {
            provider(principal, Operation.CREATE, correlation);
            provider(principal, Operation.IMPORT_WRITE, correlation);
            authority.authorizeConfiguredSource(principal, source);
        });
        return new Submission(result.created(), new Receipt(result.pending().id(), "ADMITTED", owner,
                registration.composition(), digest, result.pending().received().toString(),
                "/api/v1/registrations/" + result.pending().id()));
    }

    /** Compatibility entry point for existing OpenAPI clients. */
    public Submission submitOpenApi(ResourceServer.Principal principal, ContractSource source,
            UUID attempt, String revision, String key, byte[] input, UUID correlation) {
        if (source == null || !"openapi".equals(source.format().sourceType()))
            throw new IllegalArgumentException("UNSUPPORTED_ORIGIN");
        return submitTechnical(principal, source, attempt, revision, key, input, correlation);
    }

    /** Retain one provider-authorized structured skill supplement for an admitted Agent Card. */
    public UUID supplementA2a(ResourceServer.Principal principal, UUID registration, String skillId,
            UUID supplementAttempt, byte[] input, UUID correlation) {
        return supplementTechnical(principal, registration, "A2A", skillId, supplementAttempt, input, correlation);
    }

    /** Private application boundary for an owner-supplied missing MCP output schema. */
    public String supplementMcp(ResourceServer.Principal principal, UUID registration,
            String toolIdentity, UUID supplementAttempt, byte[] input, UUID correlation) {
        return supplementMcp(principal, registration, toolIdentity, supplementAttempt, input, correlation,
                attach((ManagementFactory)org.karabakom.registry.SemanticRegistry::new));
    }

    String supplementMcp(ResourceServer.Principal principal, UUID registration, String toolIdentity,
            UUID supplementAttempt, byte[] input, UUID correlation, Management management) {
        supplementTechnical(principal, registration, "MCP", toolIdentity, supplementAttempt, input, correlation);
        return management.qualifyTechnical(principal, registration, correlation);
    }

    private UUID supplementTechnical(ResourceServer.Principal principal, UUID registration, String origin,
            String skillId, UUID supplementAttempt, byte[] input, UUID correlation) {
        if (registration == null || supplementAttempt == null || input == null || input.length > 65536)
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        var admitted = inbox.requireTechnical(registration).registration();
        String owner = provider(principal, Operation.IMPORT_WRITE, correlation);
        if (!owner.equals(provider(principal, Operation.CREATE, correlation))
                || !principal.subject().equals(admitted.subject())
                || !origin.equals(admitted.origin()) || !owner.equals(admitted.provider())
                || !principal.issuer().equals(admitted.issuer())
                || !principal.client().equals(admitted.client())
                || !owner.equals(technicalOwners.get(admitted.source())))
            throw new SecurityException("RESOURCE_DENIED");
        var source = new com.google.gson.Gson().fromJson(admitted.configuration(), ContractSource.class);
        if (!sha256(admitted.configuration().getBytes(StandardCharsets.UTF_8)).equals(technicalPins.get(source.id()))
                || !owner.equals(owners.get(admitted.resource()))
                || !admitted.resource().equals(technicalResources.get(source.id())))
            throw new IllegalStateException("STALE_IMPORT_CONTEXT");
        var authority = new AuthorizedAcquisition((ImportStorage)store, security,
                List.of(new AuthorizedAcquisition.Assignment(owner, source)));
        security.requireImporter(principal.issuer(), principal.client(), owner, Set.of(admitted.resource()));
        authority.supplement(principal, source, admitted.attempt(), admitted.revision(), skillId,
                supplementAttempt, input.clone());
        return registration;
    }

    /** Admit a complete immutable description against one inspected base snapshot. */
    public Submission submit(ResourceServer.Principal principal, String version, String composition, String key,
            byte[] input, UUID correlation) {
        String provider = provider(principal, Operation.CREATE, correlation);
        if (!"1".equals(version)) throw new IllegalArgumentException("UNSUPPORTED_VERSION");
        if (key == null || !key.matches("[A-Za-z0-9_-]{1,96}")) throw new IllegalArgumentException("MALFORMED_REQUEST");
        var base = store.current();
        if (!base.metadata().composition().equals(composition)) throw new IllegalArgumentException("COMPOSITION_MISMATCH");
        if (input.length > SubmissionPolicy.MAX_BYTES) throw new IllegalArgumentException("BODY_TOO_LARGE");
        byte[] bytes = input.clone();
        String digest = sha256(bytes);
        String fingerprint = sha256(String.join("\n","submit",version,composition,SubmissionPolicy.MEDIA,digest)
                .getBytes(StandardCharsets.US_ASCII));
        var previous = inbox.retry(principal.issuer(), provider, key);
        if (previous.isPresent()) {
            var retained = previous.get().packet();
            if (!principal.client().equals(retained.client()) || !principal.subject().equals(retained.subject()))
                throw new SecurityException("RESOURCE_DENIED");
            if (!retained.fingerprint().equals(fingerprint)) throw new IllegalArgumentException("IDEMPOTENCY_CONFLICT");
            var replay = ModelFactory.createDefaultModel();
            try {
                var affected = policy.parse(bytes, replay);
                security.requireSubmitter(principal.issuer(), principal.client(), provider, affected);
                if (affected.stream().anyMatch(id -> !provider.equals(owners.get(id))))
                    throw new SecurityException("RESOURCE_DENIED");
            } finally { replay.close(); }
            var original = receipt(previous.get());
            var history = journal.inspect(original.registrationId());
            String state = history.latest().filter(decision -> Set.of("PUBLISHED", "REJECTED")
                            .contains(decision.state()))
                    .map(RegistryJournal.Decision::state)
                    .orElseGet(() -> journal.qualification(original.registrationId())
                            .map(this::privateStatus)
                            .orElseGet(() -> history.state(registryPolicy)));
            return new Submission(false, new Receipt(original.registrationId(), state, original.provider(),
                    original.composition(), original.digest(), original.received(), original.location()));
        }
        var assertions = ModelFactory.createDefaultModel();
        var cleanup = new ModelCleanup();
        Throwable primary = null;
        try {
            Set<String> affected;
            try { affected = policy.parse(bytes, assertions); }
            catch (RiotException invalid) { throw new IllegalArgumentException("MALFORMED_RDF"); }
            if (assertions.listStatements(null,
                    assertions.getProperty("https://karabakom.org/karabakom/ontology/capability/realizesCapability"),
                    (org.apache.jena.rdf.model.RDFNode)null).toList().stream().anyMatch(row ->
                            row.getObject().isURIResource()
                                    && row.getSubject().listProperties(assertions.getProperty(
                                            "https://karabakom.org/karabakom/ontology/core/hasSemanticReference"))
                                            .toList().stream().anyMatch(ref -> ref.getObject().isResource()
                                                    && ref.getResource().hasProperty(assertions.getProperty(
                                                            "https://karabakom.org/karabakom/ontology/core/referencedVocabularyGraphIRI"))
                                                    && ref.getResource().hasProperty(assertions.getProperty(
                                                            "https://karabakom.org/karabakom/ontology/core/referencedTermIRI"),
                                                            assertions.createTypedLiteral(row.getResource().getURI(),
                                                                    org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI)))))
                throw new SecurityException("QUALIFIED_IMPORT_REQUIRED");
            SubmissionPolicy.requireMappingProposal(assertions);
            authorizeDefinitions(principal,provider,base.id(),affected,assertions,digest,correlation,cleanup);
            var packet = new RegistrationInbox.Packet(principal.issuer(), principal.client(), principal.subject(), provider,
                    version, composition, key, fingerprint, digest, Base64.getEncoder().encodeToString(bytes), correlation, base.id());
            RegistrationInbox.Result result;
            try {
                result = inbox.admit(packet, assertions, () -> {
                    provider(principal, Operation.CREATE, correlation);
                }, assertions::close);
            } catch (RuntimeException failure) {
                if (transferred(failure)) cleanup.callerCloses = false;
                throw failure;
            }
            return new Submission(result.created(), receipt(result.pending()));
        } catch (RuntimeException | Error failure) {
            primary = failure;
            throw failure;
        } finally {
            if (cleanup.callerCloses) {
                try { assertions.close(); }
                catch (RuntimeException | Error closeFailure) {
                    if (primary == null) throw closeFailure;
                    primary.addSuppressed(closeFailure);
                }
            }
        }
    }

    private static final class ModelCleanup { boolean callerCloses = true; }

    private static boolean transferred(RuntimeException failure) {
        return failure.getCause() instanceof java.util.concurrent.TimeoutException
                && Set.of("PERSISTENCE_DEADLINE_CANCELLED", "PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN")
                        .contains(failure.getMessage())
                || failure.getCause() instanceof InterruptedException
                && Set.of("PERSISTENCE_CALLER_INTERRUPTED_CANCELLED", "PERSISTENCE_CALLER_INTERRUPTED_OUTCOME_UNKNOWN")
                        .contains(failure.getMessage());
    }

    private void authorizeDefinitions(ResourceServer.Principal principal, String provider, UUID base, Set<String> affected,
            org.apache.jena.rdf.model.Model assertions, String packetDigest, UUID correlation, ModelCleanup cleanup) {
        for (String id : affected) {
            var assigned = owners.get(id);
            if (assigned == null) throw new SecurityException("UNKNOWN_OWNERSHIP");
            if (!assigned.equals(provider)) throw new SecurityException("RESOURCE_DENIED");
        }
        Set<String> committed;
        var equivalent = journal.activeNativeOriginal(base, affected, assertions, packetDigest);
        if (equivalent.isPresent()) committed = equivalent.get();
        else {
            try { committed = inbox.existing(base, affected, assertions, assertions::close); }
            catch (RuntimeException failure) {
                if (transferred(failure)) cleanup.callerCloses = false;
                throw failure;
            }
        }
        for (String id : affected) {
            boolean existing = committed.contains(id);
            security.authorize(principal, existing ? Operation.REVISE : Operation.CREATE, id,
                    existing ? new ResourceServer.Owned(owners.get(id)) : ResourceServer.Absent.CONFIRMED, correlation)
                    .orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
        }
    }

    private static String sha256(byte[] input) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input)); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private static Receipt receipt(RegistrationInbox.Pending pending) {
        return new Receipt(pending.id(), pending.status(), pending.packet().provider(), pending.packet().composition(),
                pending.packet().digest(), pending.received().toString(), "/api/v1/registrations/" + pending.id());
    }

    /** Releases the store only for a standalone service; borrowed services leave it to their owner. */
    @Override public void close() throws IOException { if (ownsStore) store.close(); }
}
