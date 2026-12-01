# Step 18.3 cold-store evidence

All values below were read from N-Quads archives produced with Jena 5.5.0 and Thrift 0.23.0. The archive digest covers every quad, including original payloads, internal idempotency lookup records, and historical graph membership. The fixtures use only synthetic identities. Verification compares RDF across the whole dataset and separately checks payload digests and authenticated retries.

## banking

Store `96e50ac0-1af2-4a70-9b9e-2e29943a8d23`, composition `c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834`, archive SHA-256 `c8d4dc647ec0c2d25e9d128e422f153b115e5f6b0afaa7c759dc19711077ab3b`. Whole dataset: 1682 quads.

| Snapshot | Parent | Active and pinned graph membership |
|---|---|---|
| `7d9c10d2-40a7-4e28-aa85-53b158aee95d` | — | empty |
| `0471c2d5-3443-4134-95f3-5934c07b8777` | 7d9c10d2-40a7-4e28-aa85-53b158aee95d | active urn:karabakom:enterprise:assertions:providers |
| `d97d100a-8605-4a2e-91d3-ca0dc290ffcf` (head) | 0471c2d5-3443-4134-95f3-5934c07b8777 | active urn:karabakom:enterprise:assertions:fourth, active urn:karabakom:enterprise:assertions:providers |

| Named graph | Quads |
|---|---:|
| urn:karabakom:enterprise:assertions:fourth | 42 |
| urn:karabakom:enterprise:assertions:providers | 1611 |
| urn:karabakom:storage:index | 12 |
| urn:karabakom:storage:registration-inbox | 17 |

Revision links in enterprise assertions: aboutRevision × 19, commitsToContractRevision × 11, describedBySchemaRevision × 4, dialectVersion × 5, exposesOfferingRevision × 9, implementsContractRevision × 9, isVersionOf × 78, ownerRevision × 9, policyRevision × 14, protocolVersion × 9, providerVersion × 4, referencedOntologyVersionIRI × 3, resourceRevision × 1, reviewedRevision × 5, sourceRevision × 3, supersedesVersion × 10.

| Provider | Receipt | SHA-256 of original bytes | Key |
|---|---|---|---|
| banking | `93cd1ed7-72b4-4530-bee8-dbb2a86b9075` | `d86a6469448d720bcbd2fade24ad158d2f8970be8bb85e03b15f37bb00cf1ef1` | packaged |

## cross-domain

Store `84955617-0dc0-4039-86e0-c34998638ca1`, composition `d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74`, archive SHA-256 `4be020ff05daaab0f4d96049189e190bbfb908e15b1b0e6f8e6707e0a6f5a317`. Whole dataset: 752 quads.

| Snapshot | Parent | Active and pinned graph membership |
|---|---|---|
| `b1da908a-28e7-445a-879b-150a960c787a` | — | empty |
| `c4c1b81d-bd89-4afa-ba64-dfc1eb4c46a3` | b1da908a-28e7-445a-879b-150a960c787a | active urn:karabakom:enterprise:assertions:insurance, active urn:karabakom:enterprise:assertions:providers |
| `6bb8d0d9-806b-46b4-af03-b8cde23a4487` (head) | c4c1b81d-bd89-4afa-ba64-dfc1eb4c46a3 | active urn:karabakom:enterprise:assertions:fourth, active urn:karabakom:enterprise:assertions:insurance, active urn:karabakom:enterprise:assertions:providers |

| Named graph | Quads |
|---|---:|
| urn:karabakom:enterprise:assertions:fourth | 42 |
| urn:karabakom:enterprise:assertions:insurance | 248 |
| urn:karabakom:enterprise:assertions:providers | 414 |
| urn:karabakom:storage:index | 14 |
| urn:karabakom:storage:registration-inbox | 34 |

Revision links in enterprise assertions: aboutRevision × 2, commitsToContractRevision × 10, dialectVersion × 3, exposesOfferingRevision × 10, implementsContractRevision × 10, isVersionOf × 48, policyRevision × 2, protocolVersion × 10.

| Provider | Receipt | SHA-256 of original bytes | Key |
|---|---|---|---|
| insurance | `3deca08d-5851-4e30-b09b-ff75d5680722` | `049e33196ca2ddc564af6a40681d65849df7d15a5e967cefe0229f3bf13cdc61` | packaged |
| manufacturing | `cc9f787f-43ab-4c49-9b79-6737d2c9a20d` | `a88aa16ff48f8858d9996782b6a5db9a1c87890e2db198b6d8e9488d5b57c9d7` | packaged |

## insurance

Store `e3fe6695-accd-401a-8736-4abbce054235`, composition `264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31`, archive SHA-256 `19f0df09cf1894a8df1026a827e05ceb6e626f6d0ae406d4c4b0873c581a1b40`. Whole dataset: 572 quads.

| Snapshot | Parent | Active and pinned graph membership |
|---|---|---|
| `b93faa26-e2cc-46db-8bf8-8e7100a1ec6b` | — | empty |
| `6069d5ce-3fd6-49bd-bc1f-6411244778f4` | b93faa26-e2cc-46db-8bf8-8e7100a1ec6b | active urn:karabakom:enterprise:assertions:insurance, active urn:karabakom:enterprise:assertions:providers |
| `8df2858e-914d-4d2f-9ca0-f7c916cfadde` (head) | 6069d5ce-3fd6-49bd-bc1f-6411244778f4 | active urn:karabakom:enterprise:assertions:fourth, active urn:karabakom:enterprise:assertions:insurance, active urn:karabakom:enterprise:assertions:providers |

