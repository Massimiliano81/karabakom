// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;
import org.apache.jena.query.Dataset;
import org.apache.jena.rdf.model.*;
import org.karabakom.setup.Installation;
import org.karabakom.persistence.ImportStorage.SourceState;
import org.karabakom.persistence.ImportStorage.AnswerRecord;

/** Stores acquisition workspace records and immutable evidence in the owning store's transaction.
 * It neither opens a dataset nor owns transaction or lifecycle coordination. */
final class AcquisitionRecords {
    private static final String WORKSPACE = "urn:karabakom:storage:import-v1";
    private final Tdb2KnowledgeStore store;
    private final Dataset dataset;
    private final Installation.ConfiguredStorage configuration;

    AcquisitionRecords(Tdb2KnowledgeStore store, Dataset dataset, Installation.ConfiguredStorage configuration) {
        this.store = store;
        this.dataset = dataset;
        this.configuration = configuration;
    }

    private <T> T transaction(boolean write, Supplier<T> work) { return store.transaction(write, work); }
    private Property field(String name) { return store.field(name); }
    private String value(Resource record, String key) { return store.value(record, key); }

    // Blank record subjects and literal-only fields cannot become URI definitions,
    // revision pins or ownership links in cross-graph subject searches.
    Resource workspaceRecord(String ownerKey, String key, boolean create) {
        Model model = dataset.getNamedModel(WORKSPACE);
        var records = model.listResourcesWithProperty(field("workspaceKey"), key);
        try {
            if (records.hasNext()) return records.next();
            if (!create) throw new NoSuchElementException("Workspace record unavailable");
        } finally { records.close(); }
        var counters = model.listResourcesWithProperty(field("workspaceCapacity"), ownerKey);
        Resource ledger;
        try {
            ledger = counters.hasNext() ? counters.next()
                    : model.createResource().addProperty(field("workspaceCapacity"), ownerKey);
        } finally { counters.close(); }
        long count = ledger.hasProperty(field("count")) ? ledger.getRequiredProperty(field("count")).getLong() : 0;
        if (count >= configuration.maxPending()) throw new IllegalStateException("WORKSPACE_CAPACITY");
        ledger.removeAll(field("count")).addLiteral(field("count"), count + 1);
        return model.createResource().addProperty(field("workspaceKey"), key);
    }

    static String sourceKey(String owner, UUID source) {
        return Objects.requireNonNull(owner) + "/" + Objects.requireNonNull(source);
    }

    public SourceState sourceState(Supplier<String> owner, UUID source) {
        return transaction(false, () -> {
            String grant = owner.get();
            Resource record = workspaceRecord(grant, sourceKey(grant, source), false);
            String created = value(record, "created");
            return new SourceState(created, record.hasProperty(field("modified")) ? value(record, "modified") : created,
                    record.hasProperty(field("head")) ? value(record, "head") : null);
        });
    }

    public void requireConfiguration(Supplier<String> owner, UUID source, String configuration) {
        transaction(false, () -> {
            String grant = owner.get();
            Resource record = workspaceRecord(grant, sourceKey(grant, source), false);
            if (!configuration.equals(value(record, "configuration"))) throw new SecurityException("RESOURCE_DENIED");
            return null;
        });
    }

    public String createSource(Supplier<String> owner, UUID source, String configuration) {
        return transaction(true, () -> {
            String grant = owner.get();
            Resource record = workspaceRecord(grant, sourceKey(grant, source), true);
            if (record.hasProperty(field("configuration"))) {
                if (!value(record, "configuration").equals(configuration))
                    throw new IllegalStateException("SOURCE_CONFLICT");
            } else {
                record.addProperty(field("configuration"), configuration)
                        .addProperty(field("created"), Instant.now().toString());
            }
            if (!grant.equals(owner.get())) throw new SecurityException("RESOURCE_DENIED");
            return value(record, "created");
        });
    }

