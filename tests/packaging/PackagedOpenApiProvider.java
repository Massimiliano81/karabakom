// SPDX-License-Identifier: Apache-2.0
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import com.google.gson.*;

/** Independent provider process that submits an OpenAPI document over the public Server route. */
public class PackagedOpenApiProvider {
    public static void main(String[] args) throws Exception {
        var source = JsonParser.parseString(Files.readString(Path.of(args[1])));
        var fields = new JsonObject();
        fields.add("source",source);
        fields.addProperty("attempt",UUID.randomUUID().toString());
        fields.addProperty("revision","1");
        fields.addProperty("key","1".equals(System.getenv("R13B_MULTI")) ? "packaged-openapi" : "packaged");
        if (args.length < 4 || !"acquire".equals(args[3]))
            fields.addProperty("documentBase64",Base64.getEncoder().encodeToString(Files.readAllBytes(Path.of(args[2]))));
        var request = HttpRequest.newBuilder(URI.create(args[0]))
                .header("Authorization","Bearer "+System.getenv("OPENAPI_PROVIDER_TOKEN"))
                .header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(fields.toString(),StandardCharsets.UTF_8)).build();
        var response = HttpClient.newHttpClient().send(request,HttpResponse.BodyHandlers.ofString());
        if (response.statusCode()!=202) throw new AssertionError("OpenAPI intake "+response.statusCode()+" "+response.body());
        var receipt = JsonParser.parseString(response.body()).getAsJsonObject();
        if (!"PRIVATE_QUALIFICATION".equals(receipt.get("status").getAsString()))
            throw new AssertionError("OpenAPI intake state: "+receipt);
        if (args.length > 3 && "acquire".equals(args[3])) {
            var replay = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
            if (replay.statusCode() != 200 || !receipt.get("registrationId").equals(
                    JsonParser.parseString(replay.body()).getAsJsonObject().get("registrationId")))
                throw new AssertionError("OpenAPI acquired registration replay changed identity");
            System.out.println("OPENAPI ACQUISITION REPLAYED");
        }
        System.out.println("OPENAPI provider registration="+receipt.get("registrationId").getAsString());
    }
}
