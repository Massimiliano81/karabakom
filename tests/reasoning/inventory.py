"""Inventory the packaged catalog documents and write manifests for offline workers."""
import json
import xml.etree.ElementTree as ET
from collections import defaultdict
import rdflib
import networkx as nx
from rdflib import Graph, URIRef, BNode, RDF, RDFS, OWL
from prepare import RES, WORK

rdflib.NORMALIZE_LITERALS = False
sources = [s for s in json.loads((RES / "catalog/sources.json").read_text())["sources"] if s["enabled"]]
catalog = {}
def visit(path):
    for item in ET.parse(path).getroot():
        if item.tag.endswith("}nextCatalog"):
            visit(path.parent / item.attrib["catalog"])
        elif item.tag.endswith("}uri"):
            catalog[item.attrib["name"]] = (path.parent / item.attrib["uri"]).resolve()
visit(RES / "catalog/catalog-v001.xml")
WORK.mkdir(exist_ok=True)
families = defaultdict(Graph)
manifest = []
document_stats = ["family\tiri\tfile\ttriples\timports\tnamedClasses\tnamedIndividuals\trestrictionNodes"]
for path in sorted(set(catalog.values())):
    rel = path.relative_to(RES).as_posix()
    source, = [s for s in sources if rel == s["location"] or (s["location"].endswith("/") and rel.startswith(s["location"]))]
    g = Graph().parse(path)
    iri, = g.subjects(RDF.type, OWL.Ontology)
    assert all(str(i) in catalog for i in g.objects(iri, OWL.imports))
    manifest.append((source["id"], "ONTOLOGY", str(iri), rel))
    document_stats.append("\t".join(map(str,(source["id"],iri,rel,len(g),len(set(g.objects(iri,OWL.imports))),sum(isinstance(x,URIRef) for x in g.subjects(RDF.type,OWL.Class)),len(set(g.subjects(RDF.type,OWL.NamedIndividual))),len(set(g.subjects(RDF.type,OWL.Restriction)))))))
    families[source["id"]] += g
(WORK / "document-statistics.tsv").write_text("\n".join(document_stats)+"\n")
for s in sources:
    for extra in s.get("additionalGraphs", []):
        if extra["role"] == "ASSERTIONS":
            manifest.append((s["id"], extra["role"], extra["graphIri"], extra["resourcePath"]))
(WORK / "documents.tsv").write_text("".join("\t".join(row)+"\n" for row in manifest))
(WORK / "catalog.tsv").write_text("".join(f"{k}\t{v.relative_to(RES).as_posix()}\n" for k,v in catalog.items()))
predicates = "equivalentClass equivalentProperty disjointWith inverseOf propertyChainAxiom sameAs differentFrom someValuesFrom allValuesFrom cardinality minCardinality maxCardinality qualifiedCardinality minQualifiedCardinality maxQualifiedCardinality intersectionOf unionOf complementOf oneOf hasKey".split()
types = "Class NamedIndividual ObjectProperty DatatypeProperty AnnotationProperty FunctionalProperty InverseFunctionalProperty TransitiveProperty SymmetricProperty AsymmetricProperty ReflexiveProperty IrreflexiveProperty NegativePropertyAssertion AllDisjointClasses AllDifferent Restriction".split()
whole = Graph()
for g in families.values():
    whole += g
families["ontology_union"] = whole
for name,g in families.items():
    h = nx.DiGraph((s,o) for s,o in g.subject_objects(RDFS.subClassOf) if isinstance(s,URIRef) and isinstance(o,URIRef))
    cycles = [c for c in nx.strongly_connected_components(h) if len(c)>1 or any(h.has_edge(i,i) for i in c)]
    stats = {"triples":len(g),"multipleParents":sum(d>1 for _,d in h.out_degree()),"cyclicComponents":len(cycles),"depthEdges":nx.dag_longest_path_length(nx.condensation(h))}
    stats["namedClassIRIs"] = sum(isinstance(x,URIRef) for x in g.subjects(RDF.type,OWL.Class))
    stats.update({t:len(set(g.subjects(RDF.type,OWL[t]))) for t in types})
    stats.update({p:len(list(g.subject_objects(OWL[p]))) for p in predicates})
    stats.update({str(t):len(set(g.subjects(RDF.type,t))) for t in [RDF.Property,RDFS.Datatype]})
    print(name,json.dumps(stats,sort_keys=True))

