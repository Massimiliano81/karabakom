# AR.2 Batch E.1 retained corpus replay

Run from the repository root with Python 3, Maven 3.9 and Temurin Java 27:

```text
python -B tests/semantic-matching/parity/replay.py
```

The optional argument is an already extracted `e32332490c10786e3c007845960af010067aa58e` source directory. Without it, the driver uses `git archive` to reconstruct an isolated temporary source. Set `PARITY_JAVA_HOME` to another Java 27 installation when needed. The driver never switches the primary checkout. It injects a temporary test class into each checkout and removes it after Maven runs. The archived original keeps its Java production implementation. The driver copies the current packaged resources into the isolated source so both matchers see byte-identical ontology and catalog artifacts. A clean focused build of the original source refreshes copied resources. The current build is focused and incremental.

`input.json` is the shared fixture input. It contains only identifiers, profiles, schemas and exact selectors. Oracle associations and rationales remain in the historical fixture files and never enter the matcher. `fixture-inventory.json` lists all 63 exact case identities and selectors. `original-results.json` and `final-results.json` hold complete deterministic decisions and trace diagnostics. `comparison.json` contains field-level differences, profile counts, composition identities, and input, adapter, production-source and shared-resource SHA-256 fingerprints. JSON array order, proposal order, evidence order and trace order are compared. Duration, temporary paths and generated store UUIDs are excluded because they are operational metadata. The lock resource maps and composition identities must match before the comparator runs.

The original adapter is generated from `FinalCorpusCapture.java` by the replacements in `replay.py`; this preserves one input and output format while binding each implementation's actual index and decision APIs. The script exits nonzero for missing cases, resource mismatch or any decision mismatch.

For the Batch E.2 technical target sample, run `python -B tests/semantic-matching/parity/replay.py --technical`. This uses the same isolated reference, resource installation, adapters and comparator, but writes `technical-*.json` artifacts so the accepted E.1 inventories remain intact. Six exact fixtures cover CAPABILITY, PARAMETER, INPUT, OUTPUT, the scalar output property rule and an input property. The capture compares the original and final normalized technical fields and scalar flag before comparing complete decisions. These six cases currently contain no retrieved candidates; they establish only the stated input and unmatched decision scope. The three original production sources must match the pinned SHA-256 values, the reference must be an extracted isolated directory, and original ServiceLoader resources are restored after shared resource synchronization.
