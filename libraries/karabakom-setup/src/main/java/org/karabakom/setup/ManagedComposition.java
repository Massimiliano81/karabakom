// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.riot.Lang;
import org.karabakom.engine.graph.*;
import org.karabakom.engine.matching.*;
import org.karabakom.engine.ontology.*;
import org.karabakom.engine.SemanticEngine;

/** Rebuild the additions to the immutable setup baseline. No setup file or live graph is modified. */
public final class ManagedComposition {
    private ManagedComposition() {}

    public record Selection(OntologyInventory.Preview preview,byte[] source) {
        public Selection { source = source==null ? null : source.clone(); }
        @Override public byte[] source() { return source==null ? null : source.clone(); }
    }

    public static Installation.ConfiguredStorage open(Path directory, Installation.ConfiguredStorage base,
            OntologyInventory inventory, List<Selection> selected) throws IOException {
        var intent = inventory.verifiedIntent(directory);
        var choices = new TreeMap<>(intent.ontologies());
        var customers = new TreeMap<String,Selection>();
        var versions = new HashSet<String>();
        for (var item : selected) {
            var preview = item.preview();
            var edition = preview.edition();
            if (!preview.matches(inventory.identity()) || !inventory.composition().equals(preview.composition())
                    || edition.active() || edition.protectedRoot()) throw new ConcurrentModificationException();
            if (item.source!=null) {
                if (customers.put(edition.ontologyIri(),item)!=null || !versions.add(edition.versionIri()))
                    throw new IllegalStateException("EDITION_CONFLICT");
            } else {
                if (choices.putIfAbsent(edition.distribution(),new Intent.Selection(true,edition.entry(),Map.of()))!=null
                        || !inventory.preview(directory,edition.distribution(),edition.entry()).equals(preview))
                    throw new IllegalStateException("EDITION_CONFLICT");
            }
        }
        var proposed = new Intent(choices,intent.alignments(),intent.profiles(),intent.administrationState());
        var composition = new Composition(proposed);
        var loaded = composition.open();
        try {
            var shapes = composition.enterpriseShapes();
            if (customers.isEmpty()) return new Installation.ConfiguredStorage(base.directory(),loaded,shapes,
                    base.maxPending(),base.importSources(),base.importConfigurations());
            var effective = extend(directory,inventory,loaded,customers,versions);
            loaded.close();
            return new Installation.ConfiguredStorage(base.directory(),effective,shapes,base.maxPending(),
                    base.importSources(),base.importConfigurations());
        } catch (IOException | RuntimeException | Error failure) { loaded.close(); throw failure; }
    }

    private static Installation.Loaded extend(Path directory,OntologyInventory inventory,Installation.Loaded loaded,
            Map<String,Selection> customers,Set<String> versions) throws IOException {
        var models = new LinkedHashMap<OntologyDocumentIndex.Entry,Model>();
        var pins = new ArrayList<String>();
        pins.add(loaded.identity());
        try {
            for (var item : customers.values()) {
                var preview = item.preview();
                var e = preview.edition();
                var verified = ExternalOntology.inspect(inventory,directory,item.source,e.name(),e.license(),
                        e.coordinates().get("language"),versions);
                if (!verified.equals(preview)) throw new ConcurrentModificationException();
                var model = ModelFactory.createDefaultModel();
                try {
                    var terms = new TreeSet<String>();
                    for (var t : ExternalOntology.parse(item.source)) {
                        if (t.getPredicate().equals(org.apache.jena.vocabulary.RDF.type.asNode())
                                && !t.getSubject().getURI().equals(e.ontologyIri())) terms.add(t.getSubject().getURI());
                        model.getGraph().add(t);
                    }
                    var entry = document(preview,terms,model.size());
                    models.put(entry,model);
                    pins.add(preview.digest());
                } catch (RuntimeException | Error failure) { model.close(); throw failure; }
            }
            var engine = loaded.engine().withCustomerOntologies(models);
            try {
                String identity = Composition.identity(Inventory.JSON.toJsonTree(pins));
                check(engine,models,identity);
                var runtime = com.google.gson.JsonParser.parseString(loaded.lockJson()).getAsJsonObject();
                runtime.addProperty("compositionIdentity",identity);
                for (String root : customers.keySet()) runtime.getAsJsonArray("entryPoints").add(root);
                return new Installation.Loaded(engine,identity,Inventory.JSON.toJson(runtime));
            } catch (RuntimeException | Error failure) { engine.close(); throw failure; }
        } finally { models.values().forEach(Model::close); }
    }

    private static OntologyDocumentIndex.Entry document(OntologyInventory.Preview preview,Set<String> terms,long count) {
        var e = preview.edition();
        String id = "customer-"+preview.digest();
        var graph = new GraphDescriptor(id,"urn:karabakom:customer:"+preview.digest(),Optional.of(e.versionIri()));
        var resource = new ResolvedOntologyResource(e.ontologyIri(),id+".nt",Optional.of(Lang.NTRIPLES),
                e.ontologyIri(),"ontology-sources");
        var doc = new LoadedOntology(resource,List.of(e.ontologyIri()),List.of(e.versionIri()),
                preview.dependencies(),List.copyOf(terms),count);
        return new OntologyDocumentIndex.Entry(doc,graph,Optional.of(preview.candidate()));
    }

    private static void check(SemanticEngine engine,Map<OntologyDocumentIndex.Entry,Model> models,String identity) {
        long end = System.nanoTime()+30_000_000_000L;
        VocabularyAccess active = visitor -> {
            engine.visitOntologyGraphs((id,graph) -> visitor.accept(id,graph,null,CustomerVocabulary.installedScope(id)));
            return new VocabularyAccess.Identity(identity,null);
        };
        var index = new InstalledConceptIndex(active,end);
        var seen = new HashSet<String>();
        for (var entry : models.entrySet()) {
            var graph = entry.getKey().graph().graphIri();
            for (var term : entry.getKey().document().definedTerms())
                if (!seen.add(term)) throw new IllegalStateException("CANONICAL_IDENTITY_CONFLICT");
            CustomerVocabulary.checkClaims(entry.getValue());
            if (index.uniqueTerms().noneMatch(term -> term.edition().equals(graph)))
                throw new IllegalStateException("NO_CUSTOMER_CONCEPTS");
        }
        CustomerVocabulary.checkLabels(index,end);
    }
}
