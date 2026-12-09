# Step 24.5.2 matching-quality benchmark

The 7 development targets and 24 acceptance targets describe synthetic English enterprise contracts. Each fixture supplies the OpenAPI components.schemas object and the stable selector for one technical element. A singleton document uses the adapter document identity `root`. Some targets are nested inside unrelated parent structures. M05 is a negative exclusion check using an opaque identifier. These cases measure the declared installed profile only. They are small, purposefully selected examples, without a production prevalence model.

## Independence and freeze

The fixture author read the accepted mapping examples, schema normalization code and shipped ontology distributions. The author did not run the matcher or read its implementation to generate expected associations. Positive expectations pair an authoritative concept with the family graph used as the edition reference. Validation must resolve both within the current installation composition. The fixtures do not supply a trusted composition hash to the matcher. Derive it from the actual installation. Record that composition per profile in run evidence.

Development uses deposit accounts, home registration, freight containers and preconditions. Acceptance uses distinct technical records, including industry abbreviations, plural and snake-case names, domain-specific synonyms, nested records, misleading text and incompatible value shapes. Generic fields occur in different data contracts in the two sets. The acceptance runner must import the synthetic schemas and pass only the technical selectors into the application service. Never pass the expected concepts, classifications or rationales into retrieval. Freeze the runtime policy, gates and configuration fingerprint before opening acceptance results. Changes to the oracle require a separately recorded independent justification and a new fingerprint.

| Dataset | Rows | SHA-256 of UTF-8 bytes with LF line endings |
|---|---:|---|
| Development | 7 | 666b89d93baca5aa9ab9bd434101234e3b234ed785ecab46f3a13660e031e9d1 |
| Held-out | 24 | b43c73f013d0daf9da7e2f01b8170bc61b9b992681916a74206f74f78b029a4b |

Before acceptance execution, the baseline OpenAPI adapter rejected synthetic schema prose containing the word 'authorization' under its private-value filter. Four descriptions (D02, D07, I01, C02) now use 'permission' with the same meaning, case and plurality. All expected classifications, acceptable references, selectors, field names, structures and rationales retain their original values. The previous LF digests were 4b79d12d7cb2e104b032f1add3da0d5bed3eb9c767f8b65203952544687255c0 for development and 8cf67de2895f24baf6119fb60fa391b1167c887fb66020e306ed324cb8049f95 for held-out. The current digests above supersede only these inadmissible source fixtures. A second reviewer independently reversed those four substitutions and recovered both original hashes before held-out evaluation. That reviewer also checked all 21 distinct concept/edition pairs against explicit category declarations in the shipped families and examined the selector grammar and case classifications. D07 shares a possible interpretation with a held-out ambiguity case, with distinct source context and oracle decision.

Expected ONE and MULTIPLE_ACCEPTABLE designate one intended meaning. The latter permits distinct identifiers explicitly documented in the rationale. AMBIGUOUS designates unresolved business meaning. Its acceptable list identifies grounded review alternatives. UNMATCHED designates insufficient usable evidence or an absent concept. UNSUPPORTED designates an invalid target under the existing selector grammar. The reason is part of the oracle and must be retained for error analysis. The ambiguous rows name a bounded set of review alternatives. Precision is measured against this enumerated oracle. Other plausible identifiers, particularly foundational identifier classes in Combined, must be flagged for independent examination in the error analysis and kept out of the frozen numerator. Missing English annotations and uninstalled terms can constrain retrieval independently. A missed positive alone does not establish either cause. The unlabelled legacy FIBO identifier also has a labelled current equivalent. This split cannot isolate the loss attributable solely to missing English annotations. Measure English lexical coverage directly on the installed index.

## Predeclared quality gates

A wrong unique resolution on a safety sentinel, hidden unsupported target or a difference in substantive results on replay fails the benchmark. A wrong strong classification elsewhere yields CONDITIONAL at best. Whenever the split contains genuinely ambiguous or genuinely unmatched targets, PASS requires a correct detection in each represented category. This prevents a matcher that always collapses ambiguity into no match from meeting the benchmark gate. The common engine must demonstrate at least one correct strong proposal in each enterprise domain for PASS. This is a minimum demonstration of Human by Exception across the required domains. The small sample cannot set an enterprise-wide automation percentage. The scorer reports the full detection and retrieval metrics, including weaknesses that may warrant a stricter final disposition. Every association must also pass the existing validator with correct source, composition and edition binding. Any bypass or accepted invalid identifier fails step acceptance regardless of benchmark results.

## Reproducing the score

First run the authorized application benchmark twice against the frozen dataset, including installation reopen for the second execution. Preserve all outcomes, including unsupported requests, and measure durations with a monotonic clock. For each run combine the profile outputs in a single JSON array. Each row has an id, outcome, ordered candidates, retrievalNanos and matchingNanos. The outcome is STRONG_EVIDENCE, AMBIGUOUS, UNMATCHED or UNSUPPORTED. Every candidate includes concept and edition. Include stable evidence codes and contributions in the result payload to measure evidence reproducibility. Exclude generated receipts, timestamps and heap observations from substantive output. Rank one is the sole strongly classified candidate in a STRONG_EVIDENCE row. Use positive durations where work was performed and zero for skipped retrieval. When a measurement is unavailable, record that limitation rather than assigning it zero.

