# AI credential custody and cold recovery

Use a dedicated runtime account, trusted host and isolated directories. The
core works keyless. For immediate online credential management enroll once
before serving traffic. No administrator password or TLS key is reused.
Only the offline operator controls key provisioning and recovery.

## Preparation and upgrade

After Setup apply, create three distinct absolute directories outside the
installation, TDB2, logs and their backup trees. Use operator-controlled
ancestors without links, POSIX 0700 directories, 0600 files and a stable
owner matching the runtime. On Windows use the dedicated owner alone, with
inheritable access for that owner and no inherited grants to other users.
Verify effective permissions and absence of additional links independently.
Java cannot guarantee Windows directory fsync or detect NTFS hard links.
Use protected Linux volumes when those guarantees are required.

Use the distribution Java classpath and add both JVM options before the main
class for Setup, maintenance and Server. Here /keys and /checkpoints represent
the first two private directories. /escrow is a temporary separate protected
restore location available only during maintenance.

```sh
java -Dkarabakom.ai.keys=/keys -Dkarabakom.ai.checkpoints=/checkpoints \
  -cp 'lib/*' org.karabakom.setup.Setup prepare-ai --config-dir /installation
```

Record the returned public epoch UUID. The command creates a new random key
under that name, never overwriting or selecting an existing key. It cannot
enable AI by itself. Protect an independent offline escrow copy, restore it
into /escrow/EPOCH and verify the custody inventory. Replace EPOCH below with
the actual identifier. Do not copy key contents through a terminal. On a
fresh installation complete standard StoreInitialization once. On a populated
installation **skip StoreInitialization**, stop the owner and use the existing
verified installation directly.

```sh
java -Dkarabakom.ai.keys=/keys -Dkarabakom.ai.checkpoints=/checkpoints \
  -cp 'lib/*' org.karabakom.persistence.AiCustody initialize /installation EPOCH /escrow/EPOCH
```

Require successful sealing, protected /checkpoints/clean and the matching
`.ivs` allocation ledger before starting the sole Server owner. The escrow
copy is compared with the key file before commit. Remove the escrow mount.
Keep AI grants independent. Before any online write, the running owner consumes
the clean marker, matching the database marker, provider state digest, epoch,
key fingerprint and nonce history. Each credential gets an independent AES-256
data key. Its authenticated payload and key wrap bind the installation and
target. The separate nonce ledger retains burned allocations even on abort.
Rotate before 999,999 allocations per epoch. Memory erasure is best effort.
Protect JVM diagnostics, temporary storage and crash dumps accordingly.

## Docker and Compose

