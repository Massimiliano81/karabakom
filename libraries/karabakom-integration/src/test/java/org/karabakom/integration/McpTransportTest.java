// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

/** Proves the restricted MCP POST shape over pinned TLS destinations. The immutable
 * certificate contexts are shared; each case owns its listener and credential directory. */
class McpTransportTest {
    @TempDir Path directory;
    @TempDir static Path certificateDirectory;
    private static AcquisitionTest.TlsFixture validCertificate;
    private static AcquisitionTest.TlsFixture expiredCertificate;
    private static int keytoolStartsBefore;
    private static final InetAddress ADDRESS=AcquisitionTest.fixtureAddress();
    private static final SecureAcquisition.Limits LIMITS=SecureAcquisition.Limits.defaults();

    @BeforeAll static void certificates() throws Exception {
        keytoolStartsBefore=AcquisitionTest.KEYTOOL_STARTS.get();
        validCertificate=AcquisitionTest.tlsFixture(certificateDirectory,false);
        expiredCertificate=AcquisitionTest.tlsFixture(certificateDirectory,true);
    }

    @AfterAll static void reportFixtureStarts() {
        System.out.println("MCP_TLS_KEYTOOL_STARTS="
                + (AcquisitionTest.KEYTOOL_STARTS.get()-keytoolStartsBefore));
    }

    @Test void rejectsChangedAndMixedDnsBeforePosting() throws Exception {
        var fixture=validCertificate;
        try (var listener=(SSLServerSocket)fixture.context().getServerSocketFactory().createServerSocket(0,1,ADDRESS)) {
            var source=new ContractSource(UUID.randomUUID(),"mcp",McpCatalogAdapter.FORMAT,
                    new McpCatalogAdapter().identity());
            var grant=new AcquisitionGrant(source,URI.create("https://fixture.test:"+listener.getLocalPort()+"/mcp"),
                    Set.of(ADDRESS),null,fixture.trust());
            for (InetAddress[] answers:List.of(new InetAddress[]{InetAddress.ofLiteral("10.0.0.1")},
                    new InetAddress[]{ADDRESS,InetAddress.ofLiteral("10.0.0.1")},
                    new InetAddress[]{ADDRESS,InetAddress.ofLiteral("127.0.0.1")}))
                assertEquals("DNS_DENIED",assertThrows(IOException.class,()->MetadataTransport.mcp(grant,answers,
                        LIMITS,()->{},"tools/list",null)).getMessage());
            listener.setSoTimeout(100);
            assertThrows(SocketTimeoutException.class,listener::accept);
        }
    }

    @Test void rejectsBadTlsBeforeResolvingPostCredential() throws Exception {
        var fixture=validCertificate;
        var source=new ContractSource(UUID.randomUUID(),"mcp",McpCatalogAdapter.FORMAT,
                new McpCatalogAdapter().identity());
        var missing=new CredentialReference.Mounted(directory,"absent-secret");
        for (String host:List.of("other.test","fixture.test")) {
            try (var listener=(SSLServerSocket)fixture.context().getServerSocketFactory().createServerSocket(0,1,ADDRESS)) {
                var grant=new AcquisitionGrant(source,URI.create("https://"+host+":"+listener.getLocalPort()+"/mcp"),
                        Set.of(ADDRESS),missing,host.equals("fixture.test")?null:fixture.trust());
                var server=new FutureTask<Void>(()->{
                    try (var peer=(SSLSocket)listener.accept()) { peer.setSoTimeout(3000); peer.startHandshake(); }
                    catch (IOException expected) { }
                    return null;
                });
                Thread.ofVirtual().start(server);
                assertThrows(SSLException.class,()->MetadataTransport.mcp(grant,new InetAddress[]{ADDRESS},
                        LIMITS,()->{},"server/discover",null));
                server.get(5,TimeUnit.SECONDS);
            }
        }
    }

