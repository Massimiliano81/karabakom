// SPDX-License-Identifier: Apache-2.0
package org.karabakom.consumer;

import java.io.IOException;

/** Safe client failure. HTTP status is zero when no HTTP response was received. */
public final class ConsumerException extends IOException {
    private final String code;
    private final int status;

    ConsumerException(String code, int status) {
        super((status == 0 ? "" : "HTTP " + status + " ") + code);
        this.code = code;
        this.status = status;
    }

    public String code() { return code; }
    public int status() { return status; }
}
