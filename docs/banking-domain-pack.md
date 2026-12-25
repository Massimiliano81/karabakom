# Banking Domain Pack

**org.karabakom.banking, version 1.0.0.** The pack recommends a local ontology composition for describing banking providers, the financial meaning of their outputs and their functional context. Its editable [installation recipe](../config/banking.yaml) is the authoritative selection. The header identifies the pack for administrators. Setup interprets the ordinary format 1 intent beneath it. Administrators may add compatible distributions or use each ontology independently.

## Distribution inventory

All five Maven artifacts use version `0.1.0-SNAPSHOT`. The accepted installation lock identifies the actual resource bytes. Archive the matching local JARs with the installation to reproduce the snapshot.

| Distribution | Supported coordinates and roots | Source and licensing evidence |
|---|---|---|
| Mandatory native | Universal vocabulary 0.1.0-SNAPSHOT, default native root importing Core, Asset, Capability, Data, Interface, Mapping and Governance | Native distribution descriptor and validation manifest, Apache-2.0 |
| FIBO | 2026Q3, production default. Administrators can separately choose the smaller loans root. | FIBO catalog, source metadata and original document license headers |
| Independent BIAN | Default versioned vocabulary root 0.3.0. Upstream release 14.0.0, available-1 edition, package 0.5.0-rc.2. Includes assertions, evidence and diagnostics. | [Authoritative manifest](../ontology/karabakom-ontology-bian/src/main/resources/external/bian/manifest.json), adjacent source-manifest.json, LICENSE, NOTICE and SHA256SUMS |
| OMG | FIBO automatically requires this catalog. Imports reach Commons 1.3 (20250801), LCC 1.2 (20211101) and MVF 1.1 (20251101). Standalone entry choices are Identifiers and Classifiers. | OMG source classification manifest, dependency audit and external/omg/LICENSES.txt (MIT) |
| Banking alignments | Explicit supplementary edition 0.1.0-SNAPSHOT. Requires explicit FIBO and BIAN selections. | [Alignment manifest](../ontology/karabakom-ontology-banking-alignments/src/main/resources/mappings/alignment-manifest.json), native Apache-2.0 |

The edition contains two directional RELATED claims. The first relates principal at close to the principal amount role of FIBO's hasLoanBalance object property, for one loan at its closing date. The second relates servicing responsibility to the independent BIAN ServiceDomain class for servicing analysis. A standalone reference cites the OMG IdentificationScheme class. Each citation identifies the exact ontology, version IRI, source bytes and term kind. Each mapping revision identifies its stable mapping. The edition declares no reviewer approval. The synthetic review and successor in the inspection fixtures illustrate revision-specific evidence. Enterprise EXACT assertions retain their direction and context. [Alignment guide](semantic-metamodel-alignments.md)

The banking-alignment recipe checks the two revisions, their contexts and the scheme citation. It also requires mapping, governance and core. Setup checks the edition and source digests and verifies the cited declarations separately. Publication, reviewed-publication and grouped-publication describe other submission contexts. Structural conformance alone grants no authority.

## Installing the recipe

Build the reactor offline, then assemble the native setup runtime as described in the [installation guide](domain-setup.md). From the repository root, add the four optional distribution JARs to that runtime and create a fresh installation directory.

```powershell
foreach ($family in 'fibo','bian','omg','banking-alignments') {
    Copy-Item "ontology/karabakom-ontology-$family/target/karabakom-ontology-$family-0.1.0-SNAPSHOT.jar" lib
}
New-Item -ItemType Directory banking-installation
Copy-Item config/banking.yaml banking-installation/karabakom.yaml
java -cp "lib/*" org.karabakom.setup.Setup list --config-dir banking-installation
java -cp "lib/*" org.karabakom.setup.Setup apply --config-dir banking-installation
java -cp "lib/*" org.karabakom.setup.Setup verify --config-dir banking-installation
```

Apply validates the candidate and publishes karabakom.lock.json. Configured application startup uses Installation.startup() and checks the accepted lock before returning the engine. A changed recipe or descriptor requires explicit reapplication. Setup records profile and shape hashes alongside the documents and graphs. The starting inventory is 202 ontology documents, 17 named graphs and 164,985 quads. Synthetic enterprise descriptions enter detached inspection snapshots only.

## Coverage for first discovery inspections

The mapping column describes the shipped alignment edition. Local contract, schema, mapping and governance records appear only in the synthetic scenarios. A vocabulary-only row has no accepted end-to-end provider inspection for that subject.

