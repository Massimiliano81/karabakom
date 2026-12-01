// SPDX-License-Identifier: Apache-2.0
package org.karabakom.provider;

import java.io.IOException;

/** Credential-safe failure of an SDK exchange. HTTP status zero indicates a local
 * failure. Known registration error codes are preserved for application decisions. */
public final class ProviderException extends IOException {
    private final int status;
    ProviderException(int status, String code) { super(code); this.status = status; }
    /** HTTP response status, or zero when no usable response arrived. */
    public int status() { return status; }
    /** Stable diagnostic without request or response content. */
    public String code() { return getMessage(); }
}
