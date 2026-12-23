# SPDX-License-Identifier: Apache-2.0
"""Run the governed discovery and direct invocation proof after the offline reactor build."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import datetime
import copy
import hashlib
import uuid
import http.client
import json
import os
from pathlib import Path
import secrets
import shutil
import socket
import ssl
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET
import zipfile

sys.dont_write_bytecode = True
from consumer import exchange, trusted_destination

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from reactor_artifacts import sector_modules
ROOT = HERE.parents[2]
JAVA = Path(os.environ["JAVA_HOME"]) / "bin/java"
KEYTOOL = JAVA.with_name("keytool")
PROVIDERS = ["first", "second", "third", "fourth"]
SEM = "urn:demo:sem:"
SDK_SCOPE = "registration:submit runtime:register"
REVIEW = "registry:read registry:approve"

# These are fixture meanings, authored independently of qualification evidence.
AUTHORITY_FIXTURES = {
    None: ("inventory", "item", "itemKey", "itemCount", "item", "inventoryInquiry",
           "ReadItemCount", "read item count", "Retrieve the current count for an inventory item.",
           "item count", "An integer count of inventory items.", "integer"),
    "insurance": ("insurance", "claim", "claimKey", "claimStatusCode", "code", "claimInquiry",
                  "ReadClaimStatus", "read claim status", "Retrieve the current status code for a claim.",
                  "claim status code", "Stores a textual insurance claim status code.", "string"),
    "manufacturing": ("manufacturing", "equipment", "equipmentKey", "temperature", "degreeCelsius", "equipmentInquiry",
                      "ReadEquipmentTemperature", "read equipment temperature", "Retrieve the current equipment temperature.",
                      "equipment temperature", "A numeric equipment temperature measured in degrees Celsius.", "number"),
    "cross-domain": ("cross-domain", "equipment", "equipmentKey", "temperature", "degreeCelsius", "equipmentInquiry",
                     "ReadEquipmentTemperature", "read equipment temperature", "Retrieve the current equipment temperature.",
                     "equipment temperature", "A numeric equipment temperature measured in degrees Celsius.", "number"),
}

# Pinned reviewer expectations: keep these separate from packet and ontology construction.
AUTHORITY_ORACLES = {
    None: ("urn:fixture:inventory:qualification:ReadItemCount",
           "itemCount", "https://example.org/karabakom/fixtures/inventory/itemCount",
           "identifierTextValue", "https://example.org/karabakom/fixtures/inventory/identifierTextValue"),
    "insurance": ("urn:fixture:insurance:qualification:ReadClaimStatus",
                  "claimStatusCode", "https://example.org/karabakom/fixtures/insurance/claimStatusCode",
                  "identifierTextValue", "https://example.org/karabakom/fixtures/insurance/identifierTextValue"),
    "manufacturing": ("urn:fixture:manufacturing:qualification:ReadEquipmentTemperature",
                      "temperature", "https://example.org/karabakom/fixtures/manufacturing/temperature",
                      "equipmentIdentifierTextValue", "https://example.org/karabakom/fixtures/manufacturing/equipmentIdentifierTextValue"),
    "cross-domain": ("urn:fixture:cross-domain:qualification:ReadEquipmentTemperature",
                     "temperature", "https://example.org/karabakom/fixtures/cross-domain/temperature",
                     "equipmentIdentifierTextValue", "https://example.org/karabakom/fixtures/cross-domain/equipmentIdentifierTextValue"),
}

DURATION_FIXTURES = {
    None: ("paymentStream", "paymentStreamKey", "totalPaymentVolume", "EUR", "settlementTime",
           "ReadTotalPaymentVolume", "read total payment volume", "Retrieve the total volume of payments in a settlement window.",
           "total payment volume", "A decimal payment volume for a settlement window."),
    "banking": ("paymentStream", "paymentStreamKey", "totalPaymentVolume", "EUR", "settlementTime",
                "ReadTotalPaymentVolume", "read total payment volume", "Retrieve the total volume of payments in a settlement window.",
                "total payment volume", "A decimal payment volume for a settlement window."),
    "insurance": ("claimsPortfolio", "claimsPortfolioKey", "totalSettledClaims", "EUR", "settlementTime",
                  "ReadTotalSettledClaims", "read total settled claims", "Retrieve the total settled claims in a portfolio window.",
                  "total settled claims", "A decimal settled claims total for a portfolio window."),
    "manufacturing": ("machine", "machineKey", "meanTemperature", "degreeCelsius", "measurementTime",
                      "ReadMeanTemperature", "read mean temperature", "Retrieve the mean machine temperature in a measurement window.",
                      "mean temperature", "A decimal machine temperature averaged over a measurement window."),
    "cross-domain": ("machine", "machineKey", "meanTemperature", "degreeCelsius", "measurementTime",
                     "ReadMeanTemperature", "read mean temperature", "Retrieve the mean machine temperature in a measurement window.",
                     "mean temperature", "A decimal machine temperature averaged over a measurement window."),
}

DURATION_ORACLES = {
    None: ("urn:fixture:duration-native:qualification:ReadTotalPaymentVolume", "totalPaymentVolume",
           "https://example.org/karabakom/fixtures/duration-native/totalPaymentVolume", "identifierTextValue",
           "https://example.org/karabakom/fixtures/duration-native/identifierTextValue"),
    "banking": ("urn:fixture:duration-banking:qualification:ReadTotalPaymentVolume", "totalPaymentVolume",
                "https://example.org/karabakom/fixtures/duration-banking/totalPaymentVolume", "identifierTextValue",
                "https://example.org/karabakom/fixtures/duration-banking/identifierTextValue"),
    "insurance": ("urn:fixture:duration-insurance:qualification:ReadTotalSettledClaims", "totalSettledClaims",
                  "https://example.org/karabakom/fixtures/duration-insurance/totalSettledClaims", "identifierTextValue",
                  "https://example.org/karabakom/fixtures/duration-insurance/identifierTextValue"),
    "manufacturing": ("urn:fixture:duration-manufacturing:qualification:ReadMeanTemperature", "meanTemperature",
                      "https://example.org/karabakom/fixtures/duration-manufacturing/meanTemperature", "machineIdentifierTextValue",
                      "https://example.org/karabakom/fixtures/duration-manufacturing/machineIdentifierTextValue"),
    "cross-domain": ("urn:fixture:duration-cross-domain:qualification:ReadMeanTemperature", "meanTemperature",
                     "https://example.org/karabakom/fixtures/duration-cross-domain/meanTemperature", "machineIdentifierTextValue",
                     "https://example.org/karabakom/fixtures/duration-cross-domain/machineIdentifierTextValue"),
}

REVIEW_FIXTURES = {
    None: ("inventory", "ReadItemMeasure", "read item measure", "Retrieve the measure for a selected inventory item.",
           "itemMeasure", "item measure", "A decimal measure for the selected inventory item.", "identifierTextValue"),
    "banking": ("banking", "ReadNominalPrincipal", "read nominal principal", "Retrieve the nominal principal for a selected loan.",
                "nominalPrincipalAmount", "nominal principal amount", "A decimal nominal principal amount for a loan.", "identifierTextValue"),
    "insurance": ("insurance", "ReadClaimSettlement", "read claim settlement", "Retrieve the settlement amount for a selected claim.",
                  "settlementAmount", "insurance claim settlement amount", "A decimal settlement amount for an insurance claim.", "identifierTextValue"),
    "manufacturing": ("manufacturing", "ReadMachineTemperature", "read machine temperature", "Retrieve the temperature for a selected machine.",
                      "temperature", "equipment temperature", "A numeric machine temperature measured in degrees Celsius.", "equipmentIdentifierTextValue"),
}

# Pinned expectations are authored from each fixture's intended meaning. They
# are never populated from the matching assessment under test.
REVIEW_ORACLES = {
    None: ("ReadItemMeasure", "identifierTextValue", "itemMeasure", "itemId", "unitCode"),
    "banking": ("ReadNominalPrincipal", "identifierTextValue", "nominalPrincipalAmount", "loanId", "currency"),
    "insurance": ("ReadClaimSettlement", "identifierTextValue", "settlementAmount", "claimId", "settlementCurrency"),
    "manufacturing": ("ReadMachineTemperature", "equipmentIdentifierTextValue", "temperature", "machineId", "measurementUnit"),
}


def review_targets(sector, actor):
    fixture="review-"+(sector or "inventory")
    capability,input_name,output_name,id_name,unit_name=REVIEW_ORACLES[sector]
    ontology=f"https://example.org/karabakom/fixtures/{fixture}/"
    operation=f"urn:fixture:{fixture}:qualification:{capability}"
    expected=[]
    def add(category,path,canonical):
        expected.append({"category":category,"selector":path,"canonical":canonical})
    for binding,groups in ((f"urn:demo:{actor}:binding1",("rows",)),
                           (f"urn:demo:{actor}:splitBinding1",("left","right"))):
        base=["operations",binding]
        add("CAPABILITY",base,operation)
        add("PARAMETER",base+["inputSchema","properties",input_name if groups==("rows",) else "key"],ontology+input_name)
        if groups==("rows",):
            add("OUTPUT",base+["outputSchema","properties",output_name],ontology+output_name)
        for group in groups:
            stem=base+["outputSchema","properties",group]
            add("OUTPUT",stem,ontology+"ObservationRows")
            record=stem+["items","properties","record"]
            add("OUTPUT",record,ontology+"ObservationRecord")
            fields=[("nominalAmount","observedMeasure"),(id_name,id_name)]
            if group=="rows": fields.append(("declaredToken",unit_name))
            if group=="right": fields=[("declaredToken",unit_name)]
            for field,meaning in fields:
                add("OUTPUT",record+["properties",field],ontology+meaning)
            if sector=="banking" and group=="rows":
                add("OUTPUT",record+["properties","outstandingPrincipal"],ontology+"outstandingPrincipal")
        if groups==("rows",):
            other=base+["outputSchema","properties","other"]
            add("OUTPUT",other,ontology+"OtherObservations")
            add("OUTPUT",other+["items","properties","elsewhere"],ontology+"separateUnit")
    return expected


def review_published_refs(sector):
    """Exact provider-owned reference IDs created from the pinned review packet."""
    prefix="urn:demo:first:"
    _,_,output_name,id_name,_=REVIEW_ORACLES[sector]
    refs=set()
    for target in review_targets(sector,"first"):
        path=target["selector"]
        binding=path[1].removeprefix(prefix)
        if target["category"]=="CAPABILITY":
            owner="splitOffering1" if binding=="splitBinding1" else "offering1"
        elif path[2]=="inputSchema": owner="key"
        elif len(path)==5:
            owner={output_name:"value","rows":"rows","other":"otherRows",
                   "left":"leftRows","right":"rightRows"}[path[4]]
        elif path[4]=="other": owner="otherCurrency"
        elif len(path)==8:
            owner={"rows":"rows","left":"leftRows","right":"rightRows"}[path[4]]
        else:
            field=path[-1]
            owner=({"nominalAmount":"amountField",id_name:"idField","declaredToken":"currencyField",
                    "outstandingPrincipal":"outstandingField"}[field] if path[4]=="rows" else
                   {"nominalAmount":"splitAmount",id_name:"splitId"}[field]
                   if path[4]=="left" else "splitCurrency")
        suffix=(":"+hashlib.sha256("\0".join(path).encode()).hexdigest()) if len(path)>5 else ""
        refs.add(prefix+owner+":published:meaning"+suffix)
    return refs


def duration_targets(sector, actor):
    binding=f"urn:demo:{actor}:binding1"
    capability,output_name,output_iri,input_name,input_iri=DURATION_ORACLES[sector]
    ontology=f"https://example.org/karabakom/fixtures/duration-{sector or 'native'}/"
    return [
        {"category":"CAPABILITY","selector":["operations",binding],"canonical":capability},
        {"category":"OUTPUT","selector":["operations",binding,"outputSchema","properties",output_name],
         "canonical":output_iri},
        {"category":"OUTPUT","selector":["operations",binding,"outputSchema","properties","rows"],
         "canonical":ontology+"ObservationRows"},
        {"category":"OUTPUT","selector":["operations",binding,"outputSchema","properties","rows","items","properties","volume"],
         "canonical":ontology+"windowVolume"},
        {"category":"PARAMETER","selector":["operations",binding,"inputSchema","properties",input_name],
         "canonical":input_iri}]


def duration_published_refs(sector):
    """Generated IDs expected from the pinned Duration packet owners."""
    refs=set()
    for actor in ("A","B","C","D"):
        for target in duration_targets(sector,actor):
            path=target["selector"]
            owner=("offering1" if target["category"]=="CAPABILITY" else
                   "key" if path[2]=="inputSchema" else
                   "rows" if path[4]=="rows" and len(path)==5 else
                   "amountField" if len(path)>5 else "value")
            suffix=(":"+hashlib.sha256("\0".join(path).encode()).hexdigest()) if len(path)>5 else ""
            refs.add(f"urn:demo:{actor}:{owner}:published:meaning{suffix}")
    return refs


def artifact(module):
    return next((module / "target").glob(module.name+"-*.jar"))


def classpaths(native_only=False):
    report = next((ROOT/"libraries/karabakom-registry/target/surefire-reports").glob("TEST-*.xml"))
    tested = ET.parse(report).find(".//property[@name='java.class.path']").get("value")
    jars = []
    for value in tested.split(os.pathsep):
        path = Path(value)
        if path.name == "classes":
            jars.append(artifact(path.parent.parent))
        elif path.suffix == ".jar" and not path.name.startswith(("junit-", "apiguardian", "opentest4j")):
            jars.append(path)
    optional_modules=sector_modules(ROOT)
    if native_only:
        optional_names={module.name for module in optional_modules}
        jars=[jar for jar in jars if not any(jar.name.startswith(name+"-") for name in optional_names)]
        assert not any(any(jar.name.startswith(name+"-") for name in optional_names) for jar in jars)
    else:
        jars.extend(artifact(module) for module in optional_modules)
    server = ROOT/"libraries/karabakom-server"
    jars.append(artifact(server))
    names = {path.name for path in jars}
    jars.extend(path for path in (server/"target/lib").glob("*.jar")
                if not path.name.startswith("karabakom-") and path.name not in names)
    sdk = [artifact(ROOT/"libraries/karabakom-provider-sdk"), artifact(ROOT/"libraries/karabakom-duration"), next(p for p in jars if p.name.startswith("gson-"))]
    return os.pathsep.join(map(str, jars)), os.pathsep.join(map(str, sdk))


def duration_classpath(classpath):
    families={"karabakom-ontology":"edition-0.2","karabakom-ontology-banking-alignments":"banking-edition-0.2"}
    replacements={artifact(ROOT/"ontology"/family):next((ROOT/"ontology"/edition/"target").glob("*.jar"))
                  for family,edition in families.items()}
    return os.pathsep.join(str(replacements.get(Path(jar),jar)) for jar in classpath.split(os.pathsep))


def fixture_edition_transition(work, source, target):
    """Authorize this disposable fixture's verified native edition pair for cold transfer."""
    assert source != target and source and target
    key=source.replace("\\","\\\\").replace(":","\\:").replace("=","\\=")
    jar=work/"banking-fixture-edition-transition.jar"
    with zipfile.ZipFile(jar,"w") as archive:
        archive.writestr("META-INF/karabakom/aggregation-duration-upgrades.properties",
                         f"{key}={target}\n")
    return jar


