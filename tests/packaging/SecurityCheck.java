// SPDX-License-Identifier: Apache-2.0
import java.nio.file.*;
import java.util.*;
import java.time.Instant;
import com.nimbusds.jwt.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import org.karabakom.security.ResourceServer;
import static org.karabakom.security.ResourceServer.Operation.*;

/** Independent packaged service consumer. Each installation supplies its own
 * generated issuer fixture and exact grants. Private keys live only in memory. */
class SecurityCheck {
    public static void main(String[] args) throws Exception {
        var yaml = Path.of(args[0]);
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(yaml.resolveSibling("public-keys.json"), new JWKSet(key.toPublicJWK()).toString());
        var server = ResourceServer.open(yaml);
        for (String domain : Arrays.copyOfRange(args, 1, args.length)) {
            var now = Instant.now();
            var claims = new JWTClaimsSet.Builder().issuer("https://identity.example.org/machines").audience("karabakom")
                    .subject(domain).claim("client_id",domain+"-client").claim("gty","client_credentials")
                    .claim("scope","registration:submit registration:read").issueTime(Date.from(now))
                    .expirationTime(Date.from(now.plusSeconds(60))).build();
            var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                    .keyID("test").build(),claims);
            jwt.sign(new RSASSASigner(key));
            var correlation = UUID.randomUUID();
            var principal = server.authenticate(jwt.serialize(),correlation);
            var id = "urn:fixture:"+domain+":revision1";
            if (!server.authorize(principal,CREATE,id,ResourceServer.Absent.CONFIRMED,correlation).orElseThrow().equals(domain)
                    || server.authorize(principal,REVISE,id,new ResourceServer.Owned("foreign"),correlation).isPresent()
                    || server.authorize(principal,READ_RECEIPT,id,new ResourceServer.Owned("foreign"),correlation).isPresent()
                    || server.authorize(principal,MODIFY,"urn:fixture:foreign:x",new ResourceServer.Owned(domain),correlation).isPresent())
                throw new AssertionError(domain);
            for (String other : Arrays.copyOfRange(args, 1, args.length)) {
                if (domain.equals(other)) continue;
                if (server.authorize(principal,MODIFY,"urn:fixture:"+other+":revision1",
                        new ResourceServer.Owned(other),correlation).isPresent()) throw new AssertionError(other);
            }
            System.out.println("SECURITY verified " + domain);
        }
    }
}
