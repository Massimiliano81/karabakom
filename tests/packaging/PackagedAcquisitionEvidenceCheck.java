// SPDX-License-Identifier: Apache-2.0
import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.karabakom.integration.AcquisitionReceipt;
import org.karabakom.integration.ContractSource;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.persistence.RegistrationInbox;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;

/** Read-only packaged witness for live acquisition provenance and immutable source bytes. */
public final class PackagedAcquisitionEvidenceCheck {
    private PackagedAcquisitionEvidenceCheck() {}

    public static void main(String[] args) throws Exception {
        Path directory = Path.of(args[0]);
        String origin = args[1].toLowerCase(java.util.Locale.ROOT);
        String provider = origin.equals("openapi") ? "api" : origin;
        ContractSource source = new Gson().fromJson(Files.readString(directory.resolve(origin + "-source.json")),
                ContractSource.class);
        String owner = new Gson().toJson(List.of("https://identity.example.org/machines", provider));
        try (var store = Tdb2KnowledgeStore.openOwned(new Installation(directory))) {
            var pending = ((RegistrationInbox) store).technicalRetry(
                    "https://identity.example.org/machines", provider,
                    args.length > 2 ? args[2] : "packaged").orElseThrow();
            UUID attempt = pending.registration().attempt();
            var storage = (ImportStorage) store;
            var receipt = new Gson().fromJson(storage.readReceipt(() -> owner, source.id(), attempt),
                    AcquisitionReceipt.class);
            if (!source.equals(receipt.source()) || !receipt.originalRetained()
                    || !receipt.contentFingerprint().equals(pending.registration().digest()))
                throw new AssertionError("Acquisition receipt does not bind registration evidence");
            byte[] acquired = storage.readEvidence(() -> owner, source.id(), attempt,
                    receipt.contentFingerprint());
            if (!receipt.contentFingerprint().equals(sha256(acquired)))
                throw new AssertionError("Acquired original digest mismatch");
            if (origin.equals("mcp")) {
                if (!"MCP_CATALOG".equals(receipt.acquisition().operation())
                        || receipt.acquisitionAttempts() == null
                        || !receipt.acquisitionAttempts().keySet().equals(
                                java.util.Set.of("discover", "page0", "page1")))
                    throw new AssertionError("MCP page provenance missing");
                var catalog = JsonParser.parseString(new String(acquired, StandardCharsets.UTF_8)).getAsJsonObject();
                for (Map.Entry<String,UUID> page : receipt.acquisitionAttempts().entrySet()) {
                    var proof = new Gson().fromJson(storage.readReceipt(() -> owner, source.id(), page.getValue()),
                            AcquisitionReceipt.class);
                    byte[] original = storage.readEvidence(() -> owner, source.id(), page.getValue(),
                            proof.contentFingerprint());
                    if (!Arrays.equals(original, catalog.get(page.getKey()).getAsString()
                            .getBytes(StandardCharsets.UTF_8)) || !proof.acquisition().operation().equals(
                                    page.getKey().equals("discover") ? "MCP_server/discover" : "MCP_tools/list"))
                        throw new AssertionError("MCP catalog differs from acquired page");
                }
            } else if (!"METADATA_GET".equals(receipt.acquisition().operation())
                    || !Arrays.equals(acquired, Files.readAllBytes(directory.resolve(origin + ".json"))))
                throw new AssertionError("Live acquisition differs from served original");
            if (origin.equals("a2a")) {
                var normalized = JsonParser.parseString(new org.karabakom.integration.A2aCardAdapter()
                        .normalizeContract(source, "7", acquired).technical().contractJson()).getAsJsonObject();
                if (!normalized.has("securitySchemes") || !normalized.has("securityRequirements")
                        || normalized.getAsJsonArray("supportedInterfaces").size() != 1
                        || !"JSONRPC".equals(normalized.getAsJsonArray("supportedInterfaces")
                                .get(0).getAsJsonObject().get("protocolBinding").getAsString())
                        || normalized.getAsJsonObject("operations").size() != 1)
                    throw new AssertionError("A2A normalized binding, skill or security metadata missing");
            }
            System.out.println("ACQUISITION ORIGINAL origin=" + origin.toUpperCase(java.util.Locale.ROOT)
                    + " operation=" + receipt.acquisition().operation() + " digest=" + sha256(acquired));
        }
    }

    private static String sha256(byte[] input) throws Exception {
        return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input));
    }
}
