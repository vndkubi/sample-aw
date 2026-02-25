# PBI Implementation Instructions

## Goal
Deliver PBIs with predictable quality by enforcing: research-first planning, explicit behavior modeling, and TDD.

## Mandatory Output Order
1. `PBI Understanding`
2. `Codebase Research`
3. `Implementation Proposal`
4. `Sequence Diagram (Mermaid)`
5. `Scenarios (Given-When-Then)`
6. `AAA Test Matrix`
7. `Implementation`
8. `Validation + AC Traceability`

## 1) PBI Understanding
Capture:
- Functional requirements
- Non-functional constraints
- Acceptance criteria (numbered)
- Out of scope

## 2) Codebase Research
Before coding:
- Locate similar features and patterns.
- Identify touched layers/files.
- Identify reusable tests and fixtures.
- Record assumptions and open questions.

## 3) Implementation Proposal
Provide a concise plan:
- Main approach (and optional fallback)
- Layer-by-layer impact
- Risk and migration notes

## 4) Sequence Diagram (required)
Create a Mermaid sequence diagram that includes actor, controller, logic, dao/client, and external systems where relevant.

## 5) Scenarios (required)
For each acceptance criterion, write at least one scenario using:
- **Given** context/preconditions
- **When** action/event
- **Then** expected result

## 6) AAA Test Matrix (required)
Map each GWT scenario to tests:
- Arrange
- Act
- Assert

Every acceptance criterion must map to at least one automated test.

## 7) Implementation Rules
- Apply TDD cycle: **Red → Green → Refactor**.
- Implement bottom-up: **Model → DAO/Client → Logic → Controller**.
- Keep API contracts explicit (DTOs, status codes, validation).
- Translate exceptions at boundaries.

## 8) Validation and Traceability
Checklist:
- [ ] Tests pass
- [ ] No layer violations
- [ ] Error paths covered
- [ ] AC-to-test mapping completed
- [ ] Docs/instructions updated if conventions changed

## Templates
Use templates under `.github/skills/pbi-delivery/resources` for:
- `sequence-diagram-template.mmd`
- `scenario-gwt-template.md`
- `aaa-test-matrix-template.md`
- `tdd-checklist.md`