    public String recordAttempt(Supplier<String> owner, UUID source, String configuration,
            String expected, String revision, String document, UUID attempt, String receipt) {
        Objects.requireNonNull(attempt);
        if ((revision != null && !revision.matches("[0-9a-f]{64}")) || document.length() > 262144 || receipt.length() > 65536)
            throw new IllegalArgumentException("Invalid private revision");
        return transaction(true, () -> {
            String grant = owner.get();
            String key = sourceKey(grant, source);
            Resource record = workspaceRecord(grant, key, false);
            if (!configuration.equals(value(record, "configuration")))
                throw new IllegalStateException("SOURCE_CONFLICT");
            Resource outcome = workspaceRecord(grant, key + "/attempt/" + attempt, true);
            boolean replayed = outcome.hasProperty(field("receipt"));
            if (replayed) {
                if (!receipt.equals(value(outcome, "receipt"))) throw new IllegalStateException("IDEMPOTENCY_CONFLICT");
            } else {
                outcome.addProperty(field("receipt"), receipt).addProperty(field("recorded"), Instant.now().toString());
            }
            if (revision == null) {
                if (!grant.equals(owner.get())) throw new SecurityException("RESOURCE_DENIED");
                return null;
            }
            if (replayed) {
                if (!grant.equals(owner.get())) throw new SecurityException("RESOURCE_DENIED");
                return value(workspaceRecord(grant, key + "/" + revision, false), "document");
            }
            String head = record.hasProperty(field("head")) ? value(record, "head") : null;
            if (!Objects.equals(expected, head) && !revision.equals(head))
                throw new ConcurrentModificationException("STALE_REVISION");
            Resource draft = workspaceRecord(grant, key + "/" + revision, true);
            if (!draft.hasProperty(field("document"))) {
                draft.addProperty(field("document"), document);
            }
            if (!revision.equals(head)) {
                record.removeAll(field("head")).addProperty(field("head"), revision);
                record.removeAll(field("modified")).addProperty(field("modified"), Instant.now().toString());
            }
            if (!grant.equals(owner.get())) throw new SecurityException("RESOURCE_DENIED");
            return value(draft, "document");
        });
    }

