// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.*;
import java.util.*;
import org.karabakom.persistence.*;
import org.karabakom.registration.RegistrationService;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.security.ResourceServer.Principal;

/** Owner-facing handoff on the same verifier and store as native registration. Prepared
 * selections stay private until an independent registry operator approves the immutable plan. */
public final class ImportPublication {
    private static final Gson JSON = new Gson();
    private final RegistrationService registration;
    private final ImportWorkspace workspace;
    private final RegistrationInbox inbox;
    private final ResourceServer security;

    /** Attach a publication service for the installation's explicitly assigned sources. */
    public static ImportPublication attach(RegistrationService registration, List<ImportWorkspace.Assignment> assignments,
            List<IntegrationAdapter> adapters) {
        return registration.attachImportWorkspace((security,storage) -> new ImportPublication(registration,
                new ImportWorkspace(storage,security,assignments,adapters),(RegistrationInbox)storage,security));
    }

    private ImportPublication(RegistrationService registration, ImportWorkspace workspace, RegistrationInbox inbox,
            ResourceServer security) {
        this.registration = registration;
        this.workspace = workspace;
        this.inbox = inbox;
        this.security = security;
        inbox.configureImportSources(intent -> {
            var source = JSON.fromJson(intent.configuration(),ImportWorkspace.Source.class);
            if (!intent.source().equals(source.id())) throw new SecurityException("RESOURCE_DENIED");
            workspace.requireImportAssignment(intent.provider(),source);
        });
    }

    /** Source intake and assertion selection belong to this same authorized workspace. */
    public ImportWorkspace workspace() { return workspace; }

    /** Installed ontology declaration witness. Registry admission checks its digest, term and kind. */
    public record Declaration(String termKind, String ontology, String sourceDocumentDigest) {}

    /** Owner commitments supplementing one normalized operation. */
    public record Contract(String mode, String operationKind, String protocolVersion, boolean successBodyRequired,
            String artifactLocation, String assetKind, String versionIdentifier, String inputLabel, String outputLabel,
            Observation observation) {
        /** A scalar output requires no separate observation schema commitment. */
        public Contract(String mode,String operationKind,String protocolVersion,boolean successBodyRequired,
                String artifactLocation,String assetKind,String versionIdentifier,String inputLabel,String outputLabel) {
            this(mode,operationKind,protocolVersion,successBodyRequired,artifactLocation,assetKind,versionIdentifier,
                    inputLabel,outputLabel,null);
        }
    }

    /** Explicit designation of one repeated observation's subject, grain and single field role. */
    public record Observation(String observedSubject, String observationGrain, String elementRole) {}

    /** Fixed diagnostic paired with the immutable operation selector that failed conversion. */
    public static final class Rejected extends IllegalArgumentException {
        private final SemanticMappingManifest.Selector selector;
        Rejected(String operation) {
            super("UNSUPPORTED_IMPORT_CONTRACT");
            selector = new SemanticMappingManifest.Selector(SemanticMappingManifest.Target.CAPABILITY,List.of("operations",operation));
        }
        /** Exact private operation-local target for the finding. */
        public SemanticMappingManifest.Selector selector() { return selector; }
    }

