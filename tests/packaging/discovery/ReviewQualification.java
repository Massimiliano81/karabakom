// SPDX-License-Identifier: Apache-2.0
import java.lang.reflect.*;
import java.util.concurrent.atomic.*;
import org.karabakom.persistence.*;
import org.karabakom.registration.RegistrationHttp;
import org.karabakom.registry.SemanticRegistry;

/** Disposable HTTPS service used after cold restart. Its persistence decorator injects
 * one exception at the final authorization callback of the first review publication.
 * The actual transaction, registry, token verifier and HTTP adapter come from packaged JARs. */
class ReviewQualification {
    public static void main(String[] args) throws Exception {
        var failOnce = new AtomicBoolean(true);
        RegistrationHttp.start(args,(security,store,owners) -> {
            var decorated = (EnterpriseKnowledgeStore)Proxy.newProxyInstance(store.getClass().getClassLoader(),
                    new Class<?>[]{EnterpriseKnowledgeStore.class,RegistrationInbox.class,RegistryJournal.class},
                    (proxy,method,values) -> {
                        if (method.getName().equals("publishReview")) {
                            var authorize = (Runnable) values[5];
                            var calls = new AtomicInteger();
                            values[5] = (Runnable) () -> {
                                authorize.run();
                                if (calls.incrementAndGet()==2 && failOnce.compareAndSet(true,false))
                                    throw new IllegalStateException("qualification fault after staging");
                            };
                        }
                        try { return method.invoke(store,values); }
                        catch (InvocationTargetException failure) { throw failure.getCause(); }
                    });
            return new SemanticRegistry(security,decorated,owners);
        });
        System.in.transferTo(java.io.OutputStream.nullOutputStream());
        System.exit(0);
    }
}
