# D34.2 — Administration / Ontologies

24 December 2026 · [Roadmap](../../ROADMAP.md#d34-administrative-ontology-management) · [Baseline](https://github.com/Massimiliano81/karabakom/tree/113f1489db45a6f9235bc8986daa06416208a785) · [Interactive prototype](d34-2-ontologies.html)

**Approved by the maintainer on 24 December 2026.** D34.1.K was accepted for the first release with AI disabled. Keep [production assistance locked](../adr/0036-assisted-registration.md). No change to matching, setup, permissions or installed data. The maintainer authorized [D34.3 backend work](../administrative-ontologies-api.md).

## Operator outcome

A Local Administrator can determine which editions contribute to new matches, inspect provenance, see why a change is blocked and review its impact before committing. Semantic Editor retains meaning creation and revision. Provider registration and Triage remain separate. An enterprise can run protected Native alone or add local proprietary packages without selecting a sector or an approved publisher.

Open the HTML locally in a browser. The demo has synthetic packages, a simulated administrator and a session-only history. Reload or choose Reset demo to start over. The surrounding navigation is context only. No credentials, uploads, downloads, provider calls, remote imports, actual package validation or storage writes occur. Sample rights holds convey no licensing decision.

## Screen and actions

Use the [Enterprise Compact shell](../studio-design-conventions.md) in English and Italian. Present a searchable inventory by name, type, edition and state. Each row represents one edition. The four state filters are mutually exclusive. Installed means installed and inactive. The details pane shows origin, dependency counts, historical references and allowed actions. Keep technical identities in an expandable section. Dependencies links to required editions and active dependents. History shows editions and decisions. Retain the selected edition across language changes. On narrow windows place details below the list. Production lists require bounded, authorized pages tied to one revision under [ADR 0033](../adr/0033-studio-bounded-read-architecture.md).

| Transition | Required review | Effect |
| --- | --- | --- |
| Available → Installed | Validate the exact local package, provenance, version, digest, syntax, namespace ownership, compatibility, security, rights and dependency closure. Keep failures actionable. | Stage an inactive edition. No automatic activation, dependency download or change to matching. |
| Installed → Active | Preview the exact target and every mandatory dependency. Identify active, inactive and missing editions. Require explicit acceptance for every additional activation. Missing, cyclic, conflicting or untrusted inputs block the change. | Apply only the reviewed composition. Show the effective state only after authoritative verification. |
| Upgrade | Install a successor independently. Compare predecessor and successor, dependency changes, affected consumers and unresolved obligations. Block incompatible live dependencies. | Switch only after separate confirmation. Preserve historical pins and the old composition on failure. Never silently migrate evidence. |
| Active → Installed | Review current dependents, usage and the effect on future qualification. Block unresolved dependencies and unknown impact. | Stop using the source for new matching once effective. Existing references retain their original edition. |
| Installed → Retired | Confirm impact and preservation of historical references. | Keep provenance and past decisions readable. No physical deletion. |

Native stays active and cannot be disabled, replaced through a customer import or retired. Source language is independent of the UI language. Use explicit English tags and variants. Require a governed English scope and administrator confirmation for applicable untagged customer content. Without confirmation the proposed import stays pending. Preserve explicit non-English text and exclude it from English-3. Never translate or override a tag.

## Backend assessment and safeguards

[Setup](../domain-setup.md#initial-setup-and-changes) already lists local distributions, builds isolated candidates, validates imports and emits a composition lock. Reuse its selectable roots, edition identity, provenance and verified loading. Its single-writer atomic file replacement does not establish a concurrent administration API or power-loss recovery. The [existing shell](../../frontend/lib/app/application_shell.dart) provides the administrator context. Persistent staging, an authorized inventory and impact preview, guarded writes and audit projections still require design and implementation.

- Only the authenticated Local Administrator after bootstrap may list, inspect, preview or apply. Hide the route for other identities and deny direct API access before disclosing names, counts or history. Recheck authority at commit. Treat missing impact evidence as unknown.
- Bind a preview to the installation revision, exact editions, digests, dependency closure, language evidence and intended actions. Reject a stale preview and require a fresh review. On uncertain completion reread durable state before retrying. Record actor, time, correlation, reason, before/after composition and outcome without secrets.
- Distinguish planned, accepted and effective composition. Keep the last verified state visible during failure or pending restart. The prototype simulates successful completion immediately. D34.3 must establish concurrency, activation timing, restart, recovery and failure semantics before implementation. No runtime hot swap or rollback mechanism is assumed.
- D34.4 owns external source admission and language declarations. D34.5 owns canonical identity and matching integration. D34.6 owns lifecycle and dependency governance. D34.7 implements the approved Flutter screens. Preserve [distribution obligations](../platform-deployment.md#offline-licenses-and-redistribution).

## Walkthrough and evidence

| Scenario | Expected observation |
| --- | --- |
| Select Karabakom Native | Protected, no deactivate or retire action. |
| Activate Asset Management 3.2 | Review Enterprise Commons 2.1. Cancel preserves both inactive states. Explicit acceptance activates both. Deactivating Commons is then blocked. |
| Install Work Orders and activate it | Installation leaves it inactive. Its active dependency on 3.2 blocks the upgrade. Deactivate Work Orders and retry. |
| Upgrade Asset Management | Installing 3.3 leaves 3.2 active. A separate activation retires 3.2. The 12 historical references on 3.1 remain visible. |
| Import Maintenance | Inspect 18 English, five untagged and two Italian labels. Confirmation enables installation only. Duplicate import is blocked. |
| Import Fleet or Parts | Missing module or namespace conflict blocks the operation without inventory changes. |
| Select Industrial Measures or FIBO | The first illustrates optional installation and activation. The second illustrates a rights hold. |

Focused local Chromium 138 automation exercised these simulated journeys in both languages, including keyboard dismissal, search, filters, reset and the narrow activation dialog. Checked horizontal overflow at 1366, 1211, 1024, 800, 412 and 360 CSS pixels. Reviewed the desktop rendering. This is prototype evidence only. Real authorization, dependency resolution, source validation, persistent audit, stale-write rejection, recovery, native desktop and maintainer visual acceptance remain unverified.