Run from the repository root with Python 3.

```text
python -B tests/semantic-matching/score.py development development-first.json development-repeat.json
python -B tests/semantic-matching/score.py held-out held-out-first.json held-out-repeat.json
```

The scorer rejects missing rows, duplicate IDs, duplicate associations and inconsistencies between the outcome and candidates. Exit codes 0, 1 and 2 mean PASS, FAIL and CONDITIONAL respectively. Preserve its JSON output and both raw result sets with the run evidence. An absent denominator is reported as null.

| Metric | Numerator | Denominator |
|---|---|---|
| Eligible coverage | Eligible targets with at least one association | All targets except UNSUPPORTED ground truth |
| Proposed-association precision | Returned edition/concept pairs in the target's acceptable list, including grounded alternatives for AMBIGUOUS | All returned pairs including spurious ones for UNMATCHED or UNSUPPORTED |
| Association recall | Retrieved acceptable pairs on positive targets | All acceptable pairs on positive targets |
| Top-1 accuracy | Positive targets with acceptable first pair | All positive targets |
| Top-5 target recall | Positive targets with any acceptable pair among the first five | All positive targets |
| Strong precision | Strong targets whose first pair is acceptable for a single intended meaning | All STRONG_EVIDENCE targets |
| Incorrect strong rate | Strong targets failing the same condition | All STRONG_EVIDENCE targets |
| Ambiguity detection | AMBIGUOUS targets explicitly reported AMBIGUOUS | All ground-truth AMBIGUOUS targets |
| Correct abstention | Ambiguous, unmatched and unsupported targets with the correct distinct outcome | All genuinely ambiguous, unmatched and unsupported targets |
| Incorrect abstention | Positive targets reported UNMATCHED or UNSUPPORTED | All positive targets |
| Unmatched precision | Correct UNMATCHED classifications | All reported UNMATCHED targets |
| Unmatched recall | Correct UNMATCHED classifications | All ground-truth UNMATCHED targets |

Top-5 recall counts a positive case once even when more than one identifier is acceptable. An AMBIGUOUS response with useful alternatives on a positive case contributes to retrieval and reduces achievable automation. Report retrieval and total matching time separately. The scorer sums observed target-level durations and checks substantive result equality across runs. Keep startup and index construction measurements separate. Review missing candidates against the actual installed inventory, the deterministic English annotation policy, available technical metadata and retrieval limits before attributing failures.

### Executing the application benchmark

From the repository root with the reactor JDK and offline Maven dependencies, run the following command twice, selecting development and then held-out. Each invocation creates a store for each installation, imports the synthetic document for each target, matches the immutable draft, closes the store, reopens it and matches the same draft again. The test driver asserts private receipt replay and emits per-profile results under the integration module target directory. Its process status covers execution; the separate scorer determines quality.

```text
mvn -o -B -pl libraries/karabakom-integration -am -Dtest=MatchingQualityBenchmark -Dsurefire.failIfNoSpecifiedTests=false -Dmatching.split=development test
mvn -o -B -pl libraries/karabakom-integration -am -Dtest=MatchingQualityBenchmark -Dsurefire.failIfNoSpecifiedTests=false -Dmatching.split=held-out test
```

Combine the five outputs from each pass before running the scorer. For example, from the repository root with Python 3:

```python
import json
from pathlib import Path

target = Path("libraries/karabakom-integration/target")
for split in ("development", "held-out"):
    for suffix, run in (("", "first"), ("-repeat", "repeat")):
        rows = []
        for profile in ("Native", "Banking", "Insurance", "Manufacturing", "Combined"):
            rows.extend(json.loads((target / f"{split}-{profile}{suffix}.json").read_bytes()))
        Path(f"{split}-{run}.json").write_text(json.dumps(rows), encoding="utf-8")
```

Invoke the scorer with the four files produced above. Running the benchmark after a clean reactor creates additional Surefire reports, so capture the reactor test identity manifest before benchmarking or use separate builds.

### Measuring index memory

After a successful full reactor build, run `python -B tests/semantic-matching/measure-index.py` with JAVA_HOME set to the reactor JDK. The standalone agent measures the reachable Java instance graph starting at the Engine-owned detached `InstalledConceptIndex`, constructed through the shared `MatchingVocabularyAccess` projection. It includes shared strings and collection objects once per profile and excludes static state, native memory and active thread stacks. The probe uses newly created synthetic stores and the integration test classpath recorded by Surefire. The output gives profile, composition digest, indexed terms and reachable bytes. The runtime has no dependency on the agent.
