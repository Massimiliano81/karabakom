// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.KeyStore;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises destination grants and single-use TLS connections against disposable private fixtures. */
class AcquisitionTest {
    @TempDir static Path directory;
    private static KeyStore anchors;
    private static SSLContext server;
    static InetAddress fixtureAddress() {
        try {
            return NetworkInterface.networkInterfaces().flatMap(NetworkInterface::inetAddresses)
                    .filter(a -> a instanceof Inet4Address && a.isSiteLocalAddress())
                    .findFirst().orElseThrow(() -> new IllegalStateException("Private local fixture address required"));
        } catch (SocketException e) { throw new IllegalStateException("Local fixture unavailable"); }
    }
    private static final InetAddress LOCAL = fixtureAddress();
    private static final ContractSource SOURCE = new ContractSource(UUID.randomUUID(), "v1",
            SyntheticAdapter.FORMAT, new SyntheticAdapter().identity());

    @BeforeAll static void certificates() throws Exception {
        var fixture = tlsFixture(directory,false);
        server = fixture.context();
        anchors = fixture.trust();
    }

    record TlsFixture(SSLContext context, KeyStore trust) {}
    static final java.util.concurrent.atomic.AtomicInteger KEYTOOL_STARTS = new java.util.concurrent.atomic.AtomicInteger();

    static TlsFixture tlsFixture(Path parent, boolean expired) throws Exception {
        Path dir = Files.createTempDirectory(parent,"tls");
        Path keys = dir.resolve("keys.p12");
        Path ca = dir.resolve("ca.p12");
        keytool(dir,"-genkeypair","-keystore",ca.toString(),"-alias","ca","-keyalg","RSA","-dname","CN=Fixture CA",
                "-startdate","-5d","-validity","30","-ext","bc:c");
        keytool(dir,"-exportcert","-keystore",ca.toString(),"-alias","ca","-file","ca.der");
        keytool(dir,"-genkeypair","-keystore",keys.toString(),"-alias","fixture","-keyalg","RSA","-dname","CN=fixture.test");
        keytool(dir,"-certreq","-keystore",keys.toString(),"-alias","fixture","-file","request");
        keytool(dir,"-gencert","-keystore",ca.toString(),"-alias","ca","-infile","request","-outfile","leaf",
                "-ext","SAN=dns:fixture.test","-startdate",expired ? "-3d" : "-1d","-validity",expired ? "1" : "10");
        keytool(dir,"-importcert","-keystore",keys.toString(),"-alias","ca","-file","ca.der");
        keytool(dir,"-importcert","-keystore",keys.toString(),"-alias","fixture","-file","leaf");
        var store = KeyStore.getInstance(keys.toFile(),"fixture-pass".toCharArray());
        var km = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        km.init(store,"fixture-pass".toCharArray());
        var context = SSLContext.getInstance("TLS");
        context.init(km.getKeyManagers(),null,null);
        var trust = KeyStore.getInstance("PKCS12");
        trust.load(null,null);
        trust.setCertificateEntry("ca",store.getCertificate("ca"));
        return new TlsFixture(context,trust);
    }

    private static void keytool(Path dir, String... args) throws Exception {
        var command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"),"bin","keytool").toString()));
        command.addAll(List.of(args));
        command.addAll(List.of("-noprompt","-storetype","PKCS12","-storepass","fixture-pass"));
        var process = new ProcessBuilder(command).directory(dir.toFile()).redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        KEYTOOL_STARTS.incrementAndGet();
        try { assertTrue(process.waitFor(30,TimeUnit.SECONDS)); assertEquals(0,process.exitValue()); }
        finally { process.destroyForcibly(); }
    }

    private static AcquisitionGrant grant(String uri, Set<InetAddress> peers, CredentialReference secret, KeyStore trust) {
        return new AcquisitionGrant(SOURCE,URI.create(uri),peers,secret,trust);
    }

