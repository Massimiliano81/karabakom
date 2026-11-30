"""Build repeatable local ontology fixtures and ground term probes for both APIs."""
from prepare import WORK
from rdflib import OWL, RDF, RDFS
n = "urn:assessment:test:"
prefix = f"""@prefix : <{n}> .
@prefix owl: <{OWL}> .
@prefix rdf: <{RDF}> .
@prefix rdfs: <{RDFS}> .
@prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
"""
schema = """
:A a owl:Class ; rdfs:subClassOf :B .
:B a owl:Class ; rdfs:subClassOf :C .
:C a owl:Class ; owl:equivalentClass :D .
:D a owl:Class . :Range a owl:Class . :Domain a owl:Class .
:p a owl:ObjectProperty ; rdfs:subPropertyOf :q .
:q a owl:ObjectProperty ; rdfs:subPropertyOf :r .
:r a owl:ObjectProperty ; owl:inverseOf :inverse ; owl:equivalentProperty :alias ;
   rdfs:domain :Domain ; rdfs:range :Range .
:inverse a owl:ObjectProperty . :alias a owl:ObjectProperty .
:path a owl:TransitiveProperty, owl:ObjectProperty .
:chain a owl:ObjectProperty ; owl:propertyChainAxiom (:p :p) .
:Some a owl:Class ; owl:equivalentClass [ a owl:Restriction ; owl:onProperty :p ; owl:someValuesFrom :A ] .
:Universal a owl:Class ; rdfs:subClassOf [ a owl:Restriction ; owl:onProperty :p ; owl:allValuesFrom :Target ] .
:Target a owl:Class . :Empty a owl:Class ; rdfs:subClassOf :Left, :Right .
:Left a owl:Class ; owl:disjointWith :Right . :Right a owl:Class .
:Single a owl:Class ; rdfs:subClassOf [ a owl:Restriction ; owl:onProperty :p ; owl:maxCardinality "1"^^xsd:nonNegativeInteger ] .
"""
data = """
:x a owl:NamedIndividual, :Universal ; :p :y ; :path :y .
:y a owl:NamedIndividual, :A ; :p :z ; :path :z .
:z a owl:NamedIndividual .
:u a owl:NamedIndividual, :Single ; :p :v, :w .
:v a owl:NamedIndividual, :Left . :w a owl:NamedIndividual .
"""
schema_path = WORK / "schema.ttl"
schema_path.write_text(prefix + f"<urn:assessment:schema> a owl:Ontology .\n" + schema)
for name, body in {"fixture":data, "fixtureRestricted":"", "fixtureConflict":data+" :bad a :Empty ."}.items():
    (WORK / (name+".ttl")).write_text(prefix + f"<urn:assessment:{name}> a owl:Ontology ; owl:imports <urn:assessment:schema> .\n"+body)
rows = [
("subclass","A","sub","C"), ("subproperty","p","prop","r"), ("individual","y","type","C"),
("classEquivalent","A","sub","D"), ("propertyEquivalent","x","alias","y"), ("inverse","y","inverse","x"),
("domain","x","type","Domain"),("range","y","type","Range"),("transitive","x","path","z"),
("chain","x","chain","z"),("unsatisfiable","Empty","sub",str(OWL.Nothing)),("existential","x","type","Some"),
("universal","y","type","Target"),("maxOne","w","type","Left"),("openWorld","x","type","Right"),
("asserted","y","type","A"),
("equivalentClassForward","C","sub","D"), ("equivalentClassReverse","D","sub","C"),
("equivalentPropertyForward","r","prop","alias"), ("equivalentPropertyReverse","alias","prop","r")]
def term(x):
    return x if ":" in x else n+x
(WORK/"fixture.tsv").write_text("".join("\t".join([k,term(s),p if p in ("type","prop","sub") else term(p),term(o)])+"\n" for k,s,p,o in rows))


