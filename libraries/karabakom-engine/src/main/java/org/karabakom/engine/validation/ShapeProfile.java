// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.validation;

import java.util.Locale;
import java.util.Set;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.regex.Pattern;
import org.apache.jena.graph.Graph;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.Triple;
import org.apache.jena.query.QueryFactory;
import org.apache.jena.query.Syntax;
import org.apache.jena.shacl.Shapes;
import org.apache.jena.shacl.ShaclValidator;
import org.apache.jena.sparql.pfunction.PropertyFunctionRegistry;
import org.apache.jena.vocabulary.RDF;
import org.karabakom.engine.ontology.OntologyResourceLoader;

/** Admission profile for trusted local shapes. Check every triple before handing the graph
 * to Jena, including constraints outside the target closure. Jena's packaged syntax
 * shapes supplement its parser. SPARQL admission uses a positive lexical subset plus
 * the SPARQL 1.1 parser. No global ARQ context or function registry is changed. */
final class ShapeProfile {
    private static final String SH = "http://www.w3.org/ns/shacl#";
    static final Set<String> PREDICATES = Set.of("targetClass", "targetNode", "targetSubjectsOf",
            "targetObjectsOf", "class", "datatype", "minCount", "maxCount", "minLength", "maxLength",
            "minInclusive", "lessThan", "pattern", "nodeKind", "in", "hasValue", "node", "property", "closed",
            "ignoredProperties", "and", "or", "not", "message", "severity", "path", "alternativePath",
            "inversePath", "sparql", "select");
    private static final Set<String> WORDS = Set.of("prefix", "select", "where", "filter", "exists",
            "not", "count", "distinct", "as", "optional", "group", "by", "in", "sameterm", "a");
    private static final Set<String> REFERENCES = Set.of(SH + "node", SH + "property", SH + "and", SH + "or",
            SH + "not", SH + "alternativePath", RDF.first.getURI(), RDF.rest.getURI());
    // Deliberately omit strings, escapes, relative IRIs, comments and vendor syntax.
    private static final Pattern TOKEN = Pattern.compile(
            "\\s+|<https?://[A-Za-z0-9./_:#%-]+>|[A-Za-z][A-Za-z0-9_]*:[A-Za-z0-9_]*"
            + "|[?$][A-Za-z_][A-Za-z0-9_]*|[A-Za-z]+|!=|\\|\\||&&|[{}();,.|*/!]");

    static Shapes parse(ShapeSet source, Graph graph) {
        for (Triple t : source.triples()) {
            String iri = t.getPredicate().getURI();
            if (iri.equals(RDF.type.getURI())) {
                var type = t.getObject();
                if (!type.isURI() || !Set.of(SH + "NodeShape", SH + "PropertyShape",
                        "http://www.w3.org/2000/01/rdf-schema#Class").contains(type.getURI()))
                    throw new UnsupportedOperationException("Unqualified shape type: " + type);
            } else if (!iri.equals(RDF.first.getURI()) && !iri.equals(RDF.rest.getURI())) {
                if (!iri.startsWith(SH) || !PREDICATES.contains(iri.substring(SH.length())))
                    throw new UnsupportedOperationException("Unqualified shapes predicate: " + iri);
                if (iri.equals(SH + "select")) {
                    if (!t.getObject().isLiteral() || !"http://www.w3.org/2001/XMLSchema#string"
                            .equals(t.getObject().getLiteralDatatypeURI()))
                        throw new IllegalArgumentException("sh:select requires a string literal");
                    qualifySelect(t.getObject().getLiteralLexicalForm());
                }
                if (iri.equals(SH + "sparql")) {
                    var queries = graph.find(t.getObject(), org.apache.jena.shacl.vocabulary.SHACL.select, Node.ANY);
                    try {
                        if (!queries.hasNext()) throw new IllegalArgumentException("Missing sh:select");
                        queries.next();
                        if (queries.hasNext()) throw new IllegalArgumentException("Expected a single sh:select");
                    } finally { queries.close(); }
                }
            }
        }
        rejectRecursiveStructures(source);
        var syntax = new OntologyResourceLoader().load("std/shacl-shacl.ttl");
        try {
            var report = ShaclValidator.get().validate(syntax.getGraph(), graph);
            try {
                if (!report.conforms()) throw new IllegalArgumentException("Shape syntax: " + report.getEntries().iterator().next());
            } finally { ShaclValidationEngine.release(report); }
        } finally { syntax.close(); }
        var shapes = Shapes.parse(graph);
        if (shapes.numShapes() == 0) throw new IllegalArgumentException("No SHACL shapes supplied");
        return shapes;
    }

