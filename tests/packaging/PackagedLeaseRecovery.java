// SPDX-License-Identifier: Apache-2.0
import com.google.gson.*;
import com.nimbusds.jose.jwk.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import org.karabakom.mcp.McpApplication;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;

/** One JVM per stage, against an isolated copy of the confirmed four-origin installation. */
public final class PackagedLeaseRecovery {
    private static final String ISSUER = "https://identity.example.org/machines";
    private static final String PREFIX = "urn:fixture:native:";
    private static final String OFFER = PREFIX+"offer1";
    private static final String CAPABILITY = "urn:fixture:work:OrchestrateInternalWork";
    private static final Gson JSON = new Gson();
    private final HttpClient client;
    private final RSAKey key;
    private final String base, resource, composition;

    private PackagedLeaseRecovery(HttpClient client, Path dir, String base, String resource) throws Exception {
        this.client = client;
        this.base = base;
        this.resource = resource;
        key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        composition = JsonParser.parseString(Files.readString(dir.resolve("karabakom.lock.json")))
                .getAsJsonObject().get("compositionIdentity").getAsString();
    }

    private JsonObject post(HttpRequest.Builder request,String token,Object body) throws Exception {
        return post(request,token,body,200);
    }

    private JsonObject post(HttpRequest.Builder request,String token,Object body,int status) throws Exception {
        var response = client.send(request.timeout(Duration.ofSeconds(15)).header("Authorization","Bearer "+token)
                .header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(body))).build(),HttpResponse.BodyHandlers.ofString());
        if (response.statusCode()!=status) throw new AssertionError(response.uri().getPath()+" status="+response.statusCode());
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    private String compare(String reader, Boolean unavailable, int count) throws Exception {
        return compare(reader,unavailable,count,CAPABILITY);
    }

    private String compare(String reader, Boolean unavailable, int count, String capability) throws Exception {
        var query = new HashMap<String,Object>(Map.of("composition",composition,"capability",capability));
        if (unavailable != null) query.put("includeUnavailable",unavailable);
        var rest = pair(reader,query,null,false);
        if (rest.get("truncated").getAsBoolean()
                || rest.getAsJsonArray("conditional").size()!=count
                || !rest.getAsJsonArray("compatible").isEmpty() || !rest.getAsJsonArray("rejected").isEmpty())
            throw new AssertionError("Unexpected parity or count for "+reader+" expected="+count);
        var providers = new HashSet<String>();
        // In this fixture all catalog-mode checks occur without a matching active lease.
        String availability = Boolean.TRUE.equals(unavailable) ? "NO_ACTIVE_INSTANCE" : "ACTIVE";
        for (var item : rest.getAsJsonArray("conditional")) {
            var row = item.getAsJsonObject();
            if (!availability.equals(row.get("availability").getAsString()))
                throw new AssertionError("Unexpected availability for "+reader+" expected="+availability);
            providers.add(row.get("provider").getAsString());
        }
        var expected = count==0 ? Set.of() : switch (reader) {
            case "restricted" -> Set.of("native");
            case "openapi-restricted" -> Set.of("api");
            case "search" -> Set.of("api","mcp","a2a");
            default -> throw new IllegalArgumentException(reader);
        };
        if (!providers.equals(expected)) throw new AssertionError("Unexpected providers "+providers);
        boolean nativeExpected = providers.contains("native");
        if (rest.toString().contains(OFFER)!=nativeExpected) throw new AssertionError("Native visibility "+reader);
        System.out.println("LEASE PARITY "+reader+" unavailable="+unavailable+" results="+count);
        return rest.get("snapshot").getAsString();
    }

    private JsonObject pair(String reader,Object query,String denial,boolean measure) throws Exception {
        long start = System.nanoTime();
        var rest = post(HttpRequest.newBuilder(URI.create(base+"/discovery/search")),
                RegistrationCheck.token(key,reader,reader,"discovery:read"),query,denial==null ? 200 : "RATE_LIMITED".equals(denial) ? 429 : 413);
        long mid = System.nanoTime();
        String version = "2026-07-28";
        var meta = Map.of("io.modelcontextprotocol/protocolVersion",version,
                "io.modelcontextprotocol/clientInfo",Map.of("name","recovery","version","1"),
                "io.modelcontextprotocol/clientCapabilities",Map.of());
        var rpc = post(HttpRequest.newBuilder(URI.create(resource)).header("Accept","application/json, text/event-stream")
                        .header("Mcp-Method","tools/call").header("Mcp-Name","semantic_search")
                        .header("MCP-Protocol-Version",version),
                RegistrationCheck.token(key,reader,reader,"discovery:read",ISSUER,resource),
                Map.of("jsonrpc","2.0","id",1,"method","tools/call",
                        "params",Map.of("_meta",meta,"name","semantic_search","arguments",query)));
        long end = System.nanoTime();
        var result = rpc.getAsJsonObject("result");
        if (denial!=null) {
            if (!rest.toString().contains(denial) || rest.has("conditional") || rest.has("compatible")
                    || rest.has("rejected") || result==null || !result.get("isError").getAsBoolean()
                    || result.has("structuredContent") || result.getAsJsonArray("content").size()!=1
                    || !denial.equals(result.getAsJsonArray("content").get(0)
                            .getAsJsonObject().get("text").getAsString()))
                throw new AssertionError("Expected bounded discovery denial");
            System.out.println("F2 DENIED REST+MCP="+denial);
            return null;
        }
        if (result==null || !result.has("structuredContent")) throw new AssertionError("MCP search failed");
        var actual = result.getAsJsonObject("structuredContent");
        if (!actual.equals(JsonParser.parseString(result.getAsJsonArray("content").get(0)
                .getAsJsonObject().get("text").getAsString()))) throw new AssertionError("MCP text mismatch");
        rest.remove("evaluatedAt");
        actual.remove("evaluatedAt");
        if (!rest.equals(actual)) throw new AssertionError("REST/MCP mismatch");
        if (measure) {
            var heap = java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
            System.out.printf(Locale.ROOT,"F2 PAGE restMs=%.2f mcpMs=%.2f heapMiB=%.1f rows=%d truncated=%s%n",
                    (mid-start)/1e6,(end-mid)/1e6,heap.getUsed()/1048576.0,
                    rest.getAsJsonArray("conditional").size(),rest.get("truncated"));
        }
        return rest;
    }

    private void scale(boolean limit) throws Exception {
        JsonObject first = null;
        for (int size : limit ? List.of(1) : List.of(16,16,16,16,32)) {
            var page = pair("search",Map.of("composition",composition,"capability",CAPABILITY,
                    "maxResults",size,"includeUnavailable",true),limit || size==32 ? "DISCOVERY_LIMIT" : null,true);
            if (limit) return;
            if (size==32) {
                // Five pairs have consumed the shared ten-request window.
                pair("search",Map.of("composition",composition,"capability",CAPABILITY,
                        "maxResults",1,"includeUnavailable",true),"RATE_LIMITED",false);
                return;
            }
            var rows = page.getAsJsonArray("conditional");
            if (rows.size()!=size || !page.get("truncated").getAsBoolean()
                    || !page.getAsJsonArray("compatible").isEmpty() || !page.getAsJsonArray("rejected").isEmpty())
                throw new AssertionError("Unexpected page size or classification");
            var ids = new HashSet<String>();
            for (var row : rows)
                if (!ids.add(row.getAsJsonObject().get("offering").getAsString()))
                    throw new AssertionError("Duplicate offering");
            if (first==null) first = page;
            if (!first.get("snapshot").equals(page.get("snapshot"))) throw new AssertionError("Head changed");
            for (int i=0;i<16;i++)
                if (!rows.get(i).equals(first.getAsJsonArray("conditional").get(i)))
                    throw new AssertionError("Unstable ranking");
        }
    }

    private String register() throws Exception {
        var reply = post(HttpRequest.newBuilder(URI.create(base+"/runtime/instances")),
                RegistrationCheck.token(key,"native-client","native","runtime:register"),
                Map.of("instanceId","lease-recovery","composition",composition,"asset",PREFIX+"asset1",
                        "offerings",List.of(OFFER),"bindings",List.of(PREFIX+"binding1")));
        return reply.get("generation").getAsString();
    }

    private void run(String stage,UUID registration) throws Exception {
        if (stage.equals("scale") || stage.equals("limit")) {
            scale(stage.equals("limit"));
        } else if (stage.equals("expiry")) {
            String head = compare("restricted",true,1);
            String first = register();
            compare("restricted",null,1);
            Thread.sleep(8000);
            if (!head.equals(compare("restricted",false,0))) throw new AssertionError("Lease changed semantic head");
            if (!head.equals(compare("restricted",true,1))) throw new AssertionError("Expired offer missing from catalog");
            if (first.equals(register())) throw new AssertionError("Expired generation reused");
            if (!head.equals(compare("restricted",false,1))) throw new AssertionError("Registration changed head");
        } else if (stage.equals("restart")) {
            compare("restricted",null,0);
            compare("restricted",true,1);
            compare("openapi-restricted",true,1);
            register();
            compare("restricted",false,1);
            var withdrawal = post(HttpRequest.newBuilder(URI.create(base+"/registry/registrations/"+registration+"/withdraw"))
                    .header("Withdrawal-Offering",OFFER).header("Withdrawal-Reason","Fixture retirement"),
                    RegistrationCheck.token(key,"withdrawer","withdrawer","registry:withdraw"),Map.of());
            if (!"WITHDRAWN".equals(withdrawal.get("state").getAsString())) throw new AssertionError("Withdrawal failed");
            compare("restricted",true,0);
        } else if (stage.equals("withdrawn")) {
            compare("restricted",false,0);
            compare("restricted",true,0);
            compare("openapi-restricted",true,1);
            compare("search",true,3);
            compare("search",true,0,"urn:fixture:work:ArchiveInternalWork");
        } else throw new IllegalArgumentException(stage);
    }

    public static void main(String[] args) {
        try {
            var dir = Path.of(args[0]);
            UUID id;
            try (var store = Tdb2KnowledgeStore.openOwned(new Installation(dir))) {
                id = store.retry(ISSUER,"native","packaged").orElseThrow().id();
                var withdrawals = store.inspect(id).recent().stream().filter(d -> d.state().equals("WITHDRAWN")).count();
                if (withdrawals != (args[3].equals("withdrawn") ? 1 : 0)) throw new AssertionError("Withdrawal history");
                if (!"PUBLISHED".equals(store.latest(id).orElseThrow().state()) || store.confirmation(id).isEmpty())
                    throw new AssertionError("Durable decision changed");
            }
            System.setProperty("javax.net.ssl.trustStore",System.getenv("SDK_CHECK_TRUST"));
            McpApplication.main(new String[]{dir.toString(),args[1],"https"});
            try (var client = HttpClient.newHttpClient()) {
                new PackagedLeaseRecovery(client,dir,"https://127.0.0.1:"+args[1]+"/api/v1",args[2]).run(args[3],id);
            }
            System.out.println("LEASE PASS "+args[3]+" receipt="+id);
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }
}
