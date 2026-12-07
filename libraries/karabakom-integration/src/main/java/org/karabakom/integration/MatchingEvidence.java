// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.*;
import static org.karabakom.integration.DeterministicMatching.*;
import static org.karabakom.integration.InstalledConceptIndex.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Collects source-local observations against one asserted ontology term. It neither follows schema
 * references nor treats missing fields as an OWL violation. Only bounded, named relations participate. */
final class MatchingEvidence {
    private MatchingEvidence() {}
    private static final Set<String> STOP=Set.of("a","an","as","at","by","in","of","on","or","to","the","for","and",
            "that","this","with","from","which","where","when","are","has","one","used","using","some","only","than",
            "is","be","can","may","record","object","property","information","data","class","schema","field");
    private static final Set<String> COMPOSITION=Set.of("$ref","oneOf","anyOf","allOf","not","if","then","else");

    /** The input roles are kept separate even if their normalized strings happen to coincide. */
    static final class Technical {
        final String name,title,description,summary,parentName,parentDescription,parentContext,type,format,shapePath;
        final Map<String,String> properties=new LinkedHashMap<>();
        final List<String> references;
        final boolean hasReferences,unsupported;
        Technical(JsonElement contract,JsonObject node,Selector selector) {
            var path=selector.path();
            String key=path.getLast();
            var root=contract.getAsJsonObject().getAsJsonObject(path.getFirst()).getAsJsonObject(path.get(1));
            String schemaName=path.get(1);
            int start=schemaName.indexOf("#/components/schemas/");
            if (start>=0) schemaName=schemaName.substring(start+"#/components/schemas/".length());
            name=normalize(switch(selector.target()) {
                case PROPERTY -> key;
                case SCHEMA -> path.size()==2?schemaName:field(node,"title");
                case CAPABILITY -> node.has("name") ? field(node,"name") : field(node,"operationId");
                case PARAMETER -> node.has("name") ? field(node,"name") : key;
                case OUTPUT -> node.has("title") ? field(node,"title") : key;
                default -> field(node,"title");
            });
            title=normalize(field(node,"title")); description=normalize(field(node,"description"));
            summary=normalize(field(node,"summary"));
            parentName=path.size()==4 && path.getFirst().equals("schemas") && path.get(2).equals("properties")
                    ?normalize(schemaName):"";
            parentDescription=path.size()==2?"":normalize(field(root,"description")+" "+field(root,"summary"));
            var surrounding=new ArrayList<String>();
            if (path.size()>2) {
                surrounding.add(path.getFirst().equals("schemas")?schemaName:
                        root.has("name") ? field(root,"name") : field(root,"operationId"));
                surrounding.add(parentDescription);
                if (path.getFirst().equals("operations")) {
                    if (path.contains("responses") || path.contains("outputSchema")) surrounding.add("output");
                    if (path.contains("requestBody")) surrounding.add("input");
                    if (path.contains("inputSchema")) surrounding.add("input");
                    if (root.has("tags") && root.get("tags").isJsonArray()) {
                        var tags=root.getAsJsonArray("tags");
                        for (int i=0;i<Math.min(tags.size(),8);i++) {
                            var tag=tags.get(i);
                            if (tag.isJsonPrimitive() && tag.getAsJsonPrimitive().isString() && tag.getAsString().length()<=64)
                                surrounding.add(tag.getAsString());
                        }
                    }
                }
            }
            parentContext=normalize(String.join(" ",surrounding));
            var shape=node.has("schema") && node.get("schema").isJsonObject()?node.getAsJsonObject("schema"):node;
            type=field(shape,"type"); format=field(shape,"format");
            unsupported=COMPOSITION.stream().anyMatch(shape::has) || shape.has("type") && type.isBlank();
            shapePath=shape==node?"":"schema/";
            if (shape.has("properties") && shape.get("properties").isJsonObject())
                shape.getAsJsonObject("properties").keySet().stream().limit(32)
                        .forEach(keyName->properties.putIfAbsent(normalize(keyName),keyName));
            var refs=new ArrayList<String>();
            hasReferences=node.has("annotationDigests");
            if (hasReferences && node.get("annotationDigests").isJsonArray()) node.getAsJsonArray("annotationDigests")
                    .forEach(r -> { if (r.isJsonPrimitive() && r.getAsJsonPrimitive().isString()) refs.add(r.getAsString()); });
            references=List.copyOf(refs);
        }
        List<String> retrievalPhrases() {
            return List.of(name,title,summary,description,parentName.isBlank() || name.isBlank()?"":parentName+" "+name);
        }
    }

