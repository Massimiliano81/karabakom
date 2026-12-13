// SPDX-License-Identifier: Apache-2.0
import java.nio.file.*;
import java.util.*;
import org.apache.jena.query.DatasetFactory;
import org.apache.jena.riot.*;

/** Authors independent, provider-owned packets from the accepted banking example. The
 * shared identifiers are semantic designations. Provider addresses, routes and selectors
 * are filled by the provider process when its HTTPS listener has bound a socket. */
class ProofDescription {
    public static void main(String[] args) throws Exception {
        String root="urn:demo:"+args[0]+":";
        String base=Files.readString(Path.of("tests/packaging/banking-registration.ttl"));
        if (args.length==3 && args[2].equals("gold"))
            base=base.substring(0,base.indexOf("ex:policy a g:GovernancePolicy ."));
        String ttl=base
                .replace("urn:fixture:banking:",root).replace("ex:loanKeys","<urn:demo:sem:loanKey>")
                .replace("https://provider.example/","PUBLISHED_ORIGIN").replace("i:selector \"principal\"","i:selector \"OUTPUT_SELECTOR\"")
                + """
                  @prefix sem: <urn:demo:sem:> .
                  ex:value c:informationRole sem:outstandingPrincipal ; c:unit sem:EUR ; c:temporalBasis sem:operational ;
                      c:valueDatatype "http://www.w3.org/2001/XMLSchema#decimal"^^xsd:anyURI .
                  ex:read i:httpMethod "GET" ; i:routeTemplate "PUBLISHED_ROUTE" ; i:outputMediaType "application/json" .
                  ex:binding1 i:hasCorrespondence ex:inputField .
                  ex:inputField a i:ParameterCorrespondence ; i:contractSlot ex:key ; i:location i:QUERY ;
                      i:selectorNotation "UTF-8 percent-encoded query parameter" ; i:selector "INPUT_SELECTOR" .
                  ex:use a g:UsageConstraint ; g:aboutRevision ex:offering1 ; g:purpose sem:loanInquiry ;
                      g:policyRevision ex:policy1 .
                  ex:auth a g:AccessRequirement ; g:aboutRevision ex:binding1 ; g:securityScheme sem:bearer ;
                      g:requiredPermission sem:read ; g:policyRevision ex:policy1 .
                  """;
        if (args.length==3 && Set.of("authority","authorityConflict").contains(args[2])) {
            if (!args[0].equals("D") || args[2].equals("authorityConflict")) ttl += """
                    ex:authority a g:AuthorityAssertion ; g:aboutRevision ex:offering1 ; g:actor ex:office ;
                        g:issuer ex:office ; g:authorityRole sem:source ; g:scope sem:portfolio ;
                        g:policyRevision ex:policy1 ; g:purpose sem:loanInquiry ; g:evidence ex:mandate ;
                        g:validFrom "2026-01-01T00:00:00Z"^^xsd:dateTimeStamp ; g:validUntil "2100-01-01T00:00:00Z"^^xsd:dateTimeStamp .
                    ex:mandate a g:EvidenceReference ; g:issuer ex:office ; g:representation ex:charter ;
                        g:observedAt "2026-01-01T00:00:00Z"^^xsd:dateTimeStamp .
                    """;
            if (args[2].equals("authorityConflict")) ttl += """
                    ex:rival a g:AuthorityAssertion ; g:aboutRevision ex:offering1 ; g:actor ex:otherOffice ;
                        g:issuer ex:office ; g:authorityRole sem:source ; g:scope sem:portfolio ;
                        g:policyRevision ex:policy1 ; g:purpose sem:loanInquiry ; g:evidence ex:mandate ;
                        g:validFrom "2026-01-01T00:00:00Z"^^xsd:dateTimeStamp ; g:validUntil "2100-01-01T00:00:00Z"^^xsd:dateTimeStamp .
                    """;
            if (args[0].equals("C")) ttl=ttl.replace("g:aboutRevision ex:offering1 ; g:purpose sem:loanInquiry","g:aboutRevision ex:offering1 ; g:purpose sem:marketing");
        }
        if (args.length==3 && Set.of("local","localBank","duration").contains(args[2])) {
            ttl=ttl.replace(" ; k:hasSemanticReference ed:domainReference","")
                    .replace(" ; k:hasSemanticReference ed:schemeReference"," ; c:informationRole <urn:demo:sem:requestedMeasure>")
                    .replace(" ; k:hasSemanticReference ed:principalReference","")
                    .replace("sem:outstandingPrincipal","sem:offeredMeasure").replace("sem:loanInquiry","sem:inspection")
                    + "ex:requestedCapability a c:Capability .";
        }
        if (args.length==3 && args[2].equals("localBank")) {
            ttl += """
                    @prefix d: <https://karabakom.org/karabakom/ontology/data/> .
                    ex:schema a d:DataSchema .
                    ex:schema1 a k:ResourceVersion ; k:isVersionOf ex:schema ; k:versionIdentifier "1" ;
                        d:observedSubject sem:loan ; d:observationGrain sem:oneLoan ; d:hasElement ex:nominalAmount, ex:observationDate .
                    ex:nominalAmount a d:DataElement ; d:elementRole sem:offeredMeasure ; d:minimumOccurrences 1 ;
                        d:fixedUnit sem:EUR ; d:maximumOccurrences 1 .
                    ex:observationDate a d:DataElement ; d:elementRole sem:date ; d:minimumOccurrences 1 ; d:maximumOccurrences 1 ;
                        d:logicalDatatype "http://www.w3.org/2001/XMLSchema#date"^^xsd:anyURI ; d:qualifiesElement ex:nominalAmount .
                    ex:value k:hasSemanticReference ex:elementRef ; c:subjectKind sem:loan .
                    ex:elementRef a k:SemanticReference ; k:referencedTermKind k:NAMED_INDIVIDUAL ;
                        k:referencedTermIRI "PROVIDERnominalAmount"^^xsd:anyURI .
                    ex:nominalPrincipal a k:SemanticReference ; k:referencedTermKind k:OBJECT_PROPERTY ;
                        k:referencedTermIRI "https://spec.edmcouncil.org/fibo/ontology/LOAN/LoansGeneral/Loans/hasPrincipalAmount"^^xsd:anyURI ;
                        k:referencedOntologyIRI "https://spec.edmcouncil.org/fibo/ontology/LOAN/LoansGeneral/Loans/"^^xsd:anyURI ;
                        k:referencedOntologyVersionIRI "https://spec.edmcouncil.org/fibo/ontology/master/2026Q3/LOAN/LoansGeneral/Loans/"^^xsd:anyURI ;
                        k:referencedOntologyRelease "2026Q3" .
                    """.replace("PROVIDER",root);
            ttl = ttl.replace("loan principal","nominal principal payable at or before loan maturity");
        }
        if (args.length==3 && args[0].equals("first") && Set.of("local","localBank").contains(args[2])) {
            ttl += """
                    @prefix d: <https://karabakom.org/karabakom/ontology/data/> .
                    ex:schema a d:DataSchema .
                    ex:schema1 a k:ResourceVersion ; k:isVersionOf ex:schema ; k:versionIdentifier "1" ;
                        d:observedSubject sem:loan ; d:observationGrain sem:oneLoan ; d:temporalBasis sem:operational ;
                        d:hasElement ex:nominalAmount, ex:loanId, ex:currency .
                    ex:nominalAmount a d:DataElement ; d:elementRole sem:offeredMeasure ; d:minimumOccurrences 1 ;
                        d:maximumOccurrences 1 ; d:fixedUnit sem:EUR ; d:logicalDatatype "http://www.w3.org/2001/XMLSchema#decimal"^^xsd:anyURI .
                    ex:loanId a d:DataElement ; d:elementRole sem:identifier ; d:minimumOccurrences 1 ; d:maximumOccurrences 1 .
                    ex:currency a d:DataElement ; d:elementRole sem:currency ; d:minimumOccurrences 1 ; d:maximumOccurrences 1 .
                    ex:service a d:Dataset .
                    ex:service1 d:describedBySchemaRevision ex:schema1 .
                    ex:schema2 a k:ResourceVersion ; k:isVersionOf ex:schema ; k:versionIdentifier "2" ;
                        k:supersedesVersion ex:schema1 ; d:observedSubject sem:loan ; d:observationGrain sem:oneLoan ;
                        d:hasElement ex:successorCurrency .
                    ex:successorCurrency a d:DataElement ; d:elementRole sem:currency ; d:minimumOccurrences 1 ; d:maximumOccurrences 1 .
                    ex:splitCapability a c:Capability .
                    ex:splitOffering a c:CapabilityOffering .
                    ex:splitOffering1 a k:ResourceVersion ; k:isVersionOf ex:splitOffering ; k:versionIdentifier "1" ;
                        c:providerDeclaration ex:role ; c:realizesCapability ex:splitCapability ; c:commitsToContractRevision ex:contract1 .
                    ex:splitBinding a i:ProtocolBinding .
                    ex:splitBinding1 a k:ResourceVersion ; k:isVersionOf ex:splitBinding ; k:versionIdentifier "1" ;
                        i:usesOperation ex:read ; i:exposesOfferingRevision ex:splitOffering1 ; i:implementsContractRevision ex:contract1 ;
                        i:interactionMode i:REQUEST_RESPONSE ; i:hasContainer ex:leftRows, ex:rightRows ;
                        i:hasCorrespondence ex:splitAmount, ex:splitId, ex:splitCurrency, ex:splitKey .
                    ex:splitKey a i:ParameterCorrespondence ; i:contractSlot ex:key ; i:location i:QUERY ;
                        i:selectorNotation "field name" ; i:selector "key" .
                    ex:leftRows a i:ObservationContainer ; i:location i:RESULT ; i:selectorNotation "JSON Pointer" ;
                        i:selector "/left" ; k:hasSemanticReference ex:rowsRef .
                    ex:rightRows a i:ObservationContainer ; i:location i:RESULT ; i:selectorNotation "JSON Pointer" ;
                        i:selector "/right" ; k:hasSemanticReference ex:rowsRef .
                    ex:splitAmount a i:ParameterCorrespondence ; i:contractSlot ex:collection ; i:location i:RESULT ;
                        i:selectorNotation "JSON Pointer" ; i:selector "/record/nominalAmount" ; i:withinContainer ex:leftRows ;
                        k:hasSemanticReference ex:amountFieldRef .
                    ex:splitId a i:ParameterCorrespondence ; i:contractSlot ex:collection ; i:location i:RESULT ;
                        i:selectorNotation "JSON Pointer" ; i:selector "/record/loanId" ; i:withinContainer ex:leftRows ;
                        k:hasSemanticReference ex:idFieldRef .
                    ex:splitCurrency a i:ParameterCorrespondence ; i:contractSlot ex:collection ; i:location i:RESULT ;
                        i:selectorNotation "JSON Pointer" ; i:selector "/record/currency" ; i:withinContainer ex:rightRows ;
                        k:hasSemanticReference ex:currencyFieldRef .
                    ex:binding1 i:hasContainer ex:otherRows ; i:hasCorrespondence ex:otherCurrency .
                    ex:otherRows a i:ObservationContainer ; i:location i:RESULT ; i:selectorNotation "JSON Pointer" ;
                        i:selector "/other" ; k:hasSemanticReference ex:rowsRef .
                    ex:otherCurrency a i:ParameterCorrespondence ; i:contractSlot ex:collection ; i:location i:RESULT ;
                        i:selectorNotation "JSON Pointer" ; i:selector "/elsewhere" ; i:withinContainer ex:otherRows ;
                        k:hasSemanticReference ex:currencyFieldRef .
                    ex:contract1 c:hasParameter ex:collection .
                    ex:collection a c:ContractParameter ; rdfs:label "observation collection" ; c:direction c:OUTPUT ; c:minimumCardinality 1 ; c:maximumCardinality 1 .
                    ex:binding1 i:hasContainer ex:rows ; i:hasCorrespondence ex:amountField, ex:idField, ex:currencyField .
                    ex:rows a i:ObservationContainer ; i:location i:RESULT ; i:selectorNotation "JSON Pointer" ; i:selector "/rows" .
                    """;
            for (var pair : Map.of("rows","schema1","amountField","nominalAmount","idField","loanId","currencyField","currency").entrySet()) {
                var field=pair.getKey();
                ttl += "ex:"+field+" k:hasSemanticReference ex:"+field+"Ref . ex:"+field+"Ref a k:SemanticReference ; "
                        +"k:referencedTermKind k:NAMED_INDIVIDUAL ; k:referencedTermIRI \""+root+pair.getValue()+"\"^^xsd:anyURI .";
                if (!field.equals("rows")) ttl += "ex:"+field+" a i:ParameterCorrespondence ; i:withinContainer ex:rows ; "
                        +"i:contractSlot ex:collection ; i:location i:RESULT ; i:selectorNotation \"JSON Pointer\" ; "
                        +"i:selector \"/record/"+pair.getValue()+"\" .";
            }
        }
        if (args.length==3 && args[0].equals("first") && args[2].equals("localBank")) {
            // Outstanding principal is a distinct member from the nominal amount used in F01.
            ttl += """
                    ex:schema1 d:hasElement ex:outstandingAmount .
                    ex:outstandingAmount a d:DataElement ; d:elementRole sem:outstandingPrincipal ;
                        d:minimumOccurrences 1 ; d:maximumOccurrences 1 ;
                        d:logicalDatatype "http://www.w3.org/2001/XMLSchema#decimal"^^xsd:anyURI .
                    ex:currency d:qualifiesElement ex:outstandingAmount .
                    ex:binding1 i:hasCorrespondence ex:outstandingField .
                    ex:outstandingField a i:ParameterCorrespondence ; i:withinContainer ex:rows ; i:contractSlot ex:collection ;
                        i:location i:RESULT ; i:selectorNotation "JSON Pointer" ; i:selector "/record/outstandingPrincipal" ;
                        k:hasSemanticReference ex:outstandingRef .
                    ex:splitBinding1 i:hasCorrespondence ex:splitOutstanding .
                    ex:splitOutstanding a i:ParameterCorrespondence ; i:withinContainer ex:leftRows ; i:contractSlot ex:collection ;
                        i:location i:RESULT ; i:selectorNotation "JSON Pointer" ; i:selector "/record/outstandingPrincipal" ;
                        k:hasSemanticReference ex:outstandingRef .
                    ex:outstandingRef a k:SemanticReference ; k:referencedTermKind k:NAMED_INDIVIDUAL ;
                        k:referencedTermIRI "PROVIDERoutstandingAmount"^^xsd:anyURI .
                    """.replace("PROVIDER",root);
        }
        if (args.length==3 && args[2].equals("duration")) {
            ttl=ttl.replace("sem:offeredMeasure","sem:totalPaymentVolume").replace("loan identifier","payment stream identifier")
                    .replace("loan principal","total payment volume").replace("sem:operational","sem:settlementTime")
                    + """
                    @prefix d: <https://karabakom.org/karabakom/ontology/data/> .
                    ex:service a d:Dataset .
                    ex:service1 d:describedBySchemaRevision ex:schema1 .
                    ex:schema a d:DataSchema .
                    ex:schema1 a k:ResourceVersion ; k:isVersionOf ex:schema ; k:versionIdentifier "1" ;
                        d:observedSubject sem:paymentStream ; d:observationGrain sem:aggregatePerStream ;
                        d:temporalBasis sem:settlementTime ; d:hasElement ex:volume .
                    ex:volume a d:DataElement ; d:elementRole sem:totalPaymentVolume ; d:fixedUnit sem:EUR ;
                        d:minimumOccurrences 1 ; d:maximumOccurrences 1 ;
                        d:logicalDatatype "http://www.w3.org/2001/XMLSchema#decimal"^^xsd:anyURI .
                    ex:value k:hasSemanticReference ex:volumeRef ; c:subjectKind sem:paymentStream .
                    ex:volumeRef a k:SemanticReference ; k:referencedTermKind k:NAMED_INDIVIDUAL ;
                        k:referencedTermIRI "PROVIDERvolume"^^xsd:anyURI .
                    """.replace("PROVIDER",root);
            ttl += """
                    ex:schema2 a k:ResourceVersion ; k:isVersionOf ex:schema ; k:versionIdentifier "2" ;
                        k:supersedesVersion ex:schema1 ; d:observedSubject sem:paymentStream ; d:observationGrain sem:aggregatePerStream ;
                        d:aggregationDuration "PT1H"^^xsd:dayTimeDuration ; d:hasElement ex:successorVolume .
                    ex:successorVolume a d:DataElement ; d:elementRole sem:totalPaymentVolume ; d:minimumOccurrences 1 .
                    ex:contract1 c:hasParameter ex:collection .
                    ex:collection a c:ContractParameter ; rdfs:label "observation collection" ; c:informationRole sem:observationCollection ; c:direction c:OUTPUT ;
                        c:minimumCardinality 1 ; c:maximumCardinality 1 .
                    ex:binding1 i:hasContainer ex:rows ; i:hasCorrespondence ex:amountField .
                    ex:rows a i:ObservationContainer ; i:location i:RESULT ; i:selectorNotation "JSON Pointer" ;
                        i:selector "/rows" ; k:hasSemanticReference ex:schemaRef .
                    ex:schemaRef a k:SemanticReference ; k:referencedTermKind k:NAMED_INDIVIDUAL ;
                        k:referencedTermIRI "PROVIDERschema1"^^xsd:anyURI .
                    ex:amountField a i:ParameterCorrespondence ; i:contractSlot ex:collection ; i:withinContainer ex:rows ;
                        i:location i:RESULT ; i:selectorNotation "JSON Pointer" ; i:selector "/volume" ; k:hasSemanticReference ex:volumeRef .
                    """.replace("PROVIDER",root);
        }
        if (args.length==3 && args[2].equals("gold")) {
            ttl=ttl.substring(0,ttl.indexOf("ex:use a g:UsageConstraint"));
            String operation = switch (args[0]) {
                case "original" -> "ReadOriginalPrincipal";
                case "closing" -> "ReadClosingPrincipal";
                case "balance" -> "ReadAccountBalance";
                case "customer" -> "ReadPrincipalByCustomerKey";
                default -> "ReadOutstandingPrincipal";
            };
            String[] meaning = switch (args[0]) {
                case "original" -> new String[]{"read original loan principal", "Retrieve the original principal amount recorded for a specified loan."};
                case "closing" -> new String[]{"read closing loan principal", "Retrieve the outstanding principal amount at historical closing for a specified loan."};
                case "balance" -> new String[]{"read account balance", "Retrieve the monetary balance of a specified account."};
                case "customer" -> new String[]{"read loan principal by customer key", "Retrieve outstanding loan principal using a customer identifier as the input key."};
                default -> new String[]{"read outstanding loan principal", "Retrieve the current outstanding principal amount for a specified loan."};
            };
            ttl = ttl.replace("i:operationIdentifier \"read-principal\"", "i:operationIdentifier \""+operation+"\"");
            ttl += "ex:read rdfs:label \""+meaning[0]+"\" ; rdfs:comment \""+meaning[1]+"\" .";
            ttl = ttl.replace("ed:schemeReference", "ex:textValueReference")
                    .replace("ed:principalReference", "ex:principalCitation") + """
                    ex:textValueReference a k:SemanticReference ; k:referencedTermKind k:DATATYPE_PROPERTY ;
                        k:referencedTermIRI "https://example.org/karabakom/fixtures/banking/identifierTextValue"^^xsd:anyURI ;
                        k:referencedOntologyIRI "https://example.org/karabakom/fixtures/banking/"^^xsd:anyURI ;
                        k:referencedOntologyVersionIRI "https://example.org/karabakom/fixtures/banking/1"^^xsd:anyURI ;
                        k:referencedOntologyRelease "1" .
                    ex:key c:subjectKind sem:loan ; c:informationRole sem:identifierText ;
                        c:valueDatatype "http://www.w3.org/2001/XMLSchema#string"^^xsd:anyURI .
                    ex:principalCitation a k:SemanticReference ; k:referencedTermKind k:OBJECT_PROPERTY ;
                        k:referencedTermIRI "https://spec.edmcouncil.org/fibo/ontology/LOAN/LoansGeneral/Loans/hasLoanBalance"^^xsd:anyURI ;
                        k:referencedOntologyIRI "https://spec.edmcouncil.org/fibo/ontology/LOAN/LoansGeneral/Loans/"^^xsd:anyURI ;
                        k:referencedOntologyVersionIRI "https://spec.edmcouncil.org/fibo/ontology/master/2026Q3/LOAN/LoansGeneral/Loans/"^^xsd:anyURI ;
                        k:referencedOntologyRelease "2026Q3" ;
                        k:sourceDocumentDigest "85ee2b72607567fbb4de13c5860cdea8251f88172a5d3bef6897f48b78a768e6" .
                    """;
            ttl = switch (args[0]) {
                case "first" -> ttl;
                case "original" -> ttl.replace("sem:outstandingPrincipal","sem:originalPrincipal");
                case "closing" -> ttl.replace("sem:operational","sem:historicalClose");
                case "balance" -> ttl.replace("sem:outstandingPrincipal","sem:accountBalance")
                        .replace(" ; k:hasSemanticReference ex:principalCitation","");
                case "customer" -> ttl.replace("urn:demo:sem:loanKey","urn:demo:sem:customerKey")
                        .replace("ex:key c:subjectKind sem:loan", "ex:key c:subjectKind sem:customer")
                        .replace("loan identifier","customer identifier");
                case "A", "B", "C", "D" -> ttl;
                default -> throw new IllegalArgumentException("Unknown gold-set fixture");
            };
        }
        if (args.length==3 && Set.of("review","proposal").contains(args[2])) {
            // This provider-authored decision exercises the intake prohibition.
            ttl="""
                  @prefix ex: <urn:demo:first:> .
                  @prefix sem: <urn:demo:sem:> .
                  @prefix m: <https://karabakom.org/karabakom/ontology/mapping/> .
                  @prefix k: <https://karabakom.org/karabakom/ontology/core/> .
                  @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
                  ex:map a m:SemanticMapping .
                  ex:map1 a m:MappingRevision ; k:isVersionOf ex:map ; k:versionIdentifier "1" ;
                      m:source ex:left ; m:target ex:right ; m:relation m:EXACT ; m:context ex:context .
                  ex:left a m:MappingEndpoint ; m:designation sem:outstandingPrincipal .
                  ex:right a m:MappingEndpoint ; m:designation sem:principalDue .
                  ex:context a m:MappingContext ; m:businessPurpose sem:loanInquiry .
                  """;
            if (args[2].equals("review")) ttl += """
                  ex:claimReview a m:MappingReview ; m:reviewedRevision ex:map1 ; m:outcome m:APPROVED ;
                      m:reviewer ex:namedReviewer ; m:policy ex:reviewPolicy ; m:evidence ex:claimedEvidence ;
                      m:reviewedAt "2026-01-01T00:00:00Z"^^xsd:dateTimeStamp ;
                      m:validFrom "2026-01-01T00:00:00Z"^^xsd:dateTimeStamp ; m:validUntil "2027-01-01T00:00:00Z"^^xsd:dateTimeStamp ;
                      m:justification "Synthetic assertion for the review issuance boundary." .
                  """;
        }
        var packet=DatasetFactory.create();
        try {
            var model=packet.getNamedModel("urn:registration:assertions");
            RDFParser.fromString(ttl, Lang.TURTLE).parse(model);
            if (args.length==3 && args[2].equals("gold") && args[0].equals("balance"))
                model.removeAll(model.getResource(root+"principalCitation"),null,null);
            // Native qualification needs schema-backed selectors for both contract slots.
            var iface="https://karabakom.org/karabakom/ontology/interface/";
            var binding=model.getResource(root+"binding1");
            if (model.containsResource(binding)) {
                boolean bankingBaseline=args.length==2;
                boolean bankingGold=args.length==3 && args[2].equals("gold");
                binding.addLiteral(model.getProperty(iface+"technicalInputSchema"),
                        bankingGold ? "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"INPUT_SELECTOR\":{\"type\":\"string\",\"title\":\"identifier text value\",\"description\":\"Stores serialized alphanumeric characters in a string.\"}}}"
                                : bankingBaseline ? "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"INPUT_SELECTOR\":{\"type\":\"string\",\"title\":\"loan identifier\",\"description\":\"Identifier supplied by the requester to select one loan record.\"}}}"
                                : "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"INPUT_SELECTOR\":{\"type\":\"string\"}}}");
                binding.addLiteral(model.getProperty(iface+"technicalOutputSchema"),
                        bankingGold ? "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"OUTPUT_SELECTOR\":{\"type\":\"number\",\"title\":\"" + switch (args[0]) {
                            case "original" -> "original principal amount";
                            case "closing" -> "historic cutoff principal value";
                            case "balance" -> "account balance amount";
                            default -> "outstanding principal amount";
                        } + "\",\"description\":\"" + switch (args[0]) {
                            case "original" -> "Stores a decimal scalar for an inception commitment.";
                            case "closing" -> "Stores a decimal scalar at a calendrical cutoff.";
                            case "balance" -> "Stores a decimal scalar for a ledger position.";
                            default -> "Stores a decimal scalar for an operational residual.";
                        } + "\"}}}"
                                : bankingBaseline ? "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"OUTPUT_SELECTOR\":{\"type\":\"number\",\"title\":\"outstanding principal\",\"description\":\"Current outstanding principal amount of the loan.\"}}}"
                                : "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"OUTPUT_SELECTOR\":{\"type\":\"number\"}}}");
                binding.addLiteral(model.getProperty(iface+"technicalSchemaDialect"),"json-schema-2020-12");
                if (bankingBaseline) {
                    model.getResource(root+"read").addProperty(model.getProperty("http://www.w3.org/2000/01/rdf-schema#label"),
                            "Read outstanding loan principal");
                    model.getResource(root+"read").addProperty(model.getProperty("http://www.w3.org/2000/01/rdf-schema#comment"),
                            "Retrieve the current outstanding principal amount for a specified loan.");
                }
                for (var field : List.of("inputField","field")) {
                    var resource=model.getResource(root+field);
                    resource.removeAll(model.getProperty(iface+"selectorNotation"))
                            .addLiteral(model.getProperty(iface+"selectorNotation"),"JSON Pointer");
                    resource.removeAll(model.getProperty(iface+"selector"))
                            .addLiteral(model.getProperty(iface+"selector"),
                                    field.equals("inputField") ? "/INPUT_SELECTOR" : "/OUTPUT_SELECTOR");
                }
            }
            try (var out=Files.newOutputStream(Path.of(args[1]))) { RDFDataMgr.write(out,packet,Lang.NQUADS); }
            var scope=new TreeSet<String>();
            for (var row:model.listStatements().toList()) {
                scope.add(row.getSubject().getURI());
                if (row.getObject().isURIResource() && row.getResource().getURI().startsWith("urn:demo:")) scope.add(row.getResource().getURI());
            }
            scope.forEach(System.out::println);
        } finally { packet.close(); }
    }
}
