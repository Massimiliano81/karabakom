// SPDX-License-Identifier: Apache-2.0
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.Set;
import org.karabakom.discovery.DiscoveryHttp;
import org.karabakom.persistence.*;
import org.karabakom.registration.RegistrationHttp;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.setup.Installation;

/** Independent production HTTPS assembly with a test-only barrier at the final snapshot
 * observation. All publication and review authorization executes on the original TDB2
 * owner. The harness releases the reader after a real revocation transaction completes. */
class MappingRaceServer {
    public static void main(String[] args) throws Exception {
        Path directory=Path.of(args[0]);
        var factory=DiscoveryHttp.routes(new Installation(directory));
        RegistrationHttp.start(args,SemanticRegistry::new,(security,store,owners) -> {
            var proxy=(EnterpriseKnowledgeStore)Proxy.newProxyInstance(store.getClass().getClassLoader(),
                    store.getClass().getInterfaces(),(unused,method,values) -> {
                        if (method.getName().equals("describe") && ((Set<?>)values[0]).isEmpty()
                                && Files.deleteIfExists(directory.resolve("arm-race"))) {
                            Files.createFile(directory.resolve("reader-ready"));
                            long deadline=System.nanoTime()+4_000_000_000L;
                            while (!Files.exists(directory.resolve("writer-done")) && System.nanoTime()<deadline)
                                Thread.sleep(5);
                        }
                        try { return method.invoke(store,values); }
                        catch (InvocationTargetException e) { throw e.getCause(); }
                    });
            return factory.create(security,proxy,owners);
        });
        System.in.transferTo(java.io.OutputStream.nullOutputStream());
        System.exit(0);
    }
}
