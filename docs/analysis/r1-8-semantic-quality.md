# R1.8 — Semantic Quality

24 December 2026 · Functional and visual proposal for review · [Roadmap](../../ROADMAP.md#r18--semantic-quality)

[Open the interactive prototype](r1-8-semantic-quality.html) locally. It uses fictional service and capability records, makes no external requests and writes nothing. The sample counts describe the selected department in the example.

## What the operator sees

Open **Tools → Semantic Quality**. Choose a scope and select a number to see the capabilities behind it. The numbers always describe the full authorized scope. Search and filters narrow only the list. Open a row for an explanation and a next step.

- **Shipping** expects six capabilities. Four are published and three are available now. Select **Needs attention**. **Book pickup** is published but offline, **Estimate arrival** awaits confirmation and **Cancel shipment** has no published service.
- Select **Reused** and open **Track shipment**. Two services offer the same capability. One is available. The capability contributes once to each applicable count.
- Under **Possible duplicates**, compare the two pickup proposals. In **Warehouse**, compare **Return reference**. The identical label refers to different things. Each proposal retains its own origin, meaning and review.
- Select **New department** to see how the screen handles an undefined expectation set. No percentage can be calculated.

The header, sidebar, language selector and full-width results follow [Studio conventions](../studio-design-conventions.md). Cards replace rows on narrow screens. Text labels accompany status colors. The interface changes language while source evidence remains unchanged.

## Counting rules proposed for approval

[ADR 0031](../adr/0031-unified-enterprise-catalog-and-automatic-governance.md) assigns the expected set to stewards. Use a collection explicitly designated by a steward as the expected set for that scope. Count its distinct active canonical abstract capabilities, including those with no services. Do not infer demand from published offerings, generic ontology terms or observed traffic. A scope without a designated set displays unavailable coverage. The prototype examples represent that designation.

| Indicator | Count each expected capability once when |
| --- | --- |
| Published | At least one authorized current offering has a valid publication, semantic association and technical contract. |
| Operational | At least one such offering is eligible under the existing runtime rules at the observation time. No provider call is needed. |
| Reused | At least two distinct current offerings share that same canonical capability. Further revisions, instances and restarts add no reuse. |
| Needs attention | No eligible offering is available now. Include confirmed offline, pending, correction and uncovered cases. |

These numbers overlap. They are not a score. A working offering remains operational when a second offering is offline or a successor awaits confirmation. With no valid publication, distinguish authorized pending confirmation from an unresolved issue. Never infer a private association from a label. If evidence is missing, stale or incomplete, show uncertainty and withhold affected totals. A failed request must not appear as zero. No universal thresholds or inferred equivalence.

## Existing services and missing work

- [Enterprise catalog](../enterprise-semantic-catalog.md) supplies canonical identities. [ProviderRegistry](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/ProviderRegistry.java) exposes publication identities and service details. [RuntimeRegistry](../../libraries/karabakom-registry/src/main/java/org/karabakom/runtime/RuntimeRegistry.java) provides time-bound availability evidence. The existing [Studio shell](../../frontend/lib/app/application_shell.dart) has a disabled destination.
- The current service lacks a dedicated authorized expected-set projection, quality summary and cross-provider proposal grouping. For implementation, bind each scope to its steward designation, validate exact versions and compute bounded pages and totals on the server. Keep one consistent catalog, publication and runtime observation across pages. Invalidate the view when those facts or permissions change. Never derive totals by downloading all Registry pages into Studio.
- Propose existing Registry read rights for the overview, with all contributing resources checked before releasing any totals or details. The R1.7 administrator-only decision concerns Explorer. Private comparison additionally requires existing stewardship and exact private Triage access. Hide groups with fewer than two visible proposals. Never expose suppressed counts, labels or providers.
- Use only existing assessment evidence for a bounded set of possible matches. Keep separate registration, offering, revision, assessment and origin evidence for every proposal. Comparison remains read-only. Recheck access and revision before any handoff to existing governed workflows. Follow [ADR 0034](../adr/0034-registration-decisions.md). No automatic merge, provider override, retry, AI or publication action.

## Checks and next decision

The standalone prototype passed Chromium checks in Italian and English at 1320, 390 and 320 CSS pixels. Tests covered scope selection, totals, all four shortcuts, pagination, service search, reset, keyboard dismissal, duplicate comparison, empty states, horizontal fit and absence of external requests. These examples do not qualify production counts or permission checks.

Before implementing Studio and server changes, confirm the screen, expected collection rule, reuse definition and access scope. Test denied and partial evidence, distinct offerings versus multiple instances, expiry, version changes, private isolation, bounded workloads and live Web and desktop behavior during implementation. Earlier release checks remain open.
