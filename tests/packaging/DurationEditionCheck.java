// SPDX-License-Identifier: Apache-2.0
import java.util.List;
import org.apache.jena.rdf.model.*;
import org.karabakom.data.AggregationDuration;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.ontology.*;
import org.karabakom.engine.validation.*;

/** Checks the packaged Data edition through the actual catalog, imports and SHACL processor.
 * Historical resolution is independent of the selected root. The asserted test graph describes
 * one exact schema revision. Only its optional literal changes across the validation cases. */
class DurationEditionCheck {
    static final String BASE="https://karabakom.org/karabakom/ontology/";
    static final String DATA=BASE+"data/";
    public static void main(String[] args) {
        if (args.length==2) {
            compareUpgrade(args[0],args[1]);
            return;
        }
        var resolver=new OntologyResolver(new OntologyCatalogLoader().load("catalog/native.xml"));
        var loader=new OntologyLoader(resolver,new OntologyResourceLoader());
        for (String release : List.of("0.1.0-SNAPSHOT/","0.2.0-SNAPSHOT/","")) {
            try (var closure=loader.load(DATA+release)) {
                boolean historical=release.startsWith("0.1.");
                if (closure.documentCount()!=3 || closure.model().size()!=(historical ? 212 : 216)
                        || closure.model().containsResource(closure.model().getProperty(DATA+"aggregationDuration"))==historical)
                    throw new AssertionError(release);
            }
        }
        try (var old=loader.load(BASE+"native/0.1.0-SNAPSHOT/")) {
            if (old.documentCount()!=8 || old.model().containsResource(old.model().getProperty(DATA+"aggregationDuration")))
                throw new AssertionError("Previous native root closure");
        }
        try (var closure=loader.load(BASE+"native/")) {
            var graph=closure.model();
            var module=graph.getResource(BASE+"native/");
            var metamodel=ModelFactory.createDefaultModel();
            try {
                metamodel.add(graph);
                metamodel.removeAll(module,null,null);
                var type=org.apache.jena.vocabulary.RDF.type;
                var owl=org.apache.jena.vocabulary.OWL.NS;
                long[] counts={51,95,52};
                int i=0;
                for (String kind : List.of("Class","ObjectProperty","DatatypeProperty")) {
                    int actual=metamodel.listSubjectsWithProperty(type,metamodel.getResource(owl+kind)).toSet().size();
                    if (actual!=counts[i++])
                        throw new AssertionError(kind+" "+actual);
                }
                var individuals=metamodel.listStatements(null,type,(RDFNode)null)
                        .filterKeep(s -> s.getObject().isURIResource() && s.getResource().getURI().startsWith(BASE))
                        .mapWith(Statement::getSubject).toSet();
                if (individuals.size()!=44) throw new AssertionError("Controlled individuals "+individuals.size());
                if (metamodel.size()!=826) throw new AssertionError("Native triples "+metamodel.size());
                var inferred=ModelFactory.createInfModel(org.apache.jena.reasoner.ReasonerRegistry.getOWLMicroReasoner(),metamodel);
                try {
                    if (!inferred.validate().isValid()) throw new AssertionError("OWL Micro validation");
                } finally { inferred.close(); }
            } finally { metamodel.close(); }
        }
        var model=ModelFactory.createDefaultModel();
        try {
            var revision=model.createResource("urn:duration:revision");
            var schema=model.createResource("urn:duration:schema");
            var element=model.createResource("urn:duration:element");
            var type=org.apache.jena.vocabulary.RDF.type;
            schema.addProperty(type,model.createResource(DATA+"DataSchema"));
            revision.addProperty(type,model.createResource(BASE+"core/ResourceVersion"));
            revision.addProperty(model.createProperty(BASE+"core/isVersionOf"),schema);
            revision.addProperty(model.createProperty(DATA+"observationGrain"),model.createResource("urn:grain"));
            revision.addProperty(model.createProperty(DATA+"observedSubject"),model.createResource("urn:kind"));
            revision.addProperty(model.createProperty(DATA+"hasElement"),element);
            element.addProperty(type,model.createResource(DATA+"DataElement"));
            element.addProperty(model.createProperty(DATA+"elementRole"),model.createResource("urn:role"));
            element.addLiteral(model.createProperty(DATA+"minimumOccurrences"),model.createTypedLiteral("1","http://www.w3.org/2001/XMLSchema#integer"));
            var shapes=ShapeSet.load(1000,"shapes/karabakom-data-shapes.ttl");
            var window=model.createProperty(DATA+"aggregationDuration");
            check(model,shapes,true);
            for (String value : List.of("PT5M","PT30M","PT60M","PT1H","PT0.000000001S","P1D",
                    "P99999999DT99999999H99999999M99999999.999999999S")) {
                revision.removeAll(window).addLiteral(window,model.createTypedLiteral(value,AggregationDuration.DATATYPE));
                check(model,shapes,true);
            }
            revision.addLiteral(window,model.createTypedLiteral("PT2H",AggregationDuration.DATATYPE));
            check(model,shapes,false);
            revision.removeAll(window).addLiteral(window,"PT1H");
            check(model,shapes,false);
            for (String value : List.of("PT0S","-PT1S","PT1.0000000000S","P100000000D","P1M","P1Y","invalid")) {
                revision.removeAll(window).addLiteral(window,model.createTypedLiteral(value,AggregationDuration.DATATYPE));
                check(model,shapes,false);
            }
            revision.removeAll(window);
            schema.addLiteral(window,model.createTypedLiteral("PT1H",AggregationDuration.DATATYPE));
            check(model,shapes,false);
            var expected=AggregationDuration.parse("PT1H");
            var parsed=new java.time.Duration[100000];
            long start=System.nanoTime();
            for (int i=0;i<parsed.length;i++) parsed[i]=AggregationDuration.parse("PT1H");
            long parseTime=System.nanoTime()-start;
            start=System.nanoTime();
            for (int i=0;i<parsed.length;i++) parsed[i]=AggregationDuration.parse((i&1)==0 ? "PT60M" : "PT3600S");
            long normalizationTime=System.nanoTime()-start;
            int matches=0;
            start=System.nanoTime();
            for (var value : parsed) if (value.equals(expected)) matches++;
            long comparisonTime=System.nanoTime()-start;
            if (matches!=parsed.length) throw new AssertionError();
            System.out.printf("DURATION_EDITION catalog, inventory, OWL Micro and SHACL verified. %d iterations: parseNs=%d parseEquivalentNs=%d comparisonNs=%d%n",
                    parsed.length,parseTime,normalizationTime,comparisonTime);
        } finally { model.close(); }
    }

