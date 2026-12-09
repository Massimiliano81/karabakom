// SPDX-License-Identifier: Apache-2.0
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Date;
import java.util.Set;
import java.util.UUID;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registry.EnterpriseSemanticCatalog;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** Exercises trusted catalog assessment and governed admission from packaged module jars. */
class CatalogAdmissionCheck {
    private static String token(RSAKey key) throws Exception {
        var now=Instant.now();
        var jwt=new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer("https://issuer.example").audience("test")
                        .subject("steward").claim("client_id","steward")
                        .claim("gty","client_credentials")
                        .claim("scope","registry:read registry:declaration")
                        .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    public static void main(String[] args) throws Exception {
        var root=Path.of(args[0]);
        Files.createDirectories(root);
        var key=new RSAKeyGenerator(2048).keyID("packaged-catalog")
                .algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(root.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        String namespace="https://example.org/packaged-catalog/";
        Files.writeString(root.resolve("karabakom.yaml"),"""
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  security:
                    version: 1
                    authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json}
                    authorization:
                      operators:
                        steward: {permissions: ['registry:read','registry:declaration'], resources: ['%s','urn:karabakom:catalog:standard-read']}
                      providers: {}
                """.formatted(EnterpriseSemanticCatalog.namespaceGrant(namespace)));
        var installation=new Installation(root);
        installation.apply();
        var security=ResourceServer.open(root.resolve("karabakom.yaml"));
        var correlation=UUID.randomUUID();
        var steward=security.authenticate(token(key),correlation);
        try (var store=Tdb2KnowledgeStore.create(installation)) {
            var catalog=new EnterpriseSemanticCatalog(store,security);
            var base=store.current().id();
            var definition=new EnterpriseSemanticCatalog.Definition(namespace,"QzxvatoryPackaged",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Qzxvatory packaged meaning",
                    "A steward-defined packaged catalog meaning.",null,null);
            var novelty=new EnterpriseSemanticCatalog.NoveltyEvidence(base,definition,
                    "Define a packaged catalog term.","Establish a governed catalog meaning.",
                    "This packaged admission check uses an isolated installation.",
                    "The term has a distinct specified packaged purpose.",Set.of(),Set.of(),Set.of());
            var result=catalog.resolve(steward,base,definition,new EnterpriseSemanticCatalog.Adjudication(
                    EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                    null,null,Set.of(),"The steward reviewed this isolated packaged meaning.",novelty),
                    null,correlation);
            if (result.commit()==null || catalog.find(steward,result.commit().snapshot().id(),
                    definition.iri(),correlation).isEmpty())
                throw new AssertionError("Packaged catalog admission did not establish the definition");
            System.out.println("PACKAGED_CATALOG_ADMISSION PASS");
        }
    }
}
