# SPDX-License-Identifier: Apache-2.0
"""Generate timing-only source copies in a new directory outside the reactor."""
from pathlib import Path
import sys

out = Path(sys.argv[1])
out.mkdir()
root = Path("libraries")
registry = root / "karabakom-registry/src/main/java/org/karabakom/registry"
fixture = root / "karabakom-server/src/test/java/org/karabakom/registry"
timer = "org.karabakom.registry.Timing"


def copy(path, substitutions):
    source = path.read_text(encoding="utf-8")
    for needle, replacement in substitutions:
        if source.count(needle) != 1:
            raise ValueError(f"{path.name} changed near {needle[:50]}")
        source = source.replace(needle, replacement)
    (out / path.name).write_text(source, encoding="utf-8")


def measure(statement, name):
    return statement, f'try (var measured = new {timer}("{name}")) {{ {statement} }}'


def method(path, start, name):
    source = path.read_text(encoding="utf-8")
    first = source.index("{", source.index(start))
    last = source.index("\n    }", first)
    return measure(source[first+1:last], name)


if sys.argv[2:] == ["shared"]:
    # Keep the large synthetic graph confined to the qualification visitor.
    # Ordinary consultation uses the installed vocabulary and the same TDB2 owner.
    copy(fixture / "RegistryTest.java", [
        ("long simulatedDelay;", "long simulatedDelay; Runnable readProbe;"),
        ("if (jobs != null) registry.isolatedAssistance(jobs);", """
                    if (jobs != null) registry.isolatedAssistance(jobs);
                    var verifier = configuredVerifier(directory.resolve("karabakom.yaml"));
                    var reader = verifier.authenticate(issueHuman(key,"reviewer","independent-reviewer",
                            "registry:read"),UUID.randomUUID());
                    var operator = verifier.authenticate(issue(key,"reviewer","registry:read"),UUID.randomUUID());
                    var searcher = verifier.authenticate(issue(key,"search","discovery:read describe:read"),UUID.randomUUID());
                    var current = new java.util.concurrent.atomic.AtomicReference<Tdb2KnowledgeStore>();
                    service.attach((RegistrationService.ManagementFactory)(security,store,owners) -> {
                        current.set((Tdb2KnowledgeStore)store);
                        return registry;
                    });
                    var sharedStore = current.get();
                    var assignments = installation.registrationAssignments();
                    var view = SemanticRegistry.fromStorage(verifier,sharedStore,assignments);
                    try (var runtime = new org.karabakom.runtime.RuntimeRegistry(sharedStore,verifier,assignments,
                            new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                        var discovery = new org.karabakom.discovery.DiscoveryService(sharedStore,verifier,runtime,
                                assignments,installation.discoveryPolicy().orElseThrow(),view);
                        readProbe = () -> {
                            try (var sample = new Timing("registry")) {
                                view.execute(operator,Operation.READ,null,null,UUID.randomUUID());
                            }
                            for (String queue : List.of("pending","triage")) {
                                try (var sample = new Timing(queue)) {
                                    view.approvals(reader,queue.equals("pending") ? Map.of() : Map.of("queue",queue),
                                            UUID.randomUUID(),new ProviderReadBudget());
                                }
                            }
                            try (var sample = new Timing("search")) {
                                var result = discovery.search(searcher,new org.karabakom.discovery.DiscoveryService.Request(
                                        composition,capability.iri(),16,List.of(),List.of(),Set.of(),true,null),UUID.randomUUID());
                                assertTrue(result.compatible().isEmpty());
                                assertTrue(result.conditional().isEmpty());
                            }
                        };
                    """),
        ('(System.nanoTime()-retry)/1e6);', '(System.nanoTime()-retry)/1e6); } Timing.report("shared");'),
    ])
    copy(Path("tests/d34j/ListenerScale.java"), [
        ("store.current();", "store.current(); test.readProbe.run();"),
        ("var fixture = new RegistryTest();", 'if (args.length == 2) { register(Integer.parseInt(args[1]),"MCP"); return; } var fixture = new RegistryTest();'),
    ])
    sys.exit(0)


if sys.argv[2:] == ["workers"]:
    # Run the existing worker saturation test beside the same ordinary service probes.
    # Separate test artifacts avoid introducing a registry test dependency into the server.
    copy(root / "karabakom-registry/src/test/java/org/karabakom/registry/HybridMatchingTest.java", [
        ("void inferenceLoad(@org.junit.jupiter.api.io.TempDir java.nio.file.Path directory)",
         "void inferenceLoad(java.nio.file.Path directory, int n)"),
        ("for (int n : List.of(1,2,5,10)) measure(db,n);", "measure(db,n);"),
    ])
    copy(Path("tests/d34j/ListenerScale.java"), [
        ('if (count > 0) for (String origin : List.of("MCP","A2A"))', 'if (count > 0)'),
        ('register(count,origin);', 'new HybridMatchingTest().inferenceLoad(Files.createTempDirectory(root,"load"),count);'),
        ('new int[]{0,1000,5000,10000,50000,99000}', 'new int[]{0,1,2,5,10}'),
    ])
    sys.exit(0)


db = root / "karabakom-persistence/src/main/java/org/karabakom/persistence/Tdb2KnowledgeStore.java"
security = root / "karabakom-security/src/main/java/org/karabakom/security/ResourceServer.java"
copy(db, [
    measure("dataset.begin(write ? ReadWrite.WRITE : ReadWrite.READ);", "begin"),
    ("if (write) {\n            try {\n                if (!writers.tryAcquire",
     f'if (write) {{\n            try (var measured = new {timer}("writerAdmission")) {{\n                if (!writers.tryAcquire'),
    measure("result = work.get();\n                  if (providerBudget != null) providerBudget.checkpoint();", "transactionBody"),
    measure("dataset.commit();\n                    committed = true;", "commit"),
])
copy(security, [
    method(security, "public void govern(Principal caller, Operation operation, Set<String> resources,", "govern"),
    method(security, "public Optional<String> provider(Principal principal", "provider"),
])
copy(registry / "EnglishCatalogAssessment.java", [
    measure("decisions.add(DeterministicMatching.match(index, input, deadline, retrievalNanos, null));", "english"),
])
candidates = registry / "SemanticCandidates.java"
copy(candidates, [
    method(candidates, "static Gap retrieve(", "retrieve"),
    method(candidates, "static void validate(", "validate"),
])
copy(registry / "SemanticJobs.java", [
    ("var task = new Job(receipt,base,() -> {",
     'var waiting = new Timing("queue"); var task = new Job(receipt,base,() -> { waiting.close();'),
])
copy(fixture / "RegistryTest.java", [
    ("                    long start = System.nanoTime();", '                    Timing.report("setup"); long start = System.nanoTime();'),
    ("                        awaitAssisted(jobs,id);", '                        awaitAssisted(jobs,id); Timing.report("first");'),
    ("(System.nanoTime()-retry)/1e6);", '(System.nanoTime()-retry)/1e6); Timing.report("retry");'),
    ("long replayStart = System.nanoTime();", 'Timing.report("restartAndReview"); long replayStart = System.nanoTime();'),
    ("(System.nanoTime()-replayStart)/1e6);", '(System.nanoTime()-replayStart)/1e6); Timing.report("confirmed");'),
])
copy(Path("tests/d34j/ListenerScale.java"), [
    ("var fixture = new RegistryTest();", 'if (args.length == 2) { register(Integer.parseInt(args[1]),"MCP"); return; } var fixture = new RegistryTest();'),
])
