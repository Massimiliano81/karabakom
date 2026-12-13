// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** A qualified claim must survive direction, context, relation, visibility and time
 * checks. An untrusted assertion of approval cannot promote even a matching claim. */
class MappingCompatibilityTest {
    private static final String NS="urn:mapping:", M="https://karabakom.org/karabakom/ontology/mapping/";
    @Test void ownedDataElementUsesUniqueVisibleCitationAfterNativePublication() {
        var model=ModelFactory.createDefaultModel();
        try {
            String core="https://karabakom.org/karabakom/ontology/core/";
            String capability="https://karabakom.org/karabakom/ontology/capability/";
            var stable=model.createResource(NS+"stable");
            var revision=model.createResource(NS+"revision");
            var context=model.createResource(NS+"context");
            var source=model.createResource(NS+"source");
            var target=model.createResource(NS+"target");
            var schema=model.createResource(NS+"schema");
            var element=model.createResource(NS+"element");
            var slot=model.createResource(NS+"slot");
            var dataRef=model.createResource(NS+"dataRef");
            var canonicalRef=model.createResource(NS+"canonicalRef");
            var requestedRef=model.createResource(NS+"requestedRef");
            var role=model.createResource(NS+"role");
            stable.addProperty(org.apache.jena.vocabulary.RDF.type,model.createResource(M+"SemanticMapping"));
            revision.addProperty(org.apache.jena.vocabulary.RDF.type,model.createResource(M+"MappingRevision"))
                    .addProperty(model.getProperty(core+"isVersionOf"),stable)
                    .addProperty(model.getProperty(M+"source"),source)
                    .addProperty(model.getProperty(M+"target"),target)
                    .addProperty(model.getProperty(M+"context"),context)
                    .addProperty(model.getProperty(M+"relation"),model.createResource(M+"EXACT"));
            context.addProperty(org.apache.jena.vocabulary.RDF.type,model.createResource(M+"MappingContext"))
                    .addProperty(model.getProperty(M+"businessPurpose"),model.createResource(NS+"purpose"));
            source.addProperty(org.apache.jena.vocabulary.RDF.type,model.createResource(M+"MappingEndpoint"))
                    .addProperty(model.getProperty(M+"ownedElement"),element)
                    .addProperty(model.getProperty(M+"ownerRevision"),schema);
            schema.addProperty(model.getProperty(core+"isVersionOf"),model.createResource(NS+"schemaFamily"))
                    .addLiteral(model.getProperty(core+"versionIdentifier"),"1")
                    .addProperty(model.getProperty("https://karabakom.org/karabakom/ontology/data/hasElement"),element);
            element.addProperty(org.apache.jena.vocabulary.RDF.type,
                    model.createResource("https://karabakom.org/karabakom/ontology/data/DataElement"));
            target.addProperty(org.apache.jena.vocabulary.RDF.type,model.createResource(M+"MappingEndpoint"))
                    .addProperty(model.getProperty(core+"hasSemanticReference"),requestedRef)
                    .addProperty(model.getProperty(M+"endpointRole"),role);
            requestedRef.addProperty(org.apache.jena.vocabulary.RDF.type,model.createResource(core+"SemanticReference"))
                    .addProperty(model.getProperty(core+"referencedTermKind"),model.createResource(core+"DATATYPE_PROPERTY"));
            slot.addProperty(model.getProperty(capability+"informationRole"),role)
                    .addProperty(model.getProperty(core+"hasSemanticReference"),dataRef)
                    .addProperty(model.getProperty(core+"hasSemanticReference"),canonicalRef);
            dataRef.addProperty(org.apache.jena.vocabulary.RDF.type,model.createResource(core+"SemanticReference"))
                    .addProperty(model.getProperty(core+"referencedTermKind"),model.createResource(core+"NAMED_INDIVIDUAL"))
                    .addLiteral(model.getProperty(core+"referencedTermIRI"),element.getURI());
            canonicalRef.addProperty(org.apache.jena.vocabulary.RDF.type,model.createResource(core+"SemanticReference"))
                    .addProperty(model.getProperty(core+"referencedTermKind"),model.createResource(core+"DATATYPE_PROPERTY"));
            var grants=new HashSet<String>();
            for (var row:model.listStatements().toList()) {
                grants.add(row.getSubject().getURI());
                if (row.getObject().isURIResource()) grants.add(row.getResource().getURI());
            }
            grants.add(NS+"offered");
            var head=UUID.randomUUID();
            var approval=new org.karabakom.registry.EffectiveMappingReviews.Approval(stable.getURI(),revision.getURI(),context.getURI(),
                    M+"EXACT","digest","composition",head,NS+"approval",NS+"reviewer",NS+"policy",List.of(NS+"evidence"),
                    "2026-01-01T00:00:00Z","2027-01-01T00:00:00Z",head);
            var evaluator=new MappingCompatibility(model,model,grants,Set.of(revision.getURI()),NS+"purpose",null,
                    "composition",head,key -> Optional.of(approval));
            var pin=new ContractCompatibility.MappingPin(revision.getURI(),context.getURI(),"citation",null,role.getURI());
            var field=new ContractCompatibility.Field(requestedRef.getURI(),null,null,null,null,null,
                    new ContractCompatibility.DataPin(NS+"dataset",schema.getURI(),element.getURI(),null,null),pin);
            assertEquals(dataRef.getURI(),ContractCompatibility.dataReference(slot,model,grants));
            var observed=evaluator.match(pin,"OUTPUT",requestedRef.getURI(),NS+"offered",slot,NS+"contract",field);
            assertNotNull(observed.witness(),observed.toString());
            grants.remove(dataRef.getURI());
            assertNull(evaluator.match(pin,"OUTPUT",requestedRef.getURI(),NS+"offered",slot,NS+"contract",field).witness());
            grants.add(dataRef.getURI());
            var competing=model.createResource(NS+"competingDataRef")
                    .addProperty(org.apache.jena.vocabulary.RDF.type,model.createResource(core+"SemanticReference"))
                    .addProperty(model.getProperty(core+"referencedTermKind"),model.createResource(core+"NAMED_INDIVIDUAL"))
                    .addLiteral(model.getProperty(core+"referencedTermIRI"),element.getURI());
            slot.addProperty(model.getProperty(core+"hasSemanticReference"),competing);
            grants.add(competing.getURI());
            assertNull(evaluator.match(pin,"OUTPUT",requestedRef.getURI(),NS+"offered",slot,NS+"contract",field).witness());
            model.remove(slot,model.getProperty(core+"hasSemanticReference"),competing);
            source.removeAll(model.getProperty(M+"ownedElement"))
                    .removeAll(model.getProperty(M+"ownerRevision"))
                    .addProperty(model.getProperty(core+"hasSemanticReference"),canonicalRef)
                    .addProperty(model.getProperty(M+"endpointRole"),role);
            assertNotNull(evaluator.match(pin,"OUTPUT",requestedRef.getURI(),NS+"offered",slot,NS+"contract",field).witness());
            grants.remove(canonicalRef.getURI());
            assertNull(evaluator.match(pin,"OUTPUT",requestedRef.getURI(),NS+"offered",slot,NS+"contract",field).witness());
            grants.add(canonicalRef.getURI());
            source.removeAll(model.getProperty(core+"hasSemanticReference"))
                    .addProperty(model.getProperty(core+"hasSemanticReference"),requestedRef);
            assertNull(evaluator.match(pin,"OUTPUT",requestedRef.getURI(),NS+"offered",slot,NS+"contract",field).witness());
        } finally { model.close(); }
    }
    @Test void declaredReviewCannotSubstituteForIndependentIssuance() {
        var model=ModelFactory.createDefaultModel();
        try {
            RDFParser.fromString("""
                    @prefix x: <urn:mapping:> .
                    @prefix m: <https://karabakom.org/karabakom/ontology/mapping/> .
                    @prefix k: <https://karabakom.org/karabakom/ontology/core/> .
                    x:stable a m:SemanticMapping .
                    x:r a m:MappingRevision ; k:isVersionOf x:stable ; m:context x:c ; m:source x:left ;
                        m:target x:right ; m:relation m:EXACT .
                    x:c a m:MappingContext .
                    x:left a m:MappingEndpoint ; m:designation x:s .
                    x:right a m:MappingEndpoint ; m:designation x:t .
                    x:review a m:MappingReview ; m:reviewedRevision x:r ; m:outcome m:APPROVED ; m:reviewedAt "2026-11-01T00:00:00Z" ;
                        m:policy x:policy ; m:evidence x:evidence ; m:reviewer x:reviewer .
                    """,Lang.TURTLE).parse(model);
            var grants=new HashSet<String>();
            for (var row:model.listStatements().toList()) {
                grants.add(row.getSubject().getURI());
                if (row.getObject().isURIResource()) grants.add(row.getResource().getURI());
            }
            var head=UUID.randomUUID();
            var checks=new MappingCompatibility(model,model,grants,Set.of(NS+"r"),NS+"purpose",null,"composition",head,key -> Optional.empty());
            var pin=new ContractCompatibility.MappingPin(NS+"r",NS+"c");
            grants.add(NS+"purpose");
            model.getResource(NS+"c").addProperty(model.getProperty(M+"businessPurpose"),model.getResource(NS+"purpose"));
            assertNull(checks.match(pin,"OUTPUT",NS+"t",NS+"s",null,null,null).witness());
            for (String outcome:List.of("APPROVED","REJECTED","REVOKED")) {
                model.getResource(NS+"review").removeAll(model.getProperty(M+"outcome"))
                        .addProperty(model.getProperty(M+"outcome"),model.getResource(M+outcome));
                assertNull(checks.match(pin,"INPUT",NS+"s",NS+"t",null,null,null).witness());
            }
        } finally { model.close(); }
    }

