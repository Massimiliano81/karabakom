# Contributing to Karabakom

Karabakom is an independent, domain-agnostic semantic platform. Contributions include Java development, ontology engineering, semantic mappings, tests, documentation, domain examples and use cases.

## Before you start

For Java development, use Git, Eclipse Adoptium Temurin JDK 27 and Apache Maven. Work from the repository root. The getting-started guide gives the focused engine build, and the root POM identifies the reactor modules and compiler release. [Getting started](README.md#container-deployment-preview) · [Root POM](pom.xml)

Search existing issues before opening one. For a bug, describe the expected and observed behavior, checkout revision, relevant environment and smallest reproducible example. For a feature, describe the use case, affected consumers and what would demonstrate success. Discuss substantial changes in an issue before implementation, especially changes to architecture, semantic meaning or supported contracts. Link the relevant decision or specification so reviewers can assess the proposal. [Project issues](https://github.com/Massimiliano81/karabakom/issues)

## Prepare and verify the change

1. Keep the contribution independently reviewable. Follow the standard for the affected work and update documentation that describes changed behavior. Applicable ADRs govern architectural decisions; historical and superseded ADRs do not authorize development under the [suspended roadmap](ROADMAP.md). Component specifications define supported contracts. [Engineering Standards](docs/engineering/README.md) · [Coding standards](docs/engineering/coding-standards.md)
2. For ontology or mapping work, identify the affected edition, terms, graph scope and consumers. Explain what meaning changes and which semantic checks establish it. [Semantic governance](docs/engineering/semantic-governance.md)
3. Choose Incremental, Standard or Full Qualification from the actual impact. Use the checked-out build and qualification procedures identified by the testing strategy. For a prose-only correction, a focused documentation check can suffice. [Testing strategy](docs/engineering/testing-strategy.md)
4. In the pull request, link the issue if applicable, explain the observable outcome and identify compatibility, documentation or semantic implications. Give reviewers the verification level, command or review method, revision, relevant fixtures or editions, and result or evidence location. Explain failed, unavailable or inapplicable checks and identify any remaining risk. For reused evidence, link the original run and show why the reuse policy applies.

Karabakom uses Apache-2.0. Follow the native source conventions and preserve upstream licenses, notices and attribution when including third-party code, ontologies or other resources. Check distribution rights before packaging external material. [Project license](LICENSE) · [Coding standards](docs/engineering/coding-standards.md)

## AI-assisted contributions

Contributors may use Codex, Claude Code, GitHub Copilot or other development tools. The same Engineering Standards apply to manually written and AI-assisted changes. As the submitting contributor, review the complete generated change and its evidence. You remain responsible for correctness, security, licensing, maintainability and verification. Check generated proposals against accepted decisions and supported contracts. An agent's claim that a check passed requires admissible evidence under the testing strategy.

## Accessing the agent instructions

Coding agents must follow the root [AGENTS.md](AGENTS.md) and the applicable procedures it links. The five skills have one canonical home in [.agents/skills/](.agents/skills/). Instruction discovery loads the repository entry point. Skill discovery makes procedures available for selection. The two formats are documented separately. [AGENTS.md format](https://agents.md/) · [Agent Skills specification](https://agentskills.io/specification)

| Client | Repository instructions | Canonical skills |
| --- | --- | --- |
| OpenAI Codex | Start in the checkout. Codex documents discovery of project instructions from the root to the working directory. [Instruction discovery](https://developers.openai.com/codex/guides/agents-md) | Codex scans repository `.agents/skills/` directories and loads selected instructions on demand. [Skill discovery](https://developers.openai.com/codex/skills) |
| Claude Code | Supported versions can load `AGENTS.md` automatically. Under the documented default, applicable project or local Claude instructions take precedence. If the root file was skipped, ask Claude to read it. [Project instructions](https://code.claude.com/docs/en/memory) | Claude documents `.claude/skills/` for project discovery. Ask it to open the applicable Karabakom skill by its linked path. [Skill locations](https://code.claude.com/docs/en/skills) |
| GitHub Copilot CLI | GitHub lists `AGENTS.md` as a supported agent instruction file for the CLI. [Instruction support](https://docs.github.com/en/copilot/reference/custom-instructions-support) | GitHub lists CLI skill support and `.agents/skills/` as a project location. [Customization reference](https://docs.github.com/en/copilot/reference/customization-cheat-sheet) |
| GitHub Copilot in an IDE | For example, VS Code Copilot Chat supports root `AGENTS.md`. Check the entry for your IDE and feature. [Instruction support by surface](https://docs.github.com/en/copilot/reference/custom-instructions-support) | Check skill support separately for your IDE, version and mode. Where discovery is unavailable, supply the relevant file as context. [Skill support by surface](https://docs.github.com/en/copilot/reference/customization-cheat-sheet) |

For any agent with repository read access, explicit loading is sufficient. For example, ask **“Read the root AGENTS.md, open the SKILL.md files it requires for this task, and apply them to the requested change.”** If the client lacks repository access, provide those files as context. The table describes vendor-documented mechanisms. Availability in a particular session depends on the client version, mode and configuration.
