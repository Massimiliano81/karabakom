// SPDX-License-Identifier: Apache-2.0
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import org.karabakom.provider.*;

/** Standalone machine consumer for every supported domain. The application owns its
 * description, retry key and failure policy. Take credentials only from the external
 * environment. Print the durable ID and observed state without printing credentials. */
class RegisterProvider {
    /** Author the independently assigned resources used by the native onboarding rehearsal. */
    static SemanticDescriptionBuilder nativeDescription(String provider, boolean offering) {
        var graph = SemanticDescriptionBuilder.Graph.ASSERTIONS;
        String root = "urn:fixture:"+provider+":";
        var model = new SemanticDescriptionBuilder()
                .type(graph,root+"app","asset/Application")
                .type(graph,root+"app1","core/ResourceVersion")
                .link(graph,root+"app1","core/isVersionOf",root+"app")
                .literal(graph,root+"app1","core/versionIdentifier","1","string");
        if (offering) {
            model.type(graph,root+"role","asset/ProviderRole")
                    .link(graph,root+"app1","asset/hasProviderRole",root+"role")
                    .type(graph,root+"cap","capability/Capability")
                    .type(graph,root+"offer","capability/CapabilityOffering")
                    .type(graph,root+"contract","capability/CapabilityContract");
            for (String stable : List.of("offer","contract"))
                model.type(graph,root+stable+"1","core/ResourceVersion")
                        .link(graph,root+stable+"1","core/isVersionOf",root+stable)
                        .literal(graph,root+stable+"1","core/versionIdentifier","1","string");
            model.link(graph,root+"offer1","capability/providerDeclaration",root+"role")
                    .link(graph,root+"offer1","capability/realizesCapability",root+"cap")
                    .link(graph,root+"offer1","capability/commitsToContractRevision",root+"contract1")
                    .link(graph,root+"contract1","capability/hasOperationKind",SemanticDescriptionBuilder.ROOT+"capability/READ")
                    .link(graph,root+"contract1","capability/hasParameter",root+"slot")
                    .type(graph,root+"slot","capability/ContractParameter")
                    .label(graph,root+"slot","output","")
                    .link(graph,root+"slot","capability/direction",SemanticDescriptionBuilder.ROOT+"capability/OUTPUT")
                    .literal(graph,root+"slot","capability/minimumCardinality","0","integer");
        }
        return model;
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 5 && args[0].equals("--write-native")) {
            var model = nativeDescription(args[1],Boolean.parseBoolean(args[2]));
            Files.write(Path.of(args[4]),model.prepare(args[3],"packaged").payload());
            return;
        }
        if (args.length != 5) throw new IllegalArgumentException("Expected origin composition key document provider");
        var config = new ProviderConfiguration(URI.create(args[0]),args[1]);
        var prepared = new PreparedRegistration(args[1],args[2],Files.readAllBytes(Path.of(args[3])));
        String endpoint = System.getenv("PROVIDER_TOKEN_ENDPOINT");
        try (var oauth = endpoint == null ? null : new ClientCredentials(URI.create(endpoint),
                System.getenv("PROVIDER_CLIENT_ID"),List.of("registration:submit","registration:read","registration:context:read"),
                () -> System.getenv("PROVIDER_CLIENT_SECRET").toCharArray());
             var client = new ProviderClient(config,oauth == null ? (rejected,budget) -> System.getenv("PROVIDER_ACCESS_TOKEN") : oauth)) {
            var receipt = client.bootstrap(prepared,true);
            if (!receipt.provider().equals(args[4])) throw new IllegalStateException("Unexpected receipt owner");
            System.out.println(receipt.registrationId() + " " + client.status(receipt.registrationId()).status());
        }
    }
}