    @ParameterizedTest @ValueSource(strings={"http://fixture.test/a","https://u@fixture.test/a","https://fixture.test/%2e",
            "https://fixture.test/a/../b","https://fixture.test/../a","https://fixture.test/a?q=1","https://127.1/a",
            "https://0x7f000001/a","https://metadata.google.internal/a","https://xn--p1ai.test/a"})
    void rejectsAmbiguousOrUnauthorizedForms(String uri) {
        assertThrows(IllegalArgumentException.class, () -> grant(uri,Set.of(LOCAL),null,anchors));
    }

    @ParameterizedTest @ValueSource(strings={"127.0.0.1","::1","0.0.0.0","169.254.169.254","100.100.100.200","168.63.129.16",
            "224.1.1.1","::","fe80::1","ff02::1","2001:db8::1","fd00:ec2::23","fd00:ec2::254"})
    void rejectsSpecialPeers(String address) {
        assertThrows(IllegalArgumentException.class, () -> grant("https://fixture.test/a",
                Set.of(InetAddress.ofLiteral(address)),null,anchors));
    }

    @Test void privateIpv6RequiresExactPeerAndPort() {
        var address = InetAddress.ofLiteral("fd12:3456::1");
        assertDoesNotThrow(()->grant("https://[fd12:3456::1]:8443/doc",Set.of(address),null,anchors));
        assertThrows(IllegalArgumentException.class,()->grant("https://[fd12:3456::1]:8443/doc",Set.of(LOCAL),null,anchors));
        assertThrows(IllegalArgumentException.class,()->grant("https://fixture.test:65536/doc",Set.of(address),null,anchors));
        assertThrows(IllegalArgumentException.class,()->grant("https://[::ffff:127.0.0.1]/doc",Set.of(address),null,anchors));
    }

    @Test void rotatesMountedBearerAndSanitizesFailures() throws Exception {
        var reference = new CredentialReference.Mounted(directory,"rotating");
        assertEquals("CREDENTIAL_MISSING",assertThrows(IOException.class,()->CredentialResolver.bearer(reference,16)).getMessage());
        for (String token : List.of("synthetic-one","synthetic-two")) {
            Files.writeString(directory.resolve("rotating"),token);
            assertArrayEquals(token.getBytes(StandardCharsets.US_ASCII),CredentialResolver.bearer(reference,16));
        }
        assertEquals("CREDENTIAL_INVALID",assertThrows(IOException.class,()->CredentialResolver.bearer(reference,3)).getMessage());
        assertThrows(IllegalArgumentException.class,()->new CredentialReference.Mounted(directory,"../key"));
    }

