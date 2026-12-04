// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.security.ResourceServer.Principal;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Generates English questions from one authorized English-3 evaluation. A response records an
 * actor's interpretation. Any selected assertion goes through the ordinary candidate validator.
 * The original generation and all alternative interpretations remain independently retrievable. */
public final class ClarificationService {
    private static final Gson JSON = new Gson();
    private final ImportWorkspace workspace;
    private final ImportStorage storage;

    ClarificationService(ImportWorkspace workspace, ImportStorage storage) {
        this.workspace=workspace;
        this.storage=storage;
    }

    /** Available structured responses. Notes are private and are never interpreted. */
    public enum Choice { SELECT, REJECT_ALL, INSUFFICIENT_INFORMATION, LEAVE_UNRESOLVED, CORRECT_METADATA }

    /** A bounded English question. Additional proposals are evaluated material alternatives beyond
     * the first page. Omitted counts only observed unresolved rivals beyond the original display.
     * Retrieval is bounded, so the complete installed vocabulary is never a list of choices. */
    public record Question(UUID id,int revision,UUID source,String artifact,String content,Selector selector,
            String policy,String composition,UUID generation,DeterministicMatching.Decision decision,
            String prompt,List<Choice> options,List<DeterministicMatching.Proposal> additional,
            int omitted,int evaluated,boolean evaluationLimited,List<Prior> conflictingSelections) {
        public Question { options=List.copyOf(options); additional=List.copyOf(additional); conflictingSelections=List.copyOf(conflictingSelections); }
    }

    /** A cited, validated proposal for another meaning on the same immutable selector. */
    public record Prior(UUID manifest,int revision,UUID entry,String concept,String edition) {}

    /** Select requires both installed identifiers from a verified option. Other choices carry neither. */
    public record Answer(Choice choice,String concept,String edition,String note) {
        public Answer {
            Objects.requireNonNull(choice);
            if ((choice==Choice.SELECT && (concept==null || edition==null || concept.length()>512 || edition.length()>512))
                    || (choice!=Choice.SELECT && (concept!=null || edition!=null))
                    || (note!=null && (note.length()>1024 || note.getBytes(StandardCharsets.UTF_8).length>1024
                            || note.chars().anyMatch(Character::isISOControl)
                            || !StandardCharsets.UTF_8.newEncoder().canEncode(note)))) throw invalid("INVALID_ANSWER");
        }
    }

    /** Detached historical receipt. Owner, principal, timestamp and candidate reference come from
     * authorized application and store operations. Keyed question retrieval supplies all evidence. */
    public record Response(UUID id,UUID question,int revision,String owner,String issuer,String client,
            String subject,Answer answer,UUID candidate,String recorded) {}

