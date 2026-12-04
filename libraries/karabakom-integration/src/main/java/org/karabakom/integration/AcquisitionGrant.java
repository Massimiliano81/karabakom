// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.net.*;
import java.util.*;
import java.security.KeyStore;

/** Trusted installation grant for one metadata GET, one source configuration and exact peer addresses
 * (IPv4 /32 or IPv6 /128). An absent CA store selects the JSSE platform trust anchors.
 * The constructor snapshots trust into a private client context without client keys. */
public final class AcquisitionGrant {
    final ImportWorkspace.Source source;
    final OutboundDestination destination;
    final CredentialReference credential;

    /** Restrict acquisition to a canonical HTTPS path, with no redirects, queries or user info. */
    public AcquisitionGrant(ImportWorkspace.Source source, URI uri, Set<InetAddress> peers,
                            CredentialReference credential, KeyStore anchors) {
        this.source = Objects.requireNonNull(source);
        this.destination = new OutboundDestination(uri, peers, anchors);
        this.credential = credential;
    }
}