| Business subject | Available vocabulary | Shipped mapping or citation | Executable scope and remaining enterprise work |
|---|---|---|---|
| Customers and counterparties | FIBO Customer, Client and Counterparty | None | A customer key alone cannot identify a loan. Customer ratings require a subject and scheme. |
| Parties and organizations | FIBO agents and organizations, Commons LegalEntity | None | Governance fixtures identify actors. Actual party roles require local declarations. |
| Financial agreements | FIBO Contract and CreditAgreement | None | Vocabulary only. A financial agreement and a provider interface contract serve different purposes. |
| Accounts | FIBO ClientsAndAccounts, Account | None | Account-provider contracts and field mappings remain local. |
| Loans and facilities | FIBO Loan and CreditFacility | Loan balance property cited | Required scheme-qualified loan key tested. Facility aggregation needs its own contract. |
| Outstanding balances | FIBO hasLoanBalance, hasOutstandingAmount | Principal at close RELATED to balance role | Current, historical and exposure roles distinguished. Fees and interest change meaning. |
| Payments | FIBO Payment and PaymentsAndSchedules | None | Vocabulary only. Local payment operation and input roles required. |
| Instruments | FIBO FinancialInstrument | None | Vocabulary only. Instrument-specific providers remain undescribed. |
| Collateral and guarantees | FIBO Collateral and Guaranty vocabulary | None | B04 needs an explicit security relationship to the particular loan. |
| Financial identifiers | Commons IdentificationScheme, native scheme and authority qualifiers | Standalone class citation | Loan and ledger keys retain distinct issuers. |
| Currencies | FIBO CurrencyAmount and ISO 4217 | None | Currency qualifies principal. Slot support varies by binding. |
| Temporal observations | Commons DatesAndTimes, native Data and Capability roles | Closing date and temporal basis in principal context | Current observation and historical close have separate bases, dates and grains. Freshness evaluation remains future work. |
| Banking functional domains | Independent BIAN landscape and available release records | Servicing responsibility RELATED to ServiceDomain | sd-003 contextualizes servicing analysis. Its existence supplies no provider contract. |
| Capabilities and service operations | BIAN BusinessCapability and ServiceOperation, native Capability, Offering and InterfaceOperation | No operation correspondence | Independent edition has zero populated business capabilities and architectural operations. Synthetic offerings pin contract and binding revisions. |
| Data schemas and semantic references | Native Data, Core and Mapping. MVF provides vocabulary context, LCC language and geography. | Principal and scheme citations reused locally | Archive revision, schema member and predecessor references inspected. Distribution coverage remains open. |
| Source responsibility and authority | Native Governance assignments, assertions, purpose and evidence | None | Archive steward, assignment issuer and purpose-scoped source declarations inspected. Trust and eligibility need policy. |

## Remaining business questions

- **E02** needs a governed distribution identity joining a dataset revision to an access path, cutoff and coverage interval. Operation endpoint descriptions and authority validity intervals do not establish dataset coverage. Future modeling must decide how to represent that distribution before a discovery evaluator can select a covered month.
- **B03** has a synthetic contract test for a customer rating, a loan rating and a local scheme edition. An enterprise must supply its real scheme, mapped fields and source mandate.
- **B04** has synthetic loan-to-pledged-collateral and customer-to-owned-asset contracts. Their output meanings differ even when both use the same asset identifier scheme. Only the provider can supply operational associations.

None blocks the bounded principal and data-provider inspections. There is no evidenced additional ontology requirement for this milestone. EBA integration remains deferred. The business register keeps all 30 questions and the separate 18 verified inspections. [Competency question register](semantic-metamodel-competency-questions.md)

## Reproducing the checks

On Temurin 27 with the required Maven cache, run `mvn -o -B clean verify` followed by `python tests/packaging/verify.py --setup-persistence-only` with JAVA_HOME set to the same JDK. This command checks setup and persistence. Use the [integration demo](../examples/integration/README.md) for current onboarding. The following historical results require separate scenarios. The packaged consumer ran the historical binding and alignment queries against the configured graph plus synthetic descriptions, then added the established fourth-provider fixture. That fixture describes a manufacturing service and demonstrates reuse in a banking installation. The banking principal fixtures cover an application and an agent. The three protocols describe technical commitments. The persistence consumer commits these descriptions and inspects exact historical pins after restart. The [registration service](registration-api.md) accepts pending banking descriptions against this composition. The separate governed discovery qualification exercises runtime availability, deterministic ordering and independent REST invocation. [Enterprise persistence](enterprise-persistence.md)

## Runtime availability

A published loan offering can have several runtime replicas. Each replica identifies its exact asset, offering and protocol binding revisions. The FIBO and BIAN references stay in the governed descriptions. Runtime operations leave the selected banking composition and persistent snapshot intact. [Runtime configuration and availability](runtime-registry.md)

## Semantic Discovery qualification

The governed banking rehearsal uses independently owned principal contracts. A loan-key request for operational outstanding principal in EUR discovers three live providers, then a newly published fourth. The independent consumer learns each provider's REST route and field selectors from discovery. Counterqueries for original principal, historical closing, generic account balance and a customer key do not establish compatibility. The packaged gold set publishes five independent offerings and checks that only current outstanding principal qualifies.
