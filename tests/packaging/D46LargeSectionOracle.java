// SPDX-License-Identifier: Apache-2.0
import com.google.gson.Gson;
import com.nimbusds.jose.jwk.JWKSet;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.karabakom.persistence.ProviderReadBudget;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registry.ProviderRegistry;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** Qualified source projection oracle for a disposable many-binding Native offering. */
public final class D46LargeSectionOracle {
    private static final String PROVIDER="large-section-service";
    private static final String REVISION="urn:fixture:large:offer11";
    private static final Gson JSON=new Gson();
    private D46LargeSectionOracle() {}

    private static String contractKey(ProviderRegistry.Contract item) {
        return item.contractIri()+"\u0000"+item.contractRevisionIri()+"\u0000"+item.bindingRevisionIri();
    }
    private static String contractKey(ProviderRegistry.ContractIdentity item) {
        return item.contractIri()+"\u0000"+item.contractRevisionIri()+"\u0000"+item.bindingRevisionIri();
    }
    private static String mappingKey(ProviderRegistry.Mapping item) {
        return item.evidenceId()+"\u0000"+item.category()+"\u0000"
                +JSON.toJson(item.targetSelector())+"\u0000"+item.targetIri()+"\u0000"+item.edition();
    }

    private static void verify(ProviderRegistry reader,ResourceServer.Principal caller) {
        var correlation=UUID.randomUUID();
        var full=reader.read(caller,PROVIDER,Optional.empty(),false,false,correlation,
                new ProviderReadBudget()).providers().get(PROVIDER);
        if (full==null) throw new AssertionError("Governed provider is not visible");
        System.out.println("D46_LARGE_AUTHORIZED capabilities="+full.capabilities().stream()
                .map(ProviderRegistry.Capability::offeringRevisionIri).toList()+" contracts="
                +full.contracts().size()+" mappings="+full.semanticMapping().size()
                +" state="+full.summary().publicationState());
        System.out.println("D46_LARGE_LIGHT capabilities="+reader.lightCapabilityPage(caller,PROVIDER,null,
                16,null,correlation,new ProviderReadBudget()).items().stream()
                .map(ProviderRegistry.CapabilityIdentity::offeringRevisionIri).toList());
        var expectedContracts=full.contracts().stream().filter(item -> item.bindingRevisionIri()!=null
                && (item.bindingRevisionIri().equals("urn:fixture:large:binding11")
                || item.bindingRevisionIri().startsWith("urn:fixture:large:bindingRevision")))
                .map(D46LargeSectionOracle::contractKey).sorted().toList();
        var expectedMappings=full.semanticMapping().stream().filter(item ->
                REVISION.equals(item.offeringRevisionIri())).map(D46LargeSectionOracle::mappingKey)
                .sorted().toList();
        if (expectedContracts.size()<17 || expectedMappings.size()<33)
            throw new AssertionError("Large authoritative section is too small: contracts="
                    +expectedContracts.size()+" mappings="+expectedMappings.size());
        traverse(reader,caller,"CONTRACT",8,expectedContracts,correlation,false);
        traverse(reader,caller,"CONTRACT",16,expectedContracts,correlation,false);
        traverse(reader,caller,"MAPPING",8,expectedMappings,correlation,false);
        traverse(reader,caller,"MAPPING",16,expectedMappings,correlation,false);
        var first=reader.lightSectionPage(caller,PROVIDER,REVISION,"MAPPING",null,8,null,"en",
                correlation,new ProviderReadBudget());
        if (first.next()==null || first.items().size()!=8)
            throw new AssertionError("Expected full first mapping page and continuation");
        try {
            reader.lightSectionPage(caller,PROVIDER,REVISION,"MAPPING",first.next(),8,
                    UUID.randomUUID(),"en",correlation,new ProviderReadBudget());
            throw new AssertionError("Stale head was accepted");
        } catch (IllegalStateException expected) {
            if (!"PROVIDER_READ_UNAVAILABLE".equals(expected.getMessage())) throw expected;
        }
        var resumed=reader.lightSectionPage(caller,PROVIDER,REVISION,"MAPPING",first.next(),8,
                first.snapshot(),"en",correlation,new ProviderReadBudget());
        if (!first.snapshot().equals(resumed.snapshot()))
            throw new AssertionError("Cursor resumed at another snapshot");
        try {
            reader.lightSectionPage(caller,PROVIDER,REVISION,"MAPPING",null,17,null,"en",
                    correlation,new ProviderReadBudget());
            throw new AssertionError("Oversize page was accepted");
        } catch (IllegalArgumentException expected) {
            if (!"MALFORMED_REQUEST".equals(expected.getMessage())) throw expected;
        }
        System.out.println("D46_LARGE_CURSOR revision=true snapshot=true staleHeadDenied=true sizeLimit=true");
    }

