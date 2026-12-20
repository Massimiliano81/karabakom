# Coding standards

## Simplicity First

Apply KISS, YAGNI and Reuse First to design, implementation and review. Identify the concrete release requirement and whether an existing component can satisfy it. Defer additions that can safely wait. Justify long-term maintenance and operational costs against the requirement while preserving security, semantic correctness, governance and persistence integrity. [Repository guidance](../../AGENTS.md#simplicity-first)

## Code quality

- Keep changes small, focused and independently reviewable. Preserve module responsibilities and dependency direction. Put domain behavior in its owning module or distribution.
- Apply SOLID principles where they protect a real contract. Separate responsibilities that change independently, preserve substitutability and keep consumer interfaces narrow. Introduce an abstraction when a concrete caller, boundary or variation justifies it.
- Reuse existing components when their behavior fits. Prefer readable control flow, descriptive names and explicit inputs. Preserve deterministic results, ordering and identities wherever the supported contract requires them.
- Preserve supported public APIs and observable contracts, including failure behavior, serialized representations and external consumers. An intentional incompatibility requires an explicit decision, documented transition and impact-based verification.
- Define who owns and closes each resource. Handle partial failure, cancellation and retries where supported. Propagate actionable errors without leaking sensitive information. For shared state, document concurrency guarantees and protect lifecycle transitions and invariants under concurrent access.
- Justify each added dependency against existing capabilities. Review its provenance, license and attribution obligations, security exposure and transitive or packaged footprint. Preserve third-party artifacts' original licenses and required notices.
- Treat external input and provider assertions according to their trust boundary. Validate inputs and enforce authorization at the protected operation with least privilege. Keep credentials out of sources, logs, examples and evidence.
- Preserve unrelated working-tree changes. Git operations that change repository state, including staging, committing, switching branches and pushing, and changes to external repositories or pull requests require authorization.

## Logical Git index integrity

For read-only inspection, set `GIT_OPTIONAL_LOCKS=0` and use applicable no-optional-locks options. Preserve HEAD, branch identity, logical index entry paths, object IDs, modes, stages and flags, staged inventory and pre-existing working-tree changes. Run `git diff --check` on the task diff. Do not stage, commit, reset, switch branches or push without authorization. Physical Git index bytes and metadata are not qualification criteria.

## Environment inspection

During preflight, builds and diagnostics, never dump the environment or enumerate variables using wildcard or prefix filters. Query only exact variable names required for the operation. When checking for an override, report only whether it is set. Never disclose credential values, even partially, in commands, tool output, transcripts, logs, files or qualification evidence. Prevent disclosure before output is captured.

## Projection equivalence

Apply [ADR 0033](../adr/0033-studio-bounded-read-architecture.md#decision) to every Studio projection. Test the lightweight and authoritative reads with the same grants, snapshot, filters and stable lease evidence. Compare exact identities across complete cursor traversals, including denied candidates and page boundaries. Check publication and lease state independently, and verify historical links against both authorized endpoints. A faster read that changes represented meaning or membership is a defect. Never fill missing public information from a private governance view.

## Java and documentation

Native Java source files must begin with a comment containing `SPDX-License-Identifier: Apache-2.0`. Native Java classes must have substantive English class-level Javadoc describing responsibilities, behavior and relevant limitations. Document public APIs in English, including ownership, errors and constraints where relevant. Comments should explain non-obvious decisions.

Keep documentation aligned with the implementation. Create or update an ADR when a change establishes or revises an architectural decision.

## Code hygiene

Review the affected paths before completion. Remove dead code introduced or exposed by the change, obsolete workarounds and refactoring remnants. Eliminate unnecessary duplication. Remove unused imports, methods, classes, configuration and dependencies when the evidence justifies removal.

Before deleting an apparently unused component, check indirect use through reflection, service providers, configuration, RDF resources, packaging and external consumers. A missing source reference alone is insufficient. Preserve supported entry points.

Review affected documentation and update or remove obsolete operational instructions. Preserve historical ADRs and qualification evidence. Keep cleanup within the change's scope and defer unrelated general refactoring.