    @Test void exactDirectionContextAndOwnedSelectorsRequireTheirOwnWitness() {
        var model=ModelFactory.createDefaultModel();
        try {
            RDFParser.fromString("""
                    @prefix x: <urn:mapping:> . @prefix m: <https://karabakom.org/karabakom/ontology/mapping/> .
                    @prefix c: <https://karabakom.org/karabakom/ontology/capability/> .
                    @prefix k: <https://karabakom.org/karabakom/ontology/core/> .
                    x:stable a m:SemanticMapping . x:r a m:MappingRevision ; k:isVersionOf x:stable ;
                        m:source x:left ; m:target x:right ; m:context x:c ; m:relation m:EXACT .
                    x:left a m:MappingEndpoint ; m:designation x:s . x:right a m:MappingEndpoint ; m:designation x:t .
                    x:c a m:MappingContext ; m:businessPurpose x:purpose .
                    x:v k:isVersionOf x:contract ; k:versionIdentifier "1" ;
                        c:hasParameter x:slot . x:slot a c:ContractParameter ; c:direction c:OUTPUT ; c:informationRole x:s .
                    """,Lang.TURTLE).parse(model);
            var head=UUID.randomUUID();
            var approval=new org.karabakom.registry.EffectiveMappingReviews.Approval(NS+"stable",NS+"r",NS+"c",
                    M+"EXACT","digest","composition",head,NS+"approval",NS+"reviewer",NS+"policy",List.of(NS+"evidence"),
                    "2026-01-01T00:00:00Z","2027-01-01T00:00:00Z",head);
            var grants=new HashSet<String>();
            for (var row:model.listStatements().toList()) {
                grants.add(row.getSubject().getURI());
                if (row.getObject().isURIResource()) grants.add(row.getResource().getURI());
            }
            var evaluator=new MappingCompatibility(model,model,grants,Set.of(NS+"r"),NS+"purpose",null,"composition",head,key -> Optional.of(approval));
            var pin=new ContractCompatibility.MappingPin(NS+"r",NS+"c");
            var slot=model.getResource(NS+"slot");
            var required=model.getResource(NS+"required").addProperty(model.getProperty(
                    "https://karabakom.org/karabakom/ontology/capability/informationRole"),model.getResource(NS+"t"));
            assertNotNull(evaluator.match(pin,"OUTPUT",NS+"t",NS+"s",slot,NS+"v",null).witness());
            assertNotNull(evaluator.match(pin,"INPUT",NS+"s",NS+"t",required,NS+"v",null).witness());
            assertNull(evaluator.match(pin,"OUTPUT",NS+"s",NS+"t",slot,NS+"v",null).witness());
            assertNull(evaluator.match(pin,"INPUT",NS+"t",NS+"s",slot,NS+"v",null).witness());
            String cap="https://karabakom.org/karabakom/ontology/capability/Capability";
            model.getResource(NS+"s").addProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(cap));
            model.getResource(NS+"t").addProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(cap));
            assertNotNull(evaluator.capability(pin,NS+"t"));
            assertNull(evaluator.capability(pin,NS+"s"));
            assertNull(evaluator.match(pin,"CAPABILITY",NS+"s",NS+"t",null,null,null).witness());
            var context=model.getResource(NS+"c");
            String data="https://karabakom.org/karabakom/ontology/data/";
            var scheme=model.getResource(NS+"scheme");
            var authority=model.getResource(NS+"authority");
            grants.addAll(Set.of(scheme.getURI(),authority.getURI()));
            scheme.addProperty(model.getProperty(data+"namingAuthority"),authority);
            context.addProperty(model.getProperty(M+"identifierScheme"),scheme)
                    .addProperty(model.getProperty(M+"namingAuthority"),authority);
            var field=new ContractCompatibility.Field(NS+"t",scheme.getURI(),null,null,null,null);
            assertNotNull(evaluator.match(pin,"OUTPUT",NS+"t",NS+"s",slot,NS+"v",field).witness());
            grants.remove(authority.getURI());
            assertNull(evaluator.match(pin,"OUTPUT",NS+"t",NS+"s",slot,NS+"v",field).witness());
            grants.add(authority.getURI());
            context.removeAll(model.getProperty(M+"identifierScheme")).removeAll(model.getProperty(M+"namingAuthority"));
            var unsupported=model.getProperty(M+"unsupportedQualifier");
            context.addProperty(unsupported,authority);
            assertNull(evaluator.match(pin,"OUTPUT",NS+"t",NS+"s",slot,NS+"v",field).witness());
            context.removeAll(unsupported);
            var purpose=model.getProperty(M+"businessPurpose");
            var selected=model.getResource(NS+"purpose");
            context.removeAll(purpose);
            assertNull(evaluator.match(pin,"OUTPUT",NS+"t",NS+"s",slot,NS+"v",null).witness());
            context.addProperty(purpose,model.getResource(NS+"s"));
            assertNull(evaluator.match(pin,"OUTPUT",NS+"t",NS+"s",slot,NS+"v",null).witness());
            context.addProperty(purpose,selected);
            assertNull(evaluator.match(pin,"OUTPUT",NS+"t",NS+"s",slot,NS+"v",null).witness());
            context.removeAll(purpose).addProperty(purpose,selected);
            grants.remove(NS+"c");
            assertNull(evaluator.match(pin,"OUTPUT",NS+"t",NS+"s",slot,NS+"v",null).witness());
            grants.add(NS+"c");
            grants.add(NS+"other");
            model.getResource(NS+"other").addProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(M+"MappingContext"))
                    .addProperty(purpose,selected);
            model.getResource(NS+"successor").addProperty(model.getProperty(M+"context"),model.getResource(NS+"other"));
            var wrongContext=new ContractCompatibility.MappingPin(NS+"r",NS+"other");
            assertNull(evaluator.match(wrongContext,"OUTPUT",NS+"t",NS+"s",slot,NS+"v",null).witness());
            var left=model.getResource(NS+"left");
            left.removeAll(model.getProperty(M+"designation")).addProperty(model.getProperty(M+"ownedElement"),slot)
                    .addProperty(model.getProperty(M+"ownerRevision"),model.getResource(NS+"v"));
            assertNotNull(evaluator.match(pin,"OUTPUT",NS+"t",NS+"s",slot,NS+"v",null).witness());
            assertNull(evaluator.match(pin,"OUTPUT",NS+"t",NS+"s",model.getResource(NS+"other"),NS+"v",null).witness());
            assertNull(evaluator.match(pin,"OUTPUT",NS+"t",NS+"s",slot,NS+"wrong",null).witness());
            left.addProperty(model.getProperty(M+"endpointRole"),model.getResource(NS+"t"));
            assertNull(evaluator.match(pin,"OUTPUT",NS+"t",NS+"s",slot,NS+"v",null).witness());
            left.removeAll(model.getProperty(M+"endpointRole"));
            var right=model.getResource(NS+"right");
            var key=model.getProperty(M+"designation");
            right.removeAll(key);
            String core="https://karabakom.org/karabakom/ontology/core/";
            for (var entry:Map.of("resourceRevision","v","stableResource","contract","citation","ref").entrySet()) {
                var value=model.getResource(NS+entry.getValue());
                var predicate=entry.getKey().equals("citation") ? model.getProperty(core+"hasSemanticReference")
                        : model.getProperty(M+entry.getKey());
                if (entry.getKey().equals("citation")) {
                    value.addProperty(org.apache.jena.vocabulary.RDF.type,model.getResource(core+"SemanticReference"))
                            .addProperty(model.getProperty(core+"referencedTermKind"),model.getResource(core+"CLASS"));
                    grants.add(value.getURI());
                }
                right.addProperty(predicate,value);
                var qualified=new ContractCompatibility.MappingPin(NS+"r",NS+"c",entry.getKey(),null,null);
                assertNotNull(evaluator.match(qualified,"OUTPUT",value.getURI(),NS+"s",slot,NS+"v",null).witness());
                assertNull(evaluator.match(pin,"OUTPUT",value.getURI(),NS+"s",slot,NS+"v",null).witness());
                assertNull(evaluator.match(qualified,"OUTPUT",NS+"unrelated",NS+"s",slot,NS+"v",null).witness());
                if (entry.getKey().equals("citation")) {
                    value.removeAll(model.getProperty(core+"referencedTermKind")).addProperty(
                            model.getProperty(core+"referencedTermKind"),model.getResource(core+"DATATYPE"));
                    assertNull(evaluator.match(qualified,"OUTPUT",value.getURI(),NS+"s",slot,NS+"v",null).witness());
                }
                right.removeAll(predicate);
            }
            right.addProperty(key,model.getResource(NS+"t"));
            var revision=model.getResource(NS+"r");
            for (String relation : List.of("CLOSE","RELATED","BROADER","NARROWER")) {
                revision.removeAll(model.getProperty(M+"relation")).addProperty(model.getProperty(M+"relation"),model.getResource(M+relation));
                assertEquals(Compatibility.UNSUPPORTED,evaluator.match(pin,"OUTPUT",NS+"t",NS+"s",slot,NS+"v",null).outcome());
            }
        } finally { model.close(); }
    }
}
