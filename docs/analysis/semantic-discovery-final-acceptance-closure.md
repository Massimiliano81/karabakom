# Step 22.8.1 — Final acceptance closure

**Decision.** Acceptance failed the raw index gate in the isolated checkout. The retained functional evidence passed verification. The active roadmap remains open.

## Original failure

Step 22.8 entered with index SHA-256 `92fd0d8ad13787435d8fc809fde5f58e6aa8bb6d0ab83dbf2b4dfb9480246d3e` and ended with `13be1d62bae327df4922adaf6b152b2ebc09d511904891dd5e1e797fd5f4c030`. Its 768 staged entries matched HEAD, but the file bytes changed. The writer was never identified. The original FAIL report remains byte-identical at SHA-256 `b6bf7df0c1ce5e9d8925f6234f9bb021967c5be2c57cd7f2ca67d63185e9c9a6`. [Step 22.8, section 26](semantic-discovery-final-acceptance.md#26-remaining-mandatory-blockers)

## Functional evidence and identity

All 22 evidence files listed in section 25 matched their published SHA-256 digests, including the preliminary failed packaged log. The separately published digest for `source.json` also matched. The evidence directory is `%TEMP%/karabakom228-7yeogjyo`. [Step 22.8 evidence inventory](semantic-discovery-final-acceptance.md)

| Evidence | Closure check | Executable result reused |
|---|---|---|
| Qualified source | Same HEAD plus exactly the 12 paths in `source.json` (SHA-256 `52aba26a2f6389a41107cef8bfa04a6eaa09095a5d9b7b45f09de9678ce6c182`). All 12 matched before the roadmap edit. The historical report was the sole additional path. | Production code, banking test and fixture, sector consumer and packaging drivers correspond to the qualified implementation. |
| Maven | Read Surefire XML and matched all class/name pairs to `final-tests.json`, including every baseline identity in `entry-tests.json`. Checked suite failure, error and skip counts and the reactor success record. | 659 distinct tests passed, including all 658 baseline cases. |
| Packaged artifacts | All 22 reactor JARs matched `build.json`, including both ontology editions. Discovery SHA-256 `88d07756fd1e69876b84734a2b27c41994f6036ab50d61df4411eba909e02a2d`. External jars on the Discovery test classpath, after applying the harness test-library exclusions and accounting for reactor jars, matched all 35 names and digests in `runtime.json`. | Same artifacts and dependencies as the final packaged execution. |
| Packaged HTTPS | Verified `final-packaged.log` and its zero exit record, and the supplemental combined mapping log and exit record. | Native, banking, insurance, manufacturing and combined installations. The unchanged request moved from three live bindings to four and the client authenticated directly to the fourth provider. The gold set returned one compatible result among five. All five authority traces recorded 0, 0, 1, 0. |
| Ontology | Matched each named previous/current pair in section 20 to its DURATION_COMPOSITION record in the final packaged log. Both edition probe logs matched their digests. | All 13 transitions and both qualified editions preserved. |
| Historical recovery | Matched the final recovery log digest and zero exit record, all five archive SHA-256 values in section 21 and all 316 original file digests in `legacy-source.json`. | Reopen and fresh-store restore qualified for each of the five historical installations. |

## New repository baseline and preservation

The entry checkout and private copy were on `main` at `1c112141072d2dadeeb2a23bf43139161847ce2c`. The copy was made directly under `%TEMP%/karabakom2281-closure-a/checkout` with a separate Git directory, object files and index, outside the IDE workspace. No linked worktree, checkout command or index reconstruction was involved. All 768 tracked paths and three nonignored untracked paths were copied byte for byte. Status, logical entries and the per-path SHA-256 map matched across the two directories at entry. The entry had ten unstaged tracked edits and an empty staged diff. The three untracked files were the historical FAIL report, banking-contracts.ttl and sector_contracts.py.

| Index SHA-256 | Entry | Final |
|---|---|---|
| User checkout | `13be1d62bae327df4922adaf6b152b2ebc09d511904891dd5e1e797fd5f4c030` | `13be1d62bae327df4922adaf6b152b2ebc09d511904891dd5e1e797fd5f4c030` |
| Isolated checkout | `13be1d62bae327df4922adaf6b152b2ebc09d511904891dd5e1e797fd5f4c030` | `2a5dfc576c89559250b6881c0525d9c1cbe6112f389c9da82fb3bf5f181030a8` |

## Inspection controls and observed mutation

PowerShell set `GIT_OPTIONAL_LOCKS=0` and `PYTHONDONTWRITEBYTECODE=1`. Python ran with `-B`. The private checkout used a separately copied Git directory outside the IDE workspace. Every Git inspection used `--no-optional-locks -c core.fsmonitor=false -c core.untrackedCache=false`. The wrapper hashed each existing checkout index immediately before and after each Git process.

The isolated worktree held a candidate roadmap edit and draft report. Its index still matched entry immediately before the unstaged `git diff --check`. Immediately afterward, the wrapper detected the different isolated fingerprint above and stopped delivery. This identifies the command interval. No independent process trace identifies the writer. The user checkout retained its entry fingerprint. The candidate roadmap and PASS draft were never delivered.

Subsequent diagnostic Git commands also supplied `-c diff.autoRefreshIndex=false` and checked both raw hashes before and after each command. Staged and unstaged whitespace checks then exited zero in both directories. Neither raw fingerprint changed again. The diagnostic comparison retained the original entry measurement as the acceptance criterion.

## Logical staging and protected content

In both directories, `ls-files --stage` returned exactly the entry listing, including all 768 paths, modes, stages and blob IDs. Each tuple matched the recursive HEAD tree. Both cached raw diffs were empty. All 400 protected content fingerprints matched at entry and final inspection. The unchanged historical FAIL report was checked separately.

The closure evidence is under `%TEMP%/karabakom2281-closure-a`. Its `entry.json` (SHA-256 `6bdcadba1cf85e52db023765269f414027e89e9fc734e1d8afa38029ff6213ab`) contains the full status, staged tuples and 771 entry file hashes. The wrapper journal is `inspections.jsonl`. Its final successful row precedes the failed assertion. The observed mismatch is recorded above and the subsequent command hashes are in `diagnostics.jsonl`. The changed private index was retained as observed.

## Checks, hygiene and delivery

The new checks compared manifests, executable records, source and artifact identities, Git entries, raw indexes, content and whitespace. The complete Maven reactor, packaged HTTPS suite and five historical recoveries supplied reused evidence. No functional rerun was required.

The packaging runner still calls the sector consumer and the combined review uses the qualification driver. No task-owned utility was obsolete. Historical reports, ADRs, licenses, immutable digests and both ontology editions were preserved. The sole delivered file is this report. All pre-existing tracked and nonignored untracked files in the user checkout retained their entry hashes, including the active roadmap.

## Remaining mandatory blocker

Byte-for-byte preservation of the isolated index failed. Logical staging and the original checkout passed their comparisons. Step 23 remains pending.

FAIL — First functional Semantic Discovery milestone acceptance criteria remain unresolved.
