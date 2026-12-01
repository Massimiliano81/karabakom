// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.nio.file.Path;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFParser;
import org.apache.jena.sparql.util.IsoMatcher;
import org.apache.jena.system.Txn;
import org.apache.jena.tdb2.TDB2Factory;
import org.apache.jena.tdb2.sys.TDBInternal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exercises the upstream node-table codec with trusted fixture data. Decimal
 * storage changed across Jena releases. A shared blank node also checks that
 * graph boundaries and term identities survive an actual write and reopen.
 * The registration endpoint accepts a narrower grammar than this storage probe. */
final class Tdb2TermCompatibilityTest {
    @Test void namedGraphsAndRdfTermsRoundTrip(@TempDir Path directory) {
        String trig = """
                @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
                <urn:graph:a> { <urn:asset> <urn:part> _:label . _:label <urn:text> "pompa"@it . }
                <urn:graph:b> { _:label <urn:amount> "2.125"^^xsd:decimal ;
                    <urn:observed> "2026-03-01T10:00:00Z"^^xsd:dateTimeStamp . }
                """;
        var expected = RDFParser.fromString(trig,Lang.TRIG).toDataset();
        try {
            var writer = TDB2Factory.connectDataset(directory.toString());
            var graph = writer.asDatasetGraph();
            try { Txn.executeWrite(writer,() -> expected.asDatasetGraph().find().forEachRemaining(graph::add)); }
            finally { writer.close(); TDBInternal.expel(graph); }
            var reader = TDB2Factory.connectDataset(directory.toString());
            var reopened = reader.asDatasetGraph();
            try { assertTrue(Txn.calculateRead(reader,() -> IsoMatcher.isomorphic(reopened,expected.asDatasetGraph()))); }
            finally { reader.close(); TDBInternal.expel(reopened); }
        } finally { expected.close(); }
    }
}
