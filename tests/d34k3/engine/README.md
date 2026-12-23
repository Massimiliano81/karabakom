# Discovery fixture

From the repository root, use Python 3 and the JDK 27 server-suite artifacts
from this checkout, including the AiProvidersTest Surefire XML with the Java
home and classpath. Run `python tests/d34k3/engine/run.py` for `rankings.tsv`
and `python tests/d34k3/engine/run.py --partial` for `conditional.tsv`.
Both runs use disposable installations and the same nine partitions.
The driver adapts RegistryTest in temporary storage using the approach of
tests/d34k/discovery.py. The installed Manufacturing environment is unused.

The measured boundary starts with triples from metrics/items.tsv that are
complete and agree with independent gold in all three roles. This simulates
a reviewer refusing every error. No incomplete row is submitted. The empty
English3 inventory is searched before B2 submissions. A steward declares
the referenced terms as enterprise capabilities and datatype properties.
The local name and label are qz followed by the lowercase dictionary code.
Descriptions point to the D34K2B dictionary in tests/d34k2b/benchmark.json,
which supplies the business definitions. These identifiers isolate discovery
from further lexical variation. Early attempts using business phrases or
bare abbreviated labels encountered catalog novelty refusals. The exercise
does not demonstrate automatic onboarding of that vocabulary.

Each packet is Native with one required scalar input and one required scalar
output, using number or string (including dates). All offerings have distinct
asset and contract revisions and a single authenticated fixture provider.
The provider submits each packet and declares coexistence after the first.
Qualification must reach pending confirmation with the three canonical
meanings. An independently scoped reviewer principal confirms the exact
revision and digest. Human grants use RegistryTest's test lookup. This is
a real lifecycle run on normalized contracts, not replay of original protocol
payloads, model assistance or a live operator workflow.

Consumer grants are explicit. The setup limit is 256 resources, and
DiscoveryService additionally bounds the explicit set plus a generated
publication group. A two-way Insurance pilot with nine offerings in one
partition hit DISCOVERY_LIMIT. Partition by zero-based output letter modulo
4 for Banking, 3 for Insurance and 2 for Manufacturing. Every same-output
competitor stays together. This does not measure large-catalog scalability.
For the partial-binding control the successful Manufacturing and Banking
pilot rows were retained with the final column order. Insurance was rerun
in three partitions. The final driver runs all nine directly.

The primary fixture declares REST POST and a route. The control omits both,
as in the source RegistryTest fixture. Both request unavailable inventory,
with no live instance or invocation. For compatible and semantically
established conditional hits the harness verifies provider, contract,
technical metadata presence, binding outcome, availability and both
parameter identities through contract description on pass zero. The
established column is a subset of conditional with established semantic
and contract assessments. Rejections are separate. The ms column times
only DiscoveryService.search including correlation ID generation. Two
sequential passes per store run with up to four concurrent store processes.
Times are local observations, sensitive to warmup and concurrent work.