def banking_fixture_distribution(work, sector="banking"):
    """Package a scenario vocabulary through Setup's normal distribution index."""
    ontology=f"https://example.org/karabakom/fixtures/{sector}/"
    edition=ontology+"1"
    if sector=="banking":
        content=(HERE/"banking_ontology.ttl").read_bytes()
    else:
        duration_fixture=sector.startswith("duration-")
        review_fixture=sector.startswith("review-")
        if duration_fixture:
            duration_sector=sector.removeprefix("duration-")
            duration_data=DURATION_FIXTURES[None if duration_sector=="native" else duration_sector]
            measure,label,description,kind=duration_data[2],duration_data[8],duration_data[9],"number"
        elif review_fixture:
            review_sector=sector.removeprefix("review-")
            review_data=REVIEW_FIXTURES[None if review_sector=="inventory" else review_sector]
            measure,label,description,kind=review_data[4],review_data[5],review_data[6],"number"
            group_id,group_unit,id_label,unit_label={
                "inventory":("itemId","unitCode","inventory item identifier","inventory measure symbol"),
                "banking":("loanId","currency","loan identifier","banking monetary symbol"),
                "insurance":("claimId","settlementCurrency","insurance claim identifier","insurance settlement symbol"),
                "manufacturing":("machineId","measurementUnit","machine identifier","machine measure symbol")}[review_sector]
        elif sector == "sector-insurance":
            measure,label,description,kind=("claimStatusCode","claim status code",
                "Stores a textual insurance claim status code.","string")
        else:
            _,_,_,measure,_,_,_,_,_,label,description,kind=AUTHORITY_FIXTURES[None if sector=="inventory" else sector]
        equipment=sector in ("manufacturing","cross-domain") or duration_fixture and sector in ("duration-manufacturing","duration-cross-domain") or review_fixture and sector=="review-manufacturing"
        input_name="machineIdentifierTextValue" if duration_fixture and equipment else "equipmentIdentifierTextValue" if equipment else "identifierTextValue"
        input_label="machine identifier text value" if duration_fixture and equipment else "equipment identifier text value" if equipment else "identifier text value"
        input_description=("An alphanumeric machine identifier represented as text."
                           if duration_fixture and equipment else "An alphanumeric equipment identifier represented as text."
                           if equipment else "Stores serialized alphanumeric characters in a string.")
        content=(f'''# SPDX-License-Identifier: Apache-2.0
@prefix : <{ontology}> .
@prefix owl: <http://www.w3.org/2002/07/owl#> .
@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
@prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
<{ontology}> a owl:Ontology ; owl:versionIRI <{edition}> ;
    owl:imports <https://www.omg.org/spec/Commons/TextDatatype/> .
:{input_name} a owl:DatatypeProperty ;
    {'' if equipment else 'rdfs:subPropertyOf <https://www.omg.org/spec/Commons/TextDatatype/hasTextValue> ;'}
    rdfs:label "{input_label}"@en ;
    rdfs:comment "{input_description}"@en ;
    rdfs:range xsd:string .
:{measure} a owl:DatatypeProperty ; rdfs:label "{label}"@en ;
    rdfs:comment "{description}"@en ; rdfs:range xsd:{'string' if kind=='string' else 'integer' if kind=='integer' else 'decimal'} .
{'' if sector!='sector-insurance' else ':coverageDescription a owl:DatatypeProperty ; rdfs:label "coverage description"@en ; rdfs:comment "Enterprise-local coverage description for an insured risk."@en ; rdfs:range xsd:string .'}
{'' if not duration_fixture else ':ObservationRows a owl:Class ; rdfs:label "observation rows"@en ; rdfs:comment "An ordered set of measurements for a duration window."@en .'}
{'' if not duration_fixture else ':windowVolume a owl:DatatypeProperty ; rdfs:label "window volume"@en ; rdfs:comment "A decimal measure within one duration window."@en ; rdfs:range xsd:decimal .'}
{'' if not review_fixture else ':ObservationRows a owl:Class ; rdfs:label "observation rows"@en ; rdfs:comment "A collection of observations for the selected subject."@en .'}
{'' if not review_fixture else ':OtherObservations a owl:Class ; rdfs:label "other observations"@en ; rdfs:comment "A separate collection of observations."@en .'}
{'' if not review_fixture else ':ObservationRecord a owl:Class ; rdfs:label "observation record"@en ; rdfs:comment "One observation with measure, identifier and unit."@en .'}
{'' if not review_fixture else ':observedMeasure a owl:DatatypeProperty ; rdfs:label "observed measure"@en ; rdfs:comment "A decimal observed measure."@en ; rdfs:range xsd:decimal .'}
{'' if not review_fixture else ':'+group_id+' a owl:DatatypeProperty ; rdfs:label "'+id_label+'"@en ; rdfs:comment "An alphanumeric '+id_label+' represented as text."@en ; rdfs:range xsd:string .'}
{'' if not review_fixture else ':'+group_unit+' a owl:DatatypeProperty ; rdfs:label "'+unit_label+'"@en ; rdfs:comment "Records a coded symbol attached to a measured item."@en ; rdfs:range xsd:string .'}
{'' if not review_fixture else ':separateUnit a owl:DatatypeProperty ; rdfs:label "separate measure symbol"@en ; rdfs:comment "Records a coded symbol in another observation collection."@en ; rdfs:range xsd:string .'}
{'' if not review_fixture or review_sector!='banking' else ':outstandingPrincipal a owl:DatatypeProperty ; rdfs:label "loan outstanding principal at observation"@en ; rdfs:comment "Current outstanding principal amount of the loan."@en ; rdfs:range xsd:decimal .'}
''').encode()
    fixture=f"{sector}-fixture"
    resource=f"{fixture}/ontology.ttl"
    descriptor={"format":1,"id":fixture,"artifact":f"{fixture}-test-ontology",
                "artifactVersion":"1","license":"Apache-2.0",
                "catalog":f"{fixture}/catalog.xml","sources":f"{fixture}/sources.json",
                "coordinates":{"release":"1"},
                "entries":{"default":{"ontologyIri":ontology,"versionIri":edition}}}
    sources={"sources":[{"id":fixture,"version":"1",
                         "graphIri":f"urn:karabakom:graph:ontology:{fixture}",
                         "location":f"{fixture}/","catalogPath":f"{fixture}/catalog.xml",
                         "artifacts":[{"ontologyIri":ontology,"versionIris":[edition],
                                       "location":resource,"sha256":hashlib.sha256(content).hexdigest()}]}]}
    catalog=('<?xml version="1.0" encoding="UTF-8"?>\n'
             '<catalog xmlns="urn:oasis:names:tc:entity:xmlns:xml:catalog">\n'
             f'  <uri name="{ontology}" uri="ontology.ttl"/>\n'
             f'  <uri name="{edition}" uri="ontology.ttl"/>\n</catalog>\n')
    jar=work/f"{fixture}-test-ontology.jar"
    with zipfile.ZipFile(jar,"w") as archive:
        for path,data in {"META-INF/karabakom/distributions":f"META-INF/karabakom/{fixture}.json\n",
                          f"META-INF/karabakom/{fixture}.json":json.dumps(descriptor),
                          f"{fixture}/catalog.xml":catalog,
                          f"{fixture}/sources.json":json.dumps(sources),resource:content}.items():
            archive.writestr(path,data)
    return jar


def tls(directory, realm, password):
    store = directory/(realm+".p12")
    pem = directory/(realm+".pem")
    trust = directory/(realm+"-trust.p12")
    for args, target in [(["-genkeypair","-keyalg","RSA","-dname","CN=localhost","-ext","SAN=ip:127.0.0.1","-validity","2"],store),
                         (["-exportcert","-rfc","-file",str(pem)],store),
                         (["-importcert","-noprompt","-file",str(pem)],trust)]:
        subprocess.run([KEYTOOL,*args,"-alias",realm,"-keystore",target,"-storetype","PKCS12",
                        "-storepass:file",password],check=True,capture_output=True)
    return store, pem, trust


def govern(port, context, token, receipt, expected_base=None, expected_targets=None):
    connection = http.client.HTTPSConnection("127.0.0.1",port,context=context,timeout=30)
    try:
        path="/api/v1/registry/registrations/"+receipt
        connection.request("GET",path,headers={"Authorization":"Bearer "+token})
        response=connection.getresponse()
        detail=json.loads(response.read())
        if response.status!=200:
            raise RuntimeError(f"qualification detail failed: {response.status} {detail}")
        qualification=detail.get("qualification",{})
        if qualification.get("state")!="PENDING_CONFIRMATION":
            raise RuntimeError(f"Private qualification is not confirmable: {qualification}")
        evidence=qualification["evidence"]
        if expected_targets is None:
            raise AssertionError("Independent association oracle is required before confirmation")
        actual=[{key:target[key] for key in ("category","selector","canonical")}
                for target in evidence["identity"]["targets"]]
        order=lambda target: (target["category"], target["selector"], target["canonical"])
        if sorted(actual,key=order)!=sorted(expected_targets,key=order):
            raise AssertionError(f"Qualified association differs from independent fixture oracle: {actual}")
        payload=json.dumps({"qualificationRevision":qualification["revision"],
                            "associationDigest":evidence["digest"]}).encode()
        connection.request("POST",path+"/confirm",body=payload,headers={
            "Authorization":"Bearer "+token,"Content-Type":"application/json"})
        response=connection.getresponse()
        result=json.loads(response.read())
        if response.status!=200 or result.get("state")!="PUBLISHED":
            raise RuntimeError(f"confirmation failed: {response.status} {result}")
        if expected_base is not None and result.get("base")!=expected_base:
            raise AssertionError("Unexpected change to the publication base after rejected intake")
    finally:
        connection.close()


def review_call(port, context, token, action, request, status=200, collection="mapping-reviews"):
    connection = http.client.HTTPSConnection("127.0.0.1",port,context=context,timeout=60)
    try:
        connection.request("POST","/api/v1/registry/"+collection+"/"+action,json.dumps(request),
                           {"Authorization":"Bearer "+token,"Content-Type":"application/json"})
        response = connection.getresponse()
        body = json.loads(response.read())
        if response.status not in (status if isinstance(status,tuple) else (status,)):
            raise AssertionError(f"review {action} expected {status}, got {response.status}: {body.get('code')}")
        return body
    finally:
        connection.close()


def qualify_reviews(port,context,tokens,registration,composition, native=False, successor_receipt=None, observe=None, race=None):
    query = {"revision":"urn:demo:first:map1","registration":registration}
    def call(actor,action,request,status=200):
        return review_call(port,context,tokens[actor],action,request,status)
    def inspect():
        return call("independent","inspect",query)
    state = inspect()
    assert state["outcome"]=="UNREVIEWED" and state["history"]==[]
    denied = call("consumer","inspect",query,403)
    assert denied==call("consumer","inspect",{**query,"revision":"urn:concealed","registration":"00000000-0000-0000-0000-000000000000"},403)
    call("outside","inspect",query,403)
    call("independent","inspect",{**query,"revision":"urn:demo:first:map2"},403)
    now = datetime.datetime.now(datetime.timezone.utc)
    scope = state["scope"]
    common = {**query,"digest":state["digest"],"composition":composition,"context":scope["context"],"policy":scope["policy"]}
    approval = None
    decisions = [("APPROVED","APPROVED"),("REVOKED","REVOKED"),("REJECTED","REJECTED")]
    if not native:
        decisions.append(("APPROVED","CONFLICTING"))
    for index,(decision, outcome) in enumerate(decisions):
        req = {**common,"snapshot":state["snapshot"],"decision":decision,"key":"issue-"+decision+str(index),
               "reason":"Independent evaluation","evidence":"urn:demo:evidence:"+("protected" if decision=="REJECTED" else "inspection"),
               "from":(now-datetime.timedelta(minutes=1)).isoformat(),"until":(now+datetime.timedelta(days=1)).isoformat()}
        if decision=="REVOKED":
            req["target"]=approval
        if index==0:
            call("independent","issue",{**req,"reviewer":"chosen"},400)
            call("independent","issue",{**req,"digest":"0"*64},409)
            call("independent","issue",{**req,"context":"urn:wrong:context"},409)
            call("independent","issue",{**req,"policy":"urn:wrong:policy"},409)
            call("readOnly","issue",req,403)
            call("localRead","issue",req,403)
            call("first","issue",req,403)
            call("outside","issue",req,403)
            call("consumer","issue",req,403)
        if decision=="REVOKED":
            call("independent","issue",{**req,"target":"00000000-0000-0000-0000-000000000000"},403)
            competing = {**req,"decision":"APPROVED","key":"competing-approval"}
            del competing["target"]
            with ThreadPoolExecutor(2) as pool:
                revocation = pool.submit(call,"independent","issue",req)
                new_approval = pool.submit(call,"independent","issue",competing)
                revocation.result()
                concurrent = new_approval.result()["review"]["id"]
        with ThreadPoolExecutor(2) as pool:
            issued = list(pool.map(lambda _: call("independent","issue",req),range(2)))
        assert issued[0]==issued[1] and inspect()["outcome"]==state["outcome"]
        call("independent","issue",{**req,"reason":"different"},409)
        review = issued[0]["review"]
        assert review["issuer"]=="https://issuer.example" and review["client"]=="independent"
        if index==0 and observe:
            observe("pending",state)
        publish = {**common,"snapshot":state["snapshot"],"review":review["id"],"key":"publish-"+decision+str(index)}
        call("independent","publish",publish,403)
        if decision=="APPROVED":
            call("reviewer","publish",{**publish,"snapshot":"00000000-0000-0000-0000-000000000000"},409)
        def perform_publication():
            with ThreadPoolExecutor(2) as pool:
                return list(pool.map(lambda _: call("reviewer","publish",publish),range(2)))
        results = race(perform_publication) if decision=="REVOKED" and race else perform_publication()
        state = inspect()
        assert results[0]==results[1] and state["snapshot"]==results[0]["published"] and state["outcome"]==outcome
        print("PUBLISHED_REVIEW",decision,review["id"],state["snapshot"],state["outcome"],flush=True)
        if observe:
            observe(outcome,state)
        if index==0:
            approval=review["id"]
            assert any(row["review"]==review and row["published"]==state["snapshot"] for row in state["history"])
            if successor_receipt is not None:
                successor = call("independent","inspect",{"registration":successor_receipt,"revision":"urn:demo:first:map2"})
                assert successor["snapshot"]==state["snapshot"] and successor["outcome"]=="UNREVIEWED" and successor["history"]==[]
        if decision=="REVOKED":
            call("reviewer","publish",{**publish,"key":"stale-competing","review":concurrent},409)
    assert len(state["history"])==len(decisions)+1
    print("AUTHENTICATED_REVIEW",state["snapshot"],"approval, targeted revocation, rejection and authorized retry verified",flush=True)
    return state["snapshot"], state


def authority_packet(actor, purpose):
    prefix=f"urn:demo:{actor}:"
    governance="https://karabakom.org/karabakom/ontology/governance/"
    rdf_type="http://www.w3.org/1999/02/22-rdf-syntax-ns#type"
    graph="<urn:registration:assertions> .\n"
    claims=("authority","rival") if actor=="D" else ("authority",)
    triples=[]
    for claim in claims:
        triples.extend(((prefix+claim,rdf_type,"<"+governance+"AuthorityAssertion>"),
            (prefix+claim,governance+"aboutRevision","<"+prefix+"offering1>"),
            (prefix+claim,governance+"actor","<"+prefix+("otherOffice" if claim=="rival" else "office")+">"),
            (prefix+claim,governance+"issuer","<"+prefix+"office>"),
            (prefix+claim,governance+"authorityRole","<"+SEM+"source>"),
            (prefix+claim,governance+"scope","<"+SEM+"portfolio>"),
            (prefix+claim,governance+"policyRevision","<"+prefix+"authorityPolicy1>"),
            (prefix+claim,governance+"purpose","<"+purpose+">"),
            (prefix+claim,governance+"evidence","<"+prefix+"mandate>"),
            (prefix+claim,governance+"validFrom",'"2026-01-01T00:00:00Z"^^<http://www.w3.org/2001/XMLSchema#dateTimeStamp>'),
            (prefix+claim,governance+"validUntil",'"2100-01-01T00:00:00Z"^^<http://www.w3.org/2001/XMLSchema#dateTimeStamp>')))
    core="https://karabakom.org/karabakom/ontology/core/"
    triples.extend(((prefix+"authorityPolicy",rdf_type,"<"+governance+"GovernancePolicy>"),
        (prefix+"authorityPolicy1",rdf_type,"<"+core+"ResourceVersion>"),
        (prefix+"authorityPolicy1",core+"isVersionOf","<"+prefix+"authorityPolicy>"),
        (prefix+"authorityPolicy1",core+"versionIdentifier",'"1"'),
        (prefix+"mandate",rdf_type,"<"+governance+"EvidenceReference>"),
        (prefix+"mandate",governance+"issuer","<"+prefix+"office>"),
        (prefix+"mandate",governance+"representation","<"+prefix+"charter>"),
        (prefix+"mandate",governance+"observedAt",'"2026-01-01T00:00:00Z"^^<http://www.w3.org/2001/XMLSchema#dateTimeStamp>')))
    return "".join(f"<{subject}> <{predicate}> {value} {graph}" for subject,predicate,value in triples).encode()


def role_environment():
    # Keep secrets and listener settings of an outer harness out of each child.
    keep = {"PATH", "JAVA_HOME", "SYSTEMROOT", "WINDIR", "TEMP", "TMP", "USERPROFILE", "LOCALAPPDATA", "APPDATA"}
    return {key: value for key, value in os.environ.items() if key.upper() in keep}


