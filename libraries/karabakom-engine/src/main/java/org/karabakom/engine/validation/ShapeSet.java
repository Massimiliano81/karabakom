// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.validation;

import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.apache.jena.graph.Triple;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.riot.out.NodeFmtLib;
import org.karabakom.engine.ontology.OntologyResourceLoader;

/** Immutable snapshot of explicitly supplied shape triples. The ID identifies this
 * capture, including anonymous shape identities. Synchronize external writers during
 * capture. Local resource models are owned only during loading. Shape parsing and
 * profile qualification take place per validation, without a shared provider cache. */
public final class ShapeSet {
    private final List<Triple> triples;
    private final String digest;
    private final UUID id = UUID.randomUUID();
    private final List<String> paths;

    private ShapeSet(Set<Triple> triples, List<String> paths) {
        this.triples = List.copyOf(triples);
        this.paths = List.copyOf(paths);
        try {
            var sha256 = MessageDigest.getInstance("SHA-256");
            this.triples.stream().map(t -> NodeFmtLib.strNT(t.getSubject()) + " " + NodeFmtLib.strNT(t.getPredicate())
                    + " " + NodeFmtLib.strNT(t.getObject()) + " .\n").sorted()
                    .forEach(line -> sha256.update(line.getBytes(StandardCharsets.UTF_8)));
            digest = HexFormat.of().formatHex(sha256.digest());
        } catch (NoSuchAlgorithmException unavailable) { throw new IllegalStateException(unavailable); }
    }

    /** Captures one or more caller-owned models as an explicit RDF union. */
    public static ShapeSet copyOf(int limit, Model... models) {
        if (limit < 0) throw new IllegalArgumentException("Negative shape capture limit");
        var triples = new LinkedHashSet<Triple>();
        for (var model : models) collect(model, limit, triples);
        return new ShapeSet(triples, List.of());
    }

    /** Loads only local classpath resources with the existing strict RDF loader.
     * Resource access and RDF syntax errors propagate from that loader. */
    public static ShapeSet load(int limit, String... paths) {
        if (limit < 0) throw new IllegalArgumentException("Negative shape capture limit");
        var loader = new OntologyResourceLoader();
        var triples = new LinkedHashSet<Triple>();
        for (String path : paths) {
            var model = loader.load(path);
            try { collect(model, limit, triples); }
            finally { model.close(); }
        }
        return new ShapeSet(triples, List.of(paths));
    }

    private static void collect(Model model, int limit, Set<Triple> triples) {
        var it = model.getGraph().find();
        try {
            while (it.hasNext()) {
                var triple = it.next();
                if (triples.size() >= limit && !triples.contains(triple))
                    throw new IllegalArgumentException("Shape capture limit exceeded");
                triples.add(triple);
            }
        } finally { it.close(); }
    }

    /** Identity of this immutable capture, reusable across requests. */
    public UUID id() { return id; }
    /** Explicit classpath inputs, empty for caller-owned models. */
    public List<String> paths() { return paths; }
    /** Exact number of distinct triples in the captured shapes graph. */
    public int size() { return triples.size(); }
    /** Immutable shape definition for resolving source-shape nodes in detached findings. */
    public List<Triple> triples() { return triples; }
    /** SHA-256 over sorted UTF-8 N-Triples lines using the capture's blank-node labels. */
    public String digest() { return digest; }
}