    private static void traverse(ProviderRegistry reader,ResourceServer.Principal caller,String kind,
            int size,List<String> expected,UUID correlation,boolean requireRefill) {
        var actual=new ArrayList<String>();
        var positions=new HashSet<String>();
        var work=new ArrayList<Integer>();
        int maxBytes=0;
        String after=null;
        UUID snapshot=null;
        ProviderRegistry.LightSectionItem tail=null;
        boolean refilled=false;
        do {
            var budget=new ProviderReadBudget();
            ProviderRegistry.LightSectionPage page;
            try {
                page=reader.lightSectionPage(caller,PROVIDER,REVISION,kind,after,size,null,"en",
                        correlation,budget);
            } catch (RuntimeException failure) {
                System.out.println("D46_LARGE_FAILURE kind="+kind+" rows="+actual.size()
                        +" work="+budget.examined()+" error="+failure.getMessage());
                throw failure;
            }
            if (snapshot==null) snapshot=page.snapshot();
            else if (!snapshot.equals(page.snapshot())) throw new AssertionError("Section snapshot changed");
            if (page.items().isEmpty()) throw new AssertionError("Empty continuation page");
            if (budget.examined()>10_000) throw new AssertionError("Work limit exceeded");
            int bytes=JSON.toJson(page).getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            if (bytes>256*1024) throw new AssertionError("Response size limit exceeded");
            maxBytes=Math.max(maxBytes,bytes);
            work.add(budget.examined());
            if (page.examinedCandidates()>page.items().size()+1) refilled=true;
            System.out.println("D46_LARGE_PAGE kind="+kind+" page="+work.size()
                    +" work="+budget.examined()+" rows="+page.items().size()
                    +(kind.equals("MAPPING") ? " evidence="+page.items().stream()
                            .map(row -> ((ProviderRegistry.Mapping)row.item()).evidenceId()).toList() : ""));
            for (var row:page.items()) {
                if (!positions.add(row.position())) throw new AssertionError("Duplicate cursor position");
                actual.add(kind.equals("CONTRACT")
                        ?contractKey((ProviderRegistry.ContractIdentity)row.item())
                        :mappingKey((ProviderRegistry.Mapping)row.item()));
                tail=row;
            }
            after=page.next();
        } while (after!=null);
        if (!expected.equals(actual)) throw new AssertionError(kind+" differs from authoritative order: expected="
                +expected.size()+" actual="+actual.size());
        if (work.size()<((kind.equals("CONTRACT") && size==16) ? 2 : 3))
            throw new AssertionError(kind+" did not reach the required pages");
        if (requireRefill && !refilled) throw new AssertionError("Denied rows did not refill a page");
        var identity=kind.equals("CONTRACT")
                ?((ProviderRegistry.ContractIdentity)tail.item()).contractRevisionIri()
                :((ProviderRegistry.Mapping)tail.item()).evidenceId();
        var binding=kind.equals("CONTRACT")
                ?((ProviderRegistry.ContractIdentity)tail.item()).bindingRevisionIri():null;
        var detail=reader.lightSectionDetail(caller,PROVIDER,REVISION,kind,identity,binding,
                tail.position(),"en",correlation,new ProviderReadBudget());
        if (!snapshot.equals(detail.snapshot())) throw new AssertionError("Tail detail snapshot changed");
        if (kind.equals("CONTRACT") && !contractKey(((ProviderRegistry.ContractDetail)detail.item()).contract())
                .equals(contractKey((ProviderRegistry.ContractIdentity)tail.item())))
            throw new AssertionError("Tail contract detail selected a different row");
        if (kind.equals("MAPPING") && !mappingKey((ProviderRegistry.Mapping)tail.item()).equals(
                mappingKey((ProviderRegistry.Mapping)detail.item())))
            throw new AssertionError("Tail mapping detail selected a different row");
        System.out.println("D46_LARGE_SECTION kind="+kind+" rows="+actual.size()+" pages="+work.size()
                +" firstWork="+work.getFirst()+" middleWork="+work.get(work.size()/2)
                +" finalWork="+work.getLast()+" maxBytes="+maxBytes+" tailDetail=true refill="+refilled
                +" snapshot="+snapshot);
    }

    public static void main(String[] args) throws Exception {
        var dir=Path.of(args[0]);
        var installation=new Installation(dir);
        var key=JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys()
                .getFirst().toRSAKey();
        try (var store=Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* verified cold migration */ }
            var security=ResourceServer.open(dir.resolve("karabakom.yaml"));
            org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
            var caller=security.authenticate(D40IndustrialFixture.reviewerToken(key),UUID.randomUUID());
            var registry=SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            verify(new ProviderRegistry(store,registry,security,installation.registrationAssignments(),null),
                    caller);
        }
    }
}