    /** Compare every archived RDF assertion across adoption, allowing only the documented
     * store binding and identical-membership successor in the private index graph. */
    private static void compareUpgrade(String original,String upgraded) {
        var before=org.apache.jena.query.DatasetFactory.create();
        var after=org.apache.jena.query.DatasetFactory.create();
        try {
            org.apache.jena.riot.RDFDataMgr.read(before,original,org.apache.jena.riot.Lang.NQUADS);
            org.apache.jena.riot.RDFDataMgr.read(after,upgraded,org.apache.jena.riot.Lang.NQUADS);
            String ns="urn:karabakom:storage:";
            var previous=before.getNamedModel(ns+"index").getResource(ns+"store");
            var index=after.getNamedModel(ns+"index");
            var root=index.getResource(ns+"store");
            var current=index.getProperty(ns+"current");
            var composition=index.getProperty(ns+"composition");
            var originalContext=previous.getRequiredProperty(composition).getString();
            var oldHead=previous.getRequiredProperty(current).getString();
            var head=index.getResource(ns+root.getRequiredProperty(current).getString());
            if (!oldHead.equals(head.getRequiredProperty(index.getProperty(ns+"parent")).getString())
                    || !originalContext.equals(root.getRequiredProperty(index.getProperty(ns+"previousComposition")).getString())
                    || originalContext.equals(root.getRequiredProperty(composition).getString())
                    || !root.getRequiredProperty(composition).getString().equals(head.getRequiredProperty(composition).getString()))
                throw new AssertionError("Invalid composition transition");
            var parent=index.getResource(ns+oldHead);
            for (String name : List.of("active","reference")) {
                var property=index.getProperty(ns+name);
                if (!index.listObjectsOfProperty(head,property).toSet().equals(index.listObjectsOfProperty(parent,property).toSet()))
                    throw new AssertionError("Changed "+name+" membership");
            }
            // Only detached models of the archives are modified for isomorphism comparison.
            head.removeProperties();
            root.removeAll(index.getProperty(ns+"previousComposition"));
            root.removeAll(current).addProperty(current,oldHead);
            root.removeAll(composition).addProperty(composition,originalContext);
            if (!org.apache.jena.sparql.util.IsoMatcher.isomorphic(before.asDatasetGraph(),after.asDatasetGraph()))
                throw new AssertionError("Changed historical dataset");
            System.out.println("DURATION_TRANSFER all original graphs isomorphic; historical head "+oldHead);
        } finally { before.close(); after.close(); }
    }

    private static void check(Model assertions, ShapeSet shapes, boolean expected) {
        var result=new ShaclValidationEngine().validate(assertions,shapes,ValidationOptions.defaults());
        if (result.status()!=ValidationResult.Status.COMPLETE ||
                (result.outcome()==ValidationResult.Outcome.CONFORMANT)!=expected) throw new AssertionError(result);
    }
}