    /** Evaluate one current immutable selector and save its review context. Strong results already
     * have a candidate and require a verified conflict to open a clarification. */
    public Question request(Principal actor,UUID source,String artifact,Selector selector) {
        var access=access(actor,source,true);
        access.get();
        if (!artifact.equals(workspace.state(actor,source).head())) throw new IllegalStateException("STALE_REVISION");
        var draft=workspace.read(actor,source,artifact);
        var trace=new DeterministicMatching.Trace();
        var result=workspace.mappings().match(actor,source,artifact,List.of(selector),trace);
        var decision=result.decisions().getFirst();
        var competing=new ArrayList<Prior>();
        if (decision.outcome()==DeterministicMatching.Outcome.STRONG_EVIDENCE) {
            var top=decision.proposals().getFirst();
            for (var c:workspace.mappings().alternatives(actor,source,artifact,selector)) {
                if (!result.composition().equals(c.manifest().composition())) continue;
                for (var entry:c.manifest().entries()) {
                    if (entry.meaning()==Meaning.DENOTES && selector.equals(entry.selector())
                            && !(top.concept().equals(entry.concept()) && top.edition().equals(entry.edition()))) {
                        if (competing.size()==32) throw invalid("CLARIFICATION_CONFLICT_LIMIT");
                        competing.add(new Prior(c.manifest().id(),c.manifest().revision(),entry.id(),entry.concept(),entry.edition()));
                    }
                }
            }
            if (competing.isEmpty()) throw invalid("CLARIFICATION_UNNECESSARY");
        }
        UUID generation=result.artifact()==null
                ? id(List.of(result.policy(),artifact,result.composition(),decision)) : result.artifact().manifest().id();
        var questionId=id(List.of("english-clarification-1",source,artifact,selector,generation,competing));
        var options=new ArrayList<>(List.of(Choice.INSUFFICIENT_INFORMATION,Choice.LEAVE_UNRESOLVED,Choice.CORRECT_METADATA));
        if (!decision.proposals().isEmpty()) {
            options.addFirst(Choice.REJECT_ALL);
            options.addFirst(Choice.SELECT);
        }
        var question=new Question(questionId,1,source,artifact,draft.contentFingerprint(),selector,result.policy(),
                result.composition(),generation,decision,competing.isEmpty()?prompt(decision):
                "A prior private proposal selects a different meaning. Which interpretation should be reviewed?",options,trace.additional,trace.omitted,
                trace.retrieved.size(),trace.evaluationLimited,competing);
        storage.recordQuestion(access,source,artifact,questionId,result.composition(),digest(JSON.toJson(selector)),JSON.toJson(question));
        return question;
    }

    private static String prompt(DeterministicMatching.Decision decision) {
        return switch (decision.reason()) {
            case "UNSUPPORTED_TARGET","UNSUPPORTED_STRUCTURE","AMBIGUOUS_SELECTOR" ->
                    "Correct the technical selector or its source contract before choosing a meaning.";
            case "UNRESOLVED_SOURCE_ALTERNATIVES","CONTRADICTORY_EVIDENCE" ->
                    "Review the conflicting source evidence. Does the source contract need correction?";
            case "EQUIVALENT_IDENTITIES_REQUIRE_SELECTION" ->
                    "Which documented vocabulary identity should this contract use?";
            case "COMPARATIVE_BUDGET_EXHAUSTED" ->
                    "The evaluation reached a resource limit. Can you supply more specific source documentation?";
            default -> {
                if (decision.proposals().isEmpty()) yield "No supported meaning was returned. Can you provide more source documentation or identify a required vocabulary for installation review?";
                boolean missingDescription=decision.proposals().stream().flatMap(p -> p.evidence().stream())
                        .anyMatch(e -> e.code().equals("MISSING_DESCRIPTION"));
                if (missingDescription && decision.proposals().size()==1) {
                    if (decision.selector().target()==Target.INPUT) yield "What business role does this request input serve?";
                    if (decision.selector().target()==Target.OUTPUT) yield "What business role does this response output serve?";
                    if (decision.selector().target()==Target.PARAMETER) yield "What business role does this parameter serve in the operation?";
                }
                if (decision.proposals().size()==1) yield "Does the documented meaning fit this target, or is more business context needed?";
                if (decision.proposals().stream().map(DeterministicMatching.Proposal::definition)
                        .filter(Objects::nonNull).filter(s -> !s.isBlank()).distinct().count()<2)
                    yield "The available definitions do not establish a meaningful distinction. Can you identify the intended meaning or supply more context?";
                yield "Which of the documented meanings, if any, fits this target in its business context?";
            }
        };
    }

    private Supplier<String> access(Principal actor,UUID source,boolean write) {
        var reader=workspace.owner(actor,Operation.IMPORT_READ,source);
        var writer=write ? workspace.owner(actor,Operation.IMPORT_WRITE,source) : reader;
        return () -> {
            String owner=reader.get();
            if (write && !owner.equals(writer.get())) throw new SecurityException("RESOURCE_DENIED");
            workspace.requireConceptRead(actor);
            return owner;
        };
    }

