// SPDX-License-Identifier: Apache-2.0
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import com.google.gson.*;

/** Independent provider process that submits an MCP document over the public Server route. */
public class PackagedMcpProvider {
    public static void main(String[] args) throws Exception {
        var source = JsonParser.parseString(Files.readString(Path.of(args[1])));
        var fields = new JsonObject();
        fields.add("source",source);
        fields.addProperty("attempt",UUID.randomUUID().toString());
        fields.addProperty("revision","2026-07-28");
        fields.addProperty("key",args.length > 3 && "acquire-incomplete".equals(args[3]) ? "incomplete"
                : args.length > 3 && "acquire-triage".equals(args[3]) ? "triage"
                : "1".equals(System.getenv("R13B_MULTI")) ? "packaged-mcp" : "packaged");
        if (args.length < 4 || !args[3].startsWith("acquire"))
            fields.addProperty("documentBase64",Base64.getEncoder().encodeToString(Files.readAllBytes(Path.of(args[2]))));
        var request = HttpRequest.newBuilder(URI.create(args[0]))
                .header("Authorization","Bearer "+System.getenv("MCP_PROVIDER_TOKEN"))
                .header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(fields.toString(),StandardCharsets.UTF_8)).build();
        var response = HttpClient.newHttpClient().send(request,HttpResponse.BodyHandlers.ofString());
        if (response.statusCode()!=202) throw new AssertionError("MCP intake "+response.statusCode()+" "+response.body());
        var receipt = JsonParser.parseString(response.body()).getAsJsonObject();
        if (!"PRIVATE_QUALIFICATION".equals(receipt.get("status").getAsString()))
            throw new AssertionError("MCP intake state: "+receipt);
        if (args.length > 3 && args[3].startsWith("acquire")) {
            var replay = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
            if (replay.statusCode() != 200 || !receipt.get("registrationId").equals(
                    JsonParser.parseString(replay.body()).getAsJsonObject().get("registrationId")))
                throw new AssertionError("MCP acquired registration replay changed identity");
            System.out.println("MCP ACQUISITION REPLAYED");
        }
        System.out.println("MCP provider registration="+receipt.get("registrationId").getAsString());
        if (args.length > 3 && "acquire-incomplete".equals(args[3])) {
            var supplement = new JsonObject();
            supplement.addProperty("registration", receipt.get("registrationId").getAsString());
            supplement.addProperty("skillId", "OrchestrateInternalWork");
            supplement.addProperty("attempt", UUID.randomUUID().toString());
            supplement.addProperty("documentBase64", Base64.getEncoder().encodeToString(
                    Files.readAllBytes(Path.of(args[2]).resolveSibling("mcp-supplement.json"))));
            var supplemented = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                    URI.create(args[0].replaceAll("/acquire$", "") + "/supplement"))
                    .header("Authorization", "Bearer " + System.getenv("MCP_PROVIDER_TOKEN"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(supplement.toString(), StandardCharsets.UTF_8)).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (supplemented.statusCode() != 202 || !"PENDING_CONFIRMATION".equals(
                    JsonParser.parseString(supplemented.body()).getAsJsonObject().get("state").getAsString()))
                throw new AssertionError("MCP supplementation did not qualify privately: "
                        + supplemented.statusCode() + " " + supplemented.body());
            System.out.println("MCP INCOMPLETE PRIVATE THEN SUPPLEMENTED registration="
                    + receipt.get("registrationId").getAsString());
        }
    }
}

