// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** One authenticated credential. The caller supplies authoritative binding
 * data and a wrapping nonce already burned for the selected epoch. */
final class AiEnvelope {
    private static final SecureRandom RANDOM = new SecureRandom();

    static byte[] random(int size) {
        byte[] bytes = new byte[size];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    private static byte[] tuple(String... fields) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var output = new DataOutputStream(bytes)) {
            for (String field : fields) {
                byte[] encoded = field.getBytes(StandardCharsets.UTF_8);
                output.writeInt(encoded.length);
                output.write(encoded);
            }
        }
        return bytes.toByteArray();
    }

    private static byte[] crypt(int mode, byte[] key, byte[] iv, byte[] value, String... fields) throws Exception {
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        cipher.updateAAD(tuple(fields));
        return cipher.doFinal(value);
    }

    static String create(byte[] key, byte[] nonce, String installation, String epoch,
                         String binding, byte[] secret) throws Exception {
        if (secret.length < 1 || secret.length > 8192) throw new IllegalArgumentException();
        byte[] data = random(32);
        try {
            byte[] iv = random(12);
            byte[] payload = crypt(Cipher.ENCRYPT_MODE, data, iv, secret, "ai.payload.1", installation, binding);
            return wrap(key, nonce, installation, epoch, binding, data,
                    ByteBuffer.allocate(12 + payload.length).put(iv).put(payload).array());
        } finally { Arrays.fill(data, (byte) 0); }
    }

    private static String wrap(byte[] key, byte[] nonce, String installation, String epoch,
                               String binding, byte[] data, byte[] payload) throws Exception {
        byte[] wrapped = crypt(Cipher.ENCRYPT_MODE, key, nonce, data, "ai.wrap.1", installation, binding, epoch);
        return Base64.getEncoder().encodeToString(ByteBuffer.allocate(60 + payload.length)
                .put(nonce).put(wrapped).put(payload).array());
    }

    private static byte[] unwrap(ByteBuffer bytes, byte[] key, String installation,
                                 String epoch, String binding) throws Exception {
        byte[] nonce = new byte[12], wrapped = new byte[48];
        bytes.get(nonce).get(wrapped);
        return crypt(Cipher.DECRYPT_MODE, key, nonce, wrapped, "ai.wrap.1", installation, binding, epoch);
    }

    static String rewrap(String envelope, byte[] old, byte[] key, byte[] nonce, String installation,
                         String priorEpoch, String epoch, String binding) throws Exception {
        var bytes = ByteBuffer.wrap(Base64.getDecoder().decode(envelope));
        byte[] data = unwrap(bytes, old, installation, priorEpoch, binding);
        try {
            return wrap(key, nonce, installation, epoch, binding, data, Arrays.copyOfRange(bytes.array(), 60, bytes.limit()));
        } finally { Arrays.fill(data, (byte) 0); }
    }

    static byte[] read(String envelope, byte[] key, String installation, String epoch, String binding) throws Exception {
        if (envelope.length() > 12000) throw new IllegalArgumentException();
        var bytes = ByteBuffer.wrap(Base64.getDecoder().decode(envelope));
        byte[] data = unwrap(bytes, key, installation, epoch, binding);
        try {
            byte[] iv = new byte[12];
            bytes.get(iv);
            byte[] payload = new byte[bytes.remaining()];
            bytes.get(payload);
            return crypt(Cipher.DECRYPT_MODE, data, iv, payload, "ai.payload.1", installation, binding);
        } finally { Arrays.fill(data, (byte) 0); }
    }
}
