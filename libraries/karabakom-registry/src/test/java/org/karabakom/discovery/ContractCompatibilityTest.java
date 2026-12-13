// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.nio.file.Path;
import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.RDFDataMgr;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises field-scoped witnesses against the accepted industrial fixture. The sample
 * and aggregate contracts deliberately share terminology. The tests vary temporal basis,
 * identifier scheme and visibility independently. They do not execute an endpoint. */
class ContractCompatibilityTest {
    private static final String NS = "urn:fixture:factory:";
    private static final String DECIMAL = "http://www.w3.org/2001/XMLSchema#decimal";

    @Test void equivalentAssertedAndQualifiedCitationsKeepOneVisibleMeaning() {
        var model=ModelFactory.createDefaultModel();
        try {
            String k="https://karabakom.org/karabakom/ontology/core/";
            var slot=model.createResource(NS+"result");
            var citation=model.getProperty(k+"hasSemanticReference");
            var term=model.getProperty(k+"referencedTermIRI");
            var kind=model.getProperty(k+"referencedTermKind");
            var ontology=model.getProperty(k+"referencedOntologyIRI");
            var original=model.createResource(NS+"original");
            var qualified=model.createResource(NS+"qualified");
            for (var reference:List.of(original,qualified)) {
                slot.addProperty(citation,reference);
                reference.addProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(k+"SemanticReference"))
                        .addProperty(term,"https://saref.etsi.org/saref4inma/ProductionEquipment")
                        .addProperty(kind,model.getResource(k+"CLASS"))
                        .addProperty(ontology,"https://saref.etsi.org/saref4inma/");
            }
            var request=new ContractCompatibility.Field(
                    "https://saref.etsi.org/saref4inma/ProductionEquipment",null,null,null,null,null);
            var visible=Set.of(original.getURI(),qualified.getURI());
            assertEquals(Compatibility.ESTABLISHED,ContractCompatibility.compare(slot,request,false,0,
                    model,null,visible,null,null,null).outcome());
            assertEquals(Compatibility.ESTABLISHED,ContractCompatibility.compare(slot,request,true,0,
                    model,null,visible,null,null,null).outcome());
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,ContractCompatibility.compare(slot,request,false,0,
                    model,null,Set.of(original.getURI()),null,null,null).outcome());
            qualified.removeAll(term).addProperty(term,"https://saref.etsi.org/saref4inma/ItemBatch");
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,ContractCompatibility.compare(slot,request,false,0,
                    model,null,visible,null,null,null).outcome());
            slot.addProperty(model.getProperty("https://karabakom.org/karabakom/ontology/capability/identifierScheme"),
                    model.getResource(NS+"resultScheme"));
            var anyOutput=new ContractCompatibility.Field(null,NS+"resultScheme",null,null,null,null);
            assertEquals(Compatibility.ESTABLISHED,ContractCompatibility.compare(slot,anyOutput,false,0,
                    model,null,visible,null,null,null).outcome());
            assertEquals("OUTPUT_MEANING_UNKNOWN",ContractCompatibility.compare(slot,anyOutput,false,0,
                    model,null,Set.of(original.getURI()),null,null,null).code());
            slot.removeAll(citation);
            slot.addProperty(citation,original);
            assertEquals("OUTPUT_MEANING_UNKNOWN",ContractCompatibility.compare(slot,anyOutput,false,0,
                    model,null,Set.of(),null,null,null).code());
            slot.addProperty(citation,qualified);
            var selected=new ContractCompatibility.Field(original.getURI(),null,null,null,null,null);
            assertEquals(Compatibility.ESTABLISHED,ContractCompatibility.compare(slot,selected,false,0,
                    model,null,visible,null,null,null).outcome());
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,ContractCompatibility.compare(slot,selected,false,0,
                    model,null,Set.of(original.getURI()),null,null,null).outcome());
            qualified.removeAll(term).addProperty(term,request.meaning());
            qualified.removeAll(ontology).addProperty(ontology,"https://other.example/ontology/");
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,ContractCompatibility.compare(slot,request,false,0,
                    model,null,visible,null,null,null).outcome());
        } finally { model.close(); }
    }

    @Test void canonicalMeaningRequiresVisibleTypedReference() {
        var model = ModelFactory.createDefaultModel();
        try {
            String k = "https://karabakom.org/karabakom/ontology/core/";
            var slot = model.createResource(NS+"receiptSlot");
            var reference = model.createResource("https://provider.example/receiptReference");
            slot.addProperty(model.getProperty(k+"hasSemanticReference"),reference);
            reference.addProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(k+"SemanticReference"))
                    .addProperty(model.getProperty(k+"referencedTermKind"),model.getResource(k+"CLASS"))
                    .addProperty(model.getProperty(k+"referencedTermIRI"),"urn:fixture:work:WorkReceipt");
            var field = new ContractCompatibility.Field("urn:fixture:work:WorkReceipt",null,null,null,null,null);
            var visible = ContractCompatibility.compare(slot,field,false,0,model,null,Set.of(reference.getURI()),null,null,null);
            assertEquals(Compatibility.ESTABLISHED,visible.outcome());
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,ContractCompatibility.compare(slot,field,false,0,
                    model,null,Set.of(),null,null,null).outcome());
            var direct = new ContractCompatibility.Field(reference.getURI(),null,null,null,null,null);
            assertEquals(Compatibility.ESTABLISHED,ContractCompatibility.compare(slot,direct,false,0,
                    model,null,Set.of(reference.getURI()),null,null,null).outcome());
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,ContractCompatibility.compare(slot,direct,false,0,
                    model,null,Set.of(),null,null,null).outcome());
            var contract = model.createResource(NS+"receiptContract");
            contract.addProperty(model.getProperty("https://karabakom.org/karabakom/ontology/capability/hasParameter"),slot);
            assertEquals("CONTRACT_PROJECTION_INCOMPLETE",ContractCompatibility.assess(model,model,null,
                    contract.getURI(),Set.of(contract.getURI(),slot.getURI()),List.of(),List.of(field),null)
                    .conditions().getFirst().code());
            var other = new ContractCompatibility.Field("urn:fixture:work:OtherReceipt",null,null,null,null,null);
            assertEquals(Compatibility.INCOMPATIBLE,ContractCompatibility.compare(slot,other,false,0,
                    model,null,Set.of(reference.getURI()),null,null,null).outcome());
            reference.removeAll(model.getProperty(k+"referencedTermKind"));
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,ContractCompatibility.compare(slot,field,false,0,
                    model,null,Set.of(reference.getURI()),null,null,null).outcome());
        } finally { model.close(); }
    }

    @Test void declaredInputsAndOutputsKeepTheirContext() {
        var model = load();
        try {
            var grants = localGrants(model);
            var key = new ContractCompatibility.Field(null,NS+"plantMachineKeys",null,null,null,NS+"machine");
            var value = new ContractCompatibility.Field(NS+"temperatureValue",null,NS+"sampleTime",DECIMAL,NS+"degreeCelsius",null);
            var found = ContractCompatibility.evaluate(model,NS+"sampleContract1",grants,List.of(key),List.of(value));
            assertTrue(found.contains(new ContractCompatibility.Finding(NS+"sampleKey","INPUT_ATTRIBUTES_MATCH")));
            assertTrue(found.contains(new ContractCompatibility.Finding(NS+"sampleValue","OUTPUT_ATTRIBUTES_MATCH")));
            var window = ContractCompatibility.evaluate(model,NS+"meanContract1",grants,List.of(),List.of(value));
            assertTrue(window.stream().anyMatch(f -> f.code().equals("REQUIRED_OUTPUT_UNESTABLISHED")));
            var wrongKey = new ContractCompatibility.Field(null,NS+"batchKeys",null,null,null,NS+"machine");
            found = ContractCompatibility.evaluate(model,NS+"sampleContract1",grants,List.of(wrongKey),List.of());
            assertTrue(found.contains(new ContractCompatibility.Finding(NS+"sampleKey","MISSING_OR_INCOMPATIBLE_INPUT")));
        } finally { model.close(); }
    }

    @Test void repeatedInputsNeedDistinctOccurrencesAndCanDisplaceFlexibleAllocations() {
        var model = load();
        try {
            String c = "https://karabakom.org/karabakom/ontology/capability/";
            var key = model.getResource(NS+"sampleKey");
            var minimum = model.getProperty(c+"minimumCardinality");
            key.removeAll(minimum).addLiteral(minimum,2);
            key.removeAll(model.getProperty(c+"maximumCardinality")).addLiteral(model.getProperty(c+"maximumCardinality"),2);
            var available = new ContractCompatibility.Field(null,NS+"plantMachineKeys",null,null,null,NS+"machine");
            var grants = localGrants(model);
            var contract = model.getResource(NS+"sampleContract1");
            var enough = ContractCompatibility.assess(model,model,null,contract.getURI(),grants,List.of(available,available),List.of(),null);
            assertEquals(Compatibility.ESTABLISHED,enough.outcome());
            assertEquals(Compatibility.INCOMPATIBLE,ContractCompatibility.assess(model,model,null,contract.getURI(),
                    grants,List.of(available),List.of(),null).outcome());
            var flexible = model.createResource(NS+"aFlexibleKey");
            flexible.addProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(c+"ContractParameter"))
                    .addProperty(model.getProperty(c+"direction"),model.getResource(c+"INPUT"))
                    .addLiteral(minimum,1).addProperty(model.getProperty(c+"identifierScheme"),model.getResource(NS+"plantMachineKeys"));
            contract.addProperty(model.getProperty(c+"hasParameter"),flexible);
            grants.add(flexible.getURI());
            var generic = new ContractCompatibility.Field(null,NS+"plantMachineKeys",null,null,null,null);
            var alternative = ContractCompatibility.assess(model,model,null,contract.getURI(),grants,
                    List.of(available,available,generic),List.of(),null);
            assertEquals(Compatibility.ESTABLISHED,alternative.outcome());
            assertTrue(alternative.conditions().stream().anyMatch(x -> flexible.getURI().equals(x.slot()) && x.requestIndex()==2));
        } finally { model.close(); }
    }

    @Test void ungrantedSlotsAndEndpointsAreOpaque() {
        var model = load();
        try {
            var grants = localGrants(model);
            grants.remove(NS+"sampleKey");
            var report = ContractCompatibility.evaluate(model,NS+"sampleContract1",grants,List.of(),List.of());
            assertEquals(List.of(new ContractCompatibility.Finding(null,"CONTRACT_PROJECTION_INCOMPLETE")),report);
            assertNull(TechnicalBinding.inspect(model,NS+"panelBinding1",Set.of(NS+"panelBinding1")));
        } finally { model.close(); }
    }

    @Test void exactReferencedElementAndGrainSurviveSchemaSuccession() {
        var active=load();
        var historical=ModelFactory.createDefaultModel();
        try {
            var grants=localGrants(active);
            String data="https://karabakom.org/karabakom/ontology/data/";
            String core="https://karabakom.org/karabakom/ontology/core/";
            for (String id : List.of("sampleSchema1","sampleField","sampleSchema")) {
                var old=active.getResource(NS+id);
                historical.add(old.listProperties());
                old.removeProperties();
            }
            active.getResource(NS+"sampleSchema2").addProperty(active.getProperty(data+"hasElement"),active.getResource(NS+"newField"));
            active.getResource(NS+"dataset").addProperty(org.apache.jena.vocabulary.RDF.type,active.getResource(data+"Dataset"));
            active.getResource(NS+"dataset1").addProperty(org.apache.jena.vocabulary.RDF.type,active.getResource(core+"ResourceVersion"))
                    .addProperty(active.getProperty(core+"isVersionOf"),active.getResource(NS+"dataset"))
                    .addProperty(active.getProperty(data+"describedBySchemaRevision"),active.getResource(NS+"sampleSchema1"));
            grants.addAll(localGrants(active));
            var definitions=ModelFactory.createUnion(active,historical);
            var input=new ContractCompatibility.Field(null,NS+"plantMachineKeys",null,null,null,NS+"machine");
            java.util.function.BiFunction<String,String,ContractCompatibility.Condition> evaluate=(grain,interval) -> {
                var pin=new ContractCompatibility.DataPin(NS+"dataset1",NS+"sampleSchema1",NS+"sampleField",NS+grain,interval);
                var output=new ContractCompatibility.Field(NS+"temperatureValue",null,NS+"sampleTime",DECIMAL,NS+"degreeCelsius",null,pin);
                return ContractCompatibility.assess(active,definitions,NS+"dataset1",NS+"sampleContract1",grants,List.of(input),
                        List.of(output),null).conditions().stream().filter(c -> c.requestIndex()==0 && c.data()!=null
                        || !c.code().startsWith("INPUT_")).findFirst().orElseThrow();
            };
            assertEquals(Compatibility.ESTABLISHED,evaluate.apply("oneMachineAtInstant",null).outcome());
            assertEquals("OBSERVATION_GRAIN_DIFFERS",evaluate.apply("oneMachineHourlyMean",null).code());
            assertEquals(Compatibility.UNSUPPORTED,evaluate.apply("oneMachineAtInstant",NS+"hour").outcome());
            historical.removeAll(historical.getResource(NS+"sampleSchema1"),historical.getProperty(data+"observationGrain"),null);
            assertEquals("OBSERVATION_GRAIN_UNKNOWN",evaluate.apply("oneMachineAtInstant",null).code());
            historical.getResource(NS+"sampleField").removeProperties();
            assertEquals("DATA_PIN_UNESTABLISHED",evaluate.apply("oneMachineAtInstant",null).code());
            grants.remove(NS+"sampleSchema1");
            var inaccessible=evaluate.apply("oneMachineAtInstant",null);
            assertNull(inaccessible.data());
            assertNull(inaccessible.slot());
        } finally { historical.close(); active.close(); }
    }

    @Test void durationRequiresExactAuthorizedSchemaEvidence() {
        var model=load();
        String data="https://karabakom.org/karabakom/ontology/data/";
        var schema=model.getResource(NS+"sampleSchema1");
        var duration=model.getProperty(data+"aggregationDuration");
        var pin=new ContractCompatibility.DataPin(null,schema.getURI(),NS+"sampleField",NS+"oneMachineAtInstant",null);
        var grants=localGrants(model);
        var input=new ContractCompatibility.Field(null,NS+"plantMachineKeys",null,null,null,NS+"machine");
        java.util.function.Function<String,ContractCompatibility.Condition> assess=request -> {
            var output=new ContractCompatibility.Field(NS+"temperatureValue",null,NS+"sampleTime",DECIMAL,
                    NS+"degreeCelsius",null,pin,null,null,null,request);
            return ContractCompatibility.assess(model,model,null,NS+"sampleContract1",grants,List.of(input),
                    List.of(output),null).conditions().stream().filter(c -> !c.code().startsWith("INPUT_")).findFirst().orElseThrow();
        };
        try {
            assertEquals("OUTPUT_AGGREGATION_DURATION_MISSING",assess.apply("PT30M").code());
            for (var pair : List.of(List.of("PT5M","PT5M"),List.of("PT30M","PT30M"),List.of("PT60M","PT1H"),
                    List.of("PT3600S","PT1H"),List.of("P1D","PT24H"),List.of("PT0.001S","PT0.001000000S"))) {
                schema.removeAll(duration).addLiteral(duration,model.createTypedLiteral(pair.getFirst(),
                        org.karabakom.data.AggregationDuration.DATATYPE));
                var match=assess.apply(pair.getLast());
                assertEquals("OUTPUT_AGGREGATION_DURATION_EQUAL",match.code());
                assertEquals(pair.getFirst(),match.duration().declared());
                assertEquals("OUTPUT_AGGREGATION_DURATION_DIFFERS",assess.apply("PT9M").code());
            }
            schema.addLiteral(duration,"PT1S");
            assertEquals("OUTPUT_AGGREGATION_DURATION_INVALID",assess.apply("PT1S").code());
            schema.removeAll(duration).addLiteral(duration,"PT1S");
            assertEquals("OUTPUT_AGGREGATION_DURATION_INVALID",assess.apply("PT1S").code());
            grants.remove(schema.getURI());
            var hidden=assess.apply("PT1S");
            assertNull(hidden.duration());
            assertNull(hidden.data());
            for (String invalid : List.of("P","PT","PT0S","-PT5M","P1Y","P1M","P2DT","PT.5S",
                    "PT0.0000000001S","P100000000D","1".repeat(2048)))
                assertThrows(IllegalArgumentException.class,() -> assess.apply(invalid));
        } finally { model.close(); }
    }

    @Test void durationUsesTheSingleDataCitationAlongsidePublishedTechnicalMeaning() {
        var model=load();
        String core="https://karabakom.org/karabakom/ontology/core/";
        String data="https://karabakom.org/karabakom/ontology/data/";
        var slot=model.getResource(NS+"sampleValue");
        var reference=model.createResource(NS+"sampleValue:published:meaning");
        slot.addProperty(model.getProperty(core+"hasSemanticReference"),reference);
        reference.addProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(core+"SemanticReference"))
                .addProperty(model.getProperty(core+"referencedTermKind"),model.getResource(core+"DATATYPE_PROPERTY"))
                .addProperty(model.getProperty(core+"referencedTermIRI"),model.getResource(NS+"temperatureValue"));
        var dataset=model.getResource(NS+"dataset1");
        dataset.addProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(core+"ResourceVersion"))
                .addProperty(model.getProperty(core+"isVersionOf"),model.getResource(NS+"dataset"))
                .addProperty(model.getProperty(data+"describedBySchemaRevision"),model.getResource(NS+"sampleSchema1"));
        model.getResource(NS+"dataset").addProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(data+"Dataset"));
        model.getResource(NS+"sampleSchema1").addLiteral(model.getProperty(data+"aggregationDuration"),
                model.createTypedLiteral("PT30M",org.karabakom.data.AggregationDuration.DATATYPE));
        var grants=localGrants(model);
        var input=new ContractCompatibility.Field(null,NS+"plantMachineKeys",null,null,null,NS+"machine");
        var output=new ContractCompatibility.Field(NS+"temperatureValue",null,NS+"sampleTime",DECIMAL,
                NS+"degreeCelsius",null,null,null,null,null,"PT30M");
        try {
            var result=ContractCompatibility.assess(model,model,dataset.getURI(),NS+"sampleContract1",grants,
                    List.of(input),List.of(output),null);
            assertTrue(result.conditions().stream().anyMatch(c -> c.code().equals("OUTPUT_AGGREGATION_DURATION_EQUAL")),result::toString);
            var conflicting=model.createResource(NS+"otherDataReference");
            slot.addProperty(model.getProperty(core+"hasSemanticReference"),conflicting);
            conflicting.addProperty(model.getProperty(core+"referencedTermKind"),model.getResource(core+"NAMED_INDIVIDUAL"));
            grants.add(conflicting.getURI());
            assertTrue(ContractCompatibility.assess(model,model,dataset.getURI(),NS+"sampleContract1",grants,
                    List.of(input),List.of(output),null).conditions().stream()
                    .anyMatch(c -> c.code().equals("DATA_PIN_UNESTABLISHED")));
        } finally { model.close(); }
    }

    @Test void customerRiskAndPledgedCollateralRequireTheirOwnSubjectAndScheme() {
        var path = Path.of("src/test/resources/banking-contracts.ttl");
        var model = RDFDataMgr.loadModel(path.toUri().toString());
        String ns = "urn:fixture:bank-contract:";
        try {
            var grants = localGrants(model);
            record Scenario(String contract, String key, String meaning, String scheme, Compatibility expected) {}
            for (var scenario : List.of(
                    new Scenario("customerRisk", "customerKey", "customerRating", "riskScaleV1", Compatibility.ESTABLISHED),
                    new Scenario("customerRisk", "customerKey", "customerRating", "riskScaleV2", Compatibility.INCOMPATIBLE),
                    new Scenario("loanRisk", "loanKey", "customerRating", "riskScaleV1", Compatibility.INCOMPATIBLE),
                    new Scenario("pledge", "loanKey", "pledgedCollateral", "assetKey", Compatibility.ESTABLISHED),
                    new Scenario("ownership", "customerKey", "pledgedCollateral", "assetKey", Compatibility.INCOMPATIBLE))) {
                var input = new ContractCompatibility.Field(null, ns + scenario.key(), null, null, null, null);
                var output = new ContractCompatibility.Field(ns + scenario.meaning(), ns + scenario.scheme(),
                        null, null, null, null);
                assertEquals(scenario.expected(), ContractCompatibility.assess(model, model, null,
                        ns + scenario.contract() + "Contract1", grants, List.of(input), List.of(output), null).outcome(),
                        scenario.toString());
            }
        } finally { model.close(); }
    }

    @Test void insuranceInputsAndOutputsStayWithTheRequestedContract() {
        var path=Path.of("../karabakom-engine/src/test/resources/integration/insurance-providers.ttl");
        var model=RDFDataMgr.loadModel(path.toUri().toString());
        String prefix="urn:fixture:insurance:";
        try {
            var grants=localGrants(model);
            for (var entry : Map.of("policy","policyNumber","coverage","coverageCode","claimStatus","claimNumber",
                    "undertaking","registerIdentifier").entrySet()) {
                var in=new ContractCompatibility.Field(null,prefix+entry.getValue(),null,null,null,null);
                var out=new ContractCompatibility.Field(prefix+entry.getKey()+"Reference",null,null,null,null,null);
                var contract=prefix+entry.getKey()+"Contract1";
                assertEquals(Compatibility.ESTABLISHED,ContractCompatibility.assess(model,model,null,contract,
                        grants,List.of(in),List.of(out),null).outcome());
                assertEquals(Compatibility.INCOMPATIBLE,ContractCompatibility.assess(model,model,null,contract,
                        grants,List.of(),List.of(out),null).outcome());
                String other=entry.getKey().equals("policy") ? "claimStatus" : "policy";
                var wrong=new ContractCompatibility.Field(prefix+other+"Reference",null,null,null,null,null);
                assertEquals(Compatibility.INCOMPATIBLE,ContractCompatibility.assess(model,model,null,contract,
                        grants,List.of(in),List.of(wrong),null).outcome());
            }
        } finally { model.close(); }
    }

    @Test void unknownAndExplicitlyUnsupportedOutputsRemainDistinct() {
        var model=load();
        try {
            var grants=localGrants(model);
            var input=new ContractCompatibility.Field(null,NS+"plantMachineKeys",null,null,null,NS+"machine");
            var optionalTime=new ContractCompatibility.Field(NS+"sampleTime",null,null,null,null,null);
            var unsupportedTime=new TechnicalBinding(NS+"op",null,null,null,null,null,List.of(),List.of(NS+"sampleTime"));
            var result=ContractCompatibility.assess(model,model,null,NS+"sampleContract1",grants,List.of(input),List.of(optionalTime),unsupportedTime);
            assertTrue(result.conditions().stream().anyMatch(c -> c.code().equals("OUTPUT_EXPLICITLY_UNSUPPORTED")));
            var value=new ContractCompatibility.Field(NS+"temperatureValue",null,NS+"sampleTime",DECIMAL,NS+"degreeCelsius",null);
            assertEquals(Compatibility.ESTABLISHED,ContractCompatibility.assess(model,model,null,NS+"sampleContract1",grants,
                    List.of(input),List.of(value),unsupportedTime).outcome());
            model.getResource(NS+"sampleValue").removeAll(model.getProperty("https://karabakom.org/karabakom/ontology/capability/temporalBasis"));
            var missing=ContractCompatibility.assess(model,model,null,NS+"sampleContract1",grants,List.of(input),List.of(value),null);
            assertTrue(missing.conditions().stream().anyMatch(c -> c.code().equals("OUTPUT_TEMPORAL_BASIS_UNKNOWN")));
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,missing.outcome());
        } finally { model.close(); }
    }

    @Test void groupedSelectorsPreserveTheAuthorizedContainer() {
        var path=Path.of("../karabakom-engine/src/test/resources/interface/bindings.ttl");
        var model=RDFDataMgr.loadModel(path.toUri().toString());
        String prefix="urn:fixture:interface:";
        try {
            var grants=localGrants(model);
            var fields=TechnicalBinding.inspect(model,prefix+"batch1",grants).fields();
            assertEquals(4,fields.size());
            assertTrue(fields.stream().allMatch(f -> f.grouped() && f.container().identity().equals(prefix+"rows")
                    && f.container().selector().equals("/observations")));
            grants.remove(prefix+"rows");
            fields=TechnicalBinding.inspect(model,prefix+"batch1",grants).fields();
            assertTrue(fields.stream().allMatch(f -> f.grouped() && f.container()==null));
        } finally { model.close(); }
    }

    @Test void historicalCollectionMembersStayWithinTheSameObservation() {
        var root=Path.of("../karabakom-engine/src/test/resources");
        var active=RDFDataMgr.loadModel(root.resolve("interface/bindings.ttl").toUri().toString());
        var historical=RDFDataMgr.loadModel(root.resolve("data/banking.ttl").toUri().toString());
        try {
            RDFDataMgr.read(active,root.resolve("interface/observations.ttl").toUri().toString());
            var definitions=ModelFactory.createUnion(active,historical);
            var grants=localGrants(definitions);
            String ex="urn:fixture:interface:", data="urn:fixture:data:";
            var group=new ContractCompatibility.Member(ex+"rows",ex+"observations",1,null);
            java.util.function.Function<String,ContractCompatibility.Field> field=element -> new ContractCompatibility.Field(
                    null,null,null,null,null,null,new ContractCompatibility.DataPin(data+"archive1",data+"close1",
                    data+element,null,null),null,null,group);
            java.util.function.Function<List<ContractCompatibility.Field>,ContractCompatibility.Assessment> assess=members ->
                    ContractCompatibility.assess(active,definitions,data+"archive1",ex+"batchContract1",grants,List.of(),members,
                            TechnicalBinding.inspect(active,ex+"batch1",grants));
            var amount=field.apply("close1Principal");
            var currency=field.apply("close1Currency");
            var members=List.of(field.apply("close1Loan"),amount,currency);
            var result=assess.apply(members);
            assertEquals(Compatibility.ESTABLISHED,result.outcome(),result::toString);
            assertEquals(ex+"rowAmount",result.conditions().get(1).member().correspondence());
            assertEquals(Compatibility.INCOMPATIBLE,assess.apply(List.of(amount,amount)).outcome());
            assertNotEquals(Compatibility.ESTABLISHED,assess.apply(List.of(field.apply("close2Principal"))).outcome());
            java.util.function.Function<ContractCompatibility.Member,ContractCompatibility.Field> withBounds=member ->
                    new ContractCompatibility.Field(null,null,null,null,null,null,currency.data(),null,null,member);
            var unpinned=new ContractCompatibility.Member(null,ex+"observations",1,null);
            assertEquals(Compatibility.ESTABLISHED,assess.apply(List.of(withBounds.apply(unpinned))).outcome());
            var twoCollections=new ContractCompatibility.Member(null,ex+"observations",1,null,2,0,null);
            assertEquals("OUTPUT_COLLECTION_MINIMUM_INSUFFICIENT",assess.apply(List.of(withBounds.apply(twoCollections))).conditions().getFirst().code());
            var nonempty=new ContractCompatibility.Member(null,ex+"observations",1,null,1,1,null);
            assertEquals("OUTPUT_OBSERVATION_COUNT_UNKNOWN",assess.apply(List.of(withBounds.apply(nonempty))).conditions().getFirst().code());
            var exact=new ContractCompatibility.Member(null,ex+"observations",1,"/currency",1,0,1);
            assertEquals(Compatibility.ESTABLISHED,assess.apply(List.of(withBounds.apply(exact))).outcome());
            var optional=new ContractCompatibility.Member(null,ex+"observations",0,"/unrepresented");
            assertEquals(Compatibility.ESTABLISHED,assess.apply(List.of(amount,withBounds.apply(optional))).outcome());
            var element=historical.getResource(data+"close1Currency");
            var maximum=historical.getProperty("https://karabakom.org/karabakom/ontology/data/maximumOccurrences");
            var saved=element.getProperty(maximum);
            element.removeAll(maximum);
            assertEquals("OUTPUT_MEMBER_MAXIMUM_UNKNOWN",assess.apply(List.of(withBounds.apply(exact))).conditions().getFirst().code());
            element.addLiteral(maximum,2);
            assertEquals("OUTPUT_MEMBER_MAXIMUM_EXCEEDED",assess.apply(List.of(withBounds.apply(exact))).conditions().getFirst().code());
            element.removeAll(maximum).addLiteral(maximum,0);
            assertEquals("OUTPUT_MEMBER_DEFINITION_UNESTABLISHED",assess.apply(List.of(withBounds.apply(exact))).conditions().getFirst().code());
            element.removeAll(maximum);
            historical.add(saved);
            var iface="https://karabakom.org/karabakom/ontology/interface/";
            var notation=active.getProperty(iface+"selectorNotation");
            var tech=active.getResource(ex+"rowCurrency");
            tech.removeAll(notation).addLiteral(notation,"unknown notation");
            assertEquals(Compatibility.UNSUPPORTED,assess.apply(members).outcome());
            assertEquals(Compatibility.ESTABLISHED,assess.apply(List.of(amount,withBounds.apply(optional))).outcome());
            tech.removeAll(notation).addLiteral(notation,"JSON Pointer");
            for (var mismatch : List.of(
                    new ContractCompatibility.Field(null,data+"badScheme",null,null,null,null,currency.data(),null,null,group),
                    new ContractCompatibility.Field(null,null,null,DECIMAL,null,null,currency.data(),null,null,group),
                    new ContractCompatibility.Field(null,null,data+"wrongBasis",null,null,null,currency.data(),null,null,group),
                    new ContractCompatibility.Field(null,null,null,null,null,null,new ContractCompatibility.DataPin(
                            data+"archive1",data+"close1",data+"close1Currency",data+"wrongGrain",null),null,null,group))) {
                grants.addAll(List.of(data+"badScheme",data+"wrongBasis",data+"wrongGrain"));
                assertNotEquals(Compatibility.ESTABLISHED,assess.apply(List.of(mismatch)).outcome());
            }
            grants.remove(data+"close1Currency");
            assertNull(assess.apply(members).conditions().getLast().member());
            grants.add(data+"close1Currency");
            active.getResource(ex+"rowCurrency").removeAll(active.getProperty(
                    "https://karabakom.org/karabakom/ontology/interface/withinContainer"));
            assertNotEquals(Compatibility.ESTABLISHED,assess.apply(members).outcome());
        } finally { historical.close(); active.close(); }
    }

    @Test void inputCollectionMustCoverEachRequiredSchemaMemberAndFitProviderBounds() {
        var root=Path.of("../karabakom-engine/src/test/resources");
        var model=RDFDataMgr.loadModel(root.resolve("interface/bindings.ttl").toUri().toString());
        try {
            RDFDataMgr.read(model,root.resolve("interface/observations.ttl").toUri().toString());
            RDFDataMgr.read(model,root.resolve("data/banking.ttl").toUri().toString());
            String ex="urn:fixture:interface:", data="urn:fixture:data:", base="https://karabakom.org/karabakom/ontology/";
            String c=base+"capability/", d=base+"data/", iface=base+"interface/";
            var slot=model.getResource(ex+"observations");
            slot.removeAll(model.getProperty(c+"direction")).addProperty(model.getProperty(c+"direction"),model.getResource(c+"INPUT"));
            var available=new ArrayList<ContractCompatibility.Field>();
            var schema=model.getResource(data+"close1");
            var location=model.getProperty(iface+"location");
            for (String id : List.of("rows","rowLoan","rowAmount","rowDate","rowCurrency"))
                model.getResource(ex+id).removeAll(location).addProperty(location,model.getResource(iface+"ARGUMENT"));
            for (var row : schema.listProperties(model.getProperty(d+"hasElement")).toList()) {
                var element=row.getResource();
                var pin=new ContractCompatibility.DataPin(data+"archive1",schema.getURI(),element.getURI(),null,null);
                available.add(new ContractCompatibility.Field(ContractCompatibility.single(element,d+"elementRole"),
                        ContractCompatibility.single(element,d+"identifierScheme"),ContractCompatibility.single(schema,d+"temporalBasis"),
                        ContractCompatibility.single(element,d+"logicalDatatype"),ContractCompatibility.single(element,d+"fixedUnit"),
                        ContractCompatibility.single(schema,d+"observedSubject"),pin,null,null,new ContractCompatibility.Member(
                                ex+"rows",slot.getURI(),1,null,1,0,1)));
            }
            var grants=localGrants(model);
            java.util.function.Supplier<ContractCompatibility.Assessment> assess=() -> ContractCompatibility.assess(model,model,
                    data+"archive1",ex+"batchContract1",grants,available,List.of(),TechnicalBinding.inspect(model,ex+"batch1",grants));
            var complete=assess.get();
            assertEquals(Compatibility.ESTABLISHED,complete.outcome(),complete::toString);
            var limit=slot.getProperty(model.getProperty(c+"maximumCardinality"));
            slot.removeAll(limit.getPredicate()).addLiteral(limit.getPredicate(),0);
            assertNotEquals(Compatibility.ESTABLISHED,assess.get().outcome());
            slot.removeAll(limit.getPredicate());
            model.add(limit);
            var original=available.getFirst();
            available.set(0,new ContractCompatibility.Field(original.meaning(),original.identifierScheme(),original.temporalBasis(),
                    original.datatype(),original.unit(),original.subjectKind(),original.data(),null,null,
                    new ContractCompatibility.Member(ex+"rows",slot.getURI(),1,null,1,0,2)));
            assertEquals(Compatibility.INCOMPATIBLE,assess.get().outcome());
            available.set(0,original);
            var missing=available.removeLast();
            assertEquals(Compatibility.INCOMPATIBLE,assess.get().outcome());
            grants.remove(missing.data().element());
            assertEquals(Compatibility.INSUFFICIENT_EVIDENCE,assess.get().outcome());
        } finally { model.close(); }
    }

    private Model load() {
        return RDFDataMgr.loadModel(Path.of("../karabakom-engine/src/test/resources/integration/machine-temperature.ttl").toUri().toString());
    }

    private Set<String> localGrants(Model model) {
        var grants = new HashSet<String>();
        for (var row : model.listStatements().toList()) {
            grants.add(row.getSubject().getURI());
            if (row.getObject().isURIResource()) grants.add(row.getResource().getURI());
        }
        return grants;
    }
}
