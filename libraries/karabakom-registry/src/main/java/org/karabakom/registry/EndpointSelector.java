// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.RDF;

/** Resolves the five closed Mapping endpoint forms in a caller-supplied authorized
 * projection. A revision-owned member needs an explicit edge from its exact owner.
 * The caller remains responsible for the snapshot, authenticated content, citation
 * provenance and applicability to the particular contract position. */
public record EndpointSelector(String endpoint,String kind,String value,String ownerRevision,String role) {
    private static final String ROOT="https://karabakom.org/karabakom/ontology/";
    private static final String M=ROOT+"mapping/", K=ROOT+"core/", C=ROOT+"capability/", D=ROOT+"data/";

    /** Resolve exactly one visible selector or return null for incomplete evidence. */
    public static EndpointSelector resolve(Resource e,Model definitions,Set<String> grants) {
        if (!e.isURIResource() || !grants.contains(e.getURI()) || !type(e,M+"MappingEndpoint")) return null;
        String role=iri(e,M+"endpointRole"),owner=iri(e,M+"ownerRevision");
        if (invalidOptional(grants,e,M+"endpointRole",role) || invalidOptional(grants,e,M+"ownerRevision",owner)) return null;
        EndpointSelector selected=null;
        for (String kind:List.of("designation","citation","stableResource","resourceRevision","ownedElement")) {
            String predicate=kind.equals("citation") ? K+"hasSemanticReference" : M+kind;
            if (!e.hasProperty(e.getModel().getProperty(predicate))) continue;
            String value=iri(e,predicate);
            if (selected!=null || value==null || !grants.contains(value) || kind.equals("ownedElement")!=(owner!=null)) return null;
            var subject=definitions.getResource(value);
            if (kind.equals("citation") && !type(subject,K+"SemanticReference")
                    || kind.equals("stableResource") && !stable(subject)
                    || kind.equals("resourceRevision") && !revision(subject,grants)
                    || kind.equals("ownedElement") && !owns(definitions.getResource(owner),subject,grants)) return null;
            selected=new EndpointSelector(e.getURI(),kind,value,owner,role);
        }
        return selected;
    }

    private static boolean stable(Resource subject) {
        var model=subject.getModel();
        if (subject.hasProperty(model.getProperty(K+"isVersionOf"))) return false;
        return subject.listProperties(RDF.type).toList().stream().anyMatch(row -> row.getObject().isURIResource()
                && org.karabakom.registration.SubmissionPolicy.stableType(row.getResource().getURI()))
                || model.contains(null,model.getProperty(K+"isVersionOf"),subject);
    }

    private static boolean revision(Resource r,Set<String> grants) {
        String stable=iri(r,K+"isVersionOf");
        return stable!=null && grants.contains(stable) && r.hasProperty(r.getModel().getProperty(K+"versionIdentifier"));
    }

    private static boolean owns(Resource owner,Resource member,Set<String> grants) {
        var definitions=owner.getModel();
        if (!revision(owner,grants)) return false;
        return owner.hasProperty(definitions.getProperty(C+"hasParameter"),member) && type(member,C+"ContractParameter")
                || owner.hasProperty(definitions.getProperty(D+"hasElement"),member) && type(member,D+"DataElement")
                || owner.hasProperty(definitions.getProperty(ROOT+"interface/hasCorrespondence"),member)
                    && type(member,ROOT+"interface/ParameterCorrespondence");
    }

    /** Check an exact date qualifier on the same Data observation. The accepted Data
     * shape constrains both ends of a qualifiesElement edge to scalar fields. */
    public static boolean observationDate(Model definitions,String schema,String element,String date) {
        if (schema==null || element==null || date==null || element.equals(date)) return false;
        var owner=definitions.getResource(schema);
        var qualifier=definitions.getResource(date);
        var member=definitions.getResource(element);
        var hasElement=definitions.getProperty(D+"hasElement");
        var datatype=qualifier.getProperty(definitions.getProperty(D+"logicalDatatype"));
        return type(qualifier,D+"DataElement") && type(member,D+"DataElement")
                && owner.hasProperty(hasElement,member) && owner.hasProperty(hasElement,qualifier)
                && qualifier.hasProperty(definitions.getProperty(D+"qualifiesElement"),member)
                && datatype!=null && datatype.getObject().isLiteral()
                && Set.of("date","dateTime","dateTimeStamp").stream()
                    .anyMatch(local -> datatype.getString().equals("http://www.w3.org/2001/XMLSchema#"+local));
    }

    private static boolean invalidOptional(Set<String> grants,Resource r,String predicate,String value) {
        return r.hasProperty(r.getModel().getProperty(predicate)) && (value==null || !grants.contains(value));
    }
    private static boolean type(Resource r,String type) {
        return r.hasProperty(RDF.type,r.getModel().getResource(type));
    }
    private static String iri(Resource r,String predicate) {
        var rows=r.listProperties(r.getModel().getProperty(predicate)).toList();
        return rows.size()==1 && rows.getFirst().getObject().isURIResource() ? rows.getFirst().getResource().getURI() : null;
    }
}