| Named graph | Quads |
|---|---:|
| urn:karabakom:enterprise:assertions:fourth | 42 |
| urn:karabakom:enterprise:assertions:insurance | 248 |
| urn:karabakom:enterprise:assertions:providers | 251 |
| urn:karabakom:storage:index | 14 |
| urn:karabakom:storage:registration-inbox | 17 |

Revision links in enterprise assertions: aboutRevision × 2, commitsToContractRevision × 8, dialectVersion × 2, exposesOfferingRevision × 8, implementsContractRevision × 8, isVersionOf × 39, policyRevision × 2, protocolVersion × 8.

| Provider | Receipt | SHA-256 of original bytes | Key |
|---|---|---|---|
| insurance | `056e225b-19fc-4d4c-9dd1-5176bfb0ed0c` | `049e33196ca2ddc564af6a40681d65849df7d15a5e967cefe0229f3bf13cdc61` | packaged |

## karabakom.example

Store `bc054707-3343-48af-ad33-12642aeeff27`, composition `6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4`, archive SHA-256 `f51fdeb2dee2b4c11b25890ea0d4124f0ef27412a628b43e018ddef5d06b8c9e`. Whole dataset: 373 quads.

| Snapshot | Parent | Active and pinned graph membership |
|---|---|---|
| `8ebd5777-da8a-490f-8818-5a6011400907` | — | empty |
| `f27cab29-5b82-4edf-b3bb-5d86aae389a1` | 8ebd5777-da8a-490f-8818-5a6011400907 | active urn:karabakom:enterprise:assertions:providers |
| `712092a9-e2f3-495d-af03-50f5cdd6dc4f` (head) | f27cab29-5b82-4edf-b3bb-5d86aae389a1 | active urn:karabakom:enterprise:assertions:fourth, active urn:karabakom:enterprise:assertions:providers |

| Named graph | Quads |
|---|---:|
| urn:karabakom:enterprise:assertions:fourth | 42 |
| urn:karabakom:enterprise:assertions:providers | 251 |
| urn:karabakom:storage:index | 12 |
| urn:karabakom:storage:registration-inbox | 68 |

Revision links in enterprise assertions: aboutRevision × 1, commitsToContractRevision × 4, dialectVersion × 1, exposesOfferingRevision × 4, implementsContractRevision × 4, isVersionOf × 22, policyRevision × 1, protocolVersion × 4.

| Provider | Receipt | SHA-256 of original bytes | Key |
|---|---|---|---|
| fourth | `346aa1fe-d0a2-40f2-9ae7-3087758ec859` | `93a1aebf0d5c209f4cfc26900325b156e7ecd98639b40e874659e1dbc4cdf2a5` | packaged |
| native | `81abc24f-eb42-41ae-9f22-c87a4f19315b` | `f9d4fe4d86b86b3b17e376d1db0cc7892ca7f1f612e3c5a036319068dd073c94` | packaged |
| third | `d6bdb3a2-b567-4e40-aa7c-6c01e666a2e8` | `29e46db7dca575be8bc182fc094a7df79dbc57c234b45c959babcadc468347df` | packaged |
| second | `f9e4a8dc-78cd-4c50-add2-6c80f80abc00` | `b2cffd3001f3eb42b25f17942c4632b4a6e9cf56b9769f9bfcf48bb363133605` | packaged |

## manufacturing

Store `021b0efe-9e8d-477a-ba72-7f0eb626016c`, composition `43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a`, archive SHA-256 `ec7fa197190db4cf7d76c55050b71e2586a1e3e76acb1ab881a35969a570f2c7`. Whole dataset: 485 quads.

| Snapshot | Parent | Active and pinned graph membership |
|---|---|---|
| `437df743-97cc-4e6b-8776-9ca4778d10c3` | — | empty |
| `0d660b87-33ee-42a1-aa14-0b3fb2212ce5` | 437df743-97cc-4e6b-8776-9ca4778d10c3 | active urn:karabakom:enterprise:assertions:providers |
| `525b5a69-b756-44bd-beb5-10615ab7fec5` (head) | 0d660b87-33ee-42a1-aa14-0b3fb2212ce5 | active urn:karabakom:enterprise:assertions:fourth, active urn:karabakom:enterprise:assertions:providers |

| Named graph | Quads |
|---|---:|
| urn:karabakom:enterprise:assertions:fourth | 42 |
| urn:karabakom:enterprise:assertions:providers | 414 |
| urn:karabakom:storage:index | 12 |
| urn:karabakom:storage:registration-inbox | 17 |

Revision links in enterprise assertions: aboutRevision × 1, commitsToContractRevision × 6, dialectVersion × 2, exposesOfferingRevision × 6, implementsContractRevision × 6, isVersionOf × 31, policyRevision × 1, protocolVersion × 6.

| Provider | Receipt | SHA-256 of original bytes | Key |
|---|---|---|---|
| manufacturing | `658f68d8-4e67-43db-9f24-a6723e256d46` | `a88aa16ff48f8858d9996782b6a5db9a1c87890e2db198b6d8e9488d5b57c9d7` | packaged |
