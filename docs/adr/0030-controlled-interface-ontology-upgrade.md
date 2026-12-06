# ADR 0030. Controlled interface ontology upgrade

**Accepted by the maintainer for Step 24.8.3.** This decision authorizes only the five historical installation profiles named below. It does not change ordinary startup or authorize automatic ontology migration.

## Decision

- **OU01:** Reuse `StoreTransfer.upgrade()` and its fresh-store successor snapshot algorithm.
- **OU02:** Admit additive ontology composition transitions through a separate bounded source-to-target inventory, without changing the existing duration inventory or adding a migration framework.
- **OU03:** Authorize exactly Native, Banking, Insurance, Manufacturing and cross-domain transitions in `interface-extension-upgrades.properties`. The exact composition pairs and resource fingerprints are recorded in the [Step 24.8.3 acceptance report](../analysis/a2a-functional-completion-acceptance.md).
- **OU04:** The successor changes only the current composition and inherits membership. Historical snapshots, semantic assertions, receipts, acquisition evidence and governance records remain byte-equivalent to the verified archive.
- **OU05:** Verify the original installation and archive against their trusted source composition, and the proposed installation against the exact target composition and pinned ontology and SHACL closure. Unsupported pairs and unexpected fingerprints fail closed.
- **OU06:** Upgrade only through an explicit administrator-controlled, disposable staging installation. Ordinary startup still requires its accepted lock and never regenerates it from runtime resources.

## Consequences

The legacy `DurationEditionTransfer` entry point remains the offline successor-transfer tool. The original duration inventory stays byte-for-byte unchanged. Current 0.1 compositions need distinct, explicitly pinned duration targets because the approved interface extension is packaged in the current 0.2 ontology as well. A separate bounded current-duration inventory preserves that path; the interface inventory still contains exactly the five OU03 pairs. All inventories are consulted independently. A failed transfer cannot leave a valid store marker. The target lock in a disposable stage is provisional, and the installation is accepted only after source, target, archive, successor, semantic and application checks succeed. No historical assertions or snapshot identifiers are rewritten.
