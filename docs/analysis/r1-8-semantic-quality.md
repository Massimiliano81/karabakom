# R1.8 — Semantic Quality

24 December 2026 · Prototype and access rules approved. Implementation accepted by the maintainer with the limitations below at `ce32505586e5081a97b24e5fc43f6593d3ae10a1` · [Roadmap](../../ROADMAP.md#r18--semantic-quality)

[Open the interactive prototype](r1-8-semantic-quality.html) locally. It uses fictional service and capability records, makes no external requests and writes nothing. The sample counts describe the selected department in the example.

## What the operator sees

Open **Tools → Semantic Quality**. Choose a scope and select a number to see the capabilities behind it. The numbers always describe the full authorized scope. Search and filters narrow only the list. Open a row for an explanation and a next step.

- **Shipping** expects six capabilities. Four are published and three are available now. Select **Needs attention**. **Book pickup** is published but offline, **Estimate arrival** awaits confirmation and **Cancel shipment** has no published service.
- Select **Reused** and open **Track shipment**. Two services offer the same capability. One is available. The capability contributes once to each applicable count.
- Under **Possible duplicates**, compare the two pickup proposals. In **Warehouse**, compare **Return reference**. The identical label refers to different things. Each proposal retains its own origin, meaning and review.
- Select **New department** to see how the screen handles an undefined expectation set. No percentage can be calculated.

The header, sidebar, language selector and full-width results follow [Studio conventions](../studio-design-conventions.md). Cards replace rows on narrow screens. Text labels accompany status colors. The interface changes language while source evidence remains unchanged.

## Approved counting rules

[ADR 0031](../adr/0031-unified-enterprise-catalog-and-automatic-governance.md) assigns the expected set to stewards. Use a collection explicitly designated by a steward as the expected set for that scope. Count its distinct active canonical abstract capabilities, including those with no services. Do not infer demand from published offerings, generic ontology terms or observed traffic. A scope without a designated set displays unavailable coverage. The prototype examples represent that designation.

| Indicator | Count each expected capability once when |
| --- | --- |
| Published | At least one authorized current offering has a valid publication, semantic association and technical contract. |
| Operational | At least one such offering is eligible under the existing runtime rules at the observation time. No provider call is needed. |
| Reused | At least two distinct current offerings share that same canonical capability. Further revisions, instances and restarts add no reuse. |
| Needs attention | No eligible offering is available now. Include confirmed offline, pending, correction and uncovered cases. |

These numbers overlap. They are not a score. A working offering remains operational when a second offering is offline or a successor awaits confirmation. With no valid publication, distinguish authorized pending confirmation from an unresolved issue. Never infer a private association from a label. If evidence is missing, stale or incomplete, show uncertainty and withhold affected totals. A failed request must not appear as zero. No universal thresholds or inferred equivalence.

## Studio and Registry

The [Studio page](../../frontend/lib/app/semantic_quality.dart) uses the [server projection](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticQuality.java) at `POST /api/v1/registry/providers/quality`. Registry readers see authorized totals and five results per page. The language selector changes the interface between English and Italian. Service names and source evidence retain their original wording.

- **Set the reference.** There was no existing designation for expected collections. A human Semantic Steward with declaration authority can confirm **Use as reference** or **Remove reference** for an authorized enterprise namespace. A journal decision records the choice and survives restart. It follows future active capabilities in the collection. This is the only write. The local administrator alone does not qualify as a steward. A new installation can have no reference.
- **Read coverage.** The server checks canonical identities, current publication eligibility and active or expiring instance leases for exact offering revisions. Missing runtime observation hides operational and attention totals. Paging and details carry a version. Changed evidence requires refresh. The existing read budget applies, with ceilings of 128 collections, 4,096 capabilities, 64 relevant registrations per queue and 64 proposals per term. Exceeding a limit fails the request.
- **Compare privately.** Only a steward with the required Triage access can compare at least two visible proposals sharing an assessed capability candidate and edition. Registration, assessment, contract and path distinguish proposals. The list excludes singletons and does not infer a match from similar names. Pending evidence uses existing review permissions. See [ADR 0034](../adr/0034-registration-decisions.md). No merge of proposals, provider changes, retries, AI or publishing.

## Implementation checks

- Java 27 package build and four focused Registry tests passed. Cases cover designation, restart, stale requests, revocation, restricted reads, administrator denial of private access over HTTPS, real publications, reuse and unavailable runtime evidence. Isolated row tests exercise mixed availability and private groups.
- Flutter analysis, release Web build and ten focused widget tests passed, including 320-pixel Italian navigation, private comparison, permission loss and late responses. The complete Flutter run had 175 passes and four failing visual comparisons in the same tests as R1.7 (login, account access, Registry and user administration). Reference images are unchanged. The Web build retains the existing Cupertino font warning.
- Chromium against a disposable HTTPS server passed local administrator login, menu navigation, authenticated quality read with CSRF protection, the empty reference message and absence of private comparison. The harness supplied a local test font for offline execution.

Still open before release are live populated Web and desktop workflows with multiple identities, real private group isolation and changing leases, scale and concurrency checks, the visual discrepancies, independent review and full Java qualification. No release or merge. Earlier limitations remain open.
