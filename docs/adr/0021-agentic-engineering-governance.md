# ADR 0021. Adopt Agentic Engineering Governance

## Context

Karabakom changes can span Java modules, ontology editions, external consumers and retained installations. As AI-assisted workflows grow more complex, repeating conventions in prompts makes compliance depend on the session or tool. Repeating expensive packaging and recovery runs after unrelated edits consumes qualification time. The [Step 22 acceptance closure](../analysis/semantic-discovery-final-acceptance-closure-2.md) illustrates the work required to justify reuse.

## Decision

Adopt Agentic Engineering Governance as permanent development infrastructure. Its scope ends at engineering and verification. The Semantic Engine has no runtime dependency on it.

1. Planned repository entry points, `AGENTS.md` and `CONTRIBUTING.md`, will route contributors to the instructions relevant to their change.
2. The [engineering standards](../engineering/README.md) establish one normative source per concern for both humans and agents. ADRs retain authority over individual architectural decisions.
3. Future reusable Agent Skills will live under the planned canonical `.agents/skills` directory. Each will link to governing standards and provide a task-specific procedure. Portable metadata supports discovery, followed by loading the selected instructions and then supporting resources as needed. [Agent Skills specification](https://agentskills.io/specification)
4. Deterministic Quality Gates and traceable evidence connect requirements to observed outcomes. Start with the existing Maven reactor and qualification harnesses. Automated AEG gates are a later workstream step.

Select Incremental, Standard or Full Qualification according to impact. Controlled reuse requires traceable successful evidence and unchanged relevant inputs. The [testing strategy](../engineering/testing-strategy.md) owns the selection, escalation, freshness and reporting rules.

## Alternatives and trade-offs

Prompt-only governance is easy to start but difficult to maintain consistently. Separate policies for each agent would duplicate rules and tie the workflow to specific clients. Running full qualification on every change would simplify selection at the cost of redundant work. Risk-based selection requires judgment, and proving equivalence can cost more than rerunning a check. A standard skill format improves portability while discovery and execution support still vary by client.

The [OpenAI Agents SDK](https://github.com/openai/openai-agents-python) and [Kubernetes Agent Sandbox](https://github.com/kubernetes-sigs/agent-sandbox) informed the distinction between workflow instructions and execution infrastructure. [Sentry Skills](https://github.com/getsentry/skills) and [Microsoft .NET Skills](https://github.com/dotnet/skills) provide examples of focused, reusable developer procedures. These projects are design references. Karabakom adopts its own requirements and preserves applicable licensing and attribution for any future reuse.

## Consequences

Maintainers review changes to the owning standard alongside the affected contract or procedure. Contributors and reviewers apply the same evidence policy regardless of tool. AEG.2 establishes the written foundation. Later steps will introduce skills, routing and contributor guidance, validate interoperability, evaluate operational cost and add automated gates. Their status is tracked in the [roadmap](../../README.md#roadmap).
