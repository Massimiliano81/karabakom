# SPDX-License-Identifier: Apache-2.0
"""Reproduce the two offline schema graphs from exact HL7 R5 Turtle files with RDFLib 7.6.0."""
import argparse
import hashlib
from pathlib import Path
import re
from rdflib import Graph, Literal, OWL, RDF, RDFS, URIRef

PINS = {
    "fhir": "0ced303dc994ef7a05613aca91d911ab463477ad779851a0e65195d39de5497d",
    "w5": "9ab0113e95faa56abad52d5a0c4e4c454dca852ef46707c80dd4a05ce5413d15",
}
FHIR = "http://hl7.org/fhir/"
BASE = "https://karabakom.org/projection/fhir-r5/"
KINDS = (OWL.Class, OWL.ObjectProperty, OWL.DatatypeProperty)
PREFIXES = {"f": FHIR, "w": FHIR+"w5#", "owl": str(OWL), "rdfs": str(RDFS)}


def read(source, name):
    data = (source / (name+".ttl")).read_bytes()
    if hashlib.sha256(data).hexdigest() != PINS[name]:
        raise ValueError("Unexpected HL7 R5 source digest for "+name)
    graph = Graph().parse(data=data, format="turtle")
    root = URIRef(FHIR+name+".ttl")
    imports = {URIRef(FHIR+"w5.ttl")} if name == "fhir" else set()
    version = FHIR+"R5/"+name+".ttl"
    # The published W5 file actually supplies a literal. Do not repair it in place.
    expected = Literal(version) if name == "w5" else URIRef(version)
    if (set(graph.subjects(RDF.type, OWL.Ontology)) != {root}
            or set(graph.objects(root, OWL.imports)) != imports
            or set(graph.objects(root, OWL.versionIRI)) != {expected}):
        raise ValueError("Unexpected source metadata")
    return graph


def render(node):
    if node == RDF.type:
        return "a"
    if isinstance(node, URIRef):
        for prefix, namespace in PREFIXES.items():
            local = str(node).removeprefix(namespace)
            if str(node).startswith(namespace) and re.fullmatch(r"[a-zA-Z_][a-zA-Z0-9._-]*", local):
                return prefix+":"+local
    return node.n3()


def project(source, output):
    graphs = {name: read(source, name) for name in PINS}
    terms = {s for graph in graphs.values() for kind in KINDS for s in graph.subjects(RDF.type, kind)
             if isinstance(s, URIRef) and str(s).startswith(FHIR)}
    output.mkdir(parents=True, exist_ok=True)
    for name, graph in graphs.items():
        root = URIRef(BASE+name+"/")
        triples = {(root, RDF.type, OWL.Ontology), (root, OWL.versionIRI, URIRef(root+"1/"))}
        if name == "fhir":
            triples.add((root, OWL.imports, URIRef(BASE+"w5/1/")))
        for kind in KINDS:
            for term in graph.subjects(RDF.type, kind):
                if term not in terms:
                    continue
                triples.add((term, RDF.type, kind))
                for label in graph.objects(term, RDFS.label):
                    if isinstance(label, Literal):
                        triples.add((term, RDFS.label, label))
                for edge in (RDFS.subClassOf, RDFS.subPropertyOf, RDFS.domain, RDFS.range):
                    triples.update((term, edge, target) for target in graph.objects(term, edge) if target in terms)
        lines = ["# Karabakom schema projection 1 from HL7 FHIR R5. See NOTICE.txt."]
        lines.extend(f"@prefix {key}: <{value}> ." for key, value in PREFIXES.items())
        lines.extend(sorted(" ".join(map(render, triple))+" ." for triple in triples))
        data = ("\n".join(lines)+"\n").encode()
        if set(Graph().parse(data=data, format="turtle")) != triples:
            raise ValueError("Lossy serialization")
        (output / (name+".ttl")).write_bytes(data)
        print(name, len(triples), hashlib.sha256(data).hexdigest())


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    if args.source.resolve() == args.output.resolve():
        parser.error("Choose a separate output directory")
    project(args.source, args.output)