def run(work, gold_set=False, native_review=False, sector=None, duration=False, new_edition=False, authority=False, parity=None,
        administrator=False, ai_only=False, ai_lab=None):
    work_fixture=not any((gold_set,native_review,duration,new_edition,authority,sector,parity))
    sector_authority=authority and sector!="banking"
    fixture_sector=sector or "inventory"
    duration_fixture="duration-"+(sector or "native")
    review_fixture="review-"+(sector or "inventory")
    providers = ["first", "original", "closing", "balance", "customer"] if gold_set else PROVIDERS
    if duration or authority:
        providers = ["A","B","C","D"]
    # The independent review fixture publishes only the first provider. Provision its
    # actual jurisdiction; the separate onboarding and gold-set fixtures use all peers.
    if native_review and sector=="banking":
        providers=["first"]
    if administrator:
        providers=["first","second","third"]
    for unsafe in ("http://127.0.0.1:8080", "https://127.0.0.1:443/path", "https://user@127.0.0.1:443",
                   "https://external.invalid:443", "https://127.0.0.1:443/?token=value"):
        try:
            trusted_destination(unsafe)
        except ValueError:
            continue
        raise AssertionError("Unsafe credential destination accepted")
    cp, sdk = classpaths(native_only=work_fixture)
    banking_catalog = gold_set and not duration and (not authority or sector=="banking")
    if banking_catalog or sector_authority or duration or native_review:
        cp += os.pathsep+str(banking_fixture_distribution(work,"banking" if banking_catalog else duration_fixture if duration else review_fixture if native_review else fixture_sector))
    if duration or new_edition:
        cp=duration_classpath(cp)
    installation = work/"installation"
    installation.mkdir()
    password = work/"tls-pass"
    password.write_text(secrets.token_hex(20))
    keystore, discovery_ca, trust = tls(work,"discovery",password)
    invoke_store, invoke_ca, _ = tls(work,"invocation",password)
    invoke_token = secrets.token_urlsafe(32)
    assignments, shared = {}, set()
    # Sector-specific descriptions use the same schema structure and request profile.
    group_terms={
        "insurance": ("claim", "oneClaim", "claimId", "settlementCurrency"),
        "manufacturing": ("machine", "oneMachineAtInstant", "machineId", "measurementUnit"),
    }.get(sector,("loan","oneLoan","loanId","currency") if sector=="banking" else ("item","oneItem","itemId","unitCode"))
    if new_edition:
        group_terms=("item","aggregatePerItem","itemId","unitCode")
    if duration and sector is None:
        shared.update(SEM+name for name in ("otherFunction","otherUnit","anotherBasis","anotherGrain"))
    authority_terms={
        "insurance":("claimIdentifier","claimKey","claimStatusCode","code","claimInquiry"),
        "manufacturing":("equipmentIdentifier","equipmentKey","temperature","degreeCelsius","equipmentInquiry"),
        "cross-domain":("equipmentIdentifier","equipmentKey","temperature","degreeCelsius","equipmentInquiry")
    }.get(sector,("itemIdentifier","itemKey","itemCount","item","inventoryInquiry"))
    for provider in providers:
        if work_fixture:
            ids=subprocess.check_output([JAVA,"-cp",cp,HERE.parent/"PackagedNativeCheck.java","packet",provider,work/(provider+".nq")],text=True).splitlines()
        else:
            author = "first" if administrator else provider
            ids = subprocess.check_output([JAVA,"-cp",cp,HERE/"ProofDescription.java",author,work/(provider+".nq"),
                    *(["gold",fixture_sector] if sector_authority else ["gold"] if banking_catalog else ["authority"] if authority
                      else ["duration",sector or "native"] if duration else ["gold"] if gold_set else ["localBank" if sector=="banking" else "local",sector or "inventory"] if native_review else [])],text=True).splitlines()
        if native_review and (provider=="first" or administrator) and sector!="banking":
            subject,grain,identifier,unit=group_terms
            terms={SEM+"loan":SEM+subject,SEM+"oneLoan":SEM+grain,SEM+"currency":SEM+unit,
                   "urn:demo:first:loanId":"urn:demo:"+provider+":"+identifier,"urn:demo:first:currency":"urn:demo:"+provider+":"+unit}
            packet_path=work/(provider+".nq")
            packet=packet_path.read_text()
            for old,new in terms.items():
                for end in ('>', '"'):
                    packet=packet.replace(old+end,new+end)
            packet=packet.replace('"/record/loanId"',f'"/record/{identifier}"')
            packet=packet.replace('"/record/currency"',f'"/record/{unit}"')
            if sector in ("manufacturing","insurance"):
                # Units and roles on the historical observation are independent of
                # the legacy scalar contract exercised by the mapping regressions.
                measure=SEM+("temperatureValue" if sector=="manufacturing" else "settlementAmount")
                observed_unit=SEM+("degreeCelsius" if sector=="manufacturing" else "EUR")
                packet="".join(line.replace(SEM+"offeredMeasure>",measure+">").replace(SEM+"EUR>",observed_unit+">")
                               if line.startswith("<urn:demo:first:nominalAmount> ") else line
                               for line in packet.splitlines(keepends=True))
                ids.extend((measure,observed_unit))
            ids=[terms.get(id,id) for id in ids]
            if administrator and provider!="first":
                packet=packet.replace("urn:demo:first:","urn:demo:"+provider+":")
                ids=[id.replace("urn:demo:first:","urn:demo:"+provider+":") for id in ids]
            packet_path.write_text(packet)
        if duration:
            measure,subject,unit={"insurance":("totalSettledClaims","claimsPortfolio","EUR"),
                    "manufacturing":("meanTemperature","machine","degreeCelsius"),
                    "cross-domain":("meanTemperature","machine","degreeCelsius")}.get(sector,("totalPaymentVolume","paymentStream","EUR"))
            basis="measurementTime" if subject=="machine" else "settlementTime"
            scheme={"machine":"machineKey","claimsPortfolio":"claimsPortfolioKey","paymentStream":"paymentStreamKey"}[subject]
            path=work/(provider+".nq")
            packet=path.read_text()
            for old,new in [("totalPaymentVolume",measure),("paymentStream",subject),("EUR",unit),("settlementTime",basis),("loanKey",scheme)]:
                packet=packet.replace(SEM+old+">",SEM+new+">")
                ids=[SEM+new if id==SEM+old else id for id in ids]
            if provider=="B":
                successor_lines=[line for line in packet.splitlines(keepends=True)
                                 if line.startswith(("<urn:demo:B:schema2> ","<urn:demo:B:successorVolume> "))]
                (work/"successor.nq").write_text("".join(successor_lines))
                packet="".join(line for line in packet.splitlines(keepends=True) if line not in successor_lines)
            path.write_text(packet)
        assignments.update(dict.fromkeys([id for id in ids if not id.startswith(SEM)],provider))
        if authority:
            assignments.update(dict.fromkeys((f"urn:demo:{provider}:{name}" for name in
                ("authority","office","mandate","charter","authorityPolicy","authorityPolicy1",
                 *(("rival","otherOffice") if provider=="D" else ()))),provider))
        if work_fixture or banking_catalog or sector_authority or duration or native_review:
            names=("policy","policy1","auth") if work_fixture else ("policy","policy1","auth","use")
            assignments.update(dict.fromkeys((f"urn:demo:{provider}:{name}" for name in names),provider))
        shared.update(id for id in ids if id.startswith(SEM))
    if work_fixture:
        shared.update(("urn:fixture:work:OrchestrateInternalWork","urn:fixture:work:WorkReceipt",
                       SEM+"bearer",SEM+"read"))
    banking_grant = "urn:karabakom:catalog:namespace:"+hashlib.sha256(b"urn:fixture:banking:qualification:").hexdigest()
    authority_namespace=f"urn:fixture:{fixture_sector}:qualification:"
    authority_grant="urn:karabakom:catalog:namespace:"+hashlib.sha256(authority_namespace.encode()).hexdigest()
    duration_namespace=f"urn:fixture:{duration_fixture}:qualification:"
    duration_grant="urn:karabakom:catalog:namespace:"+hashlib.sha256(duration_namespace.encode()).hexdigest()
    review_namespace=f"urn:fixture:{review_fixture}:qualification:"
    review_grant="urn:karabakom:catalog:namespace:"+hashlib.sha256(review_namespace.encode()).hexdigest()
    if banking_catalog:
        shared.update("urn:fixture:banking:qualification:"+name for name in
                      ("ReadOutstandingPrincipal","ReadOriginalPrincipal","ReadClosingPrincipal",
                       "ReadAccountBalance","ReadPrincipalByCustomerKey"))
        shared.update(SEM+name for name in ("bearer","read","loanInquiry","source","portfolio","marketing"))
        assignments.update(dict.fromkeys(("urn:demo:first:organization","urn:demo:first:category"),"first"))
    if sector_authority:
        shared.add(authority_namespace+AUTHORITY_FIXTURES[sector][6])
        shared.update(SEM+name for name in ("bearer","read","source","portfolio",authority_terms[4]))
    if duration:
        shared.add(duration_namespace+DURATION_FIXTURES[sector][5])
        shared.update(SEM+name for name in ("bearer","read","inspection"))
    if native_review:
        shared.add(review_namespace+REVIEW_FIXTURES[sector][1])
        shared.update(SEM+name for name in ("bearer","read","inspection"))
        if sector=="banking":
            assignments.update(dict.fromkeys(("urn:demo:first:organization","urn:demo:first:category"),"first"))
    proposal_ids, review_only = [], set()
    if not gold_set and not work_fixture:
        review_packet = work/"review.nq"
        review_ids = subprocess.check_output([JAVA,"-cp",cp,HERE/"ProofDescription.java","first",review_packet,"review"],text=True).splitlines()
        proposal = work/"proposal.nq"
        proposal_ids = subprocess.check_output([JAVA,"-cp",cp,HERE/"ProofDescription.java","first",proposal,"proposal"],text=True).splitlines()
        review_only=set(review_ids)-set(assignments)-shared
        assignments.update(dict.fromkeys([id for id in review_ids if not id.startswith(SEM)],"first"))
        shared.update(id for id in review_ids if id.startswith(SEM))
    if native_review:
        proposal.write_bytes(proposal.read_bytes().replace(b"outstandingPrincipal",b"offeredMeasure").replace(
            b"principalDue",b"requestedMeasure").replace(b"loanInquiry",b"inspection"))
    capability_ids = {}
    if native_review and sector in (None,"banking") and not administrator:
        cap_prefix="urn:demo:first:"
        capability_ids={cap_prefix+a:cap_prefix+b for a,b in
                        [("map","capMap"),("map1","capMap1"),("left","capLeft"),("right","capRight")]}
        assignments.update(dict.fromkeys(capability_ids.values(),"first"))
        cap_packet=proposal.read_bytes()
        for before,after in {**capability_ids,SEM+"offeredMeasure":review_namespace+REVIEW_FIXTURES[sector][1],
                              SEM+"requestedMeasure":cap_prefix+"requestedCapability"}.items():
            cap_packet=cap_packet.replace(("<"+before+">").encode(),("<"+after+">").encode())
        owned_ids={original:renamed.replace("cap","owned") for original,renamed in capability_ids.items()}
        assignments.update(dict.fromkeys(owned_ids.values(),"first"))
        owned_packet=proposal.read_bytes()
        for before,after in owned_ids.items():
            owned_packet=owned_packet.replace(("<"+before+">").encode(),("<"+after+">").encode())
        mapping_ns=b"https://karabakom.org/karabakom/ontology/mapping/"
        owned_packet=owned_packet.replace(mapping_ns+b"designation> <urn:demo:sem:offeredMeasure>",
                        mapping_ns+b"ownedElement> <urn:demo:first:value>")
        owned_packet+=b"<urn:demo:first:ownedLeft> <"+mapping_ns+b"ownerRevision> <urn:demo:first:contract1> <urn:registration:assertions> .\n"
        variants = {}
        root = "urn:demo:first:"
        new_measure = root+"requestedQuantity"
        edition = new_measure+"1"
        assignments.update(dict.fromkeys((new_measure,edition),"first"))
        packet_path = work/"first.nq"
        core = "https://karabakom.org/karabakom/ontology/core/"
        rdf_type = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type"
        graph = "<urn:registration:assertions> .\n"
        with packet_path.open("ab") as packet_file:
            for subject,predicate,obj in [(new_measure,rdf_type,"<"+core+"SemanticResource>"),
                    (edition,rdf_type,"<"+core+"ResourceVersion>"),(edition,core+"isVersionOf","<"+new_measure+">"),
                    (edition,core+"versionIdentifier",'"1"')]:
                packet_file.write(f"<{subject}> <{predicate}> {obj} {graph}".encode())
        for kind,meaning in [("designation",SEM+"requestedMeasure"),("stableResource",new_measure),("resourceRevision",edition)]:
            ids = owned_ids if kind=="designation" else {a:b.replace("owned",kind) for a,b in owned_ids.items()}
            packet = owned_packet
            for original,new in ids.items():
                packet=packet.replace(("<"+owned_ids[original]+">").encode(),("<"+new+">").encode())
            packet=packet.replace(mapping_ns+b"designation> <urn:demo:sem:requestedMeasure>",
                                  mapping_ns+kind.encode()+b"> <"+meaning.encode()+b">")
            assignments.update(dict.fromkeys(ids.values(),"first"))
            variants[kind]=(ids,meaning,packet)
        if sector=="banking":
            assignments.update(dict.fromkeys((root+"principalAmount",root+"organization"),"first"))
            for key in ("citation","elementCitation","broaderCitation"):
                ids={a:b.replace("owned",key) for a,b in owned_ids.items()}
                ids[root+"context"]=root+("citation" if key=="broaderCitation" else key)+"Context"
                packet=owned_packet
                for a,b in ids.items():
                    packet=packet.replace(("<"+owned_ids.get(a,a)+">").encode(),("<"+b+">").encode())
                packet=packet.replace(mapping_ns+b"designation> <urn:demo:sem:requestedMeasure>",
                                      (core+"hasSemanticReference> <"+root+"nominalPrincipal>").encode())
                if key=="broaderCitation": packet=packet.replace(mapping_ns+b"EXACT>",mapping_ns+b"BROADER>")
                if key=="elementCitation":
                    packet=packet.replace(b"<urn:demo:first:value>",b"<urn:demo:first:nominalAmount>").replace(
                            b"<urn:demo:first:contract1>",b"<urn:demo:first:schema1>")
                    for predicate,obj in [("observationDate",root+"observationDate"),("observedSubject",SEM+"loan"),
                            ("observationGrain",SEM+"oneLoan"),("informationRole",SEM+"offeredMeasure"),
                            ("organization",root+"organization")]:
                        packet+=f"<{ids[root+'context']}> <{mapping_ns.decode()}{predicate}> <{obj}> {graph}".encode()
                for subject,predicate,obj in [(ids[root+"right"],"endpointRole",root+"principalAmount"),
                        (ids[root+"context"],"unit",SEM+"EUR"),(ids[root+"context"],"temporalBasis",SEM+"operational")]:
                    packet+=f"<{subject}> <{mapping_ns.decode()}{predicate}> <{obj}> {graph}".encode()
                assignments.update(dict.fromkeys(ids.values(),"first"))
                variants[key]=(ids,root+"nominalPrincipal",packet)
        definition_grants={}
        for kind,(_,meaning,_) in variants.items():
            deps={SEM+v for v in ("offeredMeasure","inspection","EUR","operational")}
            deps.add(meaning)
            deps.update(root+v+":published:meaning" for v in ("value","key"))
            if kind=="elementCitation":
                deps.update(root+v for v in ("schema","schema1","nominalAmount","observationDate","organization","loanId","currency","outstandingAmount"))
                deps.update(SEM+v for v in ("loan","oneLoan","date","identifier","currency","outstandingPrincipal"))
            else:
                deps.update(root+v for v in ("contract","contract1","value"))
                if sector=="banking": deps.update((root+"elementRef",root+"nominalAmount",SEM+"loan"))
            if kind=="resourceRevision": deps.add(new_measure)
            definition_grants[kind]=deps
    clients = {**dict.fromkeys(providers,SDK_SCOPE), "reviewer":REVIEW,
               "consumer":"discovery:read","limited":"discovery:read"}
    if work_fixture or banking_catalog or sector_authority or duration or native_review:
        clients["steward"]="registry:read registry:declaration"
        clients["reviewer"] += " registry:validate registry:declaration"
    if native_review:
        clients["reviewer"] += " registry:publish"
    if administrator:
        if ai_only:
            clients["unassigned-sso"] = "openid"
        clients["publisher"]="registry:publish registry:authority:publish"
        assignments.update(dict.fromkeys(("urn:demo:first:"+name for name in
            ("authority","office","mandate","charter","authorityPolicy","authorityPolicy1","map3")), "first"))
        shared.update((SEM+"source",SEM+"portfolio"))
    if authority:
        if sector=="banking":
            clients["A"]+=" runtime:deregister"
            clients["conflictReader"]="discovery:read"
        clients.update(attestor="registry:authority:issue registry:authority:read",
                       publisher="registry:authority:publish registry:authority:invalidate")
    review_permissions = ["mapping:review:"+op for op in ("read","approve","reject","revoke")]
    if not gold_set and not work_fixture:
        clients["mapped"]=clients["concealed"]="discovery:read"
        clients["readOnly"]="mapping:review:read"
        clients["localRead"]=" ".join(review_permissions)
        clients.update(independent=" ".join(review_permissions), outside=" ".join(review_permissions))
        if administrator:
            clients["first"] += " "+" ".join(review_permissions)
    reviewer_permissions = clients["reviewer"].split()
    if not administrator:
        clients["reviewer"] += " openid"
    tokens = {}
    def issue_credentials(directory=None):
        values = subprocess.check_output([JAVA,*([f"-Dqualification.mcpResource={parity.resource}"] if parity else []),
                                          "-cp",cp,HERE/"ProofCredentials.java",installation/"keys.json",
                                          *(v for pair in clients.items() for v in pair)],text=True).splitlines()
        credentials = iter(values)
        for actor, scope in clients.items():
            tokens[actor] = next(credentials)
            if parity and scope == "discovery:read":
                parity.tokens[actor] = next(credentials)
        assert next(credentials, None) is None
        if directory is not None and directory != installation:
            shutil.copy2(installation/"keys.json",directory/"keys.json")
    issue_credentials()
    config = (ROOT/("config/"+(sector if sector and sector!="cross-domain" else "karabakom.example")+".yaml" if work_fixture or native_review or duration or authority else "config/banking.yaml")).read_text()+"\n  persistence: {version: 1, type: tdb2, directory: db}\n"
    if banking_catalog:
        config=config.replace('      bian: {release:',
            '      omg: {version-iri: "https://www.omg.org/spec/Commons/20221101/Identifiers/"}\n'
            '      banking-fixture: {release: "1", version-iri: "https://example.org/karabakom/fixtures/banking/1"}\n      bian: {release:')
    if sector_authority or duration or native_review:
        selected_fixture=duration_fixture if duration else review_fixture if native_review else fixture_sector
        config=config.replace("      native:",
            f'      omg: {{version-iri: "https://www.omg.org/spec/Commons/20221101/Identifiers/"}}\n'
            f'      {selected_fixture}-fixture: {{release: "1", version-iri: "https://example.org/karabakom/fixtures/{selected_fixture}/1"}}\n'
            '      native:',1)
    if duration:
        config=config.replace('native: {vocabulary-version: "0.1','native: {vocabulary-version: "0.2')
    if sector=="cross-domain":
        config=config.replace("      native: {}", "      native: {}\n"+"".join("      "+id+": {}\n" for id in ("iof","saref","ssn","insurance","fibo")))
    config += """  runtime: {version: 1, enabled: true, lease-seconds: 600, heartbeat-seconds: 30}
  discovery: {version: 1, enabled: true, deadline-millis: 5000}
  security:
    version: 1
    authentication: {type: oauth2-jwt, issuer-uri: 'https://issuer.example', audience: discovery, principal-claim: client_id, jwks-file: keys.json}
    authorization:
      providers:
"""
    for actor in providers:
        permissions = SDK_SCOPE if administrator and actor=="first" else clients[actor]
        config += "        "+actor+": "+json.dumps({"principal":actor,"enabled":True,"permissions":permissions.split(),
                                                    "allowed-resource-namespaces":["urn:demo:"+actor+":"]})+"\n"
    if not gold_set and not work_fixture:
        assignments["urn:demo:first:map2"]="first"
        assignments["urn:demo:first:reviewPolicy"]="first"
    reviewer_resources=set(assignments) | (set.union(*definition_grants.values()) if capability_ids else set())
    if work_fixture:
        reviewer_resources |= {"urn:karabakom:catalog:standard-read", "urn:karabakom:catalog:namespace:"+hashlib.sha256(b"urn:fixture:work:").hexdigest()}
    if banking_catalog:
        reviewer_resources |= {banking_grant,"urn:karabakom:catalog:standard-read"}
    if sector_authority:
        reviewer_resources |= {authority_grant,"urn:karabakom:catalog:standard-read"}
    if duration:
        reviewer_resources |= {duration_grant,"urn:karabakom:catalog:standard-read"}
    if native_review:
        reviewer_resources |= {review_grant,"urn:karabakom:catalog:standard-read"}
    reviewer_grant = json.dumps({"permissions":reviewer_permissions,"resources":sorted(reviewer_resources)})
    if administrator:
        config += "      operators:\n        reviewer: " + reviewer_grant + "\n"
    else:
        # ProofCredentials issues an authorization-code token for independent-reviewer.
        # Keep its public client separate from machine principals.
        config = config.replace("jwks-file: keys.json}", "jwks-file: keys.json, web-public-client-id: reviewer, required-scopes: [openid]}")
        config += "      human-operators:\n        independent-reviewer: " + reviewer_grant + "\n      operators:\n"
    if administrator:
        config += "        publisher: "+json.dumps({"permissions":clients["publisher"].split(),
            "resources":sorted(reviewer_resources | {SEM+"inspection",SEM+"source",SEM+"portfolio"})})+"\n"
    if work_fixture:
        catalog_grant="urn:karabakom:catalog:namespace:"+hashlib.sha256(b"urn:fixture:work:").hexdigest()
        config += "        steward: "+json.dumps({"permissions":["registry:read","registry:declaration"],
            "resources":[catalog_grant,"urn:karabakom:catalog:standard-read"]})+"\n"
    if banking_catalog:
        config += "        steward: "+json.dumps({"permissions":["registry:read","registry:declaration"],
            "resources":[banking_grant,"urn:karabakom:catalog:standard-read"]})+"\n"
    if sector_authority:
        config += "        steward: "+json.dumps({"permissions":["registry:read","registry:declaration"],
            "resources":[authority_grant,"urn:karabakom:catalog:standard-read"]})+"\n"
    if duration:
        config += "        steward: "+json.dumps({"permissions":["registry:read","registry:declaration"],
            "resources":[duration_grant,"urn:karabakom:catalog:standard-read"]})+"\n"
    if native_review:
        config += "        steward: "+json.dumps({"permissions":["registry:read","registry:declaration"],
            "resources":[review_grant,"urn:karabakom:catalog:standard-read"]})+"\n"
    # Current private qualification and publication use separate installation identities.
    # Grant only this fixture's exact resources and the selected catalog read scope.
    application_resources = sorted(set(assignments) | shared)
    if work_fixture:
        application_resources += [catalog_grant,"urn:karabakom:catalog:standard-read"]
    if banking_catalog:
        application_resources += [banking_grant,"urn:karabakom:catalog:standard-read"]
    if sector_authority:
        application_resources += [authority_grant,"urn:karabakom:catalog:standard-read"]
    if duration:
        application_resources += [duration_grant,"urn:karabakom:catalog:standard-read"]
    if native_review:
        application_resources += [review_grant,"urn:karabakom:catalog:standard-read"]
    config += "        application-assessor: "+json.dumps({"permissions":["registry:read","registry:validate"],
            "resources":sorted(set(application_resources) | {"urn:karabakom:catalog:standard-read"})})+"\n"
    config += "        application-uniqueness: "+json.dumps({"permissions":["registry:read"],
            "resources":sorted(shared | ({catalog_grant} if work_fixture else {banking_grant} if banking_catalog else {authority_grant} if sector_authority else {duration_grant} if duration else {review_grant} if native_review else set()) | {"urn:karabakom:catalog:standard-read"})})+"\n"
    config += "        application-publisher: "+json.dumps({"permissions":["registry:publish",*(["registry:declaration"] if work_fixture or banking_catalog or sector_authority or duration or native_review else [])],
            "resources":sorted(assignments) if work_fixture else application_resources})+"\n"
    if authority:
        policy_names=("authorityPolicy1","authorityPolicy")
        auth_scope=["urn:demo:A:"+n for n in ("authority","offering1","offering","office",*policy_names,"mandate","charter")]
        if sector=="banking":
            auth_scope += [i.replace("urn:demo:A:",f"urn:demo:{owner}:") for owner in ("C","D") for i in auth_scope]
        auth_scope += [SEM+n for n in ("source","portfolio","loanInquiry" if sector=="banking" else authority_terms[4])]
        for client in ("attestor","publisher"):
            config += "        "+client+": "+json.dumps({"permissions":clients[client].split(),"resources":auth_scope})+"\n"
    if not gold_set and not work_fixture:
        prefix = "urn:demo:first:"
        scope = {"mapping":prefix+"map","owner":"first","source":prefix+"left","target":prefix+"right",
                 "source-role":"absent","target-role":"absent","context":prefix+"context","policy":prefix+"reviewPolicy"}
        config += "      reviewers:\n"
        for client in (("independent","first","readOnly","localRead") if administrator
                       else ("independent","outside","first","readOnly","localRead")):
            jurisdiction = {**scope,"source":prefix+"wrong"} if client=="outside" else scope
            revisions={prefix+"map1":jurisdiction,prefix+"map2":jurisdiction}
            if capability_ids:
                revisions[prefix+"capMap1"]={k:capability_ids.get(v,v) for k,v in jurisdiction.items()}
                for kind,(ids,meaning,_) in variants.items():
                    grant={k:ids.get(v,v) for k,v in jurisdiction.items()}
                    if kind in ("citation","elementCitation","broaderCitation"): grant["target-role"]=prefix+"principalAmount"
                    deps=definition_grants[kind]
                    if client=="readOnly":
                        deps=deps-{prefix+("schema1" if kind=="elementCitation" else "contract1")}
                    grant["dependencies"]=sorted(deps)
                    revisions[ids[prefix+"map1"]]=grant
            config += "        "+client+": "+json.dumps({"enabled":True,"permissions":["mapping:review:read"] if client=="localRead" else review_permissions,
                       "revisions":revisions})+"\n"
    config += "      consumers:\n"
    readers=["consumer","limited"] if gold_set or work_fixture else ["consumer","limited","mapped","concealed"]
    if "conflictReader" in clients: readers.append("conflictReader")
    for actor in readers:
        resources = (shared | {k for k,v in assignments.items() if v!="fourth" or actor=="consumer"}) - review_only
        if duration and actor=="limited":
            resources.discard("urn:demo:B:schema1")
        if authority and actor=="limited":
            resources.discard("urn:demo:C:use")
        if actor=="conflictReader":
            resources=shared | {id for id,owner in assignments.items() if owner=="D"} - {"urn:demo:D:rival","urn:demo:D:otherOffice"}
        if authority and actor in {"consumer","conflictReader"}:
            public_hash=hashlib.sha256(b'["https://issuer.example","attestor","attestor"]').hexdigest()
            resources.add("urn:karabakom:authority-issuer:"+public_hash)
        if actor=="consumer":
            resources.update(proposal_ids)
            if duration:
                resources.update(duration_published_refs(sector))
        if native_review and actor=="mapped":
            resources.update(review_published_refs(sector))
        if actor in {"mapped","concealed"}:
            public_id=uuid.UUID(bytes=hashlib.md5(b"https://issuer.example independent independent").digest(),version=3)
            resources.update([*proposal_ids,"urn:demo:first:map2","urn:demo:first:reviewPolicy","urn:demo:evidence:inspection",
                              "urn:karabakom:reviewer:"+str(public_id)])
        if actor=="concealed":
            resources.discard("urn:demo:evidence:inspection")
            if native_review: resources.discard("urn:demo:first:"+group_terms[3])
        grant = {"enabled":True,"permissions":["discovery:read"],"resources":sorted(resources),"allow-unavailable":duration or actor in {"mapped","concealed"} or authority and actor=="consumer"}
        if actor in {"mapped","concealed"}:
            grant["mapping-review-revisions"]=["urn:demo:first:map1","urn:demo:first:map2"]
            if capability_ids:
                grant["mapping-review-revisions"] += [prefix+"capMap1",*(ids[prefix+"map1"] for ids,_,_ in variants.values())]
        if sector=="banking" and actor in {"mapped","concealed"}:
            grant["organization"]=prefix+"organization"
            grant["consumer-category"]=prefix+"category"
        if gold_set and not duration and not authority:
            grant.update(organization="urn:demo:first:organization" if actor=="consumer" else "urn:demo:other",
                         **{"consumer-category":"urn:demo:first:category"})
        config += "        "+actor+": "+json.dumps(grant)+"\n"
    config += "  registration:\n    version: 1\n    assignments:\n"+"".join("      '"+k+"': "+v+"\n" for k,v in sorted(assignments.items()))
    if parity:
        config += parity.configuration()
    if administrator:
        from administrator_all import qualify_administrator
        config += "  administration: {version: 1, bootstrap: false, verifier-file: admin-verifier.json, web-origin: 'https://admin.example'}\n"
        # These fixture designations are installation resources shared by both providers.
        config = config.replace("    assignments:\n", "    assignments:\n"+"".join(
            "      '"+iri+"': first\n" for iri in sorted(shared) if iri.startswith("urn:")), 1)
    (installation/"karabakom.yaml").write_text(config)
    if administrator:
        administrator_secret = subprocess.check_output(
            [JAVA,"-cp",cp,HERE/"AdministratorQualification.java","recover",installation],text=True).strip()
    composition = subprocess.check_output([JAVA,"-cp",cp,HERE/"QualificationStore.java",installation],text=True).strip()
    if work_fixture or banking_catalog or sector_authority or duration or native_review:
        subprocess.run([JAVA,"-cp",cp,HERE/"QualificationStore.java",installation,
                        "banking-catalog" if banking_catalog else "authority-catalog:"+fixture_sector if sector_authority
                        else "duration-catalog:"+(sector or "native") if duration else "review-catalog:"+(sector or "inventory") if native_review else "work-catalog"],
                       input=tokens["steward"]+"\n",text=True,check=True)
    request = work/"request.json"
    request.write_text(json.dumps({"composition":composition,"purpose":SEM+"loanInquiry","protocols":["REST"],
                                   "inputs":[{"identifierScheme":SEM+"loanKey","meaning":"https://karabakom.org/karabakom/mappings/banking/0.1.0-SNAPSHOT/schemeReference"}],
                                   "outputs":[{"meaning":SEM+"outstandingPrincipal","unit":SEM+"EUR",
                                   "temporalBasis":SEM+"operational","datatype":"http://www.w3.org/2001/XMLSchema#decimal"}]}))
    if banking_catalog:
        query=json.loads(request.read_bytes())
        query["inputs"][0].update(meaning=SEM+"identifierText",
                                    subjectKind=SEM+"loan",datatype="http://www.w3.org/2001/XMLSchema#string")
        request.write_text(json.dumps(query))
    if sector_authority:
        _,subject,scheme,measure,unit,purpose,*rest=AUTHORITY_FIXTURES[sector]
        query=json.loads(request.read_bytes())
        query.update(purpose=SEM+purpose,
                     inputs=[{"meaning":SEM+"identifierText","identifierScheme":SEM+scheme,
                              "subjectKind":SEM+subject,"datatype":"http://www.w3.org/2001/XMLSchema#string"}])
        query["outputs"][0].update(meaning=SEM+measure,unit=SEM+unit,
            datatype="http://www.w3.org/2001/XMLSchema#"+("string" if sector=="insurance" else "integer" if sector is None else "decimal"))
        request.write_text(json.dumps(query))
    if work_fixture:
        request.write_text(json.dumps({"composition":composition,
            "capability":"urn:fixture:work:OrchestrateInternalWork","includeUnavailable":False,
            "protocols":["REST"],"inputs":[{"meaning":"https://karabakom.org/karabakom/ontology/capability/minimumCardinality",
                                               "datatype":"http://www.w3.org/2001/XMLSchema#integer"}],
            "outputs":[{"meaning":"urn:fixture:work:WorkReceipt"}]}))
    with socket.socket() as sock:
        sock.bind(("127.0.0.1",0))
        port = sock.getsockname()[1]
    origin = f"https://127.0.0.1:{port}"
    context = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
    context.load_verify_locations(cafile=str(discovery_ca))
    server_options = ai_lab.prepare(JAVA, cp, installation) if ai_lab else []
    def start_server(directory, classpath=None):
        if native_review and sector=="banking":
            # The full selector campaign exceeds the verifier's 15-minute JWT
            # maximum. Rotate the disposable issuer at each cold process start.
            issue_credentials(directory)
        launcher = (parity.launcher(duration) if parity else
                    ["-cp", classpath or cp, HERE/"AdministratorQualification.java","serve"] if administrator else
                    ["-cp", classpath or cp, HERE/"MappingRaceServer.java"])
        child=subprocess.Popen([JAVA,"-Xmx3g",*server_options,*launcher,directory,str(port),"https"],
                stdin=subprocess.PIPE,env={**role_environment(),"KARABAKOM_TLS_KEYSTORE":str(keystore),
                                          "KARABAKOM_TLS_PASSWORD_FILE":str(password)})
        for attempt in range(600):
            if child.poll() is not None: raise RuntimeError("Discovery startup failed")
            try:
                with socket.create_connection(("127.0.0.1",port),timeout=.5): return child
            except OSError: time.sleep(.1)
        raise AssertionError("Listener startup timed out")
    def stop_server(child):
        child.stdin.close()
        assert child.wait(timeout=60)==0
    server=start_server(installation)
    processes = []
    mapped = json.loads(request.read_bytes())
    mapped.update(capability=review_namespace+REVIEW_FIXTURES[sector][1] if native_review else "urn:demo:first:principal",
                  includeUnavailable=True)
    mapped["outputs"][0].update(meaning=SEM+("requestedMeasure" if native_review else "principalDue"),
            mappingRevision="urn:demo:first:map1",mappingContext="urn:demo:first:context")
    if native_review:
        mapped["purpose"]=SEM+"inspection"
        mapped["inputs"][0].update(meaning=SEM+"offeredMeasure",mappingRevision="urn:demo:first:map1",
                                   mappingContext="urn:demo:first:context")
    pinned_request=json.dumps(mapped,sort_keys=True).encode()
    def mapped_search(payload=pinned_request, actor="mapped", expected=200):
        for attempt in range(24):
            start=time.perf_counter_ns()
            status,data=exchange(origin,"/api/v1/discovery/search",str(discovery_ca),tokens[actor],payload)
            if status==429:
                time.sleep(3)
                continue
            assert status==expected, (status,data[:300])
            result = json.loads(data)
            if parity and status == 200:
                parity.compare(context, actor, json.loads(payload), result)
            return result,time.perf_counter_ns()-start
        raise AssertionError("Discovery budget did not reopen")
    def observe(phase,state=None):
        response,elapsed=mapped_search()
        rows=response["compatible"]
        assert bool(rows)==(phase=="APPROVED"), (phase,response)
        if state: assert response["snapshot"]==state["snapshot"]
        if phase=="CONFLICTING":
            assert "urn:demo:evidence:protected" not in json.dumps(response)
        if rows:
            hidden,_=mapped_search(actor="concealed")
            assert not hidden["compatible"] and "urn:demo:evidence:inspection" not in json.dumps(hidden)
            assert len(rows)==1 and rows[0]["provider"]=="first"
            witnesses=[c["mapping"] for c in rows[0]["contractAssessment"]["conditions"] if c.get("mapping")]
            assert {w["position"] for w in witnesses}==({"INPUT","OUTPUT"} if native_review else {"OUTPUT"})
            effective=next(r for r in state["history"] if r.get("published") and r["review"]["decision"]=="APPROVED")
            for witness in witnesses:
                proof=witness["approval"]
                assert proof["review"]=="urn:karabakom:review:"+effective["review"]["id"] and proof["digest"]==state["digest"]
                assert proof["snapshot"]==response["snapshot"] and proof["publication"]==effective["published"]
                source=SEM+("offeredMeasure" if native_review else "outstandingPrincipal")
                target=SEM+("requestedMeasure" if native_review else "principalDue")
                assert witness["source"]=={"endpoint":"urn:demo:first:left","kind":"designation","value":source}
                assert witness["target"]=={"endpoint":"urn:demo:first:right","kind":"designation","value":target}
                assert (witness["requested"],witness["offered"])==((source,target) if witness["position"]=="INPUT" else (target,source))
                assert (proof["mapping"],proof["revision"],proof["context"])==tuple("urn:demo:first:"+v for v in ("map","map1","context"))
                assert proof["relation"]=="https://karabakom.org/karabakom/ontology/mapping/EXACT"
                assert proof["composition"]==composition and proof["policy"]==state["scope"]["policy"]
                assert proof["evidence"]==effective["review"]["evidence"]
                assert all(proof[k]==effective["review"][k] for k in ("from","until"))
                print("MAPPING_WITNESS",witness["position"],proof["digest"],proof["review"],proof["snapshot"],flush=True)
                assert "client" not in proof and "subject" not in proof
            warm=[mapped_search()[1] for _ in range(2)]
            print("MAPPED_HTTPS_NS",elapsed,*warm,flush=True)
            for attr,val in [("inputs",[]),("protocols",["MCP"]),("purpose",SEM+"other")]:
                altered={**mapped,attr:val}
                assert not mapped_search(json.dumps(altered).encode())[0]["compatible"]
            for side,key,val in [("inputs","identifierScheme",SEM+"wrong"),("outputs","temporalBasis",SEM+"wrong")]:
                altered=copy.deepcopy(mapped); altered[side][0][key]=val
                assert not mapped_search(json.dumps(altered).encode())[0]["compatible"]
        if not native_review and phase in {"APPROVED","REVOKED"}:
            recover_mapping(phase,state,witnesses if rows else [])
        print("GOVERNED_MAPPING",phase,response["snapshot"],len(rows),hashlib.sha256(pinned_request).hexdigest(),flush=True)

    def recover_mapping(phase,state,witnesses,payload=pinned_request,variant="",group_proof=None):
        nonlocal server
        stop_server(server)
        transfer=[JAVA,"-cp",cp,ROOT/"tools/storage/org/karabakom/tools/StoreTransfer.java"]
        restored=work/("mapping-restore-"+variant+phase)
        shutil.copytree(installation,restored,ignore=shutil.ignore_patterns("db"))
        archive=work/("mapping-"+variant+phase+".nq")
        digest=subprocess.check_output([*transfer,"export",installation/"db",archive],text=True).strip()
        subprocess.run([*transfer,"restore",restored/"db",archive,digest],check=True)
        subprocess.run([*transfer,"verify",restored/"db",archive,digest],check=True)
        if not new_edition and native_review and sector is None and variant=="designation" and phase=="APPROVED":
            upgraded=work/"duration-upgrade"
            shutil.copytree(installation,upgraded,ignore=shutil.ignore_patterns("db","karabakom.lock.json"))
            updated_cp=duration_classpath(cp)
            setup=[JAVA,"-cp",updated_cp,"org.karabakom.setup.Setup"]
            subprocess.run([*setup,"apply","--config-dir",upgraded],stdout=subprocess.DEVNULL,check=True)
            new_identity=subprocess.check_output([*setup,"verify","--config-dir",upgraded],text=True).strip()
            transition=fixture_edition_transition(work,composition,new_identity)
            subprocess.run([JAVA,"-cp",str(transition)+os.pathsep+updated_cp,
                            transfer[-1].with_name("DurationEditionTransfer.java"),upgraded,archive,digest],check=True)
            after_archive=work/"upgraded.nq"
            subprocess.run([JAVA,"-cp",updated_cp,transfer[-1],"export",upgraded/"db",after_archive],check=True)
            subprocess.run([JAVA,"-cp",updated_cp,HERE.parent/"DurationEditionCheck.java",archive,after_archive],check=True)
            server=start_server(upgraded,updated_cp)
            try:
                request=json.loads(payload)
                request["composition"]=new_identity
                result,_=mapped_search(json.dumps(request).encode())
                assert not result["compatible"] and result["snapshot"]!=state["snapshot"]
                original=next(r["review"] for r in state["history"] if r.get("published"))
                inspected=review_call(port,context,tokens["independent"],"inspect",
                            {"revision":original["revision"],"registration":original["registration"]})
                assert inspected["outcome"]=="HISTORICAL_COMPOSITION" and inspected["history"]==state["history"]
                assert inspected["composition"]==composition
                print("DURATION_UPGRADE",composition,new_identity,digest,result["snapshot"],flush=True)
            finally:
                stop_server(server)
        for directory in (restored,installation):
            server=start_server(directory)
            result,cold_elapsed=mapped_search(payload)
            if group_proof is not None:
                group_payload,group_witnesses=group_proof
                grouped,elapsed=mapped_search(group_payload)
                assert grouped["snapshot"]==state["snapshot"] and bool(grouped["compatible"])==(phase=="APPROVED")
                recovered=[c["mapping"] for r in grouped["compatible"] for c in r["contractAssessment"]["conditions"] if c.get("mapping")]
                assert recovered==group_witnesses
                print("GROUPED_RELOAD",phase,directory.name,digest,state["snapshot"],elapsed,flush=True)
            if directory==restored and phase=="APPROVED":
                print("RESTORED_MAPPING_HTTPS_NS",cold_elapsed,mapped_search(payload)[1],mapped_search(payload)[1],flush=True)
            observed=review_call(port,context,tokens["independent"],"inspect",{
                    "revision":state["scope"]["revision"],"registration":state["history"][0]["review"]["registration"]})
            assert observed==state
            assert result["snapshot"]==state["snapshot"] and bool(result["compatible"])==(phase=="APPROVED")
            if witnesses:
                recovered=[c["mapping"] for c in result["compatible"][0]["contractAssessment"]["conditions"] if c.get("mapping")]
                assert recovered==witnesses
                assert result["compatible"][0]["availability"]!="ACTIVE"
            if directory==restored:
                stop_server(server)
                if phase=="APPROVED" and not variant:
                    restored_yaml=restored/"karabakom.yaml"
                    original_yaml=restored_yaml.read_text()
                    restored_yaml.write_text(original_yaml.replace('independent: {"enabled": true','independent: {"enabled": false'))
                    server=start_server(restored)
                    assert not mapped_search(payload)[0]["compatible"]
                    stop_server(server)
                    restored_yaml.write_text(original_yaml)
                    subprocess.run([JAVA.with_name("javac"),"-cp",cp,"-d",work,HERE/"MappingProbe.java"],check=True)
                    subprocess.run([JAVA,"-cp",str(work)+os.pathsep+cp,"org.karabakom.discovery.MappingProbe",restored],
                                   input=tokens["mapped"]+"\n",text=True,check=True)

        print("MAPPING_RELOAD",phase,digest,state["snapshot"],flush=True)

    def revoke_during_read(publish):
        (installation/"arm-race").touch()
        with ThreadPoolExecutor(1) as pool:
            reading=pool.submit(exchange,origin,"/api/v1/discovery/search",str(discovery_ca),tokens["mapped"],pinned_request)
            for _ in range(400):
                if (installation/"reader-ready").exists(): break
                time.sleep(.005)
            assert (installation/"reader-ready").exists()
            try: result=publish()
            finally: (installation/"writer-done").touch()
            status,body=reading.result()
            assert status==409 and json.loads(body)["code"]=="STALE_SNAPSHOT", (status,body)
        print("MAPPING_REVOCATION_RACE 409 STALE_SNAPSHOT",flush=True)
        return result

    consumer_env = {**role_environment(),"DISCOVERY_CA":str(discovery_ca),"INVOCATION_CA":str(invoke_ca),"INVOCATION_TOKEN":invoke_token}
    def consume(actor):
        return json.loads(subprocess.check_output([sys.executable,HERE/"consumer.py",origin,request],
                          env={**consumer_env,"DISCOVERY_TOKEN":tokens[actor]},text=True))
    def work_targets(actor):
        binding="urn:demo:"+actor+":binding1"
        return [
            {"category":"CAPABILITY","selector":["operations",binding],"canonical":"urn:fixture:work:OrchestrateInternalWork"},
            {"category":"OUTPUT","selector":["operations",binding,"outputSchema","properties","workReceipt"],
             "canonical":"urn:fixture:work:WorkReceipt"},
            {"category":"PARAMETER","selector":["operations",binding,"inputSchema","properties","minimumCardinality"],
             "canonical":"https://karabakom.org/karabakom/ontology/capability/minimumCardinality"}]
    def banking_targets(actor):
        binding="urn:demo:"+actor+":binding1"
        output={"original":"originalPrincipalAmount","closing":"historicCutoffPrincipalValue",
                "balance":"accountBalanceAmount"}.get(actor,"outstandingPrincipalAmount")
        capability={"original":"ReadOriginalPrincipal","closing":"ReadClosingPrincipal",
                    "balance":"ReadAccountBalance","customer":"ReadPrincipalByCustomerKey"}.get(actor,"ReadOutstandingPrincipal")
        ontology="https://example.org/karabakom/fixtures/banking/"
        return [
            {"category":"CAPABILITY","selector":["operations",binding],"canonical":"urn:fixture:banking:qualification:"+capability},
            {"category":"OUTPUT","selector":["operations",binding,"outputSchema","properties",output],"canonical":ontology+output},
            {"category":"PARAMETER","selector":["operations",binding,"inputSchema","properties","identifierTextValue"],"canonical":ontology+"identifierTextValue"}]
    def sector_authority_targets(actor):
        binding=f"urn:demo:{actor}:binding1"
        capability,output_name,output_iri,input_name,input_iri=AUTHORITY_ORACLES[sector]
        return [
            {"category":"CAPABILITY","selector":["operations",binding],
             "canonical":capability},
            {"category":"OUTPUT","selector":["operations",binding,"outputSchema","properties",output_name],
             "canonical":output_iri},
            {"category":"PARAMETER","selector":["operations",binding,"inputSchema","properties",input_name],
             "canonical":input_iri}]
    def publish_governed_receipt(receipt, expected_base=None, token=None):
        connection=http.client.HTTPSConnection("127.0.0.1",port,context=context,timeout=30)
        try:
            route="/api/v1/registry/registrations/"+receipt
            plan=None
            for action in ("validate","approve"):
                headers={"Authorization":"Bearer "+(token or tokens["reviewer"])}
                if plan is not None: headers["Publication-Plan"]=plan
                connection.request("POST",route+"/"+action,headers=headers)
                response=connection.getresponse()
                result=json.loads(response.read())
                assert response.status==200,(action,result)
                if action=="validate": plan=result["plan"]
            assert result["state"]=="PUBLISHED",result
            if expected_base is not None:
                assert result["base"]==expected_base,result
        finally:
            connection.close()
    def publish_work_access(actor, token=None):
        prefix=f"urn:demo:{actor}:"
        graph="<urn:registration:assertions> .\n"
        core="https://karabakom.org/karabakom/ontology/core/"
        governance="https://karabakom.org/karabakom/ontology/governance/"
        rdf_type="http://www.w3.org/1999/02/22-rdf-syntax-ns#type"
        triples=[(prefix+"policy",rdf_type,"<"+governance+"GovernancePolicy>"),
                 (prefix+"policy1",rdf_type,"<"+core+"ResourceVersion>"),
                 (prefix+"policy1",core+"isVersionOf","<"+prefix+"policy>"),
                 (prefix+"policy1",core+"versionIdentifier",'"1"'),
                 (prefix+"auth",rdf_type,"<"+governance+"AccessRequirement>"),
                 (prefix+"auth",governance+"aboutRevision","<"+prefix+"binding1>"),
                 (prefix+"auth",governance+"securityScheme","<"+SEM+"bearer>"),
                 (prefix+"auth",governance+"requiredPermission","<"+SEM+"read>"),
                 (prefix+"auth",governance+"policyRevision","<"+prefix+"policy1>")]
        if banking_catalog or sector_authority or duration or native_review:
            triples.extend(((prefix+"use",rdf_type,"<"+governance+"UsageConstraint>"),
                            (prefix+"use",governance+"aboutRevision","<"+prefix+"offering1>"),
                            (prefix+"use",governance+"purpose","<"+SEM+("marketing" if authority and actor=="C" else "inspection" if duration or native_review else authority_terms[4] if sector_authority else "loanInquiry")+">"),
                            (prefix+"use",governance+"policyRevision","<"+prefix+"policy1>")))
            if actor=="first" and (banking_catalog or native_review and sector=="banking"):
                triples.extend(((prefix+"use",governance+"organization","<"+prefix+"organization>"),
                                (prefix+"use",governance+"consumerCategory","<"+prefix+"category>")))
        packet="".join(f"<{subject}> <{predicate}> {value} {graph}" for subject,predicate,value in triples).encode()
        connection=http.client.HTTPSConnection("127.0.0.1",port,context=context,timeout=30)
        try:
            connection.request("POST","/api/v1/registrations",body=packet,headers={
                "Authorization":"Bearer "+tokens[actor],"Content-Type":"application/n-quads",
                "Registration-Version":"1","Ontology-Composition":composition,
                "Idempotency-Key":"work-access-"+actor})
            response=connection.getresponse()
            receipt=json.loads(response.read())
            assert response.status==202,receipt
            publish_governed_receipt(receipt["registrationId"],token=token)
            return receipt["registrationId"]
        finally:
            connection.close()
    try:
        if administrator:
            if ai_only:
                from ai_authorization import qualify_ai
                actors = ("reviewer", "steward", "unassigned-sso", "first", "consumer")
                subprocess.run([JAVA, "-cp", cp, HERE/"AdministratorQualification.java",
                                "authenticate", installation, *actors],
                               input="".join(tokens[actor]+"\n" for actor in actors), text=True, check=True)
                qualify_ai(port, context, tokens, administrator_secret)
                if ai_lab:
                    ai_lab.exercise(port, context, administrator_secret)
                return
            def restart(config_text):
                nonlocal server
                stop_server(server)
                (installation/"karabakom.yaml").write_text(config_text)
                server=start_server(installation)

            def onboard(actor, session, usage=True):
                child = subprocess.Popen([JAVA,"-Djavax.net.ssl.trustStore="+str(trust),"-cp",sdk,HERE/"SyntheticProvider.java",
                        origin,composition,actor,work/(actor+".nq"),review_fixture],stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True,
                        env={**role_environment(),"INVOCATION_KEYSTORE":str(invoke_store),"TLS_PASS":str(password),
                             "INVOCATION_TOKEN":invoke_token,"REGISTRATION_TOKEN":tokens[actor]})
                processes.append(child)
                receipt=child.stdout.readline().strip()
                govern(port,context,session,receipt,expected_targets=review_targets(sector,actor))
                if usage:
                    publish_work_access(actor,session)
                child.stdin.write("register\n")
                child.stdin.flush()
                assert child.stdout.readline().strip()=="ACTIVE", actor
                return receipt

            qualify_administrator(installation,config,port,context,cp,composition,tokens,proposal,mapped,
                                  onboard,restart,administrator_secret)
            return
        if duration:
            def check_window(requested, expected, grouped=False):
                query={"composition":composition,"includeUnavailable":True,"purpose":SEM+"inspection","protocols":["REST"],
                       "inputs":[dict(identifierScheme=SEM+scheme,meaning=SEM+"requestedMeasure")],
                       "outputs":[dict(meaning=SEM+measure,unit=SEM+unit,subjectKind=SEM+subject,
                                       temporalBasis=SEM+basis,datatype="http://www.w3.org/2001/XMLSchema#decimal",
                                       aggregationDuration=requested)]}
                if grouped:
                    prefix="urn:demo:B:"
                    query["capability"]=DURATION_ORACLES[sector][0]
                    query["outputs"][0].update(dataset=prefix+"service1",schema=prefix+"schema1",element=prefix+"volume",
                            collectionSlot=prefix+"collection",container=prefix+"rows",grain=SEM+"aggregatePerStream")
                response,elapsed=mapped_search(json.dumps(query).encode(),"consumer")
                rows=response["compatible"]
                assert [r["provider"] for r in rows]==[expected], response
                conditions=[c for r in rows for c in r["contractAssessment"]["conditions"] if c.get("duration")]
                assert len(conditions)==1 and conditions[0]["duration"]==dict(requested=requested,declared={"B":"PT30M","C":"PT1H"}[expected],
                            observationGrain=SEM+"aggregatePerStream",temporalBasis=SEM+basis)
                if grouped:
                    assert conditions[0]["data"]["schema"]=="urn:demo:B:schema1" and conditions[0]["member"]["container"]=="urn:demo:B:rows"
                    if sector is None and not parity:
                        concealed,_=mapped_search(json.dumps(query).encode(),"limited")
                        assert not concealed["compatible"] and "PT1H" not in json.dumps(concealed)
                        legacy=copy.deepcopy(query)
                        legacy["outputs"][0].update(interval=SEM+"namedInterval")
                        unsupported,_=mapped_search(json.dumps(legacy).encode(),"consumer")
                        assert not unsupported["compatible"] and any(c["code"]=="AGGREGATION_INTERVAL_UNSUPPORTED"
                                for row in unsupported["conditional"] for c in row["contractAssessment"]["conditions"])
                        for change in ({"meaning":SEM+"otherFunction"},{"unit":SEM+"otherUnit"},
                                       {"datatype":"http://www.w3.org/2001/XMLSchema#integer"},{"temporalBasis":SEM+"anotherBasis"},
                                       {"grain":SEM+"anotherGrain"},{"container":prefix+"otherRows"},
                                       {"schema":prefix+"schema2","element":prefix+"successorVolume"}):
                            altered=copy.deepcopy(query)
                            altered["outputs"][0].update(change)
                            assert not mapped_search(json.dumps(altered).encode(),"consumer")[0]["compatible"]
                    print("GROUP_DURATION",sector,requested,response["snapshot"],elapsed,flush=True)
                    return
                codes={r["provider"]: {c["code"] for c in r["contractAssessment"]["conditions"]} for values in response.values()
                       if isinstance(values,list) for r in values}
                assert "OUTPUT_AGGREGATION_DURATION_MISSING" in codes["D"]
                assert all("OUTPUT_AGGREGATION_DURATION_DIFFERS" in codes[x] for x in {"A","B","C"}-{expected})
                print("DURATION_HTTPS",requested,expected,response["snapshot"],elapsed,flush=True)
            def submit_window(actor, body, key, expected):
                connection=http.client.HTTPSConnection("127.0.0.1",port,context=context,timeout=30)
                try:
                    connection.request("POST","/api/v1/registrations",body=body,headers={"Authorization":"Bearer "+tokens[actor],
                            "Registration-Version":"1","Ontology-Composition":composition,"Idempotency-Key":key,
                            "Content-Type":"application/n-quads"})
                    response=connection.getresponse()
                    result=json.loads(response.read())
                    assert response.status==expected, (key,response.status,result)
                    return result
                finally:
                    connection.close()
            for actor in providers:
                child=subprocess.Popen([JAVA,"-Djavax.net.ssl.trustStore="+str(trust),"-cp",sdk,HERE/"SyntheticProvider.java",
                            origin,composition,actor,work/(actor+".nq"),
                            {"A":"PT5M","B":"PT30M","C":"PT1H","D":""}[actor],"duration-"+(sector or "native")],stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True,
                            env={**role_environment(),"INVOCATION_KEYSTORE":str(invoke_store),"TLS_PASS":str(password),
                                 "INVOCATION_TOKEN":invoke_token,"REGISTRATION_TOKEN":tokens[actor]})
                processes.append(child)
                receipt=child.stdout.readline().strip()
                if not receipt: raise AssertionError("Duration packet admission failed for "+actor)
                if actor=="B":
                    pending,_=mapped_search(json.dumps({"composition":composition,"includeUnavailable":True,
                            "capability":DURATION_ORACLES[sector][0],"outputs":[{"meaning":SEM+measure,"aggregationDuration":"PT30M"}]}).encode(),"consumer")
                    assert all(row["provider"]!="B" for group in ("compatible","conditional","rejected")
                               for row in pending[group]),pending
                govern(port,context,tokens["reviewer"],receipt,expected_targets=duration_targets(sector,actor))
                publish_work_access(actor)
                child.stdin.write("register\n")
                child.stdin.flush()
                assert child.stdout.readline().strip()=="ACTIVE", actor
            successor=(work/"successor.nq").read_bytes()
            submit_window("A",successor,"wrong-owner",403)
            submit_window("B",successor.replace(b'"PT1H"',b'"PT0S"'),"zero-window",422)
            submit_window("B",successor.replace(b'#dayTimeDuration>',b'#string>'),"untyped-window",422)
            receipt=submit_window("B",successor,"successor-window",202)["registrationId"]
            publish_governed_receipt(receipt)
            if parity:
                check_window("PT60M", "C")
                check_window("PT30M", "B", grouped=True)
                return
            attempted=successor.replace(b'"PT1H"',b'"PT2H"')
            assert submit_window("B",attempted,"immutable-window",409)["code"]=="IMMUTABLE_REVISION_CONFLICT"
            invalid_query={"composition":composition,"outputs":[{"meaning":SEM+measure,"aggregationDuration":"P1M"}]}
            error,_=mapped_search(json.dumps(invalid_query).encode(),"consumer",422)
            assert error["code"]=="AGGREGATION_DURATION_UNSUPPORTED"
            for window,expected in [("PT30M","B"),("PT60M","C"),("PT1H","C")]:
                check_window(window,expected)
            stop_server(server)
            subprocess.run([JAVA,"-cp",cp,HERE/"QualificationStore.java",installation,"archive-duration-schema"],check=True)
            server=start_server(installation)
            check_window("PT30M","B",grouped=True)
            check_window("PT30M","B")
            stop_server(server)
            restored=work/"restored"
            shutil.copytree(installation,restored,ignore=shutil.ignore_patterns("db"))
            transfer=[JAVA,"-cp",cp,ROOT/"tools/storage/org/karabakom/tools/StoreTransfer.java"]
            archive=work/"duration.nq"
            if sector is None:
                subprocess.run([JAVA.with_name("javac"),"-cp",cp,"-d",work,HERE/"GroupDurationTiming.java"],check=True)
                subprocess.run([JAVA,"-cp",str(work)+os.pathsep+cp,"org.karabakom.discovery.GroupDurationTiming",installation],check=True)
            digest=subprocess.check_output([*transfer,"export",installation/"db",archive],text=True).strip()
            subprocess.run([*transfer,"restore",restored/"db",archive,digest],check=True)
            subprocess.run([*transfer,"verify",restored/"db",archive,digest],check=True)
            server=start_server(restored)
            check_window("PT30M","B",grouped=True)
            check_window("PT30M","B")
            return
        if native_review:
            actor="first"
            child = subprocess.Popen([JAVA,"-Djavax.net.ssl.trustStore="+str(trust),"-cp",sdk,HERE/"SyntheticProvider.java",
                    origin,composition,actor,work/(actor+".nq"),review_fixture,*(["PT30M"] if new_edition else [])],stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True,
                    env={**role_environment(),"INVOCATION_KEYSTORE":str(invoke_store),"TLS_PASS":str(password),
                         "INVOCATION_TOKEN":invoke_token,"REGISTRATION_TOKEN":tokens[actor]})
            processes.append(child)
            receipt=child.stdout.readline().strip()
            govern(port,context,tokens["reviewer"],receipt,expected_targets=review_targets(sector,actor))
            publish_work_access(actor)
            child.stdin.write("register\n"); child.stdin.flush()
            assert child.stdout.readline().strip()=="ACTIVE"
            observe("unpublished")
            connection = http.client.HTTPSConnection("127.0.0.1",port,context=context,timeout=60)
            try:
                connection.request("POST","/api/v1/registrations",body=proposal.read_bytes(),headers={
                    "Authorization":"Bearer "+tokens["first"],"Content-Type":"application/n-quads","Registration-Version":"1",
                    "Ontology-Composition":composition,"Idempotency-Key":"native-proposal"})
                response = connection.getresponse()
                assert response.status==202, response.read()
                receipt = json.loads(response.read())["registrationId"]
                publish_governed_receipt(receipt)
                observe("unreviewed")
                def grouped_request(source):
                    grouped=copy.deepcopy(source)
                    scope=dict(dataset=prefix+"service1",grain=SEM+group_terms[1],schema=prefix+"schema1",container=prefix+"rows",collectionSlot=prefix+"collection")
                    grouped["outputs"][0].update(**scope,element=prefix+"nominalAmount",relativeSelector="/record/nominalAmount")
                    if sector=="banking":
                        grouped["outputs"].append(dict(**scope,element=prefix+"outstandingAmount",meaning=SEM+"outstandingPrincipal"))
                    grouped["outputs"].extend(dict(**scope,element=prefix+element) for element in group_terms[2:])
                    return grouped

                direct=grouped_request(mapped)
                direct["inputs"]=[dict(identifierScheme=SEM+"loanKey",meaning=SEM+"requestedMeasure")]
                direct["outputs"][0]=dict(direct["outputs"][0],meaning=SEM+"offeredMeasure")
                if sector in ("manufacturing","insurance"):
                    direct["outputs"][0].update(meaning=measure,unit=observed_unit)
                del direct["outputs"][0]["mappingRevision"],direct["outputs"][0]["mappingContext"]
                stop_server(server)
                subprocess.run([JAVA,"-cp",cp,HERE/"QualificationStore.java",installation,"archive-schema",*group_terms[2:]],check=True)
                server=start_server(installation)
                positive_response,elapsed=mapped_search(json.dumps(direct).encode())
                positive=positive_response["compatible"]
                hidden,_=mapped_search(json.dumps(direct).encode(),actor="concealed")
                assert not hidden["compatible"] and json.dumps(prefix+group_terms[3]) not in json.dumps(hidden)
                assert len(positive)==1, positive_response
                # Let Discovery choose a complete container for the same fields.
                unpinned=copy.deepcopy(direct)
                for field in unpinned["outputs"]: del field["container"]
                assert len(mapped_search(json.dumps(unpinned).encode())[0]["compatible"])==1
                # Currency has two valid containers in the main binding. Equal complete
                # allocations choose the same authorized witness in both requests.
                one_member={**unpinned,"outputs":[unpinned["outputs"][-1]]}
                payload=json.dumps(one_member).encode()
                for _ in range(2):
                    row=mapped_search(payload)[0]["compatible"][0]
                    chosen=next(c["member"] for c in row["contractAssessment"]["conditions"] if c.get("member"))
                    assert chosen["container"]==prefix+"otherRows" and chosen["correspondence"]==prefix+"otherCurrency"
                split=copy.deepcopy(unpinned)
                split["capability"]=review_namespace+REVIEW_FIXTURES[sector][1]
                if sector=="banking":
                    split["outputs"]=[field for field in split["outputs"] if field.get("element")!=prefix+"outstandingAmount"]
                    assert len(split["outputs"])==3
                for field in split["outputs"]: field["container"]=prefix+"leftRows"
                split_response=mapped_search(json.dumps(split).encode())[0]
                assert not split_response["compatible"] and any(row["offering"]==prefix+"splitOffering1"
                        for row in split_response["conditional"]+split_response["rejected"]), split_response
                assert len([c for c in positive[0]["contractAssessment"]["conditions"] if c.get("member")])==len(direct["outputs"])
                nested=copy.deepcopy(direct)
                nested["outputs"][0]["nestedGroup"]={"minimumObservations":1}
                nested_response,_=mapped_search(json.dumps(nested).encode(),expected=422)
                assert nested_response["code"]=="UNSUPPORTED_CRITERION"
                wrong=copy.deepcopy(direct)
                wrong["outputs"][-1]["relativeSelector"]="/elsewhere"
                assert not mapped_search(json.dumps(wrong).encode())[0]["compatible"]
                wrong=copy.deepcopy(direct)
                wrong["outputs"][-1].update(element=prefix+"successorCurrency")
                print("GROUPED_HISTORICAL_HTTPS",sector,positive_response["snapshot"],elapsed,flush=True)
                assert not mapped_search(json.dumps(wrong).encode())[0]["compatible"]
                qualify_reviews(port,context,tokens,receipt,composition,native=True,observe=observe)
                if capability_ids:
                    capability_request=copy.deepcopy(mapped)
                    capability_request.update(capability=prefix+"requestedCapability",
                            capabilityMappingRevision=prefix+"capMap1",capabilityMappingContext=prefix+"context")
                    for side,meaning in [("inputs","requestedMeasure"),("outputs","offeredMeasure")]:
                        field=capability_request[side][0]
                        field.update(meaning=SEM+meaning)
                        del field["mappingRevision"],field["mappingContext"]
                    request_bytes=json.dumps(capability_request).encode()
                    connection.request("POST","/api/v1/registrations",body=cap_packet,headers={
                            "Authorization":"Bearer "+tokens["first"],"Content-Type":"application/n-quads",
                            "Registration-Version":"1","Ontology-Composition":composition,"Idempotency-Key":"capability"})
                    response=connection.getresponse()
                    assert response.status==202, response.read()
                    cap_receipt=json.loads(response.read())["registrationId"]
                    publish_governed_receipt(cap_receipt)
                    assert not mapped_search(request_bytes)[0]["compatible"]
                    exact={"revision":prefix+"capMap1","registration":cap_receipt}
                    initial=review_call(port,context,tokens["independent"],"inspect",exact)
                    common={**exact,"snapshot":initial["snapshot"],"context":prefix+"context","policy":prefix+"reviewPolicy",
                            "composition":composition,"digest":initial["digest"]}
                    now=datetime.datetime.now(datetime.timezone.utc)
                    issued=review_call(port,context,tokens["independent"],"issue",{**common,"key":"capability","decision":"APPROVED",
                            "from":(now-datetime.timedelta(minutes=1)).isoformat(),"until":(now+datetime.timedelta(days=1)).isoformat(),
                            "reason":"Independent capability comparison","evidence":"urn:demo:evidence:inspection"})
                    review_call(port,context,tokens["reviewer"],"publish",{**common,"key":"capability","review":issued["review"]["id"]})
                    rows=mapped_search(request_bytes)[0]["compatible"]
                    assert len(rows)==1 and rows[0]["evidence"]=="CAPABILITY_REVIEWED_DIRECTIONAL_EXACT",rows
                    assert [c["mapping"]["position"] for c in rows[0]["contractAssessment"]["conditions"] if c.get("mapping")]==["CAPABILITY"]
                    print("GOVERNED_CAPABILITY",initial["digest"],issued["review"]["id"],flush=True)
                    for kind,(ids,meaning,packet) in variants.items():
                        revision=ids[prefix+"map1"]
                        request=copy.deepcopy(mapped)
                        request["inputs"][0].update(meaning=SEM+"requestedMeasure")
                        del request["inputs"][0]["mappingRevision"],request["inputs"][0]["mappingContext"]
                        family="citation" if kind in ("elementCitation","broaderCitation") else kind
                        context_id=ids.get(prefix+"context",prefix+"context")
                        request["outputs"][0].update(meaning=meaning,mappingRevision=revision,mappingSelector=family,mappingContext=context_id)
                        if family=="citation": request["outputs"][0]["mappingRole"]=prefix+"principalAmount"
                        if kind=="elementCitation":
                            request["outputs"][0].update(schema=prefix+"schema1",element=prefix+"nominalAmount",
                                                         subjectKind=SEM+"loan",grain=SEM+"oneLoan")
                        payload=json.dumps(request).encode()
                        connection.request("POST","/api/v1/registrations",body=packet,headers={
                                "Authorization":"Bearer "+tokens["first"],"Content-Type":"application/n-quads",
                                "Registration-Version":"1","Ontology-Composition":composition,"Idempotency-Key":kind})
                        response=connection.getresponse()
                        assert response.status==202, response.read()
                        registration=json.loads(response.read())["registrationId"]
                        publish_governed_receipt(registration)
                        exact={"revision":revision,"registration":registration}
                        review_call(port,context,tokens["readOnly"],"inspect",exact,403)
                        if kind=="designation":
                            for invalid in ("unknown","ownedElement"):
                                malformed=copy.deepcopy(request)
                                malformed["outputs"][0]["mappingSelector"]=invalid
                                mapped_search(json.dumps(malformed).encode(),expected=400)
                        started=time.perf_counter_ns()
                        state=review_call(port,context,tokens["independent"],"inspect",exact)
                        print("SELECTOR_INSPECT_NS",kind,time.perf_counter_ns()-started,flush=True)
                        assert not mapped_search(payload)[0]["compatible"]
                        decisions=("APPROVED","REVOKED","REJECTED") if kind=="citation" else ("APPROVED","REVOKED")
                        for decision in decisions:
                            common={**exact,"snapshot":state["snapshot"],"context":context_id,
                                    "policy":prefix+"reviewPolicy","composition":composition,"digest":state["digest"]}
                            req={**common,"key":kind+decision,"decision":decision,"from":now.isoformat(),
                                 "until":(now+datetime.timedelta(days=1)).isoformat(),"reason":"Independent comparison",
                                 "evidence":"urn:demo:evidence:inspection"}
                            if decision=="REVOKED": req["target"]=approved
                            if decision=="APPROVED":
                                review_call(port,context,tokens["independent"],"issue",
                                            {**req,"digest":hashlib.sha256(packet).hexdigest()},409)
                            issued=review_call(port,context,tokens["independent"],"issue",req)["review"]
                            if decision=="APPROVED":
                                approved=issued["id"]
                                assert issued["digest"]==hashlib.sha256(packet).hexdigest()
                                assert issued["bindingDigest"]==state["digest"]
                                assert not mapped_search(payload)[0]["compatible"]
                            review_call(port,context,tokens["reviewer"],"publish",{**common,"key":kind+decision,"review":issued["id"]})
                            state=review_call(port,context,tokens["independent"],"inspect",exact)
                            outcome=mapped_search(payload)[0]
                            rows=outcome["compatible"]
                            assert state["outcome"]==decision and bool(rows)==(decision=="APPROVED" and kind!="broaderCitation"), (state["outcome"],outcome)
                            if new_edition and kind=="designation":
                                paired=copy.deepcopy(request)
                                window=copy.deepcopy(direct["outputs"][0])
                                window["aggregationDuration"]="PT30M"
                                paired["outputs"].append(window)
                                outcome,_=mapped_search(json.dumps(paired).encode())
                                assert bool(outcome["compatible"])==(decision=="APPROVED")
                                print("MAPPED_DURATION",decision,len(outcome["compatible"]),outcome["snapshot"],flush=True)
                            if kind=="elementCitation":
                                grouped=grouped_request(request)
                                group_payload=json.dumps(grouped).encode()
                                group_rows=mapped_search(group_payload)[0]["compatible"]
                                assert bool(group_rows)==(decision=="APPROVED"), (decision,group_rows)
                                if group_rows:
                                    wrong_owner=copy.deepcopy(grouped)
                                    wrong_owner["outputs"][0].update(schema=prefix+"schema2",element=prefix+"successorCurrency")
                                    assert not mapped_search(json.dumps(wrong_owner).encode())[0]["compatible"]
                                    wrong_member=copy.deepcopy(grouped)
                                    wrong_member["outputs"][0].update(element=prefix+"outstandingAmount",relativeSelector="/record/outstandingPrincipal")
                                    wrong_member["outputs"]=wrong_member["outputs"][:1]
                                    assert not mapped_search(json.dumps(wrong_member).encode())[0]["compatible"]
                                group_witnesses=[c["mapping"] for r in group_rows for c in r["contractAssessment"]["conditions"] if c.get("mapping")]
                                print("GROUPED_MAPPING",decision,state["snapshot"],issued["id"],len(group_rows),
                                      hashlib.sha256(group_payload).hexdigest(),flush=True)
                            if rows:
                                witness=next(c["mapping"] for c in rows[0]["contractAssessment"]["conditions"] if c.get("mapping"))
                                assert witness["source"]["ownerRevision"]==prefix+("schema1" if kind=="elementCitation" else "contract1")
                                assert witness["target"]["kind"]==family
                                unrelated=copy.deepcopy(request)
                                unrelated["outputs"][0]["meaning"]=prefix+"key"
                                assert not mapped_search(json.dumps(unrelated).encode())[0]["compatible"]
                                if family=="citation":
                                    cited=witness["target"]["citation"]
                                    assert cited["term"].endswith("/Loans/hasPrincipalAmount") and cited["release"]=="2026Q3"
                                    assert cited["termKind"].endswith("/OBJECT_PROPERTY") and "2026Q3" in cited["version"]
                                    assert witness["target"]["role"]==prefix+"principalAmount"
                                    for name,value in [("unit",SEM+"other"),("mappingRole",SEM+"offeredMeasure"),
                                                       ("mappingContext",prefix+"context"),("temporalBasis",SEM+"other")]:
                                        mismatch=copy.deepcopy(request)
                                        mismatch["outputs"][0][name]=value
                                        assert not mapped_search(json.dumps(mismatch).encode())[0]["compatible"]
                            print("OWNED_SELECTOR",registration,kind,decision,state["digest"],len(rows),issued["id"],state["snapshot"],flush=True)
                            if kind!="broaderCitation" and decision!="REJECTED" and (sector=="banking" or kind=="designation"):
                                recover_mapping(decision,state,[witness] if rows else [],payload,kind,
                                                (group_payload,group_witnesses) if kind=="elementCitation" else None)
                        assert len(state["history"])==len(decisions)
                print("NATIVE_REVIEW",composition,flush=True)
            finally:
                connection.close()
            return
        receipts={}
        def publish_authority(actor):
            packet=authority_packet(actor, SEM+(authority_terms[4] if sector_authority else "loanInquiry"))
            connection=http.client.HTTPSConnection("127.0.0.1",port,context=context,timeout=120)
            try:
                connection.request("POST","/api/v1/registrations",body=packet,headers={
                    "Authorization":"Bearer "+tokens[actor],"Content-Type":"application/n-quads",
                    "Registration-Version":"1","Ontology-Composition":composition,
                    "Idempotency-Key":"authority-declaration-"+actor})
                response=connection.getresponse()
                result=json.loads(response.read())
                assert response.status==202,(actor,response.status,result)
                receipt=result["registrationId"]
                route="/api/v1/registry/registrations/"+receipt
                plan=None
                for action in ("validate","approve"):
                    headers={"Authorization":"Bearer "+tokens["reviewer"]}
                    if plan is not None: headers["Publication-Plan"]=plan
                    connection.request("POST",route+"/"+action,headers=headers)
                    response=connection.getresponse()
                    outcome=json.loads(response.read())
                    assert response.status==200,(actor,action,response.status,outcome)
                    if action=="validate": plan=outcome["plan"]
                assert outcome["state"]=="PUBLISHED",outcome
                return receipt
            finally:
                connection.close()
        for i,actor in enumerate(providers):
            child = subprocess.Popen([JAVA,"-Djavax.net.ssl.trustStore="+str(trust),
                                      "-cp",sdk,HERE/"SyntheticProvider.java",origin,composition,actor,work/(actor+".nq"),
                                      *(["work"] if work_fixture else ["banking-gold"] if banking_catalog
                                        else ["authority-"+fixture_sector] if sector_authority else [])],
                                     stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True,
                                     env={**role_environment(),"INVOCATION_KEYSTORE":str(invoke_store),"TLS_PASS":str(password),
                                          "INVOCATION_TOKEN":invoke_token,"REGISTRATION_TOKEN":tokens[actor]})
            processes.append(child)
            receipt = child.stdout.readline().strip()
            if not receipt:
                raise RuntimeError("Provider submission failed")
            receipts[actor]=receipt
            if banking_catalog or sector_authority:
                pending,_=mapped_search(request.read_bytes(),"consumer")
                assert actor not in {row["provider"] for kind in ("compatible","conditional","rejected")
                                     for row in pending[kind]}, "Pending Banking provider entered Discovery"
            if not gold_set and i==3:
                pending=consume("consumer")
                if pending!=before:
                    raise AssertionError("An admitted unpublished receipt affected discovery")
            govern(port,context,tokens["reviewer"],receipt,
                   expected_targets=work_targets(actor) if work_fixture else banking_targets(actor) if banking_catalog
                   else sector_authority_targets(actor) if sector_authority else None)
            if work_fixture or banking_catalog or sector_authority or native_review: publish_work_access(actor)
            if authority:
                receipts[actor+"-declaration"]=publish_authority(actor)
            child.stdin.write("register\n")
            child.stdin.flush()
            if child.stdout.readline().strip()!="ACTIVE":
                raise RuntimeError("Runtime registration failed")
            if not gold_set and i==2:
                before = consume("consumer")
        if gold_set:
            def check(query, expected, actor="consumer"):
                result,elapsed=mapped_search(json.dumps(query).encode(),actor)
                rows=result["compatible"]
                if result["truncated"] or {row["provider"] for row in rows}!=expected:
                    raise AssertionError(f"Banking gold set: expected {expected}, received {result}")
                if authority:
                    print("AUTHORITY_SEARCH_NS",sector or "native",elapsed,len(rows),flush=True)
                for row in rows:
                    prefix = "urn:demo:"+row["provider"]+":"
                    if row["availability"]!="ACTIVE" or row["binding"]!=prefix+"binding1" or row["contract"]!=prefix+"contract1":
                        raise AssertionError("Gold set revision or lease mismatch")
                return result
            original = json.loads(request.read_bytes())
            if authority:
                query={**original,"requiredAuthorityRole":SEM+"source","requiredAuthorityScope":SEM+"portfolio"}
                packet={"assertion":"urn:demo:A:authority","registration":receipts.get("A-declaration",receipts["A"])}
                def admin(actor,action,fields,status=200):
                    return review_call(port,context,tokens[actor],action,fields,status,"authority-attestations")
                def decision(response,provider):
                    return next(row["governance"] for kind in ("conditional","rejected","compatible")
                                for row in response[kind] if row["provider"]==provider)
                check(original,{"A","B","D"})
                initial=check(query,set())
                assert decision(initial,"A")["code"]==decision(initial,"B")["code"]=="PROVIDER_DECLARATION_ONLY"
                if sector=="banking":
                    connection=http.client.HTTPSConnection("127.0.0.1",port,context=context,timeout=30)
                    try:
                        forged=b'<urn:karabakom:authority:forged> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <https://karabakom.org/karabakom/ontology/governance/AuthorityAssertion> <urn:registration:governance> .'
                        connection.request("POST","/api/v1/registrations",body=forged,headers={
                            "Authorization":"Bearer "+tokens["A"],"Content-Type":"application/n-quads",
                            "Registration-Version":"1","Ontology-Composition":composition,"Idempotency-Key":"forged-issuer"})
                        response=connection.getresponse()
                        assert response.status==422 and json.loads(response.read())["code"]=="PROHIBITED_ASSERTION"
                    finally:
                        connection.close()
                if sector=="banking":
                    for owner in ("C","D"):
                        other={"assertion":f"urn:demo:{owner}:authority","registration":receipts[owner+"-declaration"]}
                        facts=admin("attestor","inspect",other)
                        endorsement={**other,**{k:facts[k] for k in ("digest","snapshot","composition")},"key":"endorse-"+owner}
                        endorsed=admin("attestor","issue",endorsement)
                        admin("publisher","publish",{**endorsement,"key":"publish-"+owner,"attestation":endorsed["attestation"]["id"]})
                    result=check(query,set())
                    assert decision(result,"C")["code"]=="USAGE_PURPOSE_DIFFERS"
                    assert decision(result,"D")["code"]=="AUTHORITY_CONFLICT"
                    concealed=check(query,set(),"conflictReader")
                    assert decision(concealed,"D")["code"]=="GOVERNANCE_EVIDENCE_UNESTABLISHED"
                    assert "urn:demo:D:rival" not in json.dumps(concealed) and "urn:demo:D:otherOffice" not in json.dumps(concealed)
                    hidden_use=check(original,{"A","B","D"},"limited")
                    assert decision(hidden_use,"C")["code"]=="GOVERNANCE_EVIDENCE_UNESTABLISHED"
                    assert "urn:demo:C:use" not in json.dumps(hidden_use)
                inspection=admin("attestor","inspect",packet)
                issue={**packet,**{k:inspection[k] for k in ("digest","snapshot","composition")},"key":"endorse"}
                admin("A","issue",issue,403)
                admin("attestor","issue",{**issue,"assertion":"urn:demo:B:authority","registration":receipts.get("B-declaration",receipts["B"])},403)
                admin("consumer","inspect",packet,403)
                admin("attestor","inspect",{"assertion":"urn:demo:B:authority","registration":receipts.get("B-declaration",receipts["B"])},403)
                admin("attestor","issue",{**issue,"digest":"0"*64},409)
                admin("attestor","issue",{**issue,"issuer":"caller"},400)
                pending=admin("attestor","issue",issue)
                assert pending==admin("attestor","issue",issue)
                assert decision(check(query,set()),"A")["code"]=="AUTHORITY_PENDING"
                publication={**issue,"key":"publish","attestation":pending["attestation"]["id"]}
                admin("attestor","publish",publication,403)
                with ThreadPoolExecutor(max_workers=2) as pool:
                    outcomes=list(pool.map(lambda _: admin("publisher","publish",publication),range(2)))
                assert outcomes[0]==outcomes[1]
                published=outcomes[0]
                witness=decision(check(query,{"A"}),"A")["attestation"]
                assert witness["attestation"]==published["attestation"]["id"] and witness["publication"]==published["publication"]
                assert witness["issuer"]==published["attestation"]["issuer"] and witness["declaration"]==packet["assertion"]
                assert witness["supportingEvidence"]==["urn:demo:A:mandate"]
                assert witness["validFrom"]=="2026-01-01T00:00:00Z" and witness["validUntil"]=="2100-01-01T00:00:00Z"
                assert witness["subject"]=="urn:demo:A:offering1"
                if parity:
                    print("PARITY_AUTHORITY_ATTESTED", witness["declaration"], witness["publication"], flush=True)
                    return
                limited=check(query,set(),"limited")
                assert witness["issuer"] not in json.dumps(limited) and witness["attestation"] not in json.dumps(limited)
                for changed in ({"requiredAuthorityActor":SEM+"other"},{"requiredAuthorityRole":SEM+"other"},
                                {"requiredAuthorityScope":SEM+"other"},{"requiredAuthorityIssuer":SEM+"other"},
                                {"purpose":SEM+"other"},{"inputs":[]},{"outputs":[{**query["outputs"][0],"unit":SEM+"other"}]},
                                {"outputs":[{**query["outputs"][0],"aggregationDuration":"PT1H"}]}):
                    check({**query,**changed},set())
                wrong_group=dict(query["outputs"][0],dataset="urn:demo:A:service1",schema="urn:demo:A:schema1",
                                 element="urn:demo:A:member",container="urn:demo:A:rows",collectionSlot="urn:demo:A:collection")
                check({**query,"outputs":[wrong_group]},set())
                wrong_mapping=dict(query["outputs"][0],meaning=SEM+"other",mappingRevision="urn:demo:A:map1",
                                   mappingContext="urn:demo:A:context")
                check({**query,"outputs":[wrong_mapping]},set())
                if sector=="banking":
                    provider=processes[providers.index("A")]
                    for command,state,expected in [("deregister","INACTIVE",set()),("register","ACTIVE",{"A"})]:
                        provider.stdin.write(command+"\n")
                        provider.stdin.flush()
                        assert provider.stdout.readline().strip()==state
                        check(query,expected)
                live_installation=installation
                def cold_copy(source,name):
                    restored=work/name
                    shutil.copytree(source,restored,ignore=shutil.ignore_patterns("db"))
                    transfer=[JAVA,"-cp",cp,ROOT/"tools/storage/org/karabakom/tools/StoreTransfer.java"]
                    archive=work/(name+".nq")
                    digest=subprocess.check_output([*transfer,"export",source/"db",archive],text=True).strip()
                    subprocess.run([*transfer,"restore",restored/"db",archive,digest],check=True)
                    subprocess.run([*transfer,"verify",restored/"db",archive,digest],check=True)
                    print("AUTHORITY_RESTORE",name,digest,flush=True)
                    return restored,digest
                if sector=="banking":
                    stop_server(server)
                    live_installation,digest=cold_copy(installation,"authority-published")
                    upgraded=work/"authority-edition"
                    shutil.copytree(installation,upgraded,ignore=shutil.ignore_patterns("db","karabakom.lock.json"))
                    config_file=upgraded/"karabakom.yaml"
                    config_file.write_text(config_file.read_text().replace('native: {vocabulary-version: "0.1','native: {vocabulary-version: "0.2'))
                    updated_cp=duration_classpath(cp)
                    setup=[JAVA,"-cp",updated_cp,"org.karabakom.setup.Setup"]
                    subprocess.run([*setup,"apply","--config-dir",upgraded],stdout=subprocess.DEVNULL,check=True)
                    new_identity=subprocess.check_output([*setup,"verify","--config-dir",upgraded],text=True).strip()
                    transition=fixture_edition_transition(work,composition,new_identity)
                    subprocess.run([JAVA,"-cp",str(transition)+os.pathsep+updated_cp,
                                    ROOT/"tools/storage/org/karabakom/tools/DurationEditionTransfer.java",
                                    upgraded,work/"authority-published.nq",digest],check=True)
                    server=start_server(upgraded,updated_cp)
                    assert admin("attestor","inspect",packet)["history"]==[published]
                    admin("consumer","inspect",packet,403)
                    historical_query={**query,"composition":new_identity,
                                      "capability":"urn:fixture:banking:qualification:ReadOutstandingPrincipal",
                                      "includeUnavailable":True}
                    prior,_=mapped_search(json.dumps(historical_query).encode(),"consumer")
                    assert not prior["compatible"] and not any(
                        row["provider"]=="A" for kind in ("conditional","rejected") for row in prior[kind]),prior
                    assert published["attestation"]["composition"]==composition!=new_identity
                    print("AUTHORITY_EDITION",composition,new_identity,flush=True)
                    stop_server(server)
                    for directory in (installation,live_installation):
                        server=start_server(directory)
                        assert admin("attestor","inspect",packet)["history"]==[published]
                        check(query,set())
                        for provider in processes:
                            provider.stdin.write("register\n")
                            provider.stdin.flush()
                            assert provider.stdout.readline().strip()=="ACTIVE"
                        check(query,{"A"})
                        if directory==installation:
                            stop_server(server)
                invalidate={**publication,"snapshot":published["publication"],"key":"invalidate"}
                if sector=="banking":
                    with ThreadPoolExecutor(max_workers=2) as pool:
                        races=list(pool.map(lambda key: admin("publisher","invalidate",{**invalidate,"key":key},(200,409)),
                                            ("invalidate-1","invalidate-2")))
                    assert sum(row.get("invalidation") is not None for row in races)==1
                    assert sum(row.get("code")=="STALE_SNAPSHOT" for row in races)==1
                else:
                    admin("publisher","invalidate",invalidate)
                assert decision(check(query,set()),"A")["code"]=="AUTHORITY_INVALIDATED"
                historical=admin("attestor","inspect",packet)["history"]
                assert len(historical)==1 and historical[0]["invalidation"] and historical[0]["publication"]==published["publication"]
                if sector=="banking":
                    stop_server(server)
                    restored,_=cold_copy(live_installation,"authority-invalidated")
                    server=start_server(restored)
                    assert admin("attestor","inspect",packet)["history"]==historical
                    stop_server(server)
                    acl=live_installation/"karabakom.yaml"
                    original_config=acl.read_text()
                    revised=original_config.replace('"registry:authority:issue", "registry:authority:read"','"registry:authority:read"')
                    assert revised!=original_config
                    # Reopen the original published archive with the issuer disabled for new endorsements.
                    historical_dir=cold_copy(installation,"authority-issuer-change")[0]
                    (historical_dir/"karabakom.yaml").write_text(revised)
                    server=start_server(historical_dir)
                    assert admin("attestor","inspect",packet)["history"]==[published]
                    rechecked,_=mapped_search(json.dumps({**query,"includeUnavailable":True}).encode(),"consumer")
                    assert not rechecked["compatible"] and decision(rechecked,"A")["code"]=="AUTHORITY_UNESTABLISHED"
                print("AUTHORITY_HTTPS",sector or "native","counts=0,0,1,0",published["attestation"]["id"],flush=True)
                return
            check(original, {"first"})
            for alteration in (
                    {"purpose":SEM+"marketing"},
                    {"inputs":[{**original["inputs"][0],"identifierScheme":SEM+"unknownScheme"}]},
                    {"inputs":[{**original["inputs"][0],"datatype":"http://www.w3.org/2001/XMLSchema#integer"}]},
                    {"outputs":[{**original["outputs"][0],"meaning":SEM+"unknownAmount"}]},
                    {"outputs":[{**original["outputs"][0],"temporalBasis":SEM+"unknownBasis"}]}):
                check({**original,**alteration},set())
            check({**original, "requiredPolicyRevision":"urn:demo:first:policy1"}, {"first"})
            check({**original, "requiredPolicyRevision":"urn:demo:first:policy2"}, set())
            print("BANKING_POLICY_EDITION exact edition accepted, different edition excluded")
            check(original, set(), "limited")
            for provider,side,field,designation in [
                    ("original","outputs","meaning","originalPrincipal"), ("closing","outputs","temporalBasis","historicalClose"),
                    ("balance","outputs","meaning","accountBalance"), ("customer","inputs","identifierScheme","customerKey")]:
                altered = copy.deepcopy(original)
                altered[side][0][field] = SEM+designation
                if provider=="customer":
                    altered["inputs"][0]["subjectKind"]=SEM+"customer"
                check(altered, {provider})
            check({**original, "preferredProtocol":"MCP"}, {"first"})
            status, _ = exchange(origin,"/api/v1/discovery/search",str(discovery_ca),tokens["consumer"],
                                 json.dumps({**original,"includeUnbound":True,"includeUnavailable":True}).encode())
            if status!=403:
                raise AssertionError("Binding-less catalog access requires a local catalog grant")
            print("BANKING_GOLD_SET five published active providers, one compatible current loan principal result")
            print("BANKING_NEGATIVES pending unpublished, wrong purpose, scheme, datatype, output meaning and time basis excluded")
            return
        if work_fixture:
            after=consume("consumer")
            limited=consume("limited")
            assert len(before["rows"])==3 and len(after["rows"])==4
            assert before["rows"]==limited["rows"]
            assert before["requestDigest"]==after["requestDigest"]
            assert before["snapshot"]!=after["snapshot"]
            assert {row["provider"] for row in after["rows"]}==set(providers)
            assert all(row["availability"]=="ACTIVE" for row in after["rows"])
            original=json.loads(request.read_bytes())
            for side,field,value in (("outputs","meaning","urn:fixture:work:OtherReceipt"),
                                     ("inputs","datatype","http://www.w3.org/2001/XMLSchema#decimal")):
                altered=copy.deepcopy(original)
                altered[side][0][field]=value
                status,data=exchange(origin,"/api/v1/discovery/search",str(discovery_ca),tokens["consumer"],
                                     json.dumps(altered).encode())
                assert status==200 and not json.loads(data)["compatible"],(side,field,status)
            print("GOVERNED_WORK_DISCOVERY",after["snapshot"],"four active providers and exact confirmations",flush=True)
            print("GOVERNED_WORK_NEGATIVES wrong output meaning and input datatype excluded",flush=True)
            return
        after = consume("consumer")
        limited = consume("limited")
        if (len(before["rows"])!=3 or len(after["rows"])!=4 or before["rows"]!=limited["rows"]
                or not all(row in after["rows"] for row in before["rows"])
                or before["requestDigest"]!=after["requestDigest"] or before["snapshot"]==after["snapshot"]):
            raise AssertionError("Visibility, history or request identity")
        newest = [row for row in after["rows"] if row["provider"] == "fourth"]
        if (len(newest) != 1 or newest[0]["binding"] != "urn:demo:fourth:binding1"
                or newest[0]["contract"] != "urn:demo:fourth:contract1"
                or newest[0]["technical"]["endpoint"] in {row["technical"]["endpoint"] for row in before["rows"]}):
            raise AssertionError("Fourth provider did not supply a new contract and endpoint")
        # These are reads of the same published snapshot. Only the structured
        # semantic requirement changes. No provider is contacted on these paths.
        original=json.loads(request.read_bytes())
        for field, key, value in [("inputs","identifierScheme","customerKey"),("outputs","temporalBasis","historicalClose"),
                                  ("outputs","meaning","originalPrincipal"),("outputs","meaning","accountBalance"),
                                  (None,"purpose","unrelatedPurpose")]:
            altered=copy.deepcopy(original)
            if field is None:
                altered[key]=SEM+value
            else:
                altered[field][0][key]=SEM+value
            status, data=exchange(origin,"/api/v1/discovery/search",str(discovery_ca),tokens["consumer"],json.dumps(altered).encode())
            result=json.loads(data)
            if status!=200 or result["compatible"] or result["snapshot"]!=after["snapshot"]:
                raise AssertionError("Incorrect semantic admission for "+value)
            if key in {"identifierScheme","purpose"} and len(result["rejected"])!=4:
                raise AssertionError("Explicit contradiction was not distinguished from missing evidence")
        connection = http.client.HTTPSConnection("127.0.0.1",port,context=context,timeout=30)
        try:
            headers = {"Authorization":"Bearer "+tokens["first"],"Content-Type":"application/n-quads",
                       "Registration-Version":"1","Ontology-Composition":composition,"Idempotency-Key":"review-boundary"}
            connection.request("POST","/api/v1/registrations",body=review_packet.read_bytes(),headers=headers)
            response = connection.getresponse()
            denial = json.loads(response.read())
            if response.status!=422 or denial.get("code")!="PROHIBITED_ASSERTION":
                raise AssertionError(f"Mapping review intake boundary: {response.status} {denial}")
            print("REVIEW_BOUNDARY provider review issuance rejected at intake with 422 PROHIBITED_ASSERTION")
            observe("unpublished")
            headers["Idempotency-Key"] = "proposal"
            connection.request("POST","/api/v1/registrations",body=proposal.read_bytes(),headers=headers)
            response = connection.getresponse()
            admitted = json.loads(response.read())
            if response.status!=202:
                raise AssertionError(f"Unreviewed proposal intake: {response.status} {admitted}")
            publish_governed_receipt(admitted["registrationId"],expected_base=after["snapshot"])
            observe("unreviewed")
            successor = proposal.read_bytes().replace(b"<urn:demo:first:map1>",b"<urn:demo:first:map2>").replace(b'"1"',b'"2"')
            successor += b'\n<urn:demo:first:map2> <https://karabakom.org/karabakom/ontology/core/supersedesVersion> <urn:demo:first:map1> <urn:registration:assertions> .\n'
            headers["Idempotency-Key"]="successor"
            connection.request("POST","/api/v1/registrations",body=successor,headers=headers)
            response = connection.getresponse()
            successor_receipt=json.loads(response.read())
            assert response.status==202, successor_receipt
            publish_governed_receipt(successor_receipt["registrationId"])
            final_snapshot, history = qualify_reviews(port,context,tokens,admitted["registrationId"],composition,
                                                    successor_receipt=successor_receipt["registrationId"],observe=observe,race=revoke_during_read)
            successor_state = review_call(port,context,tokens["independent"],"inspect",{
                "revision":"urn:demo:first:map2","registration":successor_receipt["registrationId"]})
            assert successor_state["outcome"]=="UNREVIEWED" and not successor_state["history"]
            # Exercise the exclusive upper bound on a different, independently reviewed revision.
            stop_server(server)
            server=start_server(installation)
            successor_query={**mapped,"outputs":[{**mapped["outputs"][0],"mappingRevision":"urn:demo:first:map2"}]}
            successor_bytes=json.dumps(successor_query).encode()
            assert not mapped_search(successor_bytes)[0]["compatible"]
            now=datetime.datetime.now(datetime.timezone.utc)
            expires=now+datetime.timedelta(seconds=12)
            common={"revision":"urn:demo:first:map2","registration":successor_receipt["registrationId"],
                    "snapshot":successor_state["snapshot"],"context":successor_state["scope"]["context"],
                    "policy":successor_state["scope"]["policy"],"composition":composition,"digest":successor_state["digest"]}
            issued=review_call(port,context,tokens["independent"],"issue",{**common,"key":"expiry","decision":"APPROVED",
                    "from":(now-datetime.timedelta(seconds=1)).isoformat(),"until":expires.isoformat(),
                    "reason":"Time-limited edition","evidence":"urn:demo:evidence:inspection"})
            published=review_call(port,context,tokens["reviewer"],"publish",{**common,"key":"expiry","review":issued["review"]["id"]})
            assert mapped_search(successor_bytes)[0]["compatible"]
            time.sleep(max(0,(expires-datetime.datetime.now(datetime.timezone.utc)).total_seconds()))
            expired=mapped_search(successor_bytes)[0]
            assert not expired["compatible"] and expired["snapshot"]==published["published"]
            history=review_call(port,context,tokens["independent"],"inspect",{"registration":admitted["registrationId"],
                                "revision":"urn:demo:first:map1"})
            final_snapshot=history["snapshot"]
            print("MAPPING_EXPIRY",final_snapshot,flush=True)
        finally:
            connection.close()
        print("BANKING_NEGATIVES pending unpublished, customer key, historical closing, original principal, account balance and differing purpose excluded")
        print("GOVERNED_DISCOVERY",composition,before["snapshot"],after["snapshot"],before["requestDigest"],
              "3 then 4 established live bindings; direct authenticated invocation; withheld fourth invisible",flush=True)
    finally:
        for child in processes:
            child.stdin.close()
        provider_failures = [child.wait(timeout=30) for child in processes]
        server.stdin.close()
        if server.wait(timeout=60)!=0 or any(provider_failures):
            raise RuntimeError("Listener failed")
    query = {"revision":"urn:demo:first:map1","registration":admitted["registrationId"]}
    def verify_restart(directory, expected, changed=None):
        listener = subprocess.Popen([JAVA,"-cp",cp,HERE/"ReviewQualification.java",directory,str(port),"https"],
                stdin=subprocess.PIPE,env={**role_environment(),"KARABAKOM_TLS_KEYSTORE":str(keystore),
                                          "KARABAKOM_TLS_PASSWORD_FILE":str(password)})
        try:
            for attempt in range(600):
                if listener.poll() is not None:
                    raise RuntimeError("Review qualification listener failed")
                try:
                    with socket.create_connection(("127.0.0.1",port),timeout=.5):
                        break
                except OSError:
                    time.sleep(.1)
            if changed in {"ownership","disabled"}:
                review_call(port,context,tokens["independent"],"inspect",query,403)
                return
            observed = review_call(port,context,tokens["independent"],"inspect",query)
            if changed=="hidden":
                assert observed["outcome"]=="INSUFFICIENT_EVIDENCE" and observed["history"]==[]
                return
            if changed=="owner-client":
                prior = expected["history"][0]["review"]
                request = {**query,"key":"owner-review","snapshot":expected["snapshot"],"digest":prior["digest"],
                           "decision":"APPROVED","context":prior["scope"]["context"],"policy":prior["scope"]["policy"],
                           "reason":"Provider reassignment check","composition":composition,"evidence":prior["evidence"][0],
                           "from":prior["from"],"until":prior["until"]}
                review_call(port,context,tokens["independent"],"issue",request,403)
                return
            if changed=="policy":
                assert observed["outcome"]=="INSUFFICIENT_EVIDENCE" and observed["history"]==expected["history"]
                old = next(e["review"] for e in expected["history"] if e["review"]["decision"]=="APPROVED" and e.get("published"))
                retry = {**query,"key":"issue-APPROVED0","snapshot":old["base"],"digest":old["digest"],
                         "decision":"APPROVED","context":old["scope"]["context"],"policy":old["scope"]["policy"],
                         "reason":old["reason"],"composition":old["composition"],"evidence":old["evidence"][0],
                         "from":old["from"].replace("Z","+00:00"),"until":old["until"].replace("Z","+00:00")}
                review_call(port,context,tokens["independent"],"issue",retry,403)
                return
            assert observed==expected
            if changed=="rollback":
                prior = expected["history"][0]["review"]
                common = {**query,"digest":expected["digest"],"composition":composition,"context":expected["scope"]["context"],
                          "policy":expected["scope"]["policy"],"snapshot":expected["snapshot"]}
                issued = review_call(port,context,tokens["independent"],"issue",{**common,"decision":"APPROVED","reason":"Rollback check",
                            "evidence":"urn:demo:evidence:rollback","key":"rollback-issue","from":prior["from"],"until":prior["until"]})
                pending = review_call(port,context,tokens["independent"],"inspect",query)
                publication = {**common,"review":issued["review"]["id"],"key":"rollback-publish"}
                review_call(port,context,tokens["reviewer"],"publish",publication,503)
                assert pending==review_call(port,context,tokens["independent"],"inspect",query)
                success = review_call(port,context,tokens["reviewer"],"publish",publication)
                assert success["published"]!=pending["snapshot"]
        finally:
            listener.stdin.close()
            assert listener.wait(timeout=60)==0
    verify_restart(installation,history)
    restored = work/"restored"
    shutil.copytree(installation,restored,ignore=shutil.ignore_patterns("db"))
    transfer = [JAVA,"-cp",cp,ROOT/"tools/storage/org/karabakom/tools/StoreTransfer.java"]
    archive = work/"review.nquads"
    digest = subprocess.check_output([*transfer,"export",installation/"db",archive],text=True).strip()
    subprocess.run([*transfer,"restore",restored/"db",archive,digest],check=True)
    subprocess.run([*transfer,"verify",restored/"db",archive,digest],check=True)
    subprocess.run([JAVA,"-cp",cp,HERE/"QualificationStore.java",restored,history["scope"]["context"],query["revision"],
                    final_snapshot,history["outcome"]],input=tokens["independent"]+"\n",text=True,check=True)
    verify_restart(restored,history,"rollback")
    yaml = installation/"karabakom.yaml"
    yaml.write_text(config.replace("'urn:demo:first:map': first","'urn:demo:first:map': third"))
    verify_restart(installation,history,"ownership")
    yaml.write_text(config.replace('"principal": "first"','"principal": "independent"'))
    verify_restart(installation,history,"owner-client")
    yaml.write_text(config.replace('"mapping:review:approve", "mapping:review:reject"', '"mapping:review:reject"'))
    verify_restart(installation,history,"policy")
    yaml.write_text(config.replace('independent: {"enabled": true','independent: {"enabled": false'))
    verify_restart(installation,history,"disabled")
    yaml.write_text(config.replace('"policy": "urn:demo:first:reviewPolicy"','"policy": "urn:demo:first:changedPolicy"'))
    verify_restart(installation,history,"hidden")
    yaml.write_text(config)
    print("REVIEW_RECOVERY",digest,final_snapshot,"restart, restored history, rollback and changed grants verified",flush=True)
    subprocess.run([JAVA,"-cp",cp,HERE/"QualificationStore.java",installation,before["snapshot"],final_snapshot],check=True)