    @Test void rejectsExpiredPostCertificateBeforeResolvingCredential() throws Exception {
        var fixture=expiredCertificate;
        var source=new ContractSource(UUID.randomUUID(),"mcp",McpCatalogAdapter.FORMAT,
                new McpCatalogAdapter().identity());
        try (var listener=(SSLServerSocket)fixture.context().getServerSocketFactory().createServerSocket(0,1,ADDRESS)) {
            var grant=new AcquisitionGrant(source,URI.create("https://fixture.test:"+listener.getLocalPort()+"/mcp"),
                    Set.of(ADDRESS),new CredentialReference.Mounted(directory,"absent-secret"),fixture.trust());
            var server=new FutureTask<Void>(()->{
                try (var peer=(SSLSocket)listener.accept()) { peer.setSoTimeout(3000); peer.startHandshake(); }
                catch (IOException expected) { }
                return null;
            });
            Thread.ofVirtual().start(server);
            assertThrows(SSLException.class,()->MetadataTransport.mcp(grant,new InetAddress[]{ADDRESS},
                    LIMITS,()->{},"tools/list",null));
            server.get(5,TimeUnit.SECONDS);
        }
    }

    @Test void isolatesCredentialsByConfiguredPostDestination() throws Exception {
        var fixture=validCertificate;
        Files.writeString(directory.resolve("first-token"),"synthetic-first");
        Files.writeString(directory.resolve("second-token"),"synthetic-second");
        for (String token:List.of("first","second")) {
            try (var listener=(SSLServerSocket)fixture.context().getServerSocketFactory().createServerSocket(0,1,ADDRESS)) {
                var source=new ContractSource(UUID.randomUUID(),token,McpCatalogAdapter.FORMAT,
                        new McpCatalogAdapter().identity());
                var grant=new AcquisitionGrant(source,URI.create("https://fixture.test:"+listener.getLocalPort()+"/"+token),
                        Set.of(ADDRESS),new CredentialReference.Mounted(directory,token+"-token"),fixture.trust());
                var server=new FutureTask<Void>(()->{
                    try (var peer=listener.accept()) {
                        peer.setSoTimeout(3000);
                        var in=new BufferedReader(new InputStreamReader(peer.getInputStream(),StandardCharsets.US_ASCII));
                        var headers=new ArrayList<String>();
                        for (String line;(line=in.readLine())!=null && !line.isEmpty();) headers.add(line);
                        assertEquals("POST /"+token+" HTTP/1.1",headers.getFirst());
                        assertTrue(headers.contains("Authorization: Bearer synthetic-"+token));
                        assertFalse(headers.contains("Authorization: Bearer synthetic-"+(token.equals("first")?"second":"first")));
                        int length=headers.stream().filter(h->h.startsWith("Content-Length: "))
                                .mapToInt(h->Integer.parseInt(h.substring(16))).findFirst().orElseThrow();
                        for (int remaining=length;remaining>0;) {
                            int count=in.read(new char[Math.min(remaining,1024)]);
                            if (count<0) throw new EOFException();
                            remaining-=count;
                        }
                        byte[] body="{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"tools\":[]}}".getBytes(StandardCharsets.US_ASCII);
                        peer.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                                +body.length+"\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                        peer.getOutputStream().write(body);
                    }
                    return null;
                });
                Thread.ofVirtual().start(server);
                var result=MetadataTransport.mcp(grant,new InetAddress[]{ADDRESS},LIMITS,()->{},"tools/list",null);
                assertEquals("application/json",result.evidence().media());
                assertFalse(result.evidence().toString().contains("synthetic-"));
                server.get(5,TimeUnit.SECONDS);
            }
        }
    }

    @ParameterizedTest @ValueSource(strings={"missing-id","wrong-id","rpc-error","wrong-version","invalid-json"})
    void rejectsMalformedJsonRpcResult(String kind) throws Exception {
        String response=switch(kind) {
            case "missing-id" -> "{\"jsonrpc\":\"2.0\",\"result\":{\"tools\":[]}}";
            case "wrong-id" -> "{\"jsonrpc\":\"2.0\",\"id\":2,\"result\":{\"tools\":[]}}";
            case "rpc-error" -> "{\"jsonrpc\":\"2.0\",\"id\":1,\"error\":{\"code\":-1,\"message\":\"bad\"}}";
            case "wrong-version" -> "{\"jsonrpc\":\"1.0\",\"id\":1,\"result\":{\"tools\":[]}}";
            default -> "not-json";
        };
        assertThrows(RuntimeException.class,()->McpCatalogAdapter.result(response));
    }

