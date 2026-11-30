"""Check discovery acceptance against completed experimental observations."""
from evidence import lines, providers

def observed(name,scope,key):
    return [r[1:] for r in lines(name,scope) if r[0]==key]

def answers(name,scope):
    return {r[0]:r[1] for r in observed(name,scope,"answer")}

for provider in providers:
    for scope in ["fixture","fixtureConflict","fixtureRestricted"]:
        assert observed(provider,scope,"process")[0][0]=="0", (provider,scope)
    full=answers(provider,"fixture")
    assert full["asserted"]=="true" and full["openWorld"]=="false",provider
    assert answers(provider,"fixtureRestricted")["asserted"]=="false",provider
    assert not answers(provider,"fixtureConflict"),provider

micro=answers("micro","fixture")
for claim in ["subclass","subproperty","individual","classEquivalent","propertyEquivalent","inverse","domain","range","transitive","equivalentClassForward","equivalentClassReverse","equivalentPropertyForward","equivalentPropertyReverse"]:
    assert micro[claim]=="true",claim
for scope,size,count in [("ontology","155134","0"),("semantic","155680","17")]:
    assert observed("microDiscovery",scope,"base")==[[size]]
    assert observed("microDiscovery",scope,"domains")==[[count,count]]
    assert observed("microDiscovery",scope,"descriptionLinks")==[[count,count]]
    assert observed("microDiscovery",scope,"mappingPresent")==[["false"]]
    assert observed("microDiscovery",scope,"process")[0][0]=="0"
print("Synthetic controls, scoped discovery and union inventories verified.")