    /** Prepare one complete operation at the supplied source and semantic revisions. */
    public String prepare(Principal owner, UUID source, String draft, UUID base, String composition, String operation,
            List<SemanticMappingService.Selection> selections, Map<String,String> identities, Contract contract,
            Map<SemanticMappingManifest.Target,Declaration> declarations) {
        declarations = Map.copyOf(declarations);
        var assigned = workspace.owner(owner,Operation.IMPORT_WRITE,source);
        String provider = security.provider(owner,Operation.CREATE,UUID.randomUUID()).orElseThrow(SecurityException::new);
        Runnable authorize = () -> {
            String grant = JSON.toJson(List.of(owner.issuer(),provider));
            if (!assigned.get().equals(grant) || !workspace.owner(owner,Operation.IMPORT_READ,source).get().equals(grant))
                throw new SecurityException("RESOURCE_DENIED");
            workspace.requireConceptRead(owner);
            security.provider(owner,Operation.CREATE,UUID.randomUUID()).orElseThrow(SecurityException::new);
        };
        authorize.run();
        var revision = workspace.read(owner,source,draft);
        var chosen = workspace.mappings().resolveSelection(owner,source,draft,composition,selections);
        OpenApiPublicationPacket.Packet packet;
        try { packet = switch (revision.source().format().sourceType()) {
            case "mcp" -> OpenApiPublicationPacket.convertMcp(revision,composition,operation,chosen,identities,contract,declarations);
            case "a2a" -> OpenApiPublicationPacket.convertA2a(revision,composition,operation,chosen,identities,contract,declarations);
            default -> OpenApiPublicationPacket.convert(revision,operation,chosen,identities,contract,declarations);
        }; }
        catch (IllegalArgumentException invalid) { throw new Rejected(operation); }
        registration.authorizeImportDefinitions(owner,base,packet.bytes(),UUID.randomUUID());
        for (var entry : chosen) {
            var witness = declarations.get(entry.entry().selector().target());
            if (witness == null) throw new Rejected(operation);
            if (entry.entry().vocabularySnapshot() == null)
                inbox.requireImportEdition(composition,entry.entry().edition(),witness.ontology());
            else inbox.requireImportVocabularyEdition(composition,entry.entry().edition(),
                    entry.entry().vocabularySnapshot(),entry.entry().concept());
        }
        var intent = new RegistrationInbox.ImportIntent("1",owner.issuer(),owner.client(),owner.subject(),provider,
                source,JSON.toJson(revision.source()),draft,revision.contentFingerprint(),composition,base,
                packet.ids().get("binding"),packet.ids().get("binding1"),packet.ids().get("offer"),packet.ids().get("offer1"),
                Base64.getEncoder().encodeToString(packet.bytes()),packet.evidence());
        inbox.prepareImport(intent,authorize);
        return intent.digest();
    }

    /** Submit the persisted bytes with a server-derived idempotency key and receipt link. */
    public RegistrationService.Submission submit(Principal actor, UUID source, String digest) {
        workspace.owner(actor,Operation.IMPORT_WRITE,source).get();
        var provider = security.provider(actor,Operation.CREATE,UUID.randomUUID()).orElseThrow(SecurityException::new);
        var intent = inbox.importIntent(actor.issuer(),provider,digest);
        if (!source.equals(intent.source())) throw new NoSuchElementException();
        workspace.authorizeConfiguredSource(actor,JSON.fromJson(intent.configuration(),ImportWorkspace.Source.class));
        return registration.submitImport(actor,digest,UUID.randomUUID());
    }

    /** Resolve a linked registration under the current source, provider and receipt grants. */
    public Optional<RegistrationService.Receipt> status(Principal actor, UUID source, String digest) {
        workspace.owner(actor,Operation.IMPORT_READ,source).get();
        String provider = security.provider(actor,Operation.READ_RECEIPT,UUID.randomUUID()).orElseThrow(SecurityException::new);
        var intent = inbox.importIntent(actor.issuer(),provider,digest);
        if (!intent.source().equals(source)) throw new NoSuchElementException();
        return inbox.retry(actor.issuer(),provider,"import-"+digest).filter(p -> digest.equals(p.packet().intent()))
                .flatMap(p -> registration.status(actor,p.id(),UUID.randomUUID()));
    }

