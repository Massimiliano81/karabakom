// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Short-lived diagnostic credential. Visible ASCII slots make NUL an unambiguous separator.
 * Only the first slot can enter the HTTP encoder. The caller wipes the original envelope plaintext. */
record AiCredential(byte[] token, char[] password) implements AutoCloseable {
    static byte[] encode(String secret, String password) {
        if (password == null) return secret.getBytes(StandardCharsets.US_ASCII);
        if (!password.matches("[!-~]{1,256}")) throw new IllegalArgumentException();
        byte[] bundle = Arrays.copyOf(secret.getBytes(StandardCharsets.US_ASCII), secret.length() + 1 + password.length());
        for (int i = 0; i < password.length(); i++) bundle[secret.length() + 1 + i] = (byte) password.charAt(i);
        return bundle;
    }

    static AiCredential decode(byte[] bundle) {
        int split = 0;
        while (split < bundle.length && bundle[split] != 0) split++;
        char[] password = new char[Math.max(0, bundle.length - split - 1)];
        for (int i = 0; i < password.length; i++) password[i] = (char) bundle[split + 1 + i];
        return new AiCredential(Arrays.copyOf(bundle, split), password);
    }

    @Override public void close() {
        Arrays.fill(token, (byte) 0);
        Arrays.fill(password, (char) 0);
    }

    boolean matches(String id) {
        byte[] value = id.getBytes(StandardCharsets.US_ASCII);
        if (java.security.MessageDigest.isEqual(token, value)) return true;
        if (password.length != value.length) return false;
        int mismatch = 0;
        for (int i = 0; i < password.length; i++) mismatch |= password[i] ^ value[i];
        return mismatch == 0;
    }

    /** Reject reflected credential material without creating a String from the secret. */
    boolean reflected(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (token.length > 0 && i + token.length <= text.length()) {
                int j = 0;
                while (j < token.length && text.charAt(i+j) == token[j]) j++;
                if (j == token.length) return true;
            }
            if (password.length > 0 && i + password.length <= text.length()) {
                int j = 0;
                while (j < password.length && text.charAt(i+j) == password[j]) j++;
                if (j == password.length) return true;
            }
        }
        return false;
    }

    void verifyIdentity(AiGrant policy) {
        try { policy.identity(password); }
        catch (Exception unavailable) { throw new IllegalStateException(); }
    }

    @Override public String toString() { return "[protected]"; }
}
