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
            var row = model.createResource(view.getURI() + ":" + i);
            String proof = batch.evidence().get(links.get(i).offeringId());
            if (proof != null) row.addProperty(property("qualificationProof"), proof)
                    .addProperty(property("proofChecksum"), hash(row.getURI() + proof));
            String data = JSON.toJson(links.get(i));
            row.addProperty(DATA, data).addProperty(CHECK, hash(row.getURI() + data));
        }
        workflow.removeAll(CURRENT).addProperty(CURRENT, view);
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
