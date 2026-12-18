// SPDX-License-Identifier: Apache-2.0
import com.google.gson.Gson;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.karabakom.persistence.ProviderReadBudget;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registry.ProviderRegistry;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** Compare page refill against individually governed exact candidate details. */
public final class D46SparseMappingOracle {
    private static final Gson JSON=new Gson();
    private D46SparseMappingOracle() {}

    private static String token(RSAKey key,String subject) throws Exception {
        var now=Instant.now();
        var jwt=new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer("https://identity.example.org/machines")
                        .audience("karabakom").subject(subject)
                        .claim("client_id","studio-review").claim("azp","studio-review")
                        .claim("gty","authorization_code")
                        .claim("scope","openid registry:read registry:approve")
                        .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600)))
                        .build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static String key(ProviderRegistry.Mapping row) {
        return row.evidenceId()+"\u0000"+row.category()+"\u0000"+JSON.toJson(row.targetSelector())
                +"\u0000"+row.targetIri()+"\u0000"+row.edition();
    }

    private static List<String> expected(Tdb2KnowledgeStore store,ProviderRegistry reader,
            ResourceServer.Principal caller,String revision) {
        var result=new ArrayList<String>();
        String after=null;
        do {
            var raw=store.journalSectionCandidates("mcp",revision,"MAPPING",after,32,
                    new ProviderReadBudget());
            for (var candidate:raw) {
                try {
                    var detail=reader.lightSectionDetail(caller,"mcp",revision,"MAPPING",
                            candidate.evidenceId(),null,candidate.position(),"en",UUID.randomUUID(),
                            new ProviderReadBudget());
                    result.add(key((ProviderRegistry.Mapping)detail.item()));
                } catch (NoSuchElementException denied) { /* Exact candidate is not in this projection. */ }
            }
            if (raw.isEmpty()) break;
            after=raw.getLast().position();
        } while (true);
        return List.copyOf(result);
    }

    private static void verify(Tdb2KnowledgeStore store,ProviderRegistry reader,
            ResourceServer.Principal caller,String revision,boolean limited) {
        var view=reader.read(caller,"mcp",Optional.of(Set.of(revision)),false,false,
                UUID.randomUUID(),new ProviderReadBudget());
        var selected=view.providers().get("mcp");
        if (selected==null) throw new AssertionError("Selected provider is not visible");
        var authoritative=selected.semanticMapping().stream().filter(row ->
                revision.equals(row.offeringRevisionIri())).map(D46SparseMappingOracle::key)
                .sorted().toList();
        var exactDetails=expected(store,reader,caller,revision);
        if (!authoritative.equals(exactDetails))
            throw new AssertionError("Exact detail differs from full authorized projection");
        int rawCount=0;
        String rawAfter=null;
        while (true) {
            var raw=store.journalSectionCandidates("mcp",revision,"MAPPING",rawAfter,32,
                    new ProviderReadBudget());
            rawCount+=raw.size();
            if (raw.isEmpty()) break;
            rawAfter=raw.getLast().position();
        }
        var actual=new ArrayList<String>();
        var positions=new HashSet<String>();
        String after=null;
        int pages=0;
        boolean refill=false;
        do {
            var budget=new ProviderReadBudget();
            var page=reader.lightSectionPage(caller,"mcp",revision,"MAPPING",after,2,null,"en",
                    UUID.randomUUID(),budget);
            pages++;
            if (page.examinedCandidates()>page.items().size()+1) refill=true;
            if (budget.examined()>10_000) throw new AssertionError("Resource limit exceeded");
            for (var item:page.items()) {
                if (!positions.add(item.position())) throw new AssertionError("Repeated candidate");
                actual.add(key((ProviderRegistry.Mapping)item.item()));
            }
            after=page.next();
        } while (after!=null);
        if (!authoritative.equals(actual)) throw new AssertionError("Sparse page differs from exact details: "
                +authoritative.size()+" vs "+actual.size());
        if (pages<2) throw new AssertionError("Missing continuation page");
        if (authoritative.size()>=rawCount || !refill)
            throw new AssertionError("Sparse authorization did not refill a page");
        if (rawCount!=18 || authoritative.size()!=17)
            throw new AssertionError("Unexpected fixture authorization difference");
        System.out.println("D46_SPARSE_MAPPING limited="+limited+" rows="+actual.size()
                +" raw="+rawCount+" pages="+pages+" refill="+refill);
    }

    public static void main(String[] args) throws Exception {
        var dir=Path.of(args[0]);
        var installation=new Installation(dir);
        RSAKey key=JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys()
                .getFirst().toRSAKey();
        try (var store=Tdb2KnowledgeStore.openOwned(installation)) {
            int batches=0;
            while (!store.backfillJournalEffects(256)) {
                if (++batches>100) throw new AssertionError("Backfill did not converge");
            }
            var security=ResourceServer.open(dir.resolve("karabakom.yaml"));
            org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
            var full=security.authenticate(token(key,"independent-reviewer"),UUID.randomUUID());
            var limited=security.authenticate(token(key,"independent-limited"),UUID.randomUUID());
            var registry=SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var reader=new ProviderRegistry(store,registry,security,installation.registrationAssignments(),null);
            var capability=reader.lightCapabilityPage(full,"mcp",null,16,null,UUID.randomUUID(),
                    new ProviderReadBudget()).items().getFirst();
            String revision=capability.offeringRevisionIri();
            verify(store,reader,full,revision,false);
            verify(store,reader,limited,revision,true);
            System.out.println("D46_SPARSE_BACKFILL batches="+batches+" revision="+revision);
        }
    }
}
