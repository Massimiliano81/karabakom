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
import org.karabakom.persistence.OntologyLifecycle;
import org.karabakom.persistence.Tdb2KnowledgeStore.OntologyReceipt;
import org.karabakom.setup.OntologyInventory;
import org.karabakom.setup.ExternalOntology;
import org.karabakom.engine.matching.*;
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
        return history.stream().filter(r -> (r.importDecision()!=null || inventory.identity().equals(r.inventory()))
                && r.preview().edition().equals(edition)).findFirst();
    }

    private static String revision(OntologyInventory inventory,List<OntologyReceipt> history,OntologyLifecycle.State state) {
        try {
            var hash = MessageDigest.getInstance("SHA-256");
            hash.update(inventory.identity().getBytes(StandardCharsets.US_ASCII));
            for (var item : history) hash.update(item.id().toString().getBytes(StandardCharsets.US_ASCII));
            if (state.last()!=null) hash.update(state.last().toString().getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(hash.digest());
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private static String text(JsonObject input,String name) {
        var value = input.get(name);
        if (value==null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()
                || value.getAsString().isBlank() || value.getAsString().length()>256) throw new IllegalArgumentException();
        return value.getAsString();
    }

    private static List<OntologyInventory.Edition> entries(OntologyInventory inventory,List<OntologyReceipt> history) {
        var entries = new ArrayList<>(inventory.entries());
        for (var receipt : history)
            if (receipt.importDecision()!=null) entries.add(receipt.preview().edition());
        return entries;
    }

    private static String label(List<OntologyReceipt> history,UUID id) {
        return history.stream().filter(r -> r.id().equals(id)).map(r -> {
            var e = r.preview().edition();
            return e.name()+("default".equals(e.entry()) ? "" : " · "+e.entry())+" · "+e.version();
        }).findFirst().orElseThrow();
    }

    private static Object page(OntologyInventory inventory,List<OntologyReceipt> history,String revision,
                               boolean audit,int offset,OntologyLifecycle.State state,JsonObject input) {
        String query = input.has("query") ? text(input,"query").strip().toLowerCase(Locale.ROOT) : "";
        String kind = input.has("kind") ? text(input,"kind") : "ALL";
        String status = input.has("state") ? text(input,"state") : "ALL";
        if (!Set.of("ALL","CUSTOMER","PACKAGED").contains(kind)
                || !Set.of("ALL","AVAILABLE","INSTALLED","ACTIVE","RETIRED").contains(status)
                || offset<0 || offset%PAGE!=0) throw new IllegalArgumentException();
        var rows = new ArrayList<Object>();
        var counts = new TreeMap<String,Integer>();
        int count = 0;
        if (audit) {
            count = history.size();
            if (offset<count) rows.addAll(history.subList(offset,Math.min(count,offset+PAGE)));
        } else {
            var installed = new HashMap<OntologyInventory.Edition,UUID>();
            for (var item : history)
                if (item.importDecision()!=null || inventory.identity().equals(item.inventory()))
                    installed.put(item.preview().edition(),item.id());
            for (var e : entries(inventory,history)) {
                boolean customer = e.distribution().startsWith("external-");
                if (!kind.equals("ALL") && customer!=kind.equals("CUSTOMER")) continue;
                if (!query.isEmpty() && !(e.name()+" "+e.version()+" "+e.distribution()+" "+e.entry()+" "+Objects.toString(e.versionIri(),""))
                        .toLowerCase(Locale.ROOT).contains(query)) continue;
                var id = installed.get(e);
                String value = e.active() || id!=null && state.active().contains(id) ? "ACTIVE"
                        : id==null ? "AVAILABLE" : state.retired().contains(id) ? "RETIRED" : "INSTALLED";
                counts.merge(value,1,Integer::sum);
                if (!status.equals("ALL") && !status.equals(value)) continue;
                if (count++>=offset && rows.size()<PAGE) rows.add(new Row(e.distribution(),e.entry(),e.name(),
                        e.version(),value,e.protectedRoot(),id));
            }
        }
        if (offset>0 && offset>=count) throw new IllegalArgumentException();
        var result = new LinkedHashMap<String,Object>();
        result.put("composition",state.composition());
        result.put("baseComposition",inventory.composition());
        if (state.pending()!=null) {
            result.put("pendingRestart",state.pending().digest());
            result.put("pendingAction",state.pending().action());
            result.put("pendingEdition",label(history,state.pending().receipt()));
        }
        result.put("revision",revision);
        result.put("items",rows);
        result.put("total",count);
        if (!audit) result.put("counts",counts);
        if (offset+rows.size()<count) result.put("nextOffset",offset+rows.size());
        return result;
    }

    private static boolean flag(JsonObject input,String name) {
        var value = input.get(name);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException();
        return value.getAsBoolean();
    }

    private record Review(OntologyInventory.Preview preview, String accept, boolean requiresEnglishConfirmation) {}

    private Object external(JsonObject input,List<OntologyReceipt> history,String revision,boolean install,
                            Runnable authorize) throws IOException {
        var fields = new HashSet<>(Set.of("revision","source","name","license","language"));
        if (install) fields.addAll(Set.of("accept","confirmRights","confirmEnglish"));
        if (!input.keySet().equals(fields) || !input.get("source").isJsonPrimitive()
                || !input.getAsJsonPrimitive("source").isString()) throw new IllegalArgumentException();
        byte[] source = Base64.getDecoder().decode(input.get("source").getAsString());
        String name = text(input,"name"), license = text(input,"license"), language = text(input,"language");
        if (source.length>131072) throw new IllegalStateException("ONTOLOGY_RESPONSE_LIMIT");
        OntologyInventory.Preview preview;
        try {
            var retired = store.ontologyState().retired();
            var versions = new HashSet<String>();
            for (var item : history)
                if (item.importDecision()!=null && !retired.contains(item.id()))
                    versions.add(item.preview().edition().versionIri());
            preview = ExternalOntology.inspect(inventory,directory,source,name,license,language,versions);
        } catch (IllegalArgumentException invalid) {
            throw new InvalidSource(invalid.getMessage());
        }
        var edition = preview.edition();
        for (var receipt : history) {
            if (receipt.importDecision()==null) continue;
            var prior = receipt.preview().edition();
            if (prior.versionIri().equals(edition.versionIri()) || prior.distribution().equals(edition.distribution()))
                throw new IllegalStateException("DUPLICATE_EDITION");
            if (!prior.ontologyIri().equals(edition.ontologyIri()) &&
                    (prior.ontologyIri().startsWith(edition.ontologyIri()+"/")
                    || edition.ontologyIri().startsWith(prior.ontologyIri()+"/")))
                throw new IllegalStateException("NAMESPACE_CONFLICT");
        }
        if (JSON.toJson(preview).getBytes(StandardCharsets.UTF_8).length>3500)
            throw new IllegalStateException("ONTOLOGY_RESPONSE_LIMIT");
        boolean untagged = !"0".equals(edition.coordinates().get("untagged"));
        String accept = ExternalOntology.acceptance(revision,preview);
        if (!install) return new Review(preview,accept,untagged);
        if (!accept.equals(text(input,"accept"))) throw new ConcurrentModificationException();
        boolean rights = flag(input,"confirmRights"), english = flag(input,"confirmEnglish");
        if (!rights || english!=untagged || untagged && !language.equals("ENGLISH"))
            throw new IllegalStateException("CONFIRMATION_REQUIRED");
        return store.stageOntology(history,inventory.identity(),preview,source,rights,english,authorize);
    }

    private Object semantics(JsonObject input,String revision,boolean match) throws IOException {
        var fields = match ? new HashSet<>(Set.of("revision","receipt","query","category"))
                : Set.of("revision","receipt","offset");
        if (match && input.has("description")) fields.add("description");
        if (!input.keySet().equals(fields)) throw new IllegalArgumentException();
        var id = UUID.fromString(text(input,"receipt"));
        long end = System.nanoTime()+2_000_000_000L;
        // A local administration session has no enterprise namespace grants.
        VocabularyAccess standard = visitor -> new VocabularyAccess.Identity(store.visitOntology(
                (edition,graph) -> visitor.accept(edition,graph,null,CustomerVocabulary.installedScope(edition))),null);
        var candidate = store.previewCustomer(directory,inventory,id,standard,end);
        var response = new LinkedHashMap<String,Object>();
        response.put("revision",revision);
        response.put("receipt",id);
        response.put("edition",candidate.edition());
        response.put("composition",candidate.composition());
        response.put("policy",DeterministicMatching.POLICY);
        response.put("scope","STANDARD_AND_SELECTED_CUSTOMER_PREVIEW");
        response.put("concepts",candidate.concepts());
        response.put("sharedLabels",candidate.evidence().stream().filter(CustomerVocabulary.Evidence::reviewRequired).count());
        if (match) {
            var category = MatchingInput.Category.valueOf(text(input,"category"));
            var query = LexicalNormalization.normalize(text(input,"query"));
            if (query.isBlank() || !Set.of(MatchingInput.Category.SCHEMA,MatchingInput.Category.PROPERTY)
                    .contains(category)) throw new IllegalArgumentException();
            String description = input.has("description") ? LexicalNormalization.normalize(text(input,"description")) : "";
            var target = new MatchingInput(category,List.of("preview",category.name()),
                    new TechnicalEvidence(query,"",description,"","","","","","","",Map.of(),List.of(),false,false));
            response.put("decision",candidate.evaluate(List.of(target),end).decisions().getFirst());
        } else {
            var value = input.get("offset");
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException();
            int offset = Math.toIntExact(value.getAsLong());
            var rows = candidate.evidence();
            if (offset<0 || offset%PAGE!=0 || offset>0 && offset>=rows.size()) throw new IllegalArgumentException();
            int limit = Math.min(rows.size(),offset+PAGE);
            response.put("items",rows.subList(offset,limit));
            if (limit<rows.size()) response.put("nextOffset",limit);
        }
        return response;
    }

    private Object lifecycle(JsonObject input,String route,String revision,OntologyLifecycle.State state,
                             List<OntologyReceipt> history,Runnable authorize) throws IOException {
        if (route.equals("/events")) {
            if (!input.keySet().equals(Set.of("revision","offset")) || !input.get("offset").isJsonPrimitive()
                    || !input.getAsJsonPrimitive("offset").isNumber()) throw new IllegalArgumentException();
            int offset = Math.toIntExact(input.get("offset").getAsLong());
            var events = store.ontologyEvents();
            if (offset<0 || offset>0 && offset>=events.size()) throw new IllegalArgumentException();
            int limit = Math.min(events.size(),offset+4);
            var result = new LinkedHashMap<String,Object>();
            result.put("revision",revision);
            result.put("items",events.subList(offset,limit));
            var names = new HashMap<UUID,String>();
            for (var event : events.subList(offset,limit))
                names.put(event.plan().receipt(),label(history,event.plan().receipt()));
            result.put("names",names);
            if (limit<events.size()) result.put("nextOffset",limit);
            return result;
        }
        if (route.equals("/cancel")) {
            if (!input.keySet().equals(Set.of("revision","accept"))) throw new IllegalArgumentException();
            if (state.pending()==null || !state.pending().digest().equals(text(input,"accept")))
                throw new ConcurrentModificationException();
            return store.decideOntology(state,history,state.pending(),true,authorize);
        }
        boolean apply = route.equals("/apply");
        var fields = new HashSet<>(Set.of("revision","receipt","action","reason"));
        if (apply) fields.addAll(Set.of("accept","confirmDependencies"));
        if (!input.keySet().equals(fields)) throw new IllegalArgumentException();
        var action = OntologyLifecycle.Action.valueOf(text(input,"action"));
        var id = UUID.fromString(text(input,"receipt"));
        var reason = text(input,"reason");
        if (reason.chars().anyMatch(Character::isISOControl)) throw new IllegalArgumentException();
        var plan = store.planOntology(directory,state,history,revision,action,id,reason);
        if (JSON.toJson(plan).getBytes(StandardCharsets.UTF_8).length>12000)
            throw new IllegalStateException("ONTOLOGY_RESPONSE_LIMIT");
        if (!apply) return Map.of("plan",plan,"accept",plan.digest(),"additionalNames",
                plan.selection().additional().stream().map(key -> label(history,key)).toList());
        if (!plan.digest().equals(text(input,"accept"))) throw new ConcurrentModificationException();
        if (!flag(input,"confirmDependencies") && (!plan.selection().additional().isEmpty()
                || !plan.selection().required().isEmpty())) throw new IllegalStateException("CONFIRMATION_REQUIRED");
        return store.decideOntology(state,history,plan,false,authorize);
    }

    private static final class InvalidSource extends RuntimeException {
        InvalidSource(String code) { super(code); }
    }

    void handle(HttpExchange exchange,String path,Runnable authorize) throws IOException {
        boolean acquired = false;
        try {
            String method = exchange.getRequestMethod();
            boolean first = method.equals("GET") && path.equals(BASE);
            String action = path.substring(BASE.length());
            if (!first && (!method.equals("POST") || !Set.of("/page","/history","/detail","/preview","/install","/import/preview",
                    "/import/install","/semantics","/match","/plan","/apply","/cancel","/events").contains(action))) {
                reply(exchange,404,"Not found");
                return;
            }
            boolean external = action.startsWith("/import/");
            boolean semantic = action.equals("/semantics") || action.equals("/match");
            boolean lifecycle = Set.of("/plan","/apply","/cancel","/events").contains(action);
            if ((external || semantic || lifecycle) && !(acquired = validation.tryAcquire())) {
                reply(exchange,429,"VALIDATION_BUSY");
                return;
            }
            JsonObject input = first ? new JsonObject() : external ? AdministrativeCommand.parse(exchange,180224)
                    : AdministrativeCommand.parse(exchange);
            var history = store.ontologyReceipts();
            var state = store.ontologyState();
            var revision = revision(inventory,history,state);
            if (!first && !revision.equals(text(input,"revision"))) throw new ConcurrentModificationException();
            Object response;
            if (lifecycle) {
                authorize.run();
                response = lifecycle(input,action,revision,state,history,authorize);
            } else if (semantic) {
                authorize.run();
                response = semantics(input,revision,action.equals("/match"));
            } else if (external) {
                authorize.run();
                response = external(input,history,revision,action.equals("/import/install"),() -> {
                    if (!state.equals(store.ontologyState())) throw new ConcurrentModificationException();
                    authorize.run();
                });
            } else if (first || action.equals("/page") || action.equals("/history")) {
                if (!first && (!input.keySet().containsAll(Set.of("revision","offset"))
                        || !(action.equals("/page") ? Set.of("revision","offset","query","state","kind")
                                : Set.of("revision","offset")).containsAll(input.keySet())
                        || !input.get("offset").isJsonPrimitive() || !input.getAsJsonPrimitive("offset").isNumber()))
                    throw new IllegalArgumentException();
                response = page(inventory,history,revision,action.equals("/history"),
                        first ? 0 : Math.toIntExact(input.get("offset").getAsLong()),state,input);
            } else if (action.equals("/detail")) {
                if (!input.keySet().equals(Set.of("revision","distribution","entry"))) throw new IllegalArgumentException();
                String distribution = text(input,"distribution"), entry = text(input,"entry");
                var edition = entries(inventory,history).stream().filter(e -> e.distribution().equals(distribution)
                        && e.aliases().contains(entry)).findFirst().orElseThrow();
                var detail = JSON.toJsonTree(edition).getAsJsonObject();
                var item = installed(inventory,history,edition);
                if (item.isPresent()) {
                    var receipt = item.get();
                    boolean effective = state.active().contains(receipt.id());
                    detail.addProperty("active",effective);
                    detail.addProperty("loadedDocument",effective || edition.loadedDocument());
                    detail.addProperty("retired",state.retired().contains(receipt.id()));
                    detail.add("dependencies",JSON.toJsonTree(receipt.preview().dependencies()));
                    var dependents = history.stream().filter(r -> state.active().contains(r.id()))
                            .filter(r -> r.preview().dependencies().contains(edition.distribution())
                                    || edition.versionIri()!=null && r.preview().dependencies().contains(edition.versionIri()))
                            .map(OntologyReceipt::id).toList();
                    detail.add("activeDependents",JSON.toJsonTree(dependents));
                    detail.add("dependentNames",JSON.toJsonTree(dependents.stream().map(id -> label(history,id)).toList()));
                    history.stream().filter(r -> !r.id().equals(receipt.id()) && state.active().contains(r.id())
                            && r.preview().edition().ontologyIri().equals(edition.ontologyIri())).findFirst()
                            .ifPresent(r -> detail.addProperty("replaces",label(history,r.id())));
                    detail.addProperty("installedAt",receipt.time());
                }
                response = detail;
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
            if (!action.endsWith("/install") && !action.equals("/apply") && !action.equals("/cancel")
                    && (!history.equals(store.ontologyReceipts()) || !state.equals(store.ontologyState())))
                throw new ConcurrentModificationException();
            authorize.run();
            reply(exchange,200,body);
        } catch (InvalidSource invalid) {
            var code = Objects.toString(invalid.getMessage(),"");
            reply(exchange,422,Set.of("INVALID_NTRIPLES","INVALID_EDITION","INVALID_NAMESPACE","MISSING_IMPORT",
                    "NAMESPACE_CONFLICT","INVALID_LABEL","INVALID_DECLARATION","NO_ENGLISH_EVIDENCE").contains(code)
                    ? code : "INVALID_SOURCE");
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
            if (code.equals("ONTOLOGY_RESPONSE_LIMIT")) reply(exchange,413,code);
            else if (code.equals("INDEX_LIMIT")) reply(exchange,413,code);
            else if (Set.of("INACTIVE_DEPENDENCY","PENDING_RESTART","INVALID_TRANSITION","IMPACT_UNRESOLVED","EDITION_CONFLICT",
                    "RETIRED_EDITION","DEPENDENCY_IN_USE","NO_CUSTOMER_CONCEPTS","CANONICAL_IDENTITY_CONFLICT","CANONICAL_REVIEW_REQUIRED","LANGUAGE_SCOPE_REQUIRED",
                    "DUPLICATE_EDITION","NAMESPACE_CONFLICT","CONFIRMATION_REQUIRED",
                    "PROTECTED_OR_ACTIVE","EXPLICIT_SELECTION","ONTOLOGY_LIMIT","DEPENDENCY_CYCLE").contains(code))
                reply(exchange,409,code);
            else reply(exchange,503,"Ontology operation unavailable");
        } catch (IOException | RuntimeException unavailable) {
            reply(exchange,503,"Ontology operation unavailable");
        } finally {
            if (acquired) validation.release();
        }
    }
}
