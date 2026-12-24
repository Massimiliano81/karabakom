// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import org.apache.jena.graph.Triple;
import org.apache.jena.rdf.model.ModelFactory;
import org.karabakom.engine.matching.CustomerVocabulary;
import org.karabakom.engine.matching.VocabularyAccess;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFParser;
import org.apache.jena.riot.system.ErrorHandlerFactory;
import org.apache.jena.riot.system.StreamRDFBase;

/** Offline inspection of a bounded, single-root customer vocabulary. Never dereference input IRIs. */
public final class ExternalOntology {
    private static final String OWL = "http://www.w3.org/2002/07/owl#";
    private static final String TYPE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";
    private static final String SKOS = "http://www.w3.org/2004/02/skos/core#";
    private static final Set<String> LABELS = Set.of("http://www.w3.org/2000/01/rdf-schema#label",
            SKOS+"prefLabel", SKOS+"altLabel", SKOS+"hiddenLabel");
    private static final int LIMIT = 131072;

    private ExternalOntology() {}

    /** Source integrity check shared by staging and recovery. */
    public static String sourceHash(byte[] bytes) {
        if (bytes.length == 0 || bytes.length > LIMIT) throw new IllegalArgumentException();
        return Inventory.digest(bytes);
    }

    /** Require renewed review even when only a different inventory item has changed. */
    public static String acceptance(String revision, OntologyInventory.Preview preview) {
        return Inventory.digest((revision+preview.digest()).getBytes(StandardCharsets.US_ASCII));
    }

    static Set<Triple> parse(byte[] bytes) {
        var triples = new HashSet<Triple>();
        try {
            var source = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            // Exclude quoted triples and typed value parsers from this lexical profile.
            if (source.contains("<<") || source.contains("^^")) throw new IllegalArgumentException();
            RDFParser.fromString(source,Lang.NTRIPLES).strict(true).checking(true)
                    .errorHandler(ErrorHandlerFactory.errorHandlerStrictNoLogging).parse(new StreamRDFBase() {
                @Override public void triple(Triple t) {
                    if (!t.getSubject().isURI() || !t.getPredicate().isURI()
                            || !(t.getObject().isURI() || t.getObject().isLiteral())
                            || triples.size() >= 2048) throw new IllegalArgumentException();
                    triples.add(t);
                }
            });
        } catch (IOException | RuntimeException invalid) {
            throw new IllegalArgumentException("INVALID_NTRIPLES");
        }
        return triples;
    }

    private static String single(Set<String> values) {
        if (values.size()!=1) throw new IllegalArgumentException("INVALID_EDITION");
        return values.iterator().next();
    }

    private static boolean overlaps(String root, String other) {
        if (other == null) return false;
        String base = other.replaceFirst("^http://","https://").replaceFirst("[/#]$","");
        return root.equals(base) || root.startsWith(base+"/") || base.startsWith(root+"/")
                || base.startsWith(root+"#");
    }

    /** Recheck a retained source against the current lock. Import claims cannot grant equivalence. */
    public static CustomerVocabulary candidate(OntologyInventory inventory, Path directory,
            OntologyInventory.Preview preview, byte[] bytes, boolean confirmed, VocabularyAccess active,
            long end) throws IOException {
        return candidate(inventory,directory,preview,bytes,confirmed,active,end,inventory.composition(),Set.of());
    }

    /** Active managed dependencies are resolved by exact version in the owning store. */
    public static CustomerVocabulary candidate(OntologyInventory inventory, Path directory,
            OntologyInventory.Preview preview, byte[] bytes, boolean confirmed, VocabularyAccess active,
            long end,String effective,Set<String> versions) throws IOException {
        var available = inventory.loadedIdentities(directory);
        available.addAll(versions);
        if (!available.containsAll(preview.dependencies())) throw new IllegalStateException("INACTIVE_DEPENDENCY");
        var edition = preview.edition();
        var meta = edition.coordinates();
        if (!preview.matches(inventory.identity()) || !preview.composition().equals(inventory.composition())
                || !sourceHash(bytes).equals(preview.candidate()))
            throw new ConcurrentModificationException();
        boolean untagged = !"0".equals(meta.get("untagged"));
        if (confirmed != untagged || confirmed && !"ENGLISH".equals(meta.get("language")))
            throw new IllegalStateException("LANGUAGE_SCOPE_REQUIRED");
        var model = ModelFactory.createDefaultModel();
        try {
            for (var triple : parse(bytes)) {
                if (triple.getSubject().getURI().equals(edition.ontologyIri()) && triple.getPredicate().getURI().equals(TYPE))
                    continue;
                model.getGraph().add(triple);
            }
            VocabularyAccess pinned = visitor -> {
                var current = active.visit(visitor);
                if (!effective.equals(current.composition())) throw new ConcurrentModificationException();
                return current;
            };
            return new CustomerVocabulary(pinned,model,preview.digest(),confirmed,end);
        } finally { model.close(); }
    }

