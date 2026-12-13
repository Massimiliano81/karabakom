// SPDX-License-Identifier: Apache-2.0
import com.sun.net.httpserver.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.io.*;
import java.security.*;
import java.util.*;
import javax.net.ssl.*;
import org.karabakom.provider.*;

/** Independent HTTPS provider and SDK client for a synthetic read operation. The
 * provider chooses its endpoint, path and selectors before submitting its description.
 * Only the external reviewer publishes the receipt. Registration and invocation use
 * separate credentials, trust material and connections. No operational value enters RDF. */
class SyntheticProvider {
    public static void main(String[] args) throws Exception {
        String id=args[2], prefix="urn:demo:"+id+":";
        String suffix=UUID.randomUUID().toString().replace("-","");
        boolean work=args.length>4 && args[4].equals("work");
        boolean bankingGold=args.length>4 && args[4].equals("banking-gold");
        String route="/read/"+suffix, input=work ? "minimumCardinality" : bankingGold ? "identifierTextValue" : "loan"+suffix,
                output=work ? "workReceipt" : bankingGold ? switch (id) {
                    case "original" -> "originalPrincipalAmount";
                    case "closing" -> "historicCutoffPrincipalValue";
                    case "balance" -> "accountBalanceAmount";
                    default -> "outstandingPrincipalAmount";
                } : "amount"+suffix;
        var store=KeyStore.getInstance("PKCS12");
        char[] pass=Files.readString(Path.of(System.getenv("TLS_PASS"))).toCharArray();
        try (var stream=Files.newInputStream(Path.of(System.getenv("INVOCATION_KEYSTORE")))) { store.load(stream,pass); }
        System.setProperty("javax.net.ssl.trustStorePassword", new String(pass));
        var keys=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keys.init(store,pass);
        Arrays.fill(pass,'\0');
        var tls=SSLContext.getInstance("TLS");
        tls.init(keys.getKeyManagers(),null,null);
        var server=HttpsServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),0),4);
        server.setHttpsConfigurator(new HttpsConfigurator(tls));
        var unexpectedCredentials=new java.util.concurrent.atomic.AtomicInteger();
        server.createContext(route,e -> {
            try (e) {
                if (!("Bearer "+System.getenv("INVOCATION_TOKEN")).equals(e.getRequestHeaders().getFirst("Authorization"))) {
                    if (e.getRequestHeaders().getFirst("Authorization")!=null) unexpectedCredentials.incrementAndGet();
                    e.sendResponseHeaders(401,-1); return;
                }
                if (!"GET".equals(e.getRequestMethod()) || !route.equals(e.getRequestURI().getRawPath())
                        || !(input+"="+(work ? "1" : "SYNTHETIC-001")).equals(e.getRequestURI().getRawQuery())) {
                    e.sendResponseHeaders(400,-1); return;
                }
                byte[] result=("{\""+output+"\":"+(work ? "{\"completed\":true}" : "120.50")+"}").getBytes(StandardCharsets.UTF_8);
                e.getResponseHeaders().set("Content-Type","application/json");
                e.sendResponseHeaders(200,result.length);
                e.getResponseBody().write(result);
            }
        });
        server.start();
        try (var client=new ProviderClient(new ProviderConfiguration(URI.create(args[0]),args[1]),
                (rejected,remaining) -> System.getenv("REGISTRATION_TOKEN"))) {
            String body=Files.readString(Path.of(args[3])).replace("PUBLISHED_ORIGIN","https://127.0.0.1:"+server.getAddress().getPort()+"/")
                    .replace("PUBLISHED_ROUTE",route).replace("INPUT_SELECTOR",input).replace("OUTPUT_SELECTOR",output);
            if (args.length==5 && !work && !bankingGold) {
                var graph=SemanticDescriptionBuilder.Graph.ASSERTIONS;
                var window=new SemanticDescriptionBuilder().type(graph,prefix+"schema1","core/ResourceVersion")
                        .link(graph,prefix+"schema1","core/isVersionOf",prefix+"schema")
                        .aggregationDuration(prefix+"schema1",args[4]).prepare(args[1],"schema-window");
                var statements=new LinkedHashSet<>(body.lines().toList());
                new String(window.payload(),StandardCharsets.UTF_8).lines().forEach(statements::add);
                body=String.join("\n",statements)+"\n";
            }
            var receipt=client.submit(new PreparedRegistration(args[1],"qualified",body.getBytes(StandardCharsets.UTF_8)));
            System.out.println(receipt.registrationId());
            var commands=new BufferedReader(new InputStreamReader(System.in));
            if (!"register".equals(commands.readLine())) return;
            var instance=new ProviderClient.Instance("replica",args[1],prefix+(work ? "asset1" : "service1"),
                    Set.of(prefix+(work ? "offer1" : "offering1")),Set.of(prefix+"binding1"));
            var lease=client.registerInstance(instance);
            System.out.println("ACTIVE");
            String command;
            while ((command=commands.readLine())!=null) {
                if (command.equals("deregister")) {
                    client.deregister(lease);
                    System.out.println("INACTIVE");
                } else if (command.equals("register")) {
                    lease=client.registerInstance(instance);
                    System.out.println("ACTIVE");
                } else break;
            }
            if (unexpectedCredentials.get()!=0) throw new AssertionError("Unexpected credential received by provider");
        } finally { server.stop(0); }
    }
}
