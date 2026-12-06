// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.io.IOException;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises installation state transitions against the real native distribution.
 * File comparisons protect administrator comments and the previous accepted lock
 * across both validation and publication failures. */
class InstallationTest {
    @TempDir Path directory;
    private static final String BASE = "karabakom:\n  setup:\n    version: 1\n";
    private Installation service() { return new Installation(directory); }
    private void write(String text) throws IOException { Files.writeString(directory.resolve("karabakom.yaml"), text); }

    @Test void restart() throws Exception {
        write(BASE + "    profiles: [core]\n");
        assertThrows(IOException.class, service()::startup);
        String accepted = service().apply();
        assertEquals(accepted, service().plan());
        String equivalent = "# comment\n" + BASE + "    ontologies: {native: {enabled: true}}\n    profiles: [core]\n";
        write(equivalent);
        try (var loaded = service().startup()) {
            assertEquals(832, loaded.engine().statistics().graph().quadCount());
            assertEquals(8, loaded.engine().statistics().graph().namedGraphCount());
            assertEquals(loaded.identity(), service().verify());
        }
        assertEquals(equivalent, Files.readString(directory.resolve("karabakom.yaml")));
        write(BASE);
        assertThrows(IOException.class, service()::startup);
        write(BASE + "    ontologies: {missing: {}}\n");
        assertThrows(IllegalArgumentException.class, service()::apply);
        assertEquals(accepted, service().show());
    }

    @Test void missingYamlAndBadLock() throws Exception {
        assertThrows(IOException.class, service()::plan);
        write(BASE);
        var lock = directory.resolve("karabakom.lock.json");
        Files.writeString(lock, "{");
        assertThrows(RuntimeException.class, service()::startup);
        Files.writeString(lock, "{\"lockVersion\":2}");
        assertThrows(IOException.class, service()::startup);
    }

    @Test void replacementFailureCleansCandidate() throws Exception {
        write(BASE);
        Path obstruction = Files.createDirectory(directory.resolve("karabakom.lock.json"));
        Files.writeString(obstruction.resolve("keep"), "existing");
        assertThrows(IOException.class, service()::apply);
        try (var files = Files.list(directory)) { assertEquals(2, files.count()); }
        assertEquals("existing", Files.readString(obstruction.resolve("keep")));
    }

    @ParameterizedTest
    @ValueSource(strings={"unknown: true", "version: 2", "ontologies: [", "ontologies: !!java.lang.String x",
        "ontologies: {native: {}, native: {}}", "ontologies: {native: {enabled: false}}",
        "ontologies: {native: {entry: alias}}", "ontologies: {missing: {}}", "ontologies: {fibo: {release: old}}",
        "ontologies: {native: {artifact-version: wrong}}", "resolution: {offline: false}", "profiles: [unknown]"})
    void rejectsInvalidIntent(String field) throws Exception {
        write(BASE + "    " + field + "\n");
        assertThrows(Exception.class, service()::apply);
        assertFalse(Files.exists(directory.resolve("karabakom.lock.json")));
    }

    @Test void rejectsUnsupportedFormat() throws Exception {
        write(BASE.replace("version: 1", "version: 2"));
        assertThrows(IllegalArgumentException.class, service()::plan);
    }

    @Test void reapplyAcceptsNewIntentAndPinsProfileClosure() throws Exception {
        write(BASE);
        service().apply();
        String oldIdentity = service().verify();
        write(BASE + "    profiles: [complete-native]\n");
        assertThrows(IOException.class, service()::verify);
        var metadata = com.google.gson.JsonParser.parseString(service().apply()).getAsJsonObject();
        assertEquals(8, metadata.getAsJsonObject("profiles").size());
        assertNotEquals(oldIdentity, service().verify());
    }

    @Test void equivalentResolvedReleaseHasSameCompositionIdentity() throws Exception {
        write(BASE);
        service().apply();
        String identity = service().verify();
        write(BASE + "    ontologies: {native: {artifact-version: '0.1.0-SNAPSHOT'}}\n");
        assertThrows(IOException.class, service()::verify);
        service().apply();
        assertEquals(identity, service().verify());
    }
}
