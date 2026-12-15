// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import org.apache.jena.atlas.iterator.Iter;
import org.apache.jena.dboe.base.record.RecordFactory;
import org.apache.jena.graph.Node;
import org.apache.jena.query.Dataset;
import org.apache.jena.tdb2.store.NodeId;
import org.apache.jena.tdb2.store.NodeIdFactory;
import org.apache.jena.tdb2.store.tupletable.TupleIndexRecord;
import org.apache.jena.tdb2.sys.TDBInternal;

/** Reads a bounded range of one journal predicate in TDB2's existing quad index.
 * The private bookmark is only valid for the same physical database generation.
 * A portable restore starts a fresh sweep and retains already verified references. */
final class JournalDecisionRange {
    private static final int PREFIX_BYTES = 2 * NodeId.SIZE;
    private static final RecordFactory KEYS = new RecordFactory(4 * NodeId.SIZE,0);

    record Row(Node subject, Node decision) {}
    record Batch(List<Row> rows, String bookmark, boolean complete) {}

    static String generation(Dataset dataset) {
        var storage = TDBInternal.getDatasetGraphTDB(dataset);
        var path = Path.of(storage.getLocation().getDirectoryPath());
        try {
            var attributes = Files.readAttributes(path,BasicFileAttributes.class);
            return path.toRealPath() + "|" + attributes.creationTime() + "|" + attributes.fileKey();
        } catch (java.io.IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    static Batch batch(Dataset dataset, Node graph, Node predicate, String bookmark, int maximum) {
        var storage = TDBInternal.getDatasetGraphTDB(dataset);
        var graphId = TDBInternal.getNodeId(storage,graph);
        var predicateId = TDBInternal.getNodeId(storage,predicate);
        if (NodeId.isDoesNotExist(graphId) || NodeId.isDoesNotExist(predicateId))
            return new Batch(List.of(),null,true);
        var index = (TupleIndexRecord)TDBInternal.findIndex(dataset.asDatasetGraph(),"GPOS");
        byte[] lower = new byte[4 * NodeId.SIZE];
        NodeIdFactory.set(graphId,lower,0);
        NodeIdFactory.set(predicateId,lower,NodeId.SIZE);
        byte[] upper = lower.clone();
        advance(upper,PREFIX_BYTES);
        if (bookmark != null) {
            byte[] previous = HexFormat.of().parseHex(bookmark);
            if (previous.length != lower.length || !Arrays.equals(lower,0,PREFIX_BYTES,previous,0,PREFIX_BYTES))
                throw new IllegalStateException("JOURNAL_EFFECT_INVALID_BOOKMARK");
            lower = previous;
            advance(lower,lower.length);
        }
        var rows = new ArrayList<Row>();
        String last = bookmark;
        var records = index.getRangeIndex().iterator(KEYS.create(lower),KEYS.create(upper));
        try {
            while (rows.size() < maximum && records.hasNext()) {
                var key = records.next().getKey();
                var subject = TDBInternal.getNode(storage,NodeIdFactory.get(key,3 * NodeId.SIZE));
                var decision = TDBInternal.getNode(storage,NodeIdFactory.get(key,2 * NodeId.SIZE));
                rows.add(new Row(subject,decision));
                last = HexFormat.of().formatHex(key);
            }
            return new Batch(List.copyOf(rows),last,!records.hasNext());
        } finally { Iter.close(records); }
    }

    private static void advance(byte[] key, int end) {
        for (int i = end - 1; i >= 0; i--)
            if (++key[i] != 0) return;
        throw new IllegalStateException("JOURNAL_EFFECT_INVALID_BOOKMARK");
    }
}
