// SPDX-License-Identifier: Apache-2.0
import java.nio.file.*;
import java.util.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.*;

/** Disposable machine issuer for the qualification installation. Tokens travel only on the
 * parent's private pipe. Only the public verification key is written to the installation. */
class ProofCredentials {
    public static void main(String[] args) throws Exception {
        var key=new RSAKeyGenerator(2048).keyID("qualification").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(Path.of(args[0]),new JWKSet(key.toPublicJWK()).toString());
        for (int i=1;i<args.length;i+=2) {
            var now=java.time.Instant.now();
            boolean interactive=args[i].equals("reviewer") || args[i].equals("unassigned-sso");
            var builder=new JWTClaimsSet.Builder()
                    .issuer(System.getProperty("qualification.issuer", "https://issuer.example"))
                    .audience(System.getProperty("qualification.audience", "discovery"))
                    .subject(interactive ? "independent-" + args[i] : args[i]).claim("client_id",args[i])
                    .claim("gty",interactive ? "authorization_code" : "client_credentials").claim("scope",args[i+1])
                    .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600)));
            if (interactive) builder.claim("azp",args[i]);
            var claims=builder.build();
            var jwt=new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                    .keyID(key.getKeyID()).build(),claims);
            jwt.sign(new RSASSASigner(key));
            System.out.println(jwt.serialize());
            String resource = System.getProperty("qualification.mcpResource");
            if (resource != null && Arrays.asList(args[i+1].split(" ")).contains("discovery:read")) {
                var scoped = new SignedJWT(jwt.getHeader(), new JWTClaimsSet.Builder(claims).audience(resource).build());
                scoped.sign(new RSASSASigner(key));
                System.out.println(scoped.serialize());
            }
        }
    }
}
