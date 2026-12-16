// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class QualificationEvidenceCodecTest {
    @Test void legacyAndCompressedEvidenceRetainExactText() {
        assertEquals("{\"legacy\":true}",QualificationEvidenceCodec.decode("{\"legacy\":true}"));
        var text = new StringBuilder("{\"evidence\":\"");
        for (int i=0;i<14000;i++) text.append("qualified αβ ").append(i).append(' ');
        String original = text.append("\"}").toString();
        String stored = QualificationEvidenceCodec.encode(original);
        assertTrue(stored.startsWith("gzip+base64:v1:"));
        assertTrue(stored.length() <= QualificationEvidenceCodec.STORED_LIMIT);
        assertEquals(original,QualificationEvidenceCodec.decode(stored));
        assertThrows(IllegalStateException.class,() -> QualificationEvidenceCodec.decode(
                stored.substring(0,stored.length()-4)));
        assertThrows(IllegalStateException.class,() -> QualificationEvidenceCodec.decode(
                stored.replaceFirst("gzip\\+base64:v1:[0-9]+:","gzip+base64:v1:9999999:")));
        assertThrows(IllegalStateException.class,() -> QualificationEvidenceCodec.decode(
                stored.replace("gzip+base64:v1:","gzip+base64:v2:")));
        assertThrows(IllegalStateException.class,() -> QualificationEvidenceCodec.decode(
                stored.substring(0,stored.length()-1)+"!"));
        String compact = "{\"text\":\""+"a".repeat(200000)+"\"}";
        assertEquals(compact,QualificationEvidenceCodec.decode(QualificationEvidenceCodec.encode(compact)));
        assertThrows(IllegalArgumentException.class,() -> QualificationEvidenceCodec.encode("x".repeat(1048577)));
    }
}
