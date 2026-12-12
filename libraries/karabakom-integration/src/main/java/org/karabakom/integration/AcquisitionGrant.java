// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.net.*;
import java.util.*;
import java.security.KeyStore;

/** Trusted installation grant for one metadata GET, one source configuration and exact peer addresses
 * (IPv4 /32 or IPv6 /128). An absent CA store selects the JSSE platform trust anchors.
 * The constructor snapshots trust into a private client context without client keys. */
public final class AcquisitionGrant {
    final ContractSource source;
    final OutboundDestination destination;
    final CredentialReference credential;
    final boolean requireVerifiedSignature;

    /** Exact source pinned by the administrator for this outbound grant. */
    public ContractSource source() { return source; }

    /** Restrict acquisition to a canonical HTTPS path, with no redirects, queries or user info. */
    public AcquisitionGrant(ContractSource source, URI uri, Set<InetAddress> peers,
                            CredentialReference credential, KeyStore anchors) {
        this(source, uri, peers, credential, anchors, false);
    }

    /** Check a published endpoint against the same canonical HTTPS URI profile as acquisition. */
    public static void requireEndpoint(URI endpoint) {
        OutboundDestination.requireEndpoint(endpoint);
    }

    /** A required signer policy cannot be met by the unsigned-card acquisition profile. */
    public AcquisitionGrant(ContractSource source, URI uri, Set<InetAddress> peers,
                            CredentialReference credential, KeyStore anchors, boolean requireVerifiedSignature) {
        this.source = Objects.requireNonNull(source);
        this.destination = new OutboundDestination(uri, peers, anchors);
        this.credential = credential;
        this.requireVerifiedSignature = requireVerifiedSignature;
    }

    /** Bind the standard public card path to an explicitly approved HTTPS origin and exact peers. */
    public static AcquisitionGrant a2aWellKnown(ContractSource source, URI origin,
            Set<InetAddress> peers, KeyStore anchors) {
        if (!A2aCardAdapter.FORMAT.equals(source.format()) || origin.getRawPath()==null
                || !origin.getRawPath().matches("/?") || origin.getRawQuery()!=null
                || origin.getRawFragment()!=null || origin.getRawUserInfo()!=null)
            throw new IllegalArgumentException("INVALID_DESTINATION");
        return new AcquisitionGrant(source,origin.resolve("/.well-known/agent-card.json"),peers,null,anchors);
    }
}
