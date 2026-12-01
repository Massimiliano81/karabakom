// SPDX-License-Identifier: Apache-2.0
package org.karabakom.provider;

import java.io.IOException;
import java.time.Duration;

/** Application-owned thread-safe source of machine bearer credentials. Return promptly
 * within the supplied remaining budget, honoring interruption. A rejected token is
 * supplied on the single authentication retry so caches can invalidate by identity.
 * Implementations must keep credentials and token endpoint responses out of diagnostics. */
@FunctionalInterface
public interface AccessTokenProvider {
    /** Acquire a usable credential, optionally replacing the credential rejected by the server. */
    String acquire(String rejectedToken, Duration remaining) throws IOException, InterruptedException;
}