    public void recordAcquisition(Supplier<String> owner, UUID source, String configuration,
            UUID attempt, String receipt, String sha256, byte[] evidence) {
        Objects.requireNonNull(attempt);
        byte[] copy = Objects.requireNonNull(evidence).clone();
        if (copy.length > 1048576 || receipt.length() > 65536 || !sha256.matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("EVIDENCE_LIMIT");
        if (!evidenceDigest(copy).equals(sha256)) throw new IllegalArgumentException("EVIDENCE_INTEGRITY_FAILURE");
        String encoded = Base64.getEncoder().encodeToString(copy);
        transaction(true, () -> {
            String grant = owner.get();
            String key = sourceKey(grant, source);
            if (!configuration.equals(value(workspaceRecord(grant, key, false), "configuration")))
                throw new IllegalStateException("SOURCE_CONFLICT");
            Resource outcome = workspaceRecord(grant, key + "/attempt/" + attempt, true);
            if (outcome.hasProperty(field("receipt"))) {
                if (!receipt.equals(value(outcome, "receipt")) || !outcome.hasProperty(field("originalEvidence"))
                        || !encoded.equals(value(outcome, "originalEvidence")))
                    throw new IllegalStateException("IDEMPOTENCY_CONFLICT");
            } else {
                outcome.addProperty(field("receipt"), receipt)
                        .addProperty(field("originalEvidence"), encoded)
                        .addProperty(field("recorded"), Instant.now().toString());
            }
            if (!grant.equals(owner.get())) throw new SecurityException("RESOURCE_DENIED");
            return null;
        });
    }

    public byte[] readEvidence(Supplier<String> owner, UUID source, UUID attempt, String sha256) {
        if (!sha256.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("INVALID_DIGEST");
        return transaction(false, () -> {
            String grant = owner.get();
            Resource outcome = workspaceRecord(grant, sourceKey(grant, source) + "/attempt/"
                    + Objects.requireNonNull(attempt), false);
            value(outcome, "receipt");
            if (!outcome.hasProperty(field("originalEvidence")))
                throw new NoSuchElementException("ORIGINAL_EVIDENCE_UNAVAILABLE");
            byte[] bytes;
            try { bytes = Base64.getDecoder().decode(value(outcome, "originalEvidence")); }
            catch (IllegalArgumentException corrupt) { throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE"); }
            if (!evidenceDigest(bytes).equals(sha256)) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            if (!grant.equals(owner.get())) throw new SecurityException("RESOURCE_DENIED");
            return bytes;
        });
    }

    public void recordSupplement(Supplier<String> owner, UUID source, String configuration,
            UUID originalAttempt, String originalDigest, UUID supplementAttempt,
            String receipt, String supplementDigest, byte[] evidence) {
        byte[] copy = Objects.requireNonNull(evidence).clone();
        if (copy.length > 131072 || receipt.length() > 65536
                || !originalDigest.matches("[0-9a-f]{64}") || !supplementDigest.matches("[0-9a-f]{64}")
                || !evidenceDigest(copy).equals(supplementDigest))
            throw new IllegalArgumentException("EVIDENCE_INTEGRITY_FAILURE");
        String encoded = Base64.getEncoder().encodeToString(copy);
        transaction(true, () -> {
            String grant = owner.get();
            String key = sourceKey(grant, source);
            if (!configuration.equals(value(workspaceRecord(grant, key, false), "configuration")))
                throw new IllegalStateException("SOURCE_CONFLICT");
            Resource original = workspaceRecord(grant, key + "/attempt/" + Objects.requireNonNull(originalAttempt), false);
            var proof = com.google.gson.JsonParser.parseString(value(original, "receipt")).getAsJsonObject();
            if (!proof.has("contentFingerprint") || !originalDigest.equals(proof.get("contentFingerprint").getAsString())
                    || !original.hasProperty(field("originalEvidence")))
                throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            byte[] card;
            try { card = Base64.getDecoder().decode(value(original, "originalEvidence")); }
            catch (IllegalArgumentException corrupt) { throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE"); }
            if (!originalDigest.equals(evidenceDigest(card))) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            // Compare under the same writer transaction as the append. Every accepted
            // attempt remains independently addressable, even for an identical assertion.
            var incoming = com.google.gson.JsonParser.parseString(receipt).getAsJsonObject();
            String skill = incoming.get("skillId").getAsString();
            boolean replay = false;
            for (UUID prior : supplementAttempts(owner, source, originalAttempt, false)) {
                Resource row = workspaceRecord(grant, key + "/attempt/" + prior, false);
                String retained = value(row, "receipt");
                var assertion = com.google.gson.JsonParser.parseString(retained).getAsJsonObject();
                if (!skill.equals(assertion.get("skillId").getAsString())) continue;
                if (!incoming.equals(assertion) || !encoded.equals(value(row, "originalEvidence")))
                    throw new IllegalStateException("IDEMPOTENCY_CONFLICT");
                replay = true;
            }
            if (!replay && (original.hasProperty(field("supplementsSealed"))
                    || original.hasProperty(field("sealedOperation"), skill)))
                throw new IllegalStateException("IDEMPOTENCY_CONFLICT");
            Resource supplement = workspaceRecord(grant, key + "/attempt/" + Objects.requireNonNull(supplementAttempt), true);
            if (supplement.hasProperty(field("receipt"))) {
                if (!receipt.equals(value(supplement, "receipt")) || !encoded.equals(value(supplement, "originalEvidence")))
                    throw new IllegalStateException("IDEMPOTENCY_CONFLICT");
            } else {
                supplement.addProperty(field("receipt"), receipt)
                        .addProperty(field("originalEvidence"), encoded)
                        .addProperty(field("recorded"), Instant.now().toString());
                if (replay) supplement.addLiteral(field("identicalRetry"), true);
            }
            if (!grant.equals(owner.get())) throw new SecurityException("RESOURCE_DENIED");
            return null;
        });
    }

    // A companion may arrive between review and confirmation. Pin the exact set
    // inside the decision transaction, including an intentionally absent set.
    void sealSupplements(String grant, UUID source, UUID originalAttempt, Map<String,String> expected, String selected) {
        String key = sourceKey(grant, source) + "/attempt/";
        var retained = new HashMap<String,String>();
        for (UUID id : supplementAttempts(() -> grant, source, originalAttempt, false)) {
            var row = workspaceRecord(grant, key + id, false);
            var proof = com.google.gson.JsonParser.parseString(value(row, "receipt")).getAsJsonObject();
            String skill = proof.get("skillId").getAsString();
            if (selected != null && !selected.equals(skill)) continue;
            String digest = proof.get("supplementDigest").getAsString();
            if (!digest.equals(expected.get(skill))) throw new IllegalStateException("QUALIFICATION_STALE");
            retained.put(skill, digest);
        }
        if (!expected.equals(retained)) throw new IllegalStateException("QUALIFICATION_STALE");
        var original = workspaceRecord(grant, key + originalAttempt, false);
        if (selected == null) original.addLiteral(field("supplementsSealed"), true);
        else original.addProperty(field("sealedOperation"),selected);
    }

    private static String evidenceDigest(byte[] bytes) {
        try { return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    List<UUID> supplementAttempts(Supplier<String> owner, UUID source, UUID originalAttempt, boolean audit) {
        return transaction(false, () -> {
            String grant = owner.get();
            String prefix = sourceKey(grant, source) + "/attempt/";
            var found = new ArrayList<UUID>();
            var records = dataset.getNamedModel(WORKSPACE).listResourcesWithProperty(field("receipt"));
            try {
                while (records.hasNext()) {
                    Resource record = records.next();
                    String key = value(record, "workspaceKey");
                    if (!key.startsWith(prefix) || !audit && record.hasProperty(field("identicalRetry"))) continue;
                    var proof = com.google.gson.JsonParser.parseString(value(record, "receipt")).getAsJsonObject();
                    if (proof.has("originalAttempt") && originalAttempt.toString().equals(proof.get("originalAttempt").getAsString()))
                        found.add(UUID.fromString(key.substring(prefix.length())));
                }
            } finally { records.close(); }
            if (!grant.equals(owner.get())) throw new SecurityException("RESOURCE_DENIED");
            return found.stream().sorted().toList();
        });
    }

    public String appendCandidate(Supplier<String> owner, UUID source, String draft, UUID manifest,
            int revision, String payload) {
        if (!draft.matches("[0-9a-f]{64}") || revision < 1 || payload.length() > 131072)
            throw new IllegalArgumentException("INVALID_CANDIDATE");
        return transaction(true, () -> {
            String grant = owner.get();
            String key = sourceKey(grant, source);
            storeCandidate(grant,key,draft,manifest,revision,payload);
            if (!grant.equals(owner.get())) throw new SecurityException("RESOURCE_DENIED");
            return payload;
        });
    }

    public String appendCurrentCandidate(Supplier<String> owner, UUID source, String draft, UUID manifest,
            int revision, String payload) {
        if (!draft.matches("[0-9a-f]{64}") || revision < 1 || payload.length() > 131072)
            throw new IllegalArgumentException("INVALID_CANDIDATE");
        return transaction(true, () -> {
            String grant=owner.get(), key=sourceKey(grant,source);
            requireCurrentSource(grant,key,draft);
            storeCandidate(grant,key,draft,manifest,revision,payload);
            if (!grant.equals(owner.get())) throw new SecurityException("RESOURCE_DENIED");
            return payload;
        });
    }

    private void storeCandidate(String grant,String key,String draft,UUID manifest,int revision,String payload) {
        value(workspaceRecord(grant, key + "/" + draft, false), "document");
        String series = key + "/mapping/" + Objects.requireNonNull(manifest);
        if (revision > 1) value(workspaceRecord(grant, series + "/" + (revision - 1), false), "candidate");
        var record = workspaceRecord(grant, series + "/" + revision, true);
        if (record.hasProperty(field("candidate"))) {
            if (!value(record, "candidate").equals(payload)) throw new IllegalStateException("REVISION_CONFLICT");
        } else {
            String scope = key + "/mapping-draft/" + draft;
            var seriesRecord = workspaceRecord(grant, scope, true);
            int count = seriesRecord.hasProperty(field("count")) ? seriesRecord.getRequiredProperty(field("count")).getInt() : 0;
            if (count >= 32) throw new IllegalStateException("MAPPING_HISTORY_LIMIT");
            seriesRecord.removeAll(field("count")).addLiteral(field("count"), count + 1);
            record.addProperty(field("mappingScope"), scope);
            record.addProperty(field("candidate"), payload).addProperty(field("recorded"), Instant.now().toString());
        }
    }

    void requireCurrentSource(String grant,String key,String draft) {
        Resource source = workspaceRecord(grant,key,false);
        if (!draft.equals(value(source,"head"))) throw new ConcurrentModificationException("STALE_REVISION");
    }

    public void recordQuestion(Supplier<String> owner, UUID source, String draft, UUID question, String composition, String selector, String payload) {
        if (payload.length()>131072) throw new IllegalArgumentException("CLARIFICATION_LIMIT");
        transaction(true, () -> {
            String grant=owner.get(), key=sourceKey(grant,source);
            requireCurrentSource(grant,key,draft);
            if (!configuration.ontology().identity().equals(composition)) throw new IllegalStateException("STALE_COMPOSITION");
            var record=workspaceRecord(grant,key+"/question/"+question,true);
            if (record.hasProperty(field("question"))) {
                if (!value(record,"question").equals(payload)) throw new IllegalStateException("QUESTION_CONFLICT");
            } else {
                var ledger=workspaceRecord(grant,key+"/questions/"+draft,true);
                int count=ledger.hasProperty(field("count")) ? ledger.getRequiredProperty(field("count")).getInt() : 0;
                if (count>=32) throw new IllegalStateException("QUESTION_HISTORY_LIMIT");
                ledger.removeAll(field("count")).addLiteral(field("count"),count+1);
                record.addProperty(field("question"),payload).addProperty(field("questionDraft"),draft)
                        .addProperty(field("questionComposition"),composition)
                        .addProperty(field("questionTarget"),key+"/questions/"+draft+"/"+composition+"/"+selector);
            }
            if (!grant.equals(owner.get())) throw new SecurityException("RESOURCE_DENIED");
            return null;
        });
    }

    public String question(Supplier<String> owner, UUID source, UUID question) {
        return transaction(false, () -> {
            String grant=owner.get();
            return value(workspaceRecord(grant,sourceKey(grant,source)+"/question/"+question,false),"question");
        });
    }

    public void answer(Supplier<String> owner, UUID source,String draft,UUID question,UUID response,
            String payload,UUID candidate,String candidatePayload) {
        if (payload.length()>8192 || (candidate==null)!=(candidatePayload==null)
                || candidatePayload!=null && candidatePayload.length()>131072) throw new IllegalArgumentException("CLARIFICATION_LIMIT");
        transaction(true, () -> {
            String grant=owner.get(), key=sourceKey(grant,source), scope=key+"/question/"+question;
            requireCurrentSource(grant,key,draft);
            var q=workspaceRecord(grant,scope,false);
            if (!configuration.ontology().identity().equals(value(q,"questionComposition"))) throw new IllegalStateException("STALE_COMPOSITION");
            if (!draft.equals(value(q,"questionDraft"))) throw new ConcurrentModificationException("STALE_REVISION");
            var r=workspaceRecord(grant,scope+"/"+response,true);
            if (r.hasProperty(field("answer"))) {
                if (!value(r,"answer").equals(payload)) throw new IllegalStateException("RESPONSE_CONFLICT");
            } else {
                int count=q.hasProperty(field("count")) ? q.getRequiredProperty(field("count")).getInt() : 0;
                if (count>=16) throw new IllegalStateException("CLARIFICATION_HISTORY_LIMIT");
                if (candidate!=null) storeCandidate(grant,key,draft,candidate,1,candidatePayload);
                q.removeAll(field("count")).addLiteral(field("count"),count+1);
                r.addProperty(field("answer"),payload).addProperty(field("answerScope"),scope)
                        .addProperty(field("answerTarget"),value(q,"questionTarget"))
                        .addProperty(field("recorded"),Instant.now().toString());
            }
            if (!grant.equals(owner.get())) throw new SecurityException("RESOURCE_DENIED");
            return null;
        });
    }

    public List<AnswerRecord> answers(Supplier<String> owner, UUID source, UUID question) {
        return transaction(false, () -> {
            String grant=owner.get(), scope=sourceKey(grant,source)+"/question/"+question;
            workspaceRecord(grant,scope,false);
            return readAnswers("answerScope",scope);
        });
    }

    public List<AnswerRecord> targetAnswers(Supplier<String> owner,UUID source,String draft,String selector) {
        if (draft.length()!=64 || !draft.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid revision");
        return transaction(false, () -> {
            String grant=owner.get(), key=sourceKey(grant,source);
            value(workspaceRecord(grant,key+"/"+draft,false),"document");
            return readAnswers("answerTarget",key+"/questions/"+draft+"/"+configuration.ontology().identity()+"/"+selector);
        });
    }

    private List<AnswerRecord> readAnswers(String property,String scope) {
        var records=dataset.getNamedModel(WORKSPACE).listResourcesWithProperty(field(property),scope);
        try {
            return records.toList().stream().sorted(java.util.Comparator
                    .comparing((Resource r) -> Instant.parse(value(r,"recorded"))).thenComparing(r -> value(r,"answer")))
                    .map(r -> new AnswerRecord(value(r,"recorded"),value(r,"answer"))).toList();
        } finally { records.close(); }
    }

    public List<String> candidateHistory(Supplier<String> owner, UUID source, String draft) {
        if (!draft.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid revision");
        return transaction(false, () -> {
            String grant = owner.get();
            String key = sourceKey(grant, source);
            value(workspaceRecord(grant, key + "/" + draft, false), "document");
            var records = dataset.getNamedModel(WORKSPACE).listResourcesWithProperty(field("mappingScope"),
                    key + "/mapping-draft/" + draft);
            try { return records.mapWith(r -> value(r, "candidate")).toList().stream().sorted().toList(); }
            finally { records.close(); }
        });
    }

    public String readCandidate(Supplier<String> owner, UUID source, UUID manifest, int revision) {
        return transaction(false, () -> {
            String grant = owner.get();
            return value(workspaceRecord(grant, sourceKey(grant, source) + "/mapping/" + manifest + "/" + revision,
                    false), "candidate");
        });
    }

    public String readReceipt(Supplier<String> owner, UUID source, UUID attempt) {
        return transaction(false, () -> {
            String grant = owner.get();
            return value(workspaceRecord(grant, sourceKey(grant, source)
                    + "/attempt/" + Objects.requireNonNull(attempt), false), "receipt");
        });
    }

    public String acquisitionBundle(Supplier<String> owner, UUID source, String revision) {
        if (!revision.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("INVALID_REVISION");
        return transaction(false, () -> {
            String grant = owner.get();
            String prefix = sourceKey(grant, source) + "/attempt/";
            String found = null;
            var records = dataset.getNamedModel(WORKSPACE).listResourcesWithProperty(field("receipt"));
            try {
                while (records.hasNext()) {
                    Resource record = records.next();
                    if (!value(record, "workspaceKey").startsWith(prefix)) continue;
                    String receipt = value(record, "receipt");
                    var json = com.google.gson.JsonParser.parseString(receipt).getAsJsonObject();
                    if (!json.has("revision") || json.get("revision").isJsonNull()
                            || !revision.equals(json.get("revision").getAsString())
                            || !json.has("acquisitionAttempts") || json.get("acquisitionAttempts").isJsonNull()) continue;
                    if (found != null) throw new IllegalStateException("AMBIGUOUS_ACQUISITION_PROVENANCE");
                    found = receipt;
                }
            } finally { records.close(); }
            if (!grant.equals(owner.get())) throw new SecurityException("RESOURCE_DENIED");
            if (found == null) throw new NoSuchElementException("ACQUISITION_PROVENANCE_UNAVAILABLE");
            return found;
        });
    }

    public String readDraft(Supplier<String> owner, UUID source, String revision) {
        if (!revision.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid revision");
        return transaction(false, () -> {
            String grant = owner.get();
            return value(workspaceRecord(grant, sourceKey(grant, source) + "/" + revision, false), "document");
        });
    }

}