    static Set<String> tokens(String phrase) {
        var words=new LinkedHashSet<>(Arrays.asList(phrase.split(" +")));
        words.removeAll(STOP);
        words.remove("");
        return words;
    }

    static String normalize(String s) {
        return phrase(s.replaceAll("[^\\p{L}\\p{M}\\p{N}_-]+"," "));
    }

    private static String field(JsonObject node,String key) {
        var value=node.get(key);
        if (value==null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) return "";
        String text=value.getAsString();
        return text.length()>512?"":text;
    }

    private static boolean contains(String sentence,String fragment) {
        return !fragment.isBlank() && (" "+sentence+" ").contains(" "+fragment+" ");
    }

    private static Evidence lexical(Technical t,Term term) {
        Evidence best=null;
        for (var word:term.words()) {
            if (prose(word) || word.phrase().isBlank()) continue;
            for (String location:List.of("name","title","description","summary")) {
                String text=switch(location) {
                    case "name" -> t.name; case "title" -> t.title; case "description" -> t.description; default -> t.summary;
                };
                if (text.isBlank()) continue;
                String alias=word.phrase();
                boolean identifier=location.equals("name") || location.equals("title");
                boolean exact=text.equals(alias);
                boolean derived=word.role().equals("DERIVED_INITIALS");
                int points;
                if (derived && (!identifier || !exact)) continue;
                if (exact) points=derived?58:identifier?70:60;
                else if (contains(text,alias)) points=alias.contains(" ")?48:28;
                else if (identifier && alias.endsWith(" "+text) && !GENERIC.contains(text)) points=22;
                else continue;
                if (best==null || points>best.contribution()) best=new Evidence(word.role(),location,word.value(),points,
                        identifier?Family.IDENTIFIER:Family.DESCRIPTION,Status.POSITIVE_EVIDENCE,
                        word.predicate()+"|"+word.originalLanguage()+"|"+word.admission());
            }
        }
        return best;
    }

    private static boolean prose(Lexeme word) {
        return word.role().equals("DESCRIPTION") || word.role().equals("DEFINITION");
    }

    static Proposal evaluate(InstalledConceptIndex index,Technical t,Term term,boolean explicit) {
        var anchor=lexical(t,term);
        if (anchor==null && !explicit) return null;
        var evidence=new ArrayList<Evidence>();
        if (anchor!=null) evidence.add(anchor);
        if (explicit) evidence.add(new Evidence("SOURCE_CONCEPT_DIGEST","annotationDigests",term.concept(),84,
                Family.SOURCE_REFERENCE,Status.POSITIVE_EVIDENCE,"source annotation"));
        var description=description(t,term);
        if (description!=null && (anchor==null || anchor.family()!=Family.DESCRIPTION || description.contribution()<=0))
            evidence.add(description);
        structural(t,term,evidence);
        context(t,term,evidence);
        if (qualifierConflict(index,t,term)) evidence.add(new Evidence("COMPETING_QUALIFIER","description or parent",
                term.concept(),0,Family.CONTEXT,Status.NEGATIVE_EVIDENCE,"competing installed identifier"));
        if (t.unsupported) evidence.add(new Evidence("UNRESOLVED_SCHEMA","schema","",0,Family.STRUCTURE,
                Status.UNSUPPORTED_EVIDENCE,"technical schema"));
        if (GENERIC.contains(t.name)) evidence.add(new Evidence("GENERIC_IDENTIFIER","name",t.name,0,
                Family.IDENTIFIER,Status.NEGATIVE_EVIDENCE,"technical identifier"));
        String label=term.words().stream().filter(w->w.role().equals("LABEL")).map(Lexeme::value).findFirst()
                .orElse("Ontology identifier: "+local(term.concept()));
        // Pay only the largest contribution per original source family. Retain all other facts.
        var maxima=new EnumMap<Family,Integer>(Family.class);
        evidence.forEach(e->maxima.merge(e.family(),e.contribution(),Math::max));
        var paid=EnumSet.noneOf(Family.class);
        evidence.replaceAll(e-> {
            if (e.contribution()==0 || (e.contribution()==maxima.get(e.family()) && paid.add(e.family()))) return e;
            return new Evidence(e.code(),e.location(),e.value(),0,e.family(),e.status(),e.origin());
        });
        String definition=term.words().stream().filter(w->w.role().equals("DEFINITION")).map(Lexeme::value).findFirst().orElse("");
        return new Proposal(term.concept(),term.edition(),label,definition,
                evidence.stream().mapToInt(Evidence::contribution).sum(),evidence,term.vocabularySnapshot());
    }

