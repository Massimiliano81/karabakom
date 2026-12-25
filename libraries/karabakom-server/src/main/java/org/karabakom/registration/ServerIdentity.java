// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.io.IOException;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import javax.net.ssl.*;

/** The single configured HTTPS identity, also pinned by the local Compose probe. */
record ServerIdentity(SSLContext context, X509Certificate certificate) {
    static ServerIdentity load() throws IOException {
        var file = System.getenv("KARABAKOM_TLS_KEYSTORE");
        var secret = System.getenv("KARABAKOM_TLS_PASSWORD_FILE");
        if (file == null || secret == null) throw new IOException("Missing TLS key configuration");
        char[] password = Files.readString(Path.of(secret)).replaceFirst("[\\r\\n]+$", "").toCharArray();
        try (var input = Files.newInputStream(Path.of(file))) {
            var store = KeyStore.getInstance("PKCS12");
            store.load(input,password);
            var aliases = Collections.list(store.aliases()).stream().filter(alias -> {
                try { return store.isKeyEntry(alias); }
                catch (KeyStoreException invalid) { throw new IllegalStateException(invalid); }
            }).toList();
            if (aliases.size()!=1 || !(store.getKey(aliases.getFirst(),password) instanceof PrivateKey) ||
                    !(store.getCertificate(aliases.getFirst()) instanceof X509Certificate leaf))
                throw new IOException("Expected one TLS server identity");
            leaf.checkValidity();
            var names = leaf.getSubjectAlternativeNames();
            if (names==null || names.stream().noneMatch(entry -> Set.of(2,7).contains(entry.getFirst()))) throw new IOException("Missing certificate subject alternative name");
            var keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keys.init(store,password);
            var context = SSLContext.getInstance("TLS");
            context.init(keys.getKeyManagers(),null,null);
            return new ServerIdentity(context, leaf);
        } catch (GeneralSecurityException invalid) { throw new IOException("Invalid TLS server identity"); }
        finally { Arrays.fill(password,'\0'); }
    }
}
