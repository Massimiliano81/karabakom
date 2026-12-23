// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import org.apache.jena.rdf.model.*;
import org.karabakom.persistence.RegistryJournal.*;
import static org.karabakom.persistence.Tdb2KnowledgeStore.INBOX;
import static org.karabakom.persistence.Tdb2KnowledgeStore.INTERNAL;

/**
 * Indexed offering links in the existing private inbox graph. The store owns the enclosing
 * transaction. Membership is fixed on first capture. Supplements and reassessments append
 * immutable views without changing historical rows or creating publication authority.
 */
final class OfferingRecords {
    private static final Gson JSON = new Gson();
    private static final int PAGE = 25;
    private static final int MAX_MEMBERS = 1024;
    private static final String PREFIX = INBOX + ":offerings:v1:";
    private static final Property CURRENT = property("offeringView");
    private static final Property MEMBERS = property("offeringMembers");
    private static final Property CONTENT = property("offeringContent");
    private static final Property COUNT = property("offeringCount");
    private static final Property PROVIDER = property("offeringProvider");
    private static final Property DATA = property("offeringData");
    private static final Property CHECK = property("offeringChecksum");
    private final Model model;

    OfferingRecords(Model model) { this.model = model; }

    private static Property property(String name) { return ResourceFactory.createProperty(INTERNAL + name); }