    private static Evidence description(Technical t,Term term) {
        if (t.description.isBlank() && t.summary.isBlank()) return new Evidence("MISSING_DESCRIPTION","description","",0,Family.DESCRIPTION,
                Status.MISSING_EVIDENCE,"technical description");
        Evidence best=null;
        for (String location:List.of("description","summary")) {
            String text=location.equals("description")?t.description:t.summary;
            if (text.isBlank()) continue;
            var observed=descriptionFacet(t,term,text,location);
            if (observed.status()==Status.CONTRADICTORY_EVIDENCE) return observed;
            if (observed.status()==Status.NEGATIVE_EVIDENCE || best==null || best.status()==Status.MISSING_EVIDENCE)
                best=observed;
        }
        return best;
    }

    private static Evidence descriptionFacet(Technical t,Term term,String text,String location) {
        var words=tokens(text);
        Evidence support=null;
        boolean sharedVocabulary=false;
        for (var word:term.words()) {
            String alias=word.phrase();
            if (!prose(word)) {
                if (alias.isBlank()) continue;
                for (String prefix:List.of("not ","not a ","not an ","not the ","does not represent ","does not denote ")) {
                    if (contains(text,prefix+alias))
                        return new Evidence("EXPLICIT_NEGATION",location,word.value(),0,Family.DESCRIPTION,
                                Status.CONTRADICTORY_EVIDENCE,word.predicate());
                }
            }
            Set<String> common=tokens(prose(word)?normalize(word.value()):alias);
            common.retainAll(words);
            common.removeAll(GENERIC);
            sharedVocabulary|=!common.isEmpty();
            // Echoing an identifier or title supplies no additional fact about business meaning.
            if (words.equals(tokens(t.name)) || words.equals(tokens(t.title))) continue;
            common.removeAll(tokens(t.name));
            common.removeAll(tokens(t.title));
            if (common.size()>=2) support=new Evidence("DESCRIPTION_AGREEMENT",location,
                    String.join(" ",common),24,Family.DESCRIPTION,Status.POSITIVE_EVIDENCE,word.predicate());
        }
        if (support!=null) return support;
        for (String parent:term.parents()) {
            String label=normalize(local(parent));
            sharedVocabulary|=contains(text,label);
            if (label.length()>=4 && !STOP.contains(label) && !GENERIC.contains(label) && !contains(t.name,label) && !contains(t.title,label)
                    && contains(text,label))
                return new Evidence("ASSERTED_SUPERCLASS",location,parent,22,Family.DESCRIPTION,
                        Status.POSITIVE_EVIDENCE,RDFS+"subClassOf");
        }
        if (!sharedVocabulary && words.size()>=4)
            return new Evidence("UNRESOLVED_DESCRIPTION",location,"",0,Family.DESCRIPTION,
                    Status.NEGATIVE_EVIDENCE,"no shared business terms in informative description");
        return new Evidence("DESCRIPTION_UNCONFIRMED",location,"",0,Family.DESCRIPTION,
                Status.MISSING_EVIDENCE,"technical description");
    }

    private static void context(Technical t,Term term,List<Evidence> evidence) {
        for (String domain:term.domains()) {
            if (normalize(local(domain)).equals(t.parentName) && !t.parentName.isBlank()) {
                evidence.add(new Evidence("ASSERTED_DOMAIN","parent name",domain,24,Family.CONTEXT,
                        Status.POSITIVE_EVIDENCE,RDFS+"domain"));
                return;
            }
        }
        String own=normalize(local(term.concept()));
        if (!t.name.isBlank() && own.endsWith(" "+t.name)) {
            String qualifier=own.substring(0,own.length()-t.name.length()-1);
            if (contains(t.parentContext,qualifier)) evidence.add(new Evidence("PARENT_QUALIFIER","parent context",
                    qualifier,12,Family.CONTEXT,Status.POSITIVE_EVIDENCE,term.concept()));
        }
    }

