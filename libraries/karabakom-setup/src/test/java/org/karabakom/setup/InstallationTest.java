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

    @Test void validationBudgetIsLocalAndPreservesDefaultLocks() throws Exception {
        String config = BASE + "    profiles: [core]\n";
        write(config);
        var original = service().apply();
        assertFalse(original.contains("maxDataTriples"));
        var identity = service().verify();
        write(config + "    max-data-triples: 200000\n");
        assertEquals(original, service().plan());
        assertEquals(identity, service().verify());
        write(config + "    max-data-triples: 862\n");
        assertTrue(assertThrows(IOException.class, service()::apply).getMessage().contains("INPUT_LIMIT"));
        assertEquals(original, service().show());
        write(config + "    max-data-triples: 863\n");
        assertThrows(IOException.class, service()::startup);
        assertNotEquals(original, service().apply());
        try (var loaded = service().startup()) {
            assertEquals(identity, loaded.identity());
            assertEquals(863, loaded.validationOptions().maxDataTriples());
        }
        write(config + "    max-data-triples: 500000\n");
        assertThrows(IOException.class, service()::verify);
        service().apply();
        try (var loaded = service().startup()) {
            assertEquals(500000, loaded.validationOptions().maxDataTriples());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "500001", "999999999999", "01", "1.5", "true", "'1000'", "null",
            "{}", "1000\n    max-data-triples: 1200"})
    void rejectsInvalidDataBudget(String value) throws Exception {
        write(BASE + "    max-data-triples: " + value + "\n");
        assertThrows(IllegalArgumentException.class, service()::plan);
        assertFalse(Files.exists(directory.resolve("karabakom.lock.json")));
    }

    @Test void restart() throws Exception {
        write(BASE + "    profiles: [core]\n");
        assertThrows(IOException.class, service()::startup);
        String accepted = service().apply();
        assertEquals(accepted, service().plan());
        String equivalent = "# comment\n" + BASE + "    ontologies: {native: {enabled: true}}\n    profiles: [core]\n";
        write(equivalent);
        try (var loaded = service().startup()) {
            assertEquals(863, loaded.engine().statistics().graph().quadCount());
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
