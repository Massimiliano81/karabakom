# R2.5 — Cold backup and isolated restore

25 December 2026 · Accepted with limitations at `c1c99e1500cf9ecd053237c3d082e2730cd2ff74`. All outstanding checks remain required. · [Roadmap](../../ROADMAP.md#r25--cold-backup-and-isolated-restore) · [Operator guide](../platform-deployment.md#cold-backup-and-isolated-restore)

The maintainer accepted [R2.4](r2-4-first-start.md) with its outstanding checks. This increment supports offline, same-version recovery of a self-contained Linux installation with a local db directory. No change to normal startup, semantic decisions, authorization, AI or the storage format. The existing upgrade export and reload procedure remains separate.

## Level 2 evidence

- Compiled Setup with Java 27 and updated its JAR in a disposable copy of the staged runtime. All 40 Setup tests passed. Python packaging discovery passed 17 tests, including six simulated Docker recovery checks.
- Ran ColdCopyCheck against the updated JAR. A real TDB2 store retained a synthetic user's identity and registration timestamp after closing, copying, restoring and reopening. Busy storage, pending password delivery, symbolic and hard links, occupied destinations, an incorrect digest and a modified lock file were refused. Failed digest checks left the target empty.
- Invoked the Java CLI independently. A competing process holding the store lock blocked backup. Limiting output file size to 128 KiB interrupted a copy with a failure exit and no success digest. A clean backup and restore returned identical digests. Sparse files expanded on copy. This controlled write failure does not qualify physical storage failure.
- Reviewed the changed paths and commands. The helper does not automatically stop, replace or activate a registry. Hashing and copying require several full reads. The operator must prevent concurrent changes and protect the independent digest. Only trusted, private installation trees are supported.

Reproduce from the repository root on Linux after staging the updated distribution. Set PAYLOAD to the directory containing lib.

```sh
umask 077
WORK=$(mktemp -d)
javac --release 27 -proc:none -cp "$PAYLOAD/lib/*" -d "$WORK" tests/packaging/ColdCopyCheck.java
java -cp "$WORK:$PAYLOAD/lib/*" org.karabakom.setup.ColdCopyCheck "$WORK"
python3 -m unittest discover -s tests/packaging -p 'test_*.py'
```

## Outstanding before release

Genuine physical fault and recovery on disposable storage remain **NOT_RUN**. Run the full build, rebuilt Docker image and volume checks, independent review, authenticated recovery of a populated four-origin registry including grants, receipts, decisions, revocations and discovery, and the final candidate rehearsal. Windows host permissions and Docker Desktop remain unqualified. No live cutover, release or merge.
