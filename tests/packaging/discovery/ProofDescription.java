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
        if (args.length>=3 && args[2].equals("gold"))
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
        if (args.length>=3 && Set.of("local","localBank","duration").contains(args[2])) {
            ttl=ttl.replace(" ; k:hasSemanticReference ed:domainReference","")
                    .replace(" ; k:hasSemanticReference ed:schemeReference"," ; c:informationRole <urn:demo:sem:requestedMeasure>")
                    .replace(" ; k:hasSemanticReference ed:principalReference","")
                    .replace("sem:outstandingPrincipal","sem:offeredMeasure").replace("sem:loanInquiry","sem:inspection")
                    + "ex:requestedCapability a c:Capability .";
        }
        if (args.length>=3 && args[2].equals("localBank")) {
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
        if (args.length>=3 && args[0].equals("first") && Set.of("local","localBank").contains(args[2])) {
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
                        i:selectorNotation "JSON Pointer" ; i:selector "/key" .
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
        if (args.length>=3 && args[0].equals("first") && args[2].equals("localBank")) {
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
        if (args.length>=3 && args[2].equals("duration")) {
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
            if (args.length==4) ttl += """
                    ex:contract1 c:hasParameter ex:rowsSlot .
                    ex:rowsSlot a c:ContractParameter ; c:direction c:OUTPUT ; c:minimumCardinality 1 ;
                        rdfs:label "observation rows" .
                    ex:binding1 i:hasCorrespondence ex:rowsField .
                    ex:rowsField a i:ParameterCorrespondence ; i:contractSlot ex:rowsSlot ; i:location i:RESULT ;
                        i:selectorNotation "JSON Pointer" ; i:selector "/rows" .
                    """;
        }
        if (args.length>=3 && args[2].equals("gold")) {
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
        if (args.length==4 && Set.of("local","localBank").contains(args[2]))
            ttl=ttl.replace("\"/record/currency\"","\"/record/declaredToken\"");
        var packet=DatasetFactory.create();
        try {
            var model=packet.getNamedModel("urn:registration:assertions");
            RDFParser.fromString(ttl, Lang.TURTLE).parse(model);
            boolean sectorAuthority=args.length==4 && args[2].equals("gold");
            boolean qualifiedDuration=args.length==4 && args[2].equals("duration");
            boolean qualifiedReview=args.length==4 && Set.of("local","localBank").contains(args[2]);
            String[] domain=sectorAuthority ? switch (args[3]) {
                case "inventory" -> new String[]{"item", "itemKey", "itemCount", "item", "ReadItemCount",
                        "read item count", "Retrieve the current count for an inventory item.",
                        "item count", "An integer count of inventory items.", "integer"};
                case "insurance" -> new String[]{"claim", "claimKey", "claimStatusCode", "code", "ReadClaimStatus",
                        "read claim status", "Retrieve the current status code for a claim.",
                        "claim status code", "Stores a textual insurance claim status code.", "string"};
                case "manufacturing", "cross-domain" -> new String[]{"equipment", "equipmentKey", "temperature", "degreeCelsius",
                        "ReadEquipmentTemperature", "read equipment temperature", "Retrieve the current equipment temperature.",
                        "equipment temperature", "A numeric equipment temperature measured in degrees Celsius.", "number"};
                default -> throw new IllegalArgumentException("Unknown authority fixture sector");
            } : null;
            String fixture=sectorAuthority ? "https://example.org/karabakom/fixtures/"+args[3]+"/" : null;
            String[] durationMeaning=qualifiedDuration ? switch (args[3]) {
                case "native", "banking" -> new String[]{"ReadTotalPaymentVolume", "read total payment volume",
                        "Retrieve the total volume of payments in a settlement window.", "total payment volume",
                        "A decimal payment volume for a settlement window.", "identifierTextValue"};
                case "insurance" -> new String[]{"ReadTotalSettledClaims", "read total settled claims",
                        "Retrieve the total settled claims in a portfolio window.", "total settled claims",
                        "A decimal settled claims total for a portfolio window.", "identifierTextValue"};
                case "manufacturing", "cross-domain" -> new String[]{"ReadMeanTemperature", "read mean temperature",
                        "Retrieve the mean machine temperature in a measurement window.", "mean temperature",
                        "A decimal machine temperature averaged over a measurement window.", "machineIdentifierTextValue"};
                default -> throw new IllegalArgumentException("Unknown duration fixture sector");
            } : null;
            String[] reviewMeaning=qualifiedReview ? switch (args[3]) {
                case "inventory" -> new String[]{"ReadItemMeasure","read item measure",
                        "Retrieve the measure for a selected inventory item.","item measure",
                        "A decimal measure for the selected inventory item.","identifierTextValue"};
                case "banking" -> new String[]{"ReadNominalPrincipal","read nominal principal",
                        "Retrieve the nominal principal for a selected loan.","nominal principal amount",
                        "A decimal nominal principal amount for a loan.","identifierTextValue"};
                case "insurance" -> new String[]{"ReadClaimSettlement","read claim settlement",
                        "Retrieve the settlement amount for a selected claim.","insurance claim settlement amount",
                        "A decimal settlement amount for an insurance claim.","identifierTextValue"};
                case "manufacturing" -> new String[]{"ReadMachineTemperature","read machine temperature",
                        "Retrieve the temperature for a selected machine.","equipment temperature",
                        "A numeric machine temperature measured in degrees Celsius.","equipmentIdentifierTextValue"};
                default -> throw new IllegalArgumentException("Unknown review fixture sector");
            } : null;
            if (qualifiedReview) {
                var core="https://karabakom.org/karabakom/ontology/core/";
                var iface="https://karabakom.org/karabakom/ontology/interface/";
                var rdfs="http://www.w3.org/2000/01/rdf-schema#";
                var operation=model.getResource(root+"read");
                operation.removeAll(model.getProperty(iface+"operationIdentifier"))
                        .addProperty(model.getProperty(iface+"operationIdentifier"),reviewMeaning[0]);
                operation.removeAll(model.getProperty(rdfs+"label"))
                        .addProperty(model.getProperty(rdfs+"label"),reviewMeaning[1]);
                operation.removeAll(model.getProperty(rdfs+"comment"))
                        .addProperty(model.getProperty(rdfs+"comment"),reviewMeaning[2]);
                model.getResource(root+"value").removeAll(model.getProperty(rdfs+"label"))
                        .addProperty(model.getProperty(rdfs+"label"),reviewMeaning[3]);
                for (String id : List.of("use","auth","policy","policy1","declaration"))
                    model.removeAll(model.getResource(root+id),null,null);
                model.getResource(root+"principal").removeAll(model.getProperty(core+"hasSemanticReference"));
            }
            if (qualifiedDuration) {
                var core="https://karabakom.org/karabakom/ontology/core/";
                var iface="https://karabakom.org/karabakom/ontology/interface/";
                var rdfs="http://www.w3.org/2000/01/rdf-schema#";
                var operation=model.getResource(root+"read");
                operation.removeAll(model.getProperty(iface+"operationIdentifier"))
                        .addProperty(model.getProperty(iface+"operationIdentifier"),durationMeaning[0]);
                operation.removeAll(model.getProperty(rdfs+"label"))
                        .addProperty(model.getProperty(rdfs+"label"),durationMeaning[1]);
                operation.removeAll(model.getProperty(rdfs+"comment"))
                        .addProperty(model.getProperty(rdfs+"comment"),durationMeaning[2]);
                model.getResource(root+"value").removeAll(model.getProperty(rdfs+"label"))
                        .addProperty(model.getProperty(rdfs+"label"),durationMeaning[3]);
                model.getResource(root+"key").removeAll(model.getProperty(rdfs+"label"))
                        .addProperty(model.getProperty(rdfs+"label"),"stream or portfolio identifier");
                for (String id : List.of("use","auth","policy","policy1","declaration"))
                    model.removeAll(model.getResource(root+id),null,null);
                model.getResource(root+"principal").removeAll(model.getProperty(core+"hasSemanticReference"));
            }
            if (sectorAuthority) {
                var core="https://karabakom.org/karabakom/ontology/core/";
                var capability="https://karabakom.org/karabakom/ontology/capability/";
                var iface="https://karabakom.org/karabakom/ontology/interface/";
                var rdfs="http://www.w3.org/2000/01/rdf-schema#";
                model.getResource(root+"principal").removeAll(model.getProperty(core+"hasSemanticReference"));
                org.apache.jena.util.ResourceUtils.renameResource(model.getResource(root+"principal"),root+"capability");
                model.getResource(root+"value").removeAll(model.getProperty(core+"hasSemanticReference"))
                        .removeAll(model.getProperty(capability+"informationRole"))
                        .addProperty(model.getProperty(capability+"informationRole"),model.getResource("urn:demo:sem:"+domain[2]))
                        .removeAll(model.getProperty(capability+"unit"))
                        .addProperty(model.getProperty(capability+"unit"),model.getResource("urn:demo:sem:"+domain[3]));
                model.removeAll(model.getResource(root+"principalCitation"),null,null);
                model.getResource(root+"key").removeAll(model.getProperty(capability+"identifierScheme"))
                        .addProperty(model.getProperty(capability+"identifierScheme"),model.getResource("urn:demo:sem:"+domain[1]))
                        .removeAll(model.getProperty(capability+"subjectKind"))
                        .addProperty(model.getProperty(capability+"subjectKind"),model.getResource("urn:demo:sem:"+domain[0]))
                        .removeAll(model.getProperty(rdfs+"label")).addProperty(model.getProperty(rdfs+"label"),domain[0]+" identifier");
                model.getResource(root+"value").removeAll(model.getProperty(rdfs+"label"))
                        .addProperty(model.getProperty(rdfs+"label"),domain[7]);
                var operation=model.getResource(root+"read");
                operation.removeAll(model.getProperty(iface+"operationIdentifier"))
                        .addProperty(model.getProperty(iface+"operationIdentifier"),domain[4]);
                operation.removeAll(model.getProperty(rdfs+"label")).addProperty(model.getProperty(rdfs+"label"),domain[5]);
                operation.removeAll(model.getProperty(rdfs+"comment")).addProperty(model.getProperty(rdfs+"comment"),domain[6]);
                var reference=model.getResource(root+"textValueReference");
                for (String property : List.of("referencedTermIRI","referencedOntologyIRI","referencedOntologyVersionIRI"))
                    reference.removeAll(model.getProperty(core+property));
                reference.addLiteral(model.getProperty(core+"referencedTermIRI"),
                        model.createTypedLiteral(fixture+(args[3].equals("manufacturing") || args[3].equals("cross-domain")
                                ? "equipmentIdentifierTextValue" : "identifierTextValue"),"http://www.w3.org/2001/XMLSchema#anyURI"));
                reference.addLiteral(model.getProperty(core+"referencedOntologyIRI"),
                        model.createTypedLiteral(fixture,"http://www.w3.org/2001/XMLSchema#anyURI"));
                reference.addLiteral(model.getProperty(core+"referencedOntologyVersionIRI"),
                        model.createTypedLiteral(fixture+"1","http://www.w3.org/2001/XMLSchema#anyURI"));
                if (!domain[9].equals("number")) model.getResource(root+"value")
                        .removeAll(model.getProperty(capability+"valueDatatype"))
                        .addLiteral(model.getProperty(capability+"valueDatatype"),
                                model.createTypedLiteral("http://www.w3.org/2001/XMLSchema#"+domain[9],"http://www.w3.org/2001/XMLSchema#anyURI"));
            }
            if (args.length>=3 && args[2].equals("gold") && args[0].equals("balance"))
                model.removeAll(model.getResource(root+"principalCitation"),null,null);
            // Native qualification needs schema-backed selectors for both contract slots.
            var iface="https://karabakom.org/karabakom/ontology/interface/";
            var binding=model.getResource(root+"binding1");
            if (model.containsResource(binding)) {
                boolean bankingBaseline=args.length==2;
                boolean bankingGold=args.length>=3 && args[2].equals("gold");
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
                if (qualifiedDuration) {
                    String inputTitle=durationMeaning[5].equals("machineIdentifierTextValue")
                            ? "machine identifier text value" : "identifier text value";
                    String inputDescription=durationMeaning[5].equals("machineIdentifierTextValue")
                            ? "An alphanumeric machine identifier represented as text."
                            : "Stores serialized alphanumeric characters in a string.";
                    binding.removeAll(model.getProperty(iface+"technicalInputSchema"))
                            .addLiteral(model.getProperty(iface+"technicalInputSchema"),
                                    "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"INPUT_SELECTOR\":{\"type\":\"string\",\"title\":\""
                                            +inputTitle+"\",\"description\":\""+inputDescription+"\"}}}");
                    binding.removeAll(model.getProperty(iface+"technicalOutputSchema"))
                            .addLiteral(model.getProperty(iface+"technicalOutputSchema"),
                                    ("""
                                     {"type":"object","additionalProperties":false,"properties":{
                                       "OUTPUT_SELECTOR":{"type":"number","title":"OUTPUT_TITLE","description":"OUTPUT_DESCRIPTION"},
                                       "rows":{"type":"array","title":"observation rows",
                                         "description":"An ordered set of measurements for a duration window.",
                                         "items":{"type":"object","additionalProperties":false,"properties":{
                                           "volume":{"type":"number","title":"window volume",
                                             "description":"A decimal measure within one duration window."}
                                         }}}
                                     }}
                                     """).replace("OUTPUT_TITLE",durationMeaning[3]).replace("OUTPUT_DESCRIPTION",durationMeaning[4]));
                }
                if (qualifiedReview) {
                    String[] groupedNames=switch (args[3]) {
                        case "inventory" -> new String[]{"itemId","unitCode","inventory item identifier","inventory measure symbol"};
                        case "banking" -> new String[]{"loanId","currency","loan identifier","banking monetary symbol"};
                        case "insurance" -> new String[]{"claimId","settlementCurrency","insurance claim identifier","insurance settlement symbol"};
                        case "manufacturing" -> new String[]{"machineId","measurementUnit","machine identifier","machine measure symbol"};
                        default -> throw new IllegalArgumentException("Unknown review fixture sector");
                    };
                    String inputTitle=reviewMeaning[5].equals("equipmentIdentifierTextValue")
                            ? "equipment identifier text value" : "identifier text value";
                    String inputDescription=reviewMeaning[5].equals("equipmentIdentifierTextValue")
                            ? "An alphanumeric equipment identifier represented as text."
                            : "Stores serialized alphanumeric characters in a string.";
                    binding.removeAll(model.getProperty(iface+"technicalInputSchema"))
                            .addLiteral(model.getProperty(iface+"technicalInputSchema"),
                                    "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"INPUT_SELECTOR\":{\"type\":\"string\",\"title\":\""
                                            +inputTitle+"\",\"description\":\""+inputDescription+"\"}}}");
                    binding.removeAll(model.getProperty(iface+"technicalOutputSchema"))
                            .addLiteral(model.getProperty(iface+"technicalOutputSchema"),
                                    ("""
                                     {"type":"object","additionalProperties":false,"properties":{
                                       "OUTPUT_SELECTOR":{"type":"number","title":"OUTPUT_TITLE","description":"OUTPUT_DESCRIPTION"},
                                       "rows":{"type":"array","title":"observation rows","description":"A collection of observations for the selected subject.",
                                         "items":{"type":"object","additionalProperties":false,"properties":{
                                           "record":{"type":"object","additionalProperties":false,"title":"observation record",
                                             "description":"One observation with measure, identifier and unit.","properties":{
                                               "nominalAmount":{"type":"number","title":"observed measure","description":"A decimal observed measure."},
                                               "GROUP_ID":{"type":"string","title":"GROUP_ID_TITLE","description":"An alphanumeric GROUP_ID_TITLE represented as text."},
                                               "GROUP_UNIT":{"type":"string","title":"GROUP_UNIT_TITLE","description":"Records a coded symbol attached to a measured item."}BANK_FIELD
                                             }}
                                         }}},
                                       "other":{"type":"array","title":"other observations","description":"A separate collection of observations.",
                                         "items":{"type":"object","additionalProperties":false,"properties":{
                                           "elsewhere":{"type":"string","title":"separate measure symbol","description":"Records a coded symbol in another observation collection."}
                                         }}}
                                     }}
                                     """).replace("OUTPUT_TITLE",reviewMeaning[3]).replace("OUTPUT_DESCRIPTION",reviewMeaning[4])
                                            .replace("GROUP_ID_TITLE",groupedNames[2]).replace("GROUP_UNIT_TITLE",groupedNames[3])
                                            .replace("GROUP_ID",groupedNames[0]).replace("GROUP_UNIT","declaredToken")
                                            .replace("BANK_FIELD",args[3].equals("banking")
                                                    ? ",\"outstandingPrincipal\":{\"type\":\"number\",\"title\":\"loan outstanding principal at observation\",\"description\":\"Current outstanding principal amount of the loan.\"}" : ""));
                }
                if (sectorAuthority) {
                    if (args[3].equals("manufacturing") || args[3].equals("cross-domain"))
                        binding.removeAll(model.getProperty(iface+"technicalInputSchema"))
                                .addLiteral(model.getProperty(iface+"technicalInputSchema"),
                                        "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"INPUT_SELECTOR\":{\"type\":\"string\",\"title\":\"equipment identifier text value\",\"description\":\"An alphanumeric equipment identifier represented as text.\"}}}");
                    binding.removeAll(model.getProperty(iface+"technicalOutputSchema"))
                            .addLiteral(model.getProperty(iface+"technicalOutputSchema"),
                                    "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"OUTPUT_SELECTOR\":{\"type\":\""
                                            +domain[9]+"\",\"title\":\""+domain[7]+"\",\"description\":\""+domain[8]+"\"}}}");
                }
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
            if (qualifiedReview && args[0].equals("first")) {
                if (args[3].equals("banking")) {
                    var splitBinding=model.getResource(root+"splitBinding1");
                    var splitOutstanding=model.getResource(root+"splitOutstanding");
                    model.remove(splitBinding,model.getProperty(iface+"hasCorrespondence"),splitOutstanding);
                    model.removeAll(splitOutstanding,null,null);
                }
                var split=model.getResource(root+"splitBinding1");
                split.addLiteral(model.getProperty(iface+"technicalInputSchema"),
                        "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"key\":{\"type\":\"string\",\"title\":\""
                                +(args[3].equals("manufacturing") ? "equipment identifier text value" : "identifier text value")
                                +"\",\"description\":\""
                                +(args[3].equals("manufacturing") ? "An alphanumeric equipment identifier represented as text."
                                        : "Stores serialized alphanumeric characters in a string.")+"\"}}}");
                split.addLiteral(model.getProperty(iface+"technicalSchemaDialect"),"json-schema-2020-12");
                String[] grouped=switch (args[3]) {
                    case "inventory" -> new String[]{"itemId","inventory item identifier","inventory measure symbol"};
                    case "banking" -> new String[]{"loanId","loan identifier","banking monetary symbol"};
                    case "insurance" -> new String[]{"claimId","insurance claim identifier","insurance settlement symbol"};
                    case "manufacturing" -> new String[]{"machineId","machine identifier","machine measure symbol"};
                    default -> throw new IllegalArgumentException("Unknown review fixture sector");
                };
                String collection="""
                        {"type":"array","title":"observation rows","description":"A collection of observations for the selected subject.",
                         "items":{"type":"object","additionalProperties":false,"properties":{
                           "record":{"type":"object","title":"observation record","description":"One observation with measure, identifier and unit.",
                             "additionalProperties":false,"properties":{FIELDS}}
                         }}}
                        """;
                String leftFields=("""
                        "nominalAmount":{"type":"number","title":"observed measure","description":"A decimal observed measure."},
                        "GROUP_ID":{"type":"string","title":"GROUP_ID_TITLE","description":"An alphanumeric GROUP_ID_TITLE represented as text."}BANK_FIELD
                        """).replace("GROUP_ID_TITLE",grouped[1]).replace("GROUP_ID",grouped[0])
                            .replace("BANK_FIELD","");
                String rightFields="\"declaredToken\":{\"type\":\"string\",\"title\":\""
                        +grouped[2]+"\",\"description\":\"Records a coded symbol attached to a measured item.\"}";
                split.addLiteral(model.getProperty(iface+"technicalOutputSchema"),
                        "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"left\":"
                                +collection.replace("FIELDS",leftFields)+",\"right\":"
                                +collection.replace("FIELDS",rightFields)+"}}");
                for (String id : List.of("binding1","splitBinding1")) {
                    var owner=model.getResource(root+id);
                    for (String direction : List.of("technicalInputSchema","technicalOutputSchema")) {
                        var property=model.getProperty(iface+direction);
                        var compact=com.google.gson.JsonParser.parseString(owner.getRequiredProperty(property).getString()).toString();
                        owner.removeAll(property).addLiteral(property,compact);
                    }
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
