// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

/** Pure synthetic normalization cases without installation or storage. */
class SyntheticAdapterTest {
    private final SyntheticAdapter adapter = new SyntheticAdapter();

    @ParameterizedTest @ValueSource(strings = {"balance input", "claim", "assembly extension", "native input"})
    void crossDomainNormalization(String document) {
        var result = adapter.normalize(SyntheticAdapter.FORMAT, document);
        assertEquals(result, adapter.normalize(SyntheticAdapter.FORMAT, document));
        assertEquals(document.split(" ")[0], result.candidate().operations().getFirst().key());
        assertEquals(document.endsWith(" input") ? List.of() : List.of(document.endsWith(" extension")
                ? IntegrationAdapter.Severity.UNSUPPORTED : IntegrationAdapter.Severity.MISSING),
                result.diagnostics().stream().map(IntegrationAdapter.Diagnostic::severity).toList());
    }

    @Test void rejectsInvalidOrUnsupportedEvidence() {
        assertNull(adapter.normalize(SyntheticAdapter.FORMAT, "invalid!").candidate());
        assertEquals(IntegrationAdapter.Severity.UNSUPPORTED,
                adapter.normalize(new IntegrationAdapter.Format("other","text/plain","1"), "native")
                        .diagnostics().getFirst().severity());
    }

}
