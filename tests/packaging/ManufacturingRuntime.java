// SPDX-License-Identifier: Apache-2.0
import java.net.URI;
import java.nio.file.*;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Instant;
import java.util.*;
import javax.net.ssl.*;
import com.google.gson.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jwt.*;
import org.karabakom.provider.*;

/** Local Manufacturing SDK replicas. Keep lease generations in memory, never in diagnostics.
 * Retry identical registrations after transport failures and loss of the server lease table. */
public final class ManufacturingRuntime {
    private static void trust(Path ca) throws Exception {
        var cert=CertificateFactory.getInstance("X.509");
        var store=KeyStore.getInstance("PKCS12"); store.load(null,null);
        try(var stream=Files.newInputStream(ca)) { store.setCertificateEntry("local-demo",cert.generateCertificate(stream)); }
        var managers=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()); managers.init(store);
        var tls=SSLContext.getInstance("TLS"); tls.init(null,managers.getTrustManagers(),null);
        SSLContext.setDefault(tls);
    }
    private static String token(RSAKey key, String provider) throws Exception {
        var now=Instant.now();
        var claims=new JWTClaimsSet.Builder().issuer("https://localhost:19443/realms/karabakom-demo")
                .audience("karabakom").subject(provider).claim("client_id",provider+"-client")
                .claim("gty","client_credentials")
                .claim("scope","runtime:register runtime:heartbeat runtime:deregister runtime:read")
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build();
        var jwt=new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),claims);
        jwt.sign(new RSASSASigner(key)); return jwt.serialize();
    }
    /** Run against the local demo mount given as the first argument. With a second
     * argument of "inspect", check the two renewing planning replicas and exit.
     * Initialization errors abort startup. Individual transport failures are retried.
     */
    public static void main(String[] args) throws Exception {
        Path root=Path.of(args[0]);
        trust(root.resolve("ca.pem"));
        var pins=JsonParser.parseString(Files.readString(root.resolve("manufacturing-pins.json"))).getAsJsonObject();
        var composition=JsonParser.parseString(Files.readString(root.resolve("runtime-pins.json")))
                .getAsJsonObject().get("composition").getAsString();
        var key=JWKSet.parse(Files.readString(root.resolve("runtime-key.json"))).getKeys().getFirst().toRSAKey();
        var config=new ProviderConfiguration(URI.create("https://localhost:8443"),composition);
        try(var client=new ProviderClient(config,(rejected,remaining)->{
            try { return token(key,"production-planning"); }
            catch(Exception failure) { throw new IllegalStateException(failure); }
        })) {
            if (args.length > 1 && args[1].equals("inspect")) {
                for (String id : List.of("northstar-planning-node-a","northstar-planning-node-b")) {
                    var value=client.inspectInstance(instance(id,composition,pins.get("production-planning").getAsString()));
                    System.out.println("INSPECT "+id+" "+value.expires());
                }
                return;
            }
        }
        var workers=new ArrayList<Thread>();
        for (var entry:pins.entrySet()) {
            String provider=entry.getKey();
            var ids=switch(provider) {
                case "production-planning" -> List.of("northstar-planning-node-a","northstar-planning-node-b","northstar-planning-temporary");
                case "industrial-asset-service" -> List.of("asset-line-one");
                case "equipment-diagnostics" -> List.of("diagnostics-main");
                case "maintenance-planning-agent" -> List.of("planning-agent");
                default -> throw new IllegalArgumentException("Unexpected demo provider");
            };
            for(String id:ids) {
                var replica=instance(id,composition,entry.getValue().getAsString());
                workers.add(Thread.ofPlatform().name(id).start(()->run(root,config,key,provider,replica)));
                Thread.sleep(400);
            }
        }
        for(var worker:workers) worker.join();
    }

    private static ProviderClient.Instance instance(String id,String composition,String offering) {
        String asset=offering.equals("urn:fixture:native:offer11") ? "urn:fixture:native:asset1"
                : offering.substring(0,offering.lastIndexOf(':'))+":asset";
        // These historical registrations support asset presence. Do not claim an offering
        // without current runtime eligibility. Planning also advertises its exact offering.
        var offerings=id.startsWith("northstar-planning-") ? Set.of(offering) : Set.<String>of();
        return new ProviderClient.Instance(id,composition,asset,offerings,Set.of());
    }

    private static void run(Path root,ProviderConfiguration config,RSAKey key,String provider,ProviderClient.Instance replica) {
        String id=replica.instanceId();
        try(var client=new ProviderClient(config,(rejected,remaining)->{
            try { return token(key,provider); }
            catch(Exception failure) { throw new IllegalStateException(failure); }
        })) {
            ProviderClient.Lease lease=null;
            long renew=0;
            while(true) {
                try {
                    if(Files.exists(root.resolve(id+".paused"))) {
                        if(lease!=null) {
                            client.deregister(lease);
                            lease=null;
                            System.out.println("DEREGISTERED "+id);
                        }
                    } else if(lease==null || System.nanoTime()>=renew) {
                        boolean first=lease==null;
                        lease=first ? client.registerInstance(replica) : client.heartbeat(lease);
                        var observed=client.inspectInstance(replica);
                        if(!observed.instance().equals(replica) || !observed.expires().equals(lease.status().expires()))
                            throw new IllegalStateException("Lease inspection mismatch");
                        System.out.println((first?"REGISTERED ":"RENEWED ")+provider+" "+id+" "+observed.expires());
                        // Leave this one unrenewed for a complete expiry window, then repeat.
                        if(id.endsWith("-temporary")) {
                            Thread.sleep(135000);
                            lease=null;
                        }
                        renew=System.nanoTime()+java.time.Duration.ofSeconds(lease==null?0:lease.heartbeatSeconds()).toNanos();
                    }
                } catch(ProviderException failure) {
                    System.out.println("RETRY "+id+" "+failure.status()+" "+failure.code());
                    if(failure.status()==404 || failure.status()==409) lease=null;
                    Thread.sleep(failure.status()==429 ? 30000 : 10000);
                } catch(java.io.IOException failure) {
                    System.out.println("RETRY "+id+" transport");
                    Thread.sleep(5000);
                }
                Thread.sleep(2000);
            }
        } catch(InterruptedException stopped) { Thread.currentThread().interrupt(); }
    }
}
