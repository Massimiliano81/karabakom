"""Select reproducible named probes from the catalog RDF inventory."""
from inventory import whole, WORK, RES, manifest
from rdflib import URIRef, Graph, RDFS, RDF, OWL
rows = []
def iri(local):
    return sorted({s for s in whole.subjects() if isinstance(s,URIRef) and s.endswith("/"+local)})[0]
def hierarchy(name):
    s = iri(name)
    candidates = sorted(o for o in whole.transitive_objects(s,RDFS.subClassOf) if isinstance(o,URIRef) and o!=s and (s,RDFS.subClassOf,o) not in whole)
    rows.append((name,s,"sub",candidates[0]))
for name in ["Person","SpotContract","Loan","FinancialInstrument","HTTPOperation"]:
    hierarchy(name)
rows.append(("PersonParty",iri("Person"),"sub",iri("Party")))
s,o = sorted((s,o) for s,o in whole.subject_objects(OWL.equivalentClass) if isinstance(s,URIRef) and isinstance(o,URIRef))[0]
rows.append(("equivalence",o,"sub",s))
s = iri("Italy")
classes = sorted({o for c in whole.objects(s,RDF.type) for o in whole.transitive_objects(c,RDFS.subClassOf) if isinstance(o,URIRef) and (s,RDF.type,o) not in whole})
rows.append(("Italy",s,"type",classes[0]))
b = "https://example.org/independent-banking/vocab/"
rows.extend([("ServiceDomain","https://example.org/independent-banking/id/service-domain/sd-001","type",b+"ArchitecturalElement"),("ServiceOperation",b+"ServiceOperation","sub",b+"ArchitecturalElement")])
a = Graph()
for _,role,_,path in manifest:
    if role=="ASSERTIONS": a.parse(RES/path)
s,p,o = sorted(a.triples((None,URIRef(b+"definesRecord"),None)))[0]
rows.append(("definesRecord",s,p,o))
rows.append(("unmapped",s,b+"representsServiceOperation",o))
triples = sorted((o,inv,s) for p,inv in whole.subject_objects(OWL.inverseOf) if isinstance(inv,URIRef) for s,o in whole.subject_objects(p) if isinstance(s,URIRef) and isinstance(o,URIRef) and (o,inv,s) not in whole)
if triples:
    rows.append(("inverseRelationship",*triples[0]))
(WORK/"real.tsv").write_text("".join("\t".join(map(str,row))+"\n" for row in rows))