if __name__=="__main__":
    scenarios = [
        ("authority-"+str(sector or "native"), "karabakom-business-authority-",
         dict(gold_set=True, authority=True, sector=sector))
        for sector in ("banking", None, "insurance", "manufacturing", "cross-domain")
    ]
    scenarios.append(("new-edition-review", "karabakom-new-edition-review-",
                      dict(native_review=True, new_edition=True)))
    scenarios.extend(("duration-"+str(sector or "native"), "karabakom-duration-",
                      dict(gold_set=True, duration=True, sector=sector))
                     for sector in (None, "banking", "insurance", "manufacturing", "cross-domain"))
    scenarios.extend([
        ("governed-discovery", "karabakom-governed-discovery-", {}),
        ("banking-gold", "karabakom-banking-gold-", dict(gold_set=True)),
        ("native-review", "karabakom-native-review-", dict(native_review=True)),
        ("administrator-all", "karabakom-administrator-all-", dict(native_review=True, administrator=True)),
        ("ai-authorization", "karabakom-ai-", dict(native_review=True, administrator=True, ai_only=True)),
    ])
    scenarios.extend(("mapping-"+sector, "karabakom-mapping-"+sector+"-",
                      dict(native_review=True, sector=sector))
                     for sector in ("manufacturing", "insurance", "banking"))
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--scenario", choices=[name for name, _, _ in scenarios],
                        help="run only the named qualification scenario")
    selected = parser.parse_args().scenario
    for name, prefix, parameters in scenarios:
        if selected is None or selected == name:
            with tempfile.TemporaryDirectory(prefix=prefix) as directory:
                run(Path(directory), **parameters)
