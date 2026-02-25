# .github configuration

This repository configures Copilot coding agent with custom agents, skills, context, and implementation/review instructions.

## Structure
- `copilot-instructions.md`: repo-level durable conventions
- `agents/`: custom agent profiles (`name`, `description`, behavioral prompt)
- `context/`: project-specific references for architecture and workflows
- `instructions/`: operational playbooks (PBI implementation, code review)
- `skills/`: folder-based agent skills (`SKILL.md` + `resources`)

## PBI Delivery Standard
Every implementation PBI follows:
1. PBI understanding
2. Codebase research
3. Solution proposal
4. Sequence diagram (Mermaid)
5. Given-When-Then scenarios
6. AAA test matrix
7. TDD implementation (Red → Green → Refactor)
8. Validation + AC traceability
