// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises the bounded projection used inside authenticated inspection. A definition
 * edge must resolve to authorized material. No prefix, cycle, or partial traversal can
 * stand in for the missing definition at the end of the edge. */
class ReviewDefinitionTest {
    @Test void exactPinsResolveOnlyReachableAuthorizedHistory() {
        var active=ModelFactory.createDefaultModel();
        var retained=ModelFactory.createDefaultModel();
        try {
            var revision=active.createResource("urn:example:revision");
            var stable=retained.createResource("urn:example:stable");
            var core="https://karabakom.org/karabakom/ontology/core/";
            revision.addProperty(RDF.type,active.createResource(core+"ResourceVersion"));
            revision.addProperty(active.createProperty(core+"isVersionOf"),stable);
            stable.addProperty(RDF.type,retained.createResource(core+"SemanticResource"));
            retained.createResource("urn:example:unrelated").addProperty(RDF.type,retained.createResource(core+"SemanticResource"));
            var grants=Set.of(revision.getURI(),stable.getURI());
            assertThrows(SecurityException.class,() -> MappingReviews.collectDefinition(revision,grants,new TreeSet<>()));
            assertThrows(SecurityException.class,() -> MappingReviews.collectDefinition(revision,Set.of(revision.getURI()),new TreeSet<>(),retained));
            var facts=new TreeSet<String>();
            MappingReviews.collectDefinition(revision,grants,facts,retained);
            assertEquals(3,facts.size());
            assertFalse(active.containsResource(active.createResource("urn:example:unrelated")));
            retained.getResource(stable.getURI()).addProperty(org.apache.jena.vocabulary.RDFS.label,"conflicting definition");
            assertThrows(SecurityException.class,() -> MappingReviews.collectDefinition(revision,grants,new TreeSet<>(),retained));
        } finally { active.close(); retained.close(); }
    }

    @Test void dependencyClosureRequiresVisibilityAndCompleteness() {
        var model=ModelFactory.createDefaultModel();
        try {
            var ids=new HashSet<String>();
            var type=model.getResource("https://karabakom.org/karabakom/ontology/data/DataElement");
            var edge=model.getProperty("https://karabakom.org/karabakom/ontology/data/qualifiesElement");
            var elements=new ArrayList<Resource>();
            for (int i=0;i<5;i++) {
                var member=model.getResource("urn:example:member"+i).addProperty(RDF.type,type);
                ids.add(member.getURI());
                elements.add(member);
                if (i>0) elements.get(i-1).addProperty(edge,member);
            }
            var root=elements.getFirst();
            assertThrows(SecurityException.class,() -> MappingReviews.collectDefinition(root,ids,new TreeSet<>()));
            elements.get(3).removeAll(edge);
            var facts=new TreeSet<String>();
            MappingReviews.collectDefinition(root,ids,facts);
            assertEquals(7,facts.size());
            elements.get(2).addProperty(edge,root);
            assertThrows(SecurityException.class,() -> MappingReviews.collectDefinition(root,ids,new TreeSet<>()));
            elements.get(2).removeAll(edge);
            ids.remove(elements.get(2).getURI());
            assertThrows(SecurityException.class,() -> MappingReviews.collectDefinition(root,ids,new TreeSet<>()));
            ids.add(elements.get(2).getURI());
            elements.get(2).removeAll(RDF.type);
            assertThrows(SecurityException.class,() -> MappingReviews.collectDefinition(root,ids,new TreeSet<>()));
        } finally { model.close(); }
    }
}