    // Sibling terms with the same head supply qualifier vocabulary. Their co-occurrence signals
    // uncertainty, never asserted disjointness. A qualifier is never removed during normalization.
    private static boolean qualifierConflict(InstalledConceptIndex index,Technical t,Term term) {
        String own=normalize(local(term.concept()));
        int split=own.lastIndexOf(' ');
        if (split<0 || !t.name.equals(own) && !contains(t.description,own) && !contains(t.summary,own)) return false;
        String head=own.substring(split+1);
        if (index.saturated(head)) {
            // Search observed qualified names directly. A popular head can have more
            // siblings than the bounded token posting, but only names actually present
            // in these source observations can trigger this guard.
            for (String source:List.of(t.name,t.description,t.summary,t.parentDescription)) {
                if (!contains(source,head)) continue;
                var words=source.split(" ");
                for (int last=1;last<words.length;last++) {
                    if (!words[last].equals(head)) continue;
                    String fragment=head;
                    for (int first=last-1;first>=0;first--) {
                        fragment=words[first]+" "+fragment;
                        if (contains(fragment,own) || contains(own,fragment)) continue;
                        String sibling=fragment;
                        if (index.incomplete(sibling) || index.lookup(sibling).stream()
                                .anyMatch(other->normalize(local(other.concept())).equals(sibling))) return true;
                    }
                }
            }
            return false;
        }
        for (var other:index.lookup(head)) {
            if (term.concept().equals(other.concept())) continue;
            String name=normalize(local(other.concept()));
            if (!name.endsWith(" "+head) || name.equals(own) || contains(name,own) || contains(own,name)) continue;
            if (contains(t.description,name) || contains(t.summary,name) || t.name.equals(name)
                    || contains(t.parentDescription,name)) return true;
        }
        return false;
    }

    private static void structural(Technical t,Term term,List<Evidence> evidence) {
        boolean literal=term.types().contains("DATATYPE_PROPERTY") || term.types().contains("DATATYPE");
        boolean scalar=Set.of("integer","number","string","boolean").contains(t.type);
        if (t.type.equals("object") && literal || scalar && term.types().contains("OBJECT_PROPERTY")) {
            evidence.add(new Evidence("CONTRADICTORY_TYPE",t.shapePath+"type",t.type,0,Family.STRUCTURE,Status.CONTRADICTORY_EVIDENCE,"ontology category"));
            return;
        }
        boolean matchedRange=false;
        for (String range:term.ranges()) {
            if (!range.startsWith("http://www.w3.org/2001/XMLSchema#") || !scalar) continue;
            String expected=switch(local(range)) {
                case "boolean","string" -> local(range);
                case "int","integer","long","short","byte","nonNegativeInteger","positiveInteger" -> "integer";
                case "float","double","decimal" -> "number";
                case "date","dateTime" -> "string";
                default -> "";
            };
            if (expected.isEmpty()) continue;
            if ((local(range).equals("date") || local(range).equals("dateTime")) && t.type.equals("string")) {
                String format=local(range).equals("date")?"date":"date-time";
                if (!format.equals(t.format)) {
                    if (Set.of("date","date-time").contains(t.format)) {
                        evidence.add(new Evidence("CONTRADICTORY_FORMAT",t.shapePath+"format",range,0,Family.STRUCTURE,
                                Status.CONTRADICTORY_EVIDENCE,RDFS+"range"));
                        return;
                    }
                    continue;
                }
            }
            boolean agree=expected.equals(t.type) || expected.equals("number") && t.type.equals("integer");
            // JSON number overlaps the value space of integer; it supplies no proof of either.
            if (expected.equals("integer") && t.type.equals("number")) continue;
            evidence.add(new Evidence(agree?"ASSERTED_RANGE":"CONTRADICTORY_RANGE",t.shapePath+"type",range,agree?(local(range).equals("string")?8:20):0,
                    Family.STRUCTURE,agree?Status.POSITIVE_EVIDENCE:Status.CONTRADICTORY_EVIDENCE,RDFS+"range"));
            matchedRange=true;
            if (!agree) return;
        }
        for (String property:term.properties()) {
            String name=normalize(local(property));
            if (t.properties.containsKey(name) && !GENERIC.contains(name)) {
                evidence.add(new Evidence("DOMAIN_PROPERTY",t.shapePath+"properties/"+t.properties.get(name),property,24,Family.STRUCTURE,
                        Status.POSITIVE_EVIDENCE,RDFS+"domain"));
                return;
            }
        }
        if (scalar && !literal && !term.types().contains("OBJECT_PROPERTY")) evidence.add(new Evidence("UNVERIFIED_CLASS_ENCODING",t.shapePath+"type",t.type,0,Family.STRUCTURE,Status.UNSUPPORTED_EVIDENCE,"ontology category"));
        if (!matchedRange) evidence.add(new Evidence(t.type.isEmpty()?"MISSING_STRUCTURE":"GENERIC_SHAPE",t.shapePath+"type",t.type,0,
                Family.STRUCTURE,t.type.isEmpty()?Status.MISSING_EVIDENCE:Status.POSITIVE_EVIDENCE,"technical schema"));
    }
}