    @Test void sendsOnlyMetadataMethodWithPinnedPeerAndScopedBearer() throws Exception {
        var fixture=validCertificate;
        Files.writeString(directory.resolve("mcp-bearer"),"fixture-only-token");
        try (var listener=(SSLServerSocket)fixture.context().getServerSocketFactory().createServerSocket(0,1,ADDRESS)) {
            var source=new ContractSource(UUID.randomUUID(),"mcp",McpCatalogAdapter.FORMAT,
                    new McpCatalogAdapter().identity());
            var grant=new AcquisitionGrant(source,URI.create("https://fixture.test:"+listener.getLocalPort()+"/mcp"),
                    Set.of(ADDRESS),new CredentialReference.Mounted(directory,"mcp-bearer"),fixture.trust());
            var server=new FutureTask<Void>(() -> {
                try (var peer=listener.accept()) {
                    peer.setSoTimeout(3000);
                    var in=new BufferedReader(new InputStreamReader(peer.getInputStream(),StandardCharsets.US_ASCII));
                    var headers=new ArrayList<String>();
                    for (String line;(line=in.readLine())!=null && !line.isEmpty();) headers.add(line);
                    assertEquals("POST /mcp HTTP/1.1",headers.getFirst());
                    assertTrue(headers.contains("Mcp-Method: tools/list"));
                    assertTrue(headers.contains("MCP-Protocol-Version: 2026-07-28"));
                    assertTrue(headers.contains("Authorization: Bearer fixture-only-token"));
                    int length=headers.stream().filter(h->h.startsWith("Content-Length: "))
                            .mapToInt(h->Integer.parseInt(h.substring(16))).findFirst().orElseThrow();
                    char[] body=new char[length];
                    int read=0;
                    while (read<length) {
                        int count=in.read(body,read,length-read);
                        if (count<0) throw new EOFException();
                        read+=count;
                    }
                    String request=new String(body);
                    assertTrue(request.contains("\"method\":\"tools/list\""));
                    assertTrue(request.contains("\"cursor\":\"next\""));
                    assertFalse(request.contains("tools/call"));
                    String response="{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"tools\":[]}}";
                    byte[] data=response.getBytes(StandardCharsets.US_ASCII);
                    peer.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                            +data.length+"\r\n\r\n"+response).getBytes(StandardCharsets.US_ASCII));
                }
                return null;
            });
            Thread.ofVirtual().start(server);
            var document=MetadataTransport.mcp(grant,new InetAddress[]{ADDRESS},LIMITS,()->{},"tools/list","next");
            assertEquals("application/json",document.evidence().media());
            assertEquals(0,McpCatalogAdapter.result(new String(document.bytes(),StandardCharsets.UTF_8))
                    .getAsJsonArray("tools").size());
            server.get(5,TimeUnit.SECONDS);
            assertThrows(IllegalArgumentException.class,()->MetadataTransport.mcp(grant,new InetAddress[]{ADDRESS},
                    LIMITS,()->{},"tools/call",null));
        }
    }

    @ParameterizedTest @ValueSource(strings={"redirect","sse","oversized"})
    void rejectsUnsupportedMetadataResponses(String kind) throws Exception {
        var fixture=validCertificate;
        try (var listener=(SSLServerSocket)fixture.context().getServerSocketFactory().createServerSocket(0,1,ADDRESS)) {
            var source=new ContractSource(UUID.randomUUID(),"mcp",McpCatalogAdapter.FORMAT,
                    new McpCatalogAdapter().identity());
            var grant=new AcquisitionGrant(source,URI.create("https://fixture.test:"+listener.getLocalPort()+"/mcp"),
                    Set.of(ADDRESS),null,fixture.trust());
            var server=new FutureTask<Void>(() -> {
                try (var peer=listener.accept()) {
                    peer.setSoTimeout(3000);
                    var in=new BufferedReader(new InputStreamReader(peer.getInputStream(),StandardCharsets.US_ASCII));
                    for (String line;(line=in.readLine())!=null && !line.isEmpty();) { }
                    String response=switch (kind) {
                        case "redirect" -> "HTTP/1.1 302 Found\r\nLocation: https://elsewhere.test/mcp\r\nContent-Length: 0\r\n\r\n";
                        case "sse" -> "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\nContent-Length: 0\r\n\r\n";
                        default -> "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: 999999999\r\n\r\n";
                    };
                    peer.getOutputStream().write(response.getBytes(StandardCharsets.US_ASCII));
                }
                return null;
            });
            Thread.ofVirtual().start(server);
            assertThrows(IOException.class,()->MetadataTransport.mcp(grant,new InetAddress[]{ADDRESS},
                    LIMITS,()->{},"server/discover",null));
            server.get(5,TimeUnit.SECONDS);
        }
    }
}
