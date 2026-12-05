// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.util.*;
import org.karabakom.security.ResourceServer.Principal;

/** One bounded, authenticated catalog snapshot. Every page is independently acquired and
 * receipted before the complete inventory enters the private workspace. */
public final class McpCatalogAcquisition {
    private final SecureAcquisition acquisition;
    private final ImportWorkspace workspace;

    /** Use the installation's existing secure acquisition and private workspace. */
    public McpCatalogAcquisition(SecureAcquisition acquisition, ImportWorkspace workspace) {
        this.acquisition = Objects.requireNonNull(acquisition);
        this.workspace = Objects.requireNonNull(workspace);
    }

    /** Acquire discovery and at most eight tool pages, then commit a complete private revision. */
    public ImportWorkspace.Draft acquire(Principal owner, ImportWorkspace.Source source, String expected, UUID attempt) {
        if (!McpCatalogAdapter.FORMAT.equals(source.format())
                || !new McpCatalogAdapter().identity().equals(source.adapter()))
            throw new IllegalArgumentException("UNSUPPORTED_FORMAT");
        var documents = new TreeMap<String,SecureAcquisition.Document>();
        var receipts = new TreeMap<String,UUID>();
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(72);
        UUID discoverAttempt = UUID.randomUUID();
        var discovered = acquisition.mcp(owner,source.id(),discoverAttempt,"server/discover",null);
        documents.put("discover",discovered);
        receipts.put("discover",discoverAttempt);
        var capabilities = McpCatalogAdapter.result(new String(discovered.bytes(),java.nio.charset.StandardCharsets.UTF_8));
        if (!McpCatalogAdapter.versions(capabilities).contains(McpCatalogAdapter.FORMAT.version())
                || !capabilities.has("capabilities")
                || !capabilities.get("capabilities").isJsonObject()
                || !capabilities.getAsJsonObject("capabilities").has("tools")
                || !capabilities.getAsJsonObject("capabilities").get("tools").isJsonObject())
            throw new IllegalStateException("UNSUPPORTED_PROTOCOL");
        String cursor = null;
        var seen = new HashSet<String>();
        int bytes = discovered.evidence().bytes();
        for (int page=0;page<8;page++) {
            if (System.nanoTime() >= deadline) throw new IllegalStateException("CATALOG_TIMEOUT");
            UUID pageAttempt = UUID.randomUUID();
            var document = acquisition.mcp(owner,source.id(),pageAttempt,"tools/list",cursor);
            bytes += document.evidence().bytes();
            if (bytes > 131072) throw new IllegalStateException("CATALOG_LIMIT");
            String id = "page"+page;
            documents.put(id,document);
            receipts.put(id,pageAttempt);
            var listing = McpCatalogAdapter.result(new String(document.bytes(),java.nio.charset.StandardCharsets.UTF_8));
            if (!listing.has("tools") || !listing.get("tools").isJsonArray())
                throw new IllegalStateException("INVALID_CATALOG");
            if (!listing.has("nextCursor") || listing.get("nextCursor").isJsonNull())
                return workspace.submitAcquired(owner,source,expected,attempt,"discover",receipts,documents);
            cursor = listing.get("nextCursor").getAsString();
            if (cursor.isBlank() || cursor.length()>512 || !seen.add(cursor))
                throw new IllegalStateException("REPEATED_CURSOR");
        }
        throw new IllegalStateException("INCOMPLETE_CATALOG");
    }
}