    /** Preview is inactive. Candidate identifies source bytes, not a proposed engine composition. */
    public static OntologyInventory.Preview inspect(OntologyInventory inventory, Path directory, byte[] bytes,
            String name, String license, String language) throws IOException {
        return inspect(inventory,directory,bytes,name,license,language,Set.of());
    }

    /** Other staged customer dependencies must use an exact immutable version IRI. */
    public static OntologyInventory.Preview inspect(OntologyInventory inventory, Path directory, byte[] bytes,
            String name, String license, String language, Set<String> stagedVersions) throws IOException {
        String hash = sourceHash(bytes);
        if (!name.matches("[A-Za-z0-9][A-Za-z0-9 ._-]{0,79}") || !license.matches("[A-Za-z0-9][A-Za-z0-9 ._+()-]{0,95}")
                || !Set.of("TAGGED","ENGLISH").contains(language)) throw new IllegalArgumentException("INVALID_DECLARATION");
        var loaded = inventory.loadedIdentities(directory);
        var triples = parse(bytes);
        var roots = new HashSet<String>();
        for (var t : triples)
            if (t.getPredicate().getURI().equals(TYPE) && t.getObject().isURI()
                    && t.getObject().getURI().equals(OWL+"Ontology")) roots.add(t.getSubject().getURI());
        String root = single(roots);
        if (root.length()>200 || !root.matches("https://[a-z0-9.-]+/[A-Za-z0-9_/-]*[A-Za-z0-9_-]")
                || root.indexOf("//",8)>=0 || URI.create(root).getHost()==null)
            throw new IllegalArgumentException("INVALID_NAMESPACE");
        var host = URI.create(root).getHost();
        for (var reserved : List.of("karabakom.org","w3.org","purl.org","xmlns.com","schema.org"))
            if (host.equals(reserved) || host.endsWith("."+reserved)) throw new IllegalArgumentException("NAMESPACE_CONFLICT");
        if (loaded.stream().anyMatch(id -> overlaps(root,id)) || inventory.entries().stream().anyMatch(e ->
                overlaps(root,e.ontologyIri()) || overlaps(root,e.versionIri())))
            throw new IllegalArgumentException("NAMESPACE_CONFLICT");
        var versions = new HashSet<String>();
        var imports = new TreeSet<String>();
        int english=0, untagged=0, other=0;
        for (var t : triples) {
            var subject = t.getSubject().getURI();
            var property = t.getPredicate().getURI();
            var value = t.getObject();
            if (!subject.equals(root) && !(subject.startsWith(root+"#") && subject.length()>root.length()+1))
                throw new IllegalArgumentException("NAMESPACE_CONFLICT");
            if (property.equals(OWL+"versionIRI") || property.equals(OWL+"imports")) {
                if (!subject.equals(root) || !value.isURI()) throw new IllegalArgumentException("INVALID_EDITION");
                if (property.equals(OWL+"versionIRI")) versions.add(value.getURI());
                else if (!loaded.contains(value.getURI()) && !stagedVersions.contains(value.getURI())) throw new IllegalArgumentException("MISSING_IMPORT");
                else imports.add(value.getURI());
            } else if (LABELS.contains(property)) {
                if (!value.isLiteral() || value.getLiteralLexicalForm().isBlank())
                    throw new IllegalArgumentException("INVALID_LABEL");
                var tag = value.getLiteralLanguage();
                if (tag.isEmpty()) untagged++;
                else {
                    Locale locale;
                    try { locale = new Locale.Builder().setLanguageTag(tag).build(); }
                    catch (IllformedLocaleException invalid) { throw new IllegalArgumentException("INVALID_LABEL"); }
                    if ((tag.equalsIgnoreCase("en") || tag.regionMatches(true,0,"en-",0,3))
                            && locale.getLanguage().equals("en")) english++;
                    else other++;
                }
            }
        }
        String version = single(versions);
        if (!version.startsWith(root+"/") || !version.substring(root.length()+1).matches("[a-zA-Z0-9][a-zA-Z0-9._-]{0,47}"))
            throw new IllegalArgumentException("INVALID_EDITION");
        if (english+untagged==0) throw new IllegalArgumentException("NO_ENGLISH_EVIDENCE");
        var metadata = Map.of("sha256",hash,"language",language,"english",Integer.toString(english),
                "untagged",Integer.toString(untagged),"other",Integer.toString(other),"format","N-TRIPLES");
        var edition = new OntologyInventory.Edition("external-"+hash,"default",List.of("default"),name,
                "customer",version.substring(root.length()+1),root,version,metadata,license,
                List.of(),List.of(),false,false,false);
        var dependencies = List.copyOf(imports);
        return new OntologyInventory.Preview(inventory.composition(),hash,edition,dependencies,1,
                OntologyInventory.pin(inventory.identity(),inventory.composition(),hash,edition,dependencies,1));
    }
}