    // Topological removal avoids invoking recursive SHACL or RDF path/list parsing on
    // cycles. Property IRIs in direct paths are terminal even if also used as shapes.
    private static void rejectRecursiveStructures(ShapeSet source) {
        var references = new HashMap<Node,List<Node>>();
        var incoming = new HashMap<Node,Integer>();
        for (var triple : source.triples()) {
            String predicate = triple.getPredicate().getURI();
            var target = triple.getObject();
            if (REFERENCES.contains(predicate) || target.isBlank() &&
                    (predicate.equals(SH + "path") || predicate.equals(SH + "inversePath"))) {
                var parent = triple.getSubject();
                references.computeIfAbsent(parent, ignored -> new ArrayList<>()).add(target);
                incoming.putIfAbsent(parent, 0);
                incoming.merge(target, 1, Integer::sum);
            }
        }
        var ready = new ArrayDeque<Node>();
        incoming.forEach((n, count) -> { if (count == 0) ready.add(n); });
        int visited = 0;
        while (!ready.isEmpty()) {
            visited++;
            for (var child : references.getOrDefault(ready.remove(), List.of())) {
                if (incoming.merge(child, -1, Integer::sum) == 0) ready.add(child);
            }
        }
        if (visited != incoming.size()) throw new UnsupportedOperationException("Cyclic shape, path or list structure");
    }

    private static void qualifySelect(String text) {
        var query = QueryFactory.create(text, Syntax.syntaxSPARQL_11);
        if (!query.isSelectType() || query.hasDatasetDescription() || !query.getResultVars().contains("this"))
            throw new UnsupportedOperationException("Only local SELECT constraints are supported");
        var tokens = TOKEN.matcher(text);
        boolean iriBefore = false;
        for (int pos = 0; pos < text.length(); pos = tokens.end()) {
            if (!tokens.region(pos, text.length()).lookingAt())
                throw new UnsupportedOperationException("Unqualified SPARQL token");
            String token = tokens.group();
            if (token.isBlank()) continue;
            // A dot inside a SPARQL local name belongs to that IRI. Admit only
            // separated triple terminators so a partial name cannot pass IRI checks.
            if (token.equals(".") && tokens.end() < text.length()
                    && !Character.isWhitespace(text.charAt(tokens.end())) && text.charAt(tokens.end()) != '}')
                throw new UnsupportedOperationException("Unqualified SPARQL dot separator");
            if (token.startsWith("$") && !token.equals("$this"))
                throw new UnsupportedOperationException("Unqualified SHACL substitution: " + token);
            if (iriBefore && token.equals("(")) throw new UnsupportedOperationException("IRI calls are prohibited");
            iriBefore = token.contains(":");
            if (iriBefore) {
                String iri = token.startsWith("<") ? token.substring(1, token.length()-1)
                        : query.expandPrefixedName(token);
                if (!(iri.startsWith("http://") || iri.startsWith("https://")) ||
                        PropertyFunctionRegistry.get().isRegistered(iri))
                    throw new UnsupportedOperationException("Unqualified SPARQL IRI: " + iri);
            } else if (Character.isLetter(token.charAt(0)) && !WORDS.contains(token.toLowerCase(Locale.ROOT))) {
                throw new UnsupportedOperationException("Unqualified SPARQL keyword: " + token);
            }
        }
    }
}
