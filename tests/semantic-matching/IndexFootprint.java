// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.lang.instrument.Instrumentation;
import java.lang.reflect.Array;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.persistence.MatchingVocabularyAccess;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;
import org.karabakom.engine.matching.InstalledConceptIndex;

/** Standalone synthetic benchmark probe. Counts all instance objects reachable from the detached
 * index once, including shared strings and collection sentinels. This is a reachable-size estimate
 * for the running VM, not a retained-size calculation. Static fields, stacks and native memory
 * are outside its scope. The probe requires the matching test classpath and an isolated store. */
public final class IndexFootprint {
    private static Instrumentation instrumentation;

    /** JVM premain receives only the standard object sizing interface. No classes are transformed. */
    public static void premain(String args, Instrumentation agent) {
        instrumentation = agent;
    }

    private static long reachableBytes(Object root) throws ReflectiveOperationException {
        var seen = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
        var queue = new ArrayDeque<Object>();
        queue.add(root);
        long bytes = 0;
        while (!queue.isEmpty()) {
            Object value = queue.removeFirst();
            if (!seen.add(value)) continue;
            bytes += instrumentation.getObjectSize(value);
            Class<?> type = value.getClass();
            if (type.isArray()) {
                if (!type.componentType().isPrimitive()) {
                    for (int i = 0; i < Array.getLength(value); i++) {
                        Object child = Array.get(value, i);
                        if (child != null) queue.add(child);
                    }
                }
            } else {
                for (Class<?> parent = type; parent != null; parent = parent.getSuperclass()) {
                    for (var field : parent.getDeclaredFields()) {
                        if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) continue;
                        field.setAccessible(true);
                        Object child = field.get(value);
                        if (child != null) queue.add(child);
                    }
                }
            }
        }
        return bytes;
    }

    /** Opens five new temporary synthetic stores using the repository configuration files. */
    public static void main(String[] args) throws Exception {
        Path configDirectory = Path.of(args[0]);
        for (String profile : new String[]{"Native", "Banking", "Insurance", "Manufacturing", "Combined"}) {
            Path directory = Files.createTempDirectory(Path.of(args[1]), "footprint-");
            String config = switch (profile) {
                case "Native" -> Files.readString(configDirectory.resolve("karabakom.example.yaml"));
                case "Combined" -> "karabakom:\n  setup: {version: 1, ontologies: {iof: {}, saref: {}, ssn: {}, insurance: {}, fibo: {}}}\n";
                default -> Files.readString(configDirectory.resolve(profile.toLowerCase(java.util.Locale.ROOT) + ".yaml"));
            };
            Files.writeString(directory.resolve("karabakom.yaml"), config + "\n  persistence: {version: 1, type: tdb2, directory: db}\n");
            var installation = new Installation(directory);
            installation.apply();
            try (var store = Tdb2KnowledgeStore.create(installation)) {
                var index = new InstalledConceptIndex(new MatchingVocabularyAccess((ImportStorage) store,
                        ignored -> true), System.nanoTime() + Duration.ofSeconds(30).toNanos());
                System.out.println(profile + " " + index.composition + " " + index.count + " " + reachableBytes(index));
            }
        }
    }
}
