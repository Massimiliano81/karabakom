// SPDX-License-Identifier: Apache-2.0
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import com.google.gson.*;

/** Independent provider process that submits an A2A document over the public Server route. */
public class PackagedA2aProvider {
    public static void main(String[] args) throws Exception {
        var source = JsonParser.parseString(Files.readString(Path.of(args[1])));
        var fields = new JsonObject();
        fields.add("source",source);
        fields.addProperty("attempt",UUID.randomUUID().toString());
        fields.addProperty("revision","7");
        fields.addProperty("key","1".equals(System.getenv("R13B_MULTI")) ? "packaged-a2a" : "packaged");
        if (args.length < 5 || !"acquire".equals(args[4]))
            fields.addProperty("documentBase64",Base64.getEncoder().encodeToString(Files.readAllBytes(Path.of(args[2]))));
        var request = HttpRequest.newBuilder(URI.create(args[0]))
                .header("Authorization","Bearer "+System.getenv("A2A_PROVIDER_TOKEN"))
                .header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(fields.toString(),StandardCharsets.UTF_8)).build();
        var response = HttpClient.newHttpClient().send(request,HttpResponse.BodyHandlers.ofString());
        if (response.statusCode()!=202) throw new AssertionError("A2A intake "+response.statusCode()+" "+response.body());
        var receipt = JsonParser.parseString(response.body()).getAsJsonObject();
        if (!"PRIVATE_QUALIFICATION".equals(receipt.get("status").getAsString()))
            throw new AssertionError("A2A intake state: "+receipt);
        if (args.length > 4 && "acquire".equals(args[4])) {
            var replay = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
            if (replay.statusCode() != 200 || !receipt.get("registrationId").equals(
                    JsonParser.parseString(replay.body()).getAsJsonObject().get("registrationId")))
                throw new AssertionError("A2A acquired registration replay changed identity");
            System.out.println("A2A ACQUISITION REPLAYED");
        }
        System.out.println("A2A provider registration="+receipt.get("registrationId").getAsString());
        var supplement = new JsonObject();
        supplement.addProperty("registration",receipt.get("registrationId").getAsString());
        supplement.addProperty("skillId","OrchestrateInternalWork");
        supplement.addProperty("attempt",UUID.randomUUID().toString());
        supplement.addProperty("documentBase64",Base64.getEncoder().encodeToString(Files.readAllBytes(Path.of(args[3]))));
        var supplemented = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create(args[0].replaceAll("/acquire$", "")+"/supplement"))
                .header("Authorization","Bearer "+System.getenv("A2A_PROVIDER_TOKEN"))
                .header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(supplement.toString(),StandardCharsets.UTF_8)).build(),
                HttpResponse.BodyHandlers.ofString());
        var second = Path.of(args[3]).resolveSibling("a2a-supplement-2.json");
        String state = supplemented.statusCode()==202 ? JsonParser.parseString(supplemented.body())
                .getAsJsonObject().get("state").getAsString() : "";
        if (supplemented.statusCode()!=202 || !Set.of("PENDING_CONFIRMATION","PRIVATE_QUALIFICATION",
                "EXCEPTION_TRIAGE").contains(state))
            throw new AssertionError("A2A supplement "+supplemented.statusCode()+" "+supplemented.body());
        if (Files.exists(second)) {
            supplement.addProperty("skillId","OrchestrateInternalWorkSecondary");
            supplement.addProperty("attempt",UUID.randomUUID().toString());
            supplement.addProperty("documentBase64",Base64.getEncoder().encodeToString(Files.readAllBytes(second)));
            supplemented = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                    URI.create(args[0].replaceAll("/acquire$", "")+"/supplement"))
                    .header("Authorization","Bearer "+System.getenv("A2A_PROVIDER_TOKEN"))
                    .header("Content-Type","application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(supplement.toString(),StandardCharsets.UTF_8)).build(),
                    HttpResponse.BodyHandlers.ofString());
            state = supplemented.statusCode()==202 ? JsonParser.parseString(supplemented.body())
                    .getAsJsonObject().get("state").getAsString() : "";
        }
        if (!"PENDING_CONFIRMATION".equals(state))
            throw new AssertionError("A2A aggregate qualification "+state+" "+supplemented.body());
        System.out.println("A2A authenticated supplement accepted");
    }
}

