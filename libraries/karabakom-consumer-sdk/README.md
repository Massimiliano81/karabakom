# Karabakom Java Consumer SDK

Read authorized services, contracts and concepts using Java 27. This preview uses the JDK HTTPS client and Gson 2.15.0. No Spring, provider SDK, server libraries or AI service are required. The client never invokes providers.

## Start without a capability identifier

Use a trusted HTTPS origin and a supplier of installation tokens with `discovery:read`.
The REST client's `bootstrap()` reads `/.well-known/karabakom` without calling the supplier.
`choices()` performs this check automatically, then posts an empty JSON object to the authorized
same-origin choices endpoint. Select a key from the returned output map for the following search.
The application handles token acquisition and renewal. Existing direct searches do not require the index.
An optional MCP address is informational and requires its own trusted audience and token.

```java
try (var client = ConsumerClient.rest(origin, tokenSupplier, Duration.ofSeconds(10))) {
    var choices = client.choices();
    System.out.println(choices.outputs());
    // After selecting an output by its meaning
    var result = client.search(Search.builder().composition(choices.composition())
            .outputs(java.util.List.of(Field.builder().meaning(selectedIri).build())).build());
}
```

## Install locally

Run from the repository root with a Java 27 JDK and Maven.

```sh
mvn -B -pl libraries/karabakom-consumer-sdk -am install
```

Add the local dependency to the consuming application's POM. This snapshot has not been published to Maven Central.

```xml
<dependency>
    <groupId>org.karabakom</groupId>
    <artifactId>karabakom-consumer-sdk</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

## Search

Supply the exact MCP HTTPS resource URL in `KB_MCP_URL`, the installed composition digest in `KB_COMPOSITION` and an exact capability IRI in `KB_CAPABILITY`. Obtain a short-lived access token for this MCP resource through the application's identity service. Supply `KB_TOKEN` privately. Never put tokens on the command line or in source control. Configure the JVM trust store for the server certificate.

```java
import java.net.URI;
import java.time.Duration;
import org.karabakom.consumer.ConsumerClient;
import org.karabakom.consumer.ConsumerException;
import org.karabakom.consumer.Models.*;

void search() throws InterruptedException {
    try (var client = ConsumerClient.mcp(URI.create(System.getenv("KB_MCP_URL")),
            () -> System.getenv("KB_TOKEN"), Duration.ofSeconds(10))) {
        var query = Search.builder().composition(System.getenv("KB_COMPOSITION"))
                .capability(System.getenv("KB_CAPABILITY")).build();
        for (var match : client.search(query).compatible()) {
            System.out.println(match.offering());
        }
    } catch (ConsumerException failure) {
        System.err.println(failure.code());
    }
}
```

The [runnable example](../../examples/consumer-sdk/SearchServices.java) also reads visible contract parameters. From the repository root after installing, run the following in a POSIX shell. On Windows use the platform classpath separator and paths.

```sh
SDK=libraries/karabakom-consumer-sdk/target/karabakom-consumer-sdk-0.1.0-SNAPSHOT.jar
GSON="$HOME/.m2/repository/com/google/code/gson/gson/2.15.0/gson-2.15.0.jar"
java -cp "$SDK:$GSON" examples/consumer-sdk/SearchServices.java
```

## API and compatibility

- `ConsumerClient.mcp(resource, tokens, timeout)` supports Karabakom's MCP 2026-07-28 HTTPS JSON tools. `ConsumerClient.rest(origin, tokens, timeout)` supports v1 search and choices. For REST, pass an HTTPS origin without a path and an installation-audience token. Keep the two audiences separate. Each call obtains a token without the Bearer prefix from the supplied function. The application owns renewal. Use try-with-resources. The positive duration controls connection and request timeouts.
- `search(Search)` needs `discovery:read`. Provide composition plus a capability or required outputs such as `outputs(List.of(Field.builder().meaning(outputIri).build()))`. Read `compatible()`, `conditional()`, `rejected()` and `truncated()`. Each candidate carries its capability, exact offering and contract references and any visible binding. The server decides membership and ranking. Omitted or false `includeUnavailable` selects live services. Explicit true requires a catalog grant and may return NO_ACTIVE_INSTANCE. Never infer permission to execute from a match.
- `describe(new DetailInput(Kind.CONTRACT, match.contract()))` needs `describe:read`. OFFERING and BINDING take the corresponding exact revisions. Check the composition and snapshot before combining responses. Direct capability description is unsupported. Retrieve the capability identifier from the candidate.
- `concepts(ConceptInput.builder().mode(Mode.LABEL).value("temperature").build())` needs `concepts:read` and returns concept matches and composition. All operations also require corresponding local grants.
- `Models` records preserve the v1 wire names. Null means omitted. Explicit empty collections and UNKNOWN remain distinct. Set `requireInputSchema(true)` and `requireOutputSchema(true)` independently or together for one binding. False and omission retain defaults. MCP tools require an input schema and may omit output. A2A skills may omit either. Explicit empty schemas count. Absent and unknown declarations do not. OpenAPI parameters can establish input. Native and OpenAPI evidence is interpreted by the server.
- Handle `ConsumerException.code()` and `status()`. HTTP 401 suggests checking audience and expiry, 403 requires checking grants, and 429 or RATE_LIMITED calls for waiting. RESOURCE_NOT_AVAILABLE may hide an inaccessible revision. TIMEOUT, TLS_ERROR, TRANSPORT_ERROR, RPC_ERROR and INVALID_RESPONSE indicate failures. Status zero means no usable HTTP response. The client rejects redirects, oversized responses (4 MiB), wrong compositions and incomplete or unmodeled v1 result fields. It performs no automatic catalog fallback. Propagate interruption separately.

## Verification

Run the module tests with Maven. After packaging the Server, run `python3 tests/packaging/verify-java-consumer.py` from the root with JAVA_HOME set and the existing packaged test prerequisites. The external probe compiles using only the consumer JAR and Gson. Regenerate immutable models with `python3 tests/packaging/java-consumer-models.py > libraries/karabakom-consumer-sdk/src/main/java/org/karabakom/consumer/Models.java` using PyYAML. The [v1 discovery](../../docs/discovery-v1.yaml) and [exploration](../../docs/exploration-v1.yaml) contracts remain authoritative.