    @Test void resolvesOnlyNamedSyntheticEnvironmentReference() throws Exception {
        // Fixture passes an exact synthetic variable to a child JVM so normal Maven runs need no shell setup.
        var builder = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                "-cp",System.getProperty("java.class.path"),EnvProbe.class.getName());
        builder.environment().put("KB_ACQUISITION_FIXTURE","synthetic-example");
        var child = builder.start();
        try { assertTrue(child.waitFor(15,TimeUnit.SECONDS)); assertEquals(0,child.exitValue()); }
        finally { child.destroyForcibly(); }
    }

    /** Child fixture compares the value in memory and emits no credential text. */
    public static final class EnvProbe {
        public static void main(String[] args) throws Exception {
            byte[] token = CredentialResolver.bearer(new CredentialReference.Environment("KB_ACQUISITION_FIXTURE"),64);
            if (!Arrays.equals(token,"synthetic-example".getBytes(StandardCharsets.US_ASCII))) throw new AssertionError();
            Arrays.fill(token,(byte)0);
        }
    }

    private SecureAcquisition.Document exchange(String host, KeyStore trust, String response, CredentialReference credential,
                                                  java.util.function.Consumer<List<String>> check) throws Exception {
        return exchange(server,host,trust,response,credential,check);
    }

    private SecureAcquisition.Document exchange(SSLContext context,String host,KeyStore trust,String response,
            CredentialReference credential,java.util.function.Consumer<List<String>> check) throws Exception {
        return exchange(context,host,trust,response,credential,check,SecureAcquisition.Limits.defaults());
    }

    private SecureAcquisition.Document exchange(SSLContext context,String host,KeyStore trust,String response,
            CredentialReference credential,java.util.function.Consumer<List<String>> check,SecureAcquisition.Limits limits) throws Exception {
        try (var listener = (SSLServerSocket)context.getServerSocketFactory().createServerSocket(0,1,LOCAL)) {
            var grant = grant("https://"+host+":"+listener.getLocalPort()+"/description",Set.of(LOCAL),credential,trust);
            var fixture = new FutureTask<Void>(() -> {
                try (var peer = listener.accept()) {
                    // A multihomed host may route the client through another local interface.
                    assertEquals(LOCAL, peer.getLocalAddress());
                    assertNotNull(NetworkInterface.getByInetAddress(peer.getInetAddress()));
                    peer.setSoTimeout(4000);
                    var reader = new BufferedReader(new InputStreamReader(peer.getInputStream(),StandardCharsets.US_ASCII));
                    List<String> headers = new ArrayList<>();
                    for (String line; (line=reader.readLine())!=null && !line.isEmpty();) headers.add(line);
                    check.accept(headers);
                    peer.getOutputStream().write(response.getBytes(StandardCharsets.US_ASCII));
                } catch (IOException disconnected) { if (!response.isEmpty()) throw disconnected; }
                return null;
            });
            Thread.ofVirtual().start(fixture);
            try {
                return MetadataTransport.get(grant,new InetAddress[]{LOCAL},limits,()->{});
            } finally { fixture.get(6,TimeUnit.SECONDS); }
        }
    }

    @Test void bindsTlsAndBearerToSelectedAddress() throws Exception {
        Files.writeString(directory.resolve("bearer"),"synthetic-token");
        var doc = exchange("fixture.test",anchors,"HTTP/1.1 200 OK\r\nContent-Length: 2\r\n\r\nok",
                new CredentialReference.Mounted(directory,"bearer"), h -> {
                    assertTrue(h.getFirst().equals("GET /description HTTP/1.1"));
                    assertTrue(h.contains("Authorization: Bearer synthetic-token"));
                    assertTrue(h.stream().anyMatch(x -> x.startsWith("Host: fixture.test:")));
                });
        assertArrayEquals(new byte[]{111,107},doc.bytes());
        assertFalse(doc.evidence().toString().contains("synthetic-token"));
    }

    @Test void ignoresAmbientProxyAndNeverFollowsRedirectWithBearer() throws Exception {
        try (var trap = new ServerSocket(0,1,LOCAL)) {
            var previous = ProxySelector.getDefault();
            var selections = new java.util.concurrent.atomic.AtomicInteger();
            try {
                ProxySelector.setDefault(new ProxySelector() {
                    @Override public List<Proxy> select(URI uri) {
                        selections.incrementAndGet();
                        return List.of(new Proxy(Proxy.Type.SOCKS,new InetSocketAddress(LOCAL,trap.getLocalPort())));
                    }
                    @Override public void connectFailed(URI uri,SocketAddress addr,IOException e) { }
                });
                Files.writeString(directory.resolve("redirect-token"),"fixture-only");
                String redirect = "HTTP/1.1 302 Moved\r\nLocation: https://"+LOCAL.getHostAddress()+":"
                        +trap.getLocalPort()+"/other\r\n\r\n";
                assertEquals("REDIRECT_DENIED",assertThrows(IOException.class,()->exchange("fixture.test",anchors,redirect,
                        new CredentialReference.Mounted(directory,"redirect-token"),
                        h->assertTrue(h.contains("Authorization: Bearer fixture-only")))).getMessage());
                trap.setSoTimeout(100);
                assertThrows(SocketTimeoutException.class,trap::accept);
                assertEquals(0,selections.get());
            } finally { ProxySelector.setDefault(previous); }
        }
    }

    @Test void rejectsUntrustedAndWrongHostBeforeCredentialResolution() {
        var missing = new CredentialReference.Mounted(directory,"absent");
        assertThrows(SSLException.class,()->exchange("other.test",anchors,"",missing,h->fail()));
        assertThrows(SSLException.class,()->exchange("fixture.test",null,"",missing,h->fail()));
    }

    @Test void rejectsExpiredChain() throws Exception {
        var expired = tlsFixture(directory,true);
        assertThrows(SSLException.class,()->exchange(expired.context(),"fixture.test",expired.trust(),"",null,h->fail()));
    }

    @Test void limitsResponseReadWhileServerWithholdsHeaders() {
        var limits = new SecureAcquisition.Limits(100,1000,2000,150,5000,1024,1024,32,1);
        assertThrows(SocketTimeoutException.class,()->exchange(server,"fixture.test",anchors,"",null,headers->{
            try { Thread.sleep(500); } catch (InterruptedException stopped) { throw new AssertionError(stopped); }
        }, limits));
    }

    @Test void boundsTcpConnectUsingLocalBacklog() throws Exception {
        // Fill only this disposable listener's accept queue. Confirm that the kernel delays a connection
        // before checking the production connect timeout. No traffic leaves the fixture machine.
        List<Socket> clients = new ArrayList<>();
        try (var listener = new ServerSocket(0,1,LOCAL)) {
            var target = new InetSocketAddress(LOCAL,listener.getLocalPort());
            boolean delayed = false;
            for (int i=0; i<16 && !delayed; i++) {
                Socket client = new Socket(Proxy.NO_PROXY);
                clients.add(client);
                try { client.connect(target,100); } catch (SocketTimeoutException expected) { delayed=true; }
            }
            assertTrue(delayed,"Fixture requires an enforceable bounded accept backlog");
            var dest = grant("https://fixture.test:"+listener.getLocalPort()+"/",Set.of(LOCAL),null,anchors).destination;
            assertThrows(SocketTimeoutException.class,()->dest.connect(new InetAddress[]{LOCAL},150,3000));
        } finally { for (var client:clients) client.close(); }
    }

    @Test void streamsUnknownLengthAndBoundsHeadersAndBody() {
        assertEquals("DOCUMENT_LIMIT",assertThrows(IOException.class,()->exchange("fixture.test",anchors,
                "HTTP/1.1 200 OK\r\n\r\n"+"x".repeat(65537),null,h->{})).getMessage());
        assertEquals("HEADER_LIMIT",assertThrows(IOException.class,()->exchange("fixture.test",anchors,
                "HTTP/1.1 200 OK\r\nX-Large: "+"x".repeat(8192)+"\r\n\r\n",null,h->{})).getMessage());
    }

    @Test void rejectsMixedResolutionBeforeAnyConnect() throws Exception {
        try (var listener = new ServerSocket(0,1,LOCAL)) {
            var grant = grant("https://fixture.test:"+listener.getLocalPort()+"/",Set.of(LOCAL),null,anchors);
            assertEquals("DNS_DENIED",assertThrows(IOException.class,()->MetadataTransport.get(grant,
                    new InetAddress[]{LOCAL,InetAddress.ofLiteral("10.0.0.1")},SecureAcquisition.Limits.defaults(),()->{})).getMessage());
            listener.setSoTimeout(100);
            assertThrows(SocketTimeoutException.class,listener::accept);
        }
    }

    @ParameterizedTest @ValueSource(strings={"302 Moved\r\nLocation: https://other.test/",
            "200 OK\r\nContent-Encoding: gzip","200 OK\r\nTransfer-Encoding: chunked","200 OK\r\nContent-Length: 65537"})
    void rejectsRedirectionEncodingAndOversize(String headers) {
        assertThrows(IOException.class,()->exchange("fixture.test",anchors,"HTTP/1.1 "+headers+"\r\n\r\n",null,h->{}));
    }
}