    /** Read one original acquisition member required to inspect an assigned governed import.
     * The registration, intent, packet and current independent operator grants determine scope. */
    public byte[] reviewEvidence(Principal reviewer, UUID registration, String member) {
        var pending = inbox.pending(registration).orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
        if (!"ADMITTED".equals(pending.status())) throw new SecurityException("RESOURCE_DENIED");
        var packet = pending.packet();
        if (packet.intent() == null) throw new SecurityException("RESOURCE_DENIED");
        var intent = inbox.importIntent(packet.issuer(), packet.provider(), packet.intent());
        if (!packet.issuer().equals(intent.issuer()) || !packet.provider().equals(intent.provider())
                || !packet.digest().equals(intent.packetDigest())) throw new SecurityException("RESOURCE_DENIED");
        byte[] packetBytes = Base64.getDecoder().decode(packet.payloadBase64());
        var model = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
        Set<String> resources;
        try { resources = new org.karabakom.registration.SubmissionPolicy().parse(packetBytes, model); }
        finally { model.close(); }
        if (!resources.containsAll(Set.of(intent.binding(),intent.bindingRevision(),intent.offering(),intent.offeringRevision())))
            throw new SecurityException("RESOURCE_DENIED");
        Runnable authorize = () -> {
            security.requireImporter(intent.issuer(),intent.client(),intent.provider(),resources);
            security.requireImporter(packet.issuer(),packet.client(),packet.provider(),resources);
            security.govern(reviewer, Operation.READ, resources, UUID.randomUUID());
            security.govern(reviewer, Operation.APPROVE, resources, UUID.randomUUID());
            security.requireImportOperator(reviewer.issuer(), reviewer.client(), reviewer.subject(), Operation.READ,
                    resources, intent.provider(), new HashSet<>(List.of(intent.client(),packet.client())),
                    new HashSet<>(List.of(intent.subject(),packet.subject())));
            security.requireImportOperator(reviewer.issuer(), reviewer.client(), reviewer.subject(), Operation.APPROVE,
                    resources, intent.provider(), new HashSet<>(List.of(intent.client(),packet.client())),
                    new HashSet<>(List.of(intent.subject(),packet.subject())));
            inbox.requireImportAccess(intent);
        };
        authorize.run();
        var evidence = com.google.gson.JsonParser.parseString(intent.evidence()).getAsJsonObject();
        String converter = evidence.get("converter").getAsString();
        if (!Set.of("openapi-scalar-get-1", "mcp-scalar-tool-1", "a2a-direct-message-1").contains(converter))
            throw new SecurityException("RESOURCE_DENIED");
        if (converter.startsWith("openapi-") && !member.equals("root")
                || converter.startsWith("mcp-") && !member.equals("discover") && !member.matches("page[0-7]")
                || converter.startsWith("a2a-") && !member.equals("card"))
            throw new SecurityException("RESOURCE_DENIED");
        byte[] bytes = workspace.reviewEvidence(intent, member, authorize);
        if (converter.startsWith("mcp-") && member.startsWith("page")) {
            String operation = evidence.get("operation").getAsString();
            var listing = McpCatalogAdapter.result(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
            boolean present = listing.getAsJsonArray("tools").asList().stream()
                    .anyMatch(tool -> tool.getAsJsonObject().get("name").getAsString().equals(operation));
            if (!present) throw new SecurityException("RESOURCE_DENIED");
        }
        authorize.run();
        return bytes;
    }

    /** Return the exact immutable owner declaration and semantic rows to an eligible reviewer.
     * The same card-byte integrity and live independent grants are required first. */
    public String reviewA2aDeclaration(Principal reviewer, UUID registration) {
        reviewEvidence(reviewer,registration,"card");
        var pending=inbox.pending(registration).orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
        if (!"ADMITTED".equals(pending.status()) || pending.packet().intent()==null)
            throw new SecurityException("RESOURCE_DENIED");
        var intent=inbox.importIntent(pending.packet().issuer(),pending.packet().provider(),pending.packet().intent());
        var evidence=JsonParser.parseString(intent.evidence()).getAsJsonObject();
        if (!"a2a-direct-message-1".equals(evidence.get("converter").getAsString()))
            throw new SecurityException("RESOURCE_DENIED");
        reviewEvidence(reviewer,registration,"card");
        return intent.evidence();
    }
}