    private static String hash(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private static void require(boolean valid) {
        if (!valid) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
    }

    private Resource match(String key) {
        require(key.matches("[a-f0-9]{64}"));
        return model.getResource(PREFIX + "match:" + key);
    }

    Map<String,String> matches(Set<String> keys) {
        require(keys.size() <= MAX_MEMBERS);
        var found = new HashMap<String,String>();
        int remaining = 1048576;
        for (String key : new TreeSet<>(keys)) {
            var row = match(key);
            if (!row.hasProperty(DATA)) {
                require(!row.hasProperty(CHECK));
                continue;
            }
            String text = row.getRequiredProperty(DATA).getString();
            require(hash(key + text).equals(row.getRequiredProperty(CHECK).getString()));
            if (text.length() <= remaining) {
                found.put(key, text);
                remaining -= text.length();
            } else break;
        }
        return Map.copyOf(found);
    }

    void append(Resource workflow, Qualification parent, OfferingBatch batch) {
        if (workflow.hasProperty(PROVIDER))
            require(batch.providerId().equals(workflow.getRequiredProperty(PROVIDER).getString()));
        else workflow.addProperty(PROVIDER, batch.providerId());
        var links = batch.members();
        if (!corrections(links.stream().map(OfferingLink::offeringId).collect(java.util.stream.Collectors.toSet()))
                .equals(batch.corrections())) throw new IllegalStateException("QUALIFICATION_STALE");
        require(!links.isEmpty() && links.size() <= MAX_MEMBERS && batch.matches().size() <= MAX_MEMBERS);
        var ids = links.stream().map(OfferingLink::offeringId).toList();
        require(ids.equals(List.copyOf(new TreeSet<>(ids))));
        String membership = hash(JSON.toJson(List.of(batch.providerId(), ids)));
        if (workflow.hasProperty(MEMBERS))
            require(membership.equals(workflow.getRequiredProperty(MEMBERS).getString()));
        else workflow.addProperty(MEMBERS, membership);

        require(batch.matches().values().stream().mapToLong(String::length).sum() <= 1048576);
        for (var entry : batch.matches().entrySet()) {
            var row = match(entry.getKey());
            String text = entry.getValue();
            String checksum = hash(entry.getKey() + text);
            if (row.hasProperty(DATA)) {
                require(checksum.equals(row.getRequiredProperty(CHECK).getString())
                        && text.equals(row.getRequiredProperty(DATA).getString()));
            } else {
                row.addProperty(DATA, text).addProperty(CHECK, checksum);
            }
        }

        // Re-running the same request must not turn its original evaluation into a reuse.
        var identities = links.stream().map(link -> List.of(link.offeringId(), link.revisionId(),
                Objects.toString(link.assessmentId(), ""), Objects.toString(link.reviewId(), ""))).toList();
        var proofs = new ArrayList<String>();
        for (var link : links) {
            String proof = batch.evidence().get(link.offeringId());
            require((proof == null) == (link.outcome() == null));
            if (proof != null) {
                require(proof.length() <= 131072);
                proofs.add(hash(proof));
            }
        }
        require(proofs.size() == batch.evidence().size());
        String content = hash(JSON.toJson(List.of(parent.id(), identities, proofs)));
        if (workflow.hasProperty(CURRENT)) {
            var last = workflow.getRequiredProperty(CURRENT).getResource();
            if (content.equals(last.getRequiredProperty(CONTENT).getString())) return;
        }
        var view = model.createResource(PREFIX + parent.registration() + ":" + UUID.randomUUID());
        view.addProperty(PROVIDER, batch.providerId()).addLiteral(COUNT, links.size())
                .addProperty(CONTENT, content).addProperty(property("parentQualification"), parent.id().toString());
        for (int i = 0; i < links.size(); i++) {
            var link = links.get(i);
            var position = position(link.offeringId());
            var latest = property("latestReceipt");
            // An older receipt re-evaluated after a correction cannot take back the pointer.
            if (!workflow.hasProperty(CURRENT) || position.hasProperty(latest,workflow)) {
                if (!workflow.hasProperty(CURRENT) && position.hasProperty(property("waiting"))) {
                    var request = position.getRequiredProperty(property("waiting")).getResource();
                    var previous = JSON.fromJson(request.getRequiredProperty(DATA).getString(),ChangeRequest.class);
                    if (!previous.pin().revision().equals(link.revisionId())) {
                        request.addProperty(property("successor"),parent.registration().toString());
                        position.removeAll(property("waiting"));
                    }
                }
                position.removeAll(latest).addProperty(latest,workflow);
                var inputs = new SelectorEvidence(parent.registration(),link.offeringId(),link.revisionId(),
                        batch.selectors().getOrDefault(link.offeringId(),"[]"));
                position.removeAll(property("selectors")).addProperty(property("selectors"),JSON.toJson(inputs));
                if (link.assessmentId() != null && !inputs.selectors().equals("[]")
                        && position.hasProperty(property("correction"))) {
                    var present = new HashSet<String>();
                    for (var element : com.google.gson.JsonParser.parseString(inputs.selectors()).getAsJsonArray()) {
                        var input = element.getAsJsonObject();
                        present.add(hash(JSON.toJson(List.of(input.get("category"),input.get("path")))));
                    }
                    for (var entry : position.listProperties(property("correction")).toList()) {
                        var row = entry.getResource();
                        var change = JSON.fromJson(row.getRequiredProperty(DATA).getString(),Correction.class);
                        if (!change.retired() && !present.contains(change.selector())) {
                            position.addProperty(property("archivedCorrection"),row);
                            row.addProperty(property("removedBy"),parent.registration().toString());
                            model.remove(entry);
                        }
                    }
                }
            }
            var row = model.createResource(view.getURI() + ":" + i);
            String proof = batch.evidence().get(links.get(i).offeringId());
            if (proof != null) row.addProperty(property("qualificationProof"), proof)
                    .addProperty(property("proofChecksum"), hash(row.getURI() + proof));
            String data = JSON.toJson(links.get(i));
            row.addProperty(DATA, data).addProperty(CHECK, hash(row.getURI() + data));
        }
        workflow.removeAll(CURRENT).addProperty(CURRENT, view);
    }

    private Resource position(String offering) {
        return model.getResource(PREFIX + "position:" + hash(offering));
    }

    List<SelectorEvidence> inventory() {
        var rows = model.listResourcesWithProperty(property("selectors"));
        var result = new ArrayList<SelectorEvidence>();
        int budget = 8388608;
        try {
            while (rows.hasNext()) {
                var text = rows.next().getRequiredProperty(property("selectors")).getString();
                if (result.size() == 4096 || (budget -= text.length()) < 0)
                    throw new IllegalStateException("PROVIDER_READ_LIMIT");
                result.add(JSON.fromJson(text,SelectorEvidence.class));
            }
        } finally { rows.close(); }
        result.sort(Comparator.comparing(SelectorEvidence::offering));
        return List.copyOf(result);
    }

    SelectorEvidence selectors(Resource workflow,TriagePin pin) {
        var link = pinned(workflow,pin);
        var position = position(link.offeringId());
        if (!position.hasProperty(property("latestReceipt"),workflow))
            throw new IllegalStateException("QUALIFICATION_STALE");
        return JSON.fromJson(position.getRequiredProperty(property("selectors")).getString(),SelectorEvidence.class);
    }

    Map<String,Correction> corrections(Set<String> ids) {
        var result = new HashMap<String,Correction>();
        for (String id : ids) {
            for (var entry : position(id).listProperties(property("correction")).toList()) {
                var change = JSON.fromJson(entry.getResource().getRequiredProperty(DATA).getString(),Correction.class);
                require(id.equals(change.pin().offering()));
                require(result.put(RegistryJournal.correctionKey(id,change.selector()),change) == null);
            }
        }
        return Map.copyOf(result);
    }

    void correct(Resource workflow,Correction next) {
        var pin = next.pin();
        var link = pinned(workflow,pin);
        var pos = position(link.offeringId());
        var previous = corrections(Set.of(pin.offering())).get(RegistryJournal.correctionKey(pin.offering(),next.selector()));
        if (!pos.hasProperty(property("latestReceipt"),workflow)
                || !Objects.equals(next.previous(),previous == null ? null : previous.id())
                || !"TRIAGE".equals(link.outcome()) && (previous == null || previous.retired()))
            throw new IllegalStateException("QUALIFICATION_STALE");
        var entry = model.createResource(PREFIX + "correction:" + next.id());
        entry.addProperty(DATA,JSON.toJson(next));
        if (previous != null) model.remove(pos,property("correction"),model.getResource(PREFIX + "correction:" + previous.id()));
        pos.addProperty(property("correction"),entry);
    }

    private OfferingLink pinned(Resource workflow, TriagePin pin) {
        var page = page(workflow,pin.receipt(),pin.offset() == 0 ? null : pin.generation(),pin.offset());
        if (!page.generation().equals(pin.generation())) throw new IllegalStateException("REFRESH_REQUIRED");
        return page.items().stream().filter(m -> m.offeringId().equals(pin.offering())
                && m.revisionId().equals(pin.revision()) && Objects.equals(m.assessmentId(),pin.assessment()))
                .findFirst().orElseThrow(() -> new IllegalStateException("QUALIFICATION_STALE"));
    }

    ChangeRequest request(Resource workflow, TriagePin pin, String reason, String actor, UUID correlation) {
        var member = pinned(workflow,pin);
        var position = position(member.offeringId());
        if (!position.hasProperty(property("latestReceipt"),workflow) || !"TRIAGE".equals(member.outcome()))
            throw new IllegalStateException("QUALIFICATION_STALE");
        var waiting = property("waiting");
        if (position.hasProperty(waiting)) {
            var prior = JSON.fromJson(position.getRequiredProperty(waiting).getResource()
                    .getRequiredProperty(DATA).getString(),ChangeRequest.class);
            if (prior.pin().equals(pin) && prior.actor().equals(actor) && prior.reason().equals(reason)) return prior;
            throw new IllegalStateException("IDEMPOTENCY_CONFLICT");
        }
        var result = new ChangeRequest(UUID.randomUUID(),pin,workflow.getRequiredProperty(PROVIDER).getString(),
                reason,actor,java.time.Instant.now().toString(),correlation);
        var row = model.createResource(PREFIX + "request:" + result.id()).addProperty(DATA,JSON.toJson(result));
        position.addProperty(waiting,row);
        workflow.addProperty(property("request-" + member.offeringId()),row);
        return result;
    }

    Optional<Remediation> remediation(Resource workflow, TriagePin pin) {
        var member = pinned(workflow,pin);
        var row = workflow.getProperty(property("request-" + member.offeringId()));
        if (row == null) row = position(member.offeringId()).getProperty(property("waiting"));
        if (row == null) return Optional.empty();
        var request = JSON.fromJson(row.getResource().getRequiredProperty(DATA).getString(),ChangeRequest.class);
        if (!request.pin().revision().equals(member.revisionId())) return Optional.empty();
        var next = row.getResource().getProperty(property("successor"));
        return Optional.of(new Remediation(request.id(),request.reason(),next == null
                ? "WAITING_FOR_RESUBMISSION" : "RESUBMITTED",next == null ? null : UUID.fromString(next.getString())));
    }

    OfferingPage page(Resource workflow, UUID receipt, UUID expected, int offset) {
        if (!workflow.hasProperty(CURRENT)) throw new NoSuchElementException();
        var view = workflow.getRequiredProperty(CURRENT).getResource();
        String prefix = PREFIX + receipt + ":";
        require(view.getURI().startsWith(prefix));
        var generation = UUID.fromString(view.getURI().substring(prefix.length()));
        if (expected != null && !generation.equals(expected)) throw new IllegalStateException("REFRESH_REQUIRED");
        require(workflow.getRequiredProperty(PROVIDER).getString().equals(view.getRequiredProperty(PROVIDER).getString()));
        int count = view.getRequiredProperty(COUNT).getInt();
        require(count > 0 && count <= MAX_MEMBERS);
        if (offset < 0 || offset >= count || offset % PAGE != 0 || (offset == 0) != (expected == null))
            throw new IllegalArgumentException("INVALID_CURSOR");
        int end = Math.min(count, offset + PAGE);
        var links = new ArrayList<OfferingLink>();
        for (int i = offset; i < end; i++) {
            var row = model.getResource(view.getURI() + ":" + i);
            String data = row.getRequiredProperty(DATA).getString();
            require(hash(row.getURI() + data).equals(row.getRequiredProperty(CHECK).getString()));
            links.add(JSON.fromJson(data, OfferingLink.class));
        }
        return new OfferingPage(receipt, view.getRequiredProperty(PROVIDER).getString(),
                generation, count, links, end < count ? end : null);
    }
}