Use the same Java commands through one-shot containers with the distribution
classpath /opt/karabakom/lib/* and entrypoint java. Provision separate named
volumes for /installation, /keys, /checkpoints and a temporary restored escrow.
Set ownership to 10001:10001 and mode 0700 on each empty volume before use.
The non-root Server mounts installation and checkpoints writable and keys
read-only. Preserve existing JVM options when adding the two path properties.
Use matching paths for every maintenance command. Never bake material into
images or credentials into descriptors. Never remove installation volumes.
Drain and allow full graceful shutdown, verify the clean marker, then recreate
with those same volumes and only one owner. A forced stop triggers recovery.

The isolated [Compose regression](../tests/packaging/verify-ai-recreation.py)
requires JDK 27, the packaged Server jar and its lib directory
and a local matching Karabakom runtime image. Run
`python tests/packaging/verify-ai-recreation.py IMAGE`. It mounts packaged
jars read-only, uses an internal Compose network with no external route,
exercises a private TLS simulator on two new
owner containers and removes only its unique disposable project volumes.
It tests the packaged administrative service and custody across recreation,
excluding the inbound HTTP listener and image assembly. The ephemeral network
must reuse its sole container address or the destination grant will change.

## Rotation, snapshots and failure

Stop cleanly, prepare and escrow a fresh epoch, repeat the maintenance
command with `rotate` instead of `initialize`. Every existing envelope must
authenticate before rewrap. Keep both keys through verified restart and
retain old escrow only for corresponding retained snapshots. Replace issuer
credentials separately on compromise. Offline epoch transitions record the
operation, operator role, time and epoch in the private custody graph.

Take cold snapshots after quiescence and seal. Include the verified installation,
private database, provider state, audit and quotas. Keep an independently
protected integrity manifest with hashes, installation identity, current
epoch, operator policies and revocation history. Keep checkpoints and keys
separate. Never roll back checkpoint storage alongside data. Simultaneous
rollback cannot be detected locally.

On missing, corrupt or inconsistent material, block egress, isolate the owner
and reconcile the last committed epoch, grants, revocations and unknown spend.
Do not rerun initialization or reuse an abandoned prepared epoch. Missing keys
are never regenerated. If only a key file was lost and state and checkpoint
remain current, restore the verified exact file from escrow. Otherwise stop
and fence the source, verify the restored data and archive any stale external
clean marker separately. Preserve ledger history. Prepare and escrow a fresh
epoch. For an enrolled installation use `recover` in the maintenance command.
Recovery changes the installation binding, clears activation and removes
**all** stored credentials and test evidence. Revoke upstream keys, invalidate
sessions, review grants, reconcile spend and explicitly rebind, test and
activate before use. Loss of all key copies permanently destroys access to
the corresponding secrets. Stop and investigate any uncertain maintenance
outcome before retrying. Never start a restored snapshot as a normal restart.

## Manufacturing · deferred first enrollment before D34.1.H

The D34.1.G demonstration is explicitly keyless. Keep the provider list
empty, with no credential or active selection. List, preset and audit reads
are available and generate events. An empty list does not establish custody
readiness. Do not prepare a key on a live Server, use the login password as
a key, add an unverified grant, or treat a second Docker volume on the same
host as independent offline escrow.

1. Schedule an exclusive maintenance window with the custodian. Approve an
   independently protected offline destination and recovery custodian first.
   Record installation identity, running image digest, Compose project and
   overrides. Stop the renewable client and all writers gracefully. Make
   and test a fresh cold backup as described in the
   [upgrade procedure](platform-deployment.md#upgrading-an-existing-studio-demonstration).
   Confirm no prior custody history, protected epoch or interrupted
   enrollment exists. Stop for reconciliation if any is found.
2. Provision the three separate locations from [Preparation and upgrade](#preparation-and-upgrade).
   Use the same qualified image and runtime UID as the Server, no network,
   an exclusive installation mount and the Docker classpath above. Run the
   displayed Setup prepare-ai command once against the existing installation.
   Skip StoreInitialization and administrator initialization. Record only the
   public epoch and its association with the installation.
3. Have the custodian transfer the epoch file to independent offline custody
   using the approved protected backup mechanism. Verify inventory and
   recover from the offline copy into the separate temporary restore mount.
   Do not display, log, paste or embed material in Compose, shell arguments
   or evidence. If transfer or restore cannot be verified, stop before
   enrollment. Preserve all partial state for operator reconciliation.
4. With the owner still stopped run the AiCustody initialize command above
   using that epoch and restored file path. Verify successful sealing,
   checkpoint and ledger. Remove temporary escrow access. Record the
   protected mount mapping and preserve all existing JVM options, TLS and
   identity settings. Start one Server with read-only keys and writable
   checkpoints. Verify a graceful stop and sealed checkpoint before restart.
   Recheck Registry, approvals, exceptions, leases, authentication and empty
   AI state. Take a new compatible protected backup under the recovery rules.
5. Keep network grants absent until separate authorization. Before any Luna
   test, independently establish protocol, model, privacy classification,
   explicit diagnostic permission, authentication, CA and optional client identity, approved DNS
   scope and egress controls using the [grant specification](ai-transport.md).
   Obtain D34.1.H approval before creating a configuration or contacting the
   endpoint. Enroll credentials only through the write-only administrator
   flow after checking the exact saved binding. Never assume compatibility.