    /** Read a saved question, including its bounded second page of evaluated options. */
    public Question read(Principal actor,UUID source,UUID question) {
        return JSON.fromJson(storage.question(access(actor,source,false),source,question),Question.class);
    }

    /** Append private structured evidence. Replaying the same actor and answer returns the original
     * receipt. Selection and response commit together after current-head and composition checks. */
    public Response submit(Principal actor,UUID source,UUID question,int revision,Answer answer) {
        var grant=access(actor,source,true);
        String owner=grant.get();
        var q=read(actor,source,question);
        if (revision!=q.revision()) throw invalid("STALE_QUESTION");
        if (!q.options().contains(answer.choice())) throw invalid("INVALID_CHOICE");
        UUID response=id(Arrays.asList(question,revision,actor.issuer(),actor.client(),actor.subject(),answer));
        UUID candidate=answer.choice()==Choice.SELECT ? id(List.of("clarified",response)) : null;
        var receipt=new Response(response,question,revision,owner,actor.issuer(),actor.client(),actor.subject(),answer,candidate,null);
        String payload=JSON.toJson(receipt);
        if (candidate==null) {
            storage.answer(grant,source,q.artifact(),question,response,payload,null,null);
        } else {
            boolean offered=java.util.stream.Stream.concat(q.decision().proposals().stream(),q.additional().stream())
                    .anyMatch(p -> p.concept().equals(answer.concept()) && p.edition().equals(answer.edition()));
            boolean cited=q.conflictingSelections().stream().anyMatch(p -> p.concept().equals(answer.concept())
                    && p.edition().equals(answer.edition()));
            if (!offered && !cited) throw invalid("INVALID_SELECTION");
            var entry=new Entry(id(List.of(candidate,"entry")),q.selector(),Meaning.DENOTES,answer.concept(),answer.edition());
            var manifest=new SemanticMappingManifest("1",candidate,1,source,q.artifact(),q.content(),q.composition(),List.of(entry));
            workspace.mappings().validateClarified(actor,manifest,new SemanticMappingService.ClarificationLink(question,response),
                    validated -> storage.answer(grant,source,q.artifact(),question,response,payload,candidate,JSON.toJson(validated)));
        }
        return history(actor,source,question).stream().filter(r -> r.id().equals(response)).findFirst().orElseThrow();
    }

    /** Read timestamped history, retaining disagreements and nonselecting answers. */
    public List<Response> history(Principal actor,UUID source,UUID question) {
        return responses(storage.answers(access(actor,source,false),source,question));
    }

    /** Read responses across all questions for this owner, selector, draft and installed composition. */
    public List<Response> targetHistory(Principal actor,UUID source,String artifact,Selector selector) {
        return responses(storage.targetAnswers(access(actor,source,false),source,artifact,digest(JSON.toJson(selector))));
    }

    private static List<Response> responses(List<ImportStorage.AnswerRecord> records) {
        return records.stream().map(record -> {
            var r=JSON.fromJson(record.payload(),Response.class);
            return new Response(r.id(),r.question(),r.revision(),r.owner(),r.issuer(),r.client(),r.subject(),
                    r.answer(),r.candidate(),record.recorded());
        }).toList();
    }

    /** Flag distinct selections or rejection alongside a selection across all questions for this
     * exact owner, source, selector, draft and composition. History order confers no precedence. */
    public boolean conflicting(Principal actor,UUID source,UUID question) {
        var q=read(actor,source,question);
        var answers=targetHistory(actor,source,q.artifact(),q.selector()).stream().map(Response::answer).toList();
        var selections=answers.stream().filter(a -> a.choice()==Choice.SELECT)
                .map(a -> List.of(a.concept(),a.edition())).distinct().count();
        return selections>1 || selections>0 && answers.stream().anyMatch(a -> a.choice()==Choice.REJECT_ALL);
    }

    private static UUID id(Object fields) {
        return UUID.nameUUIDFromBytes(JSON.toJson(fields).getBytes(StandardCharsets.UTF_8));
    }
}
