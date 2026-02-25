---
name: pbi-delivery
description: End-to-end PBI delivery skill with research, behavior artifacts, and TDD execution.
---

# PBI Delivery Skill

## When to Use
Use this skill when a user asks to implement a PBI, feature, bugfix, or incremental API behavior.

## Skill Protocol
1. Parse PBI and acceptance criteria.
2. Research repository patterns and related tests.
3. Produce implementation proposal.
4. Generate behavior artifacts:
   - Mermaid sequence diagram
   - Given-When-Then scenarios
   - AAA test matrix
5. Execute TDD (Red → Green → Refactor).
6. Implement bottom-up (Model → DAO/Client → Logic → Controller).
7. Validate and provide AC traceability.

## Required Outputs
- Proposal summary
- Sequence diagram
- GWT scenarios
- AAA matrix
- Test results
- AC coverage table

## Resources
- `resources/sequence-diagram-template.mmd`
- `resources/scenario-gwt-template.md`
- `resources/aaa-test-matrix-template.md`
- `resources/tdd-checklist.md`
