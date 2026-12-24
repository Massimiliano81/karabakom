// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.Semaphore;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.persistence.Tdb2KnowledgeStore.OntologyReceipt;
import org.karabakom.setup.OntologyInventory;
import static org.karabakom.registration.AdministrativeHttp.reply;

/** Local Administrator only. Never write the active composition or install network resources. */
final class OntologyAdministration {
    private static final String BASE = "/api/v1/admin/ontologies";
    private static final Gson JSON = new Gson();
    private static final int PAGE = 16;
    private final OntologyInventory inventory;
    private final Path directory;
    private final Tdb2KnowledgeStore store;
    private final Semaphore validation = new Semaphore(1);

    OntologyAdministration(Path directory, Tdb2KnowledgeStore store) throws IOException {
        this.inventory = store.ontologyInventory();
        this.directory = directory;
        this.store = store;
    }

    private record Row(String distribution,String entry,String name,String version,
                       String state,boolean protectedRoot,UUID receipt) {}

    private static Optional<OntologyReceipt> installed(OntologyInventory inventory, List<OntologyReceipt> history,
                                                        OntologyInventory.Edition edition) {
        return history.stream().filter(r -> inventory.identity().equals(r.inventory())
                && r.preview().edition().equals(edition)).findFirst();
    }

    private static String revision(OntologyInventory inventory,List<OntologyReceipt> history) {
        try {
            var hash = MessageDigest.getInstance("SHA-256");
            hash.update(inventory.identity().getBytes(StandardCharsets.US_ASCII));
            for (var item : history) hash.update(item.id().toString().getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(hash.digest());
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private static String text(JsonObject input,String name) {
        var value = input.get(name);
        if (value==null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()
                || value.getAsString().isBlank() || value.getAsString().length()>256) throw new IllegalArgumentException();
        return value.getAsString();
    }

    private static Object page(OntologyInventory inventory,List<OntologyReceipt> history,String revision,
                               boolean audit,int offset) {
        var entries = inventory.entries();
        int count = audit ? history.size() : entries.size();
        if (offset<0 || offset%PAGE!=0 || offset>0 && offset>=count) throw new IllegalArgumentException();
        int end = Math.min(count,offset+PAGE);
        var rows = new ArrayList<Object>();
        for (int i=offset;i<end;i++) {
            if (audit) {
                rows.add(history.get(i));
                continue;
            }
            var edition = entries.get(i);
            var installed = installed(inventory,history,edition);
            rows.add(new Row(edition.distribution(),edition.entry(),edition.name(),edition.version(),
                    edition.active() ? "ACTIVE" : installed.isPresent() ? "INSTALLED" : "AVAILABLE",
                    edition.protectedRoot(),installed.map(OntologyReceipt::id).orElse(null)));
        }
        var result = new LinkedHashMap<String,Object>();
        result.put("composition",inventory.composition());
        result.put("revision",revision);
        result.put("items",rows);
        if (end<count) result.put("nextOffset",end);
        return result;
    }

    void handle(HttpExchange exchange,String path,Runnable authorize) throws IOException {
        boolean acquired = false;
        try {
            String method = exchange.getRequestMethod();
            boolean first = method.equals("GET") && path.equals(BASE);
            String action = path.substring(BASE.length());
            if (!first && (!method.equals("POST") || !Set.of("/page","/history","/detail","/preview","/install").contains(action))) {
                reply(exchange,404,"Not found");
                return;
            }
            JsonObject input = first ? new JsonObject() : AdministrativeCommand.parse(exchange);
            var history = store.ontologyReceipts();
            var revision = revision(inventory,history);
            if (!first && !revision.equals(text(input,"revision"))) throw new ConcurrentModificationException();
            Object response;
            if (first || action.equals("/page") || action.equals("/history")) {
                if (!first && (!input.keySet().equals(Set.of("revision","offset"))
                        || !input.get("offset").isJsonPrimitive() || !input.getAsJsonPrimitive("offset").isNumber()))
                    throw new IllegalArgumentException();
                response = page(inventory,history,revision,action.equals("/history"),
                        first ? 0 : Math.toIntExact(input.get("offset").getAsLong()));
            } else if (action.equals("/detail")) {
                if (!input.keySet().equals(Set.of("revision","distribution","entry"))) throw new IllegalArgumentException();
                String distribution = text(input,"distribution"), entry = text(input,"entry");
                response = inventory.entries().stream().filter(e -> e.distribution().equals(distribution)
                        && e.aliases().contains(entry)).findFirst().orElseThrow();
            } else {
                boolean install = action.equals("/install");
                if (!input.keySet().equals(install ? Set.of("revision","distribution","entry","accept")
                        : Set.of("revision","distribution","entry"))) throw new IllegalArgumentException();
                String distribution = text(input,"distribution"), entry = text(input,"entry");
                String accepted = install ? text(input,"accept") : null;
                if (!(acquired = validation.tryAcquire())) {
                    reply(exchange,429,"VALIDATION_BUSY");
                    return;
                }
                authorize.run();
                OntologyInventory.Preview preview;
                try {
                    preview = inventory.preview(directory,distribution,entry);
                } catch (IllegalArgumentException | IOException invalid) {
                    reply(exchange,422,"ONTOLOGY_VALIDATION_FAILED");
                    return;
                }
                if (JSON.toJson(preview).getBytes(StandardCharsets.UTF_8).length>3500) {
                    reply(exchange,413,"ONTOLOGY_RESPONSE_LIMIT");
                    return;
                }
                if (install) {
                    if (!preview.digest().equals(accepted)) throw new ConcurrentModificationException();
                    response = store.stageOntology(history,inventory.identity(),preview,authorize);
                } else response = preview;
            }
            String body = JSON.toJson(response);
            if (body.getBytes(StandardCharsets.UTF_8).length>65536) {
                reply(exchange,413,"ONTOLOGY_RESPONSE_LIMIT");
                return;
            }
            if (!action.equals("/install") && !history.equals(store.ontologyReceipts()))
                throw new ConcurrentModificationException();
            authorize.run();
            reply(exchange,200,body);
        } catch (SecurityException denied) {
            reply(exchange,403,"Forbidden");
        } catch (ConcurrentModificationException stale) {
            reply(exchange,409,"REFRESH_REQUIRED");
        } catch (NoSuchElementException missing) {
            reply(exchange,404,"Unknown edition");
        } catch (IllegalArgumentException | ArithmeticException invalid) {
            reply(exchange,400,"Invalid ontology request");
        } catch (IllegalStateException conflict) {
            String code = Objects.toString(conflict.getMessage(),"");
            if (Set.of("PROTECTED_OR_ACTIVE","EXPLICIT_SELECTION","ONTOLOGY_LIMIT","DEPENDENCY_CYCLE").contains(code))
                reply(exchange,409,code);
            else reply(exchange,503,"Ontology operation unavailable");
        } catch (IOException | RuntimeException unavailable) {
            reply(exchange,503,"Ontology operation unavailable");
        } finally {
            if (acquired) validation.release();
        }
    }
}
