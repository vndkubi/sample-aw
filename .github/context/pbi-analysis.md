# PBI Analysis Context

## What is a PBI?
A Product Backlog Item (PBI) is a unit of work in agile development. Each PBI describes a feature, bug fix, or technical task to implement.

## PBI Information Structure
When a user provides PBI details, extract the following:

### Required Information
1. **Title**: Feature name or short description
2. **Description**: Detailed requirements and business context
3. **Acceptance Criteria**: Specific testable conditions that must be met

### Optional Information
4. **API Contract**: REST endpoints (method, path, request/response bodies)
5. **Data Model**: Database tables, columns, relationships
6. **External Integrations**: Third-party APIs or services
7. **Business Rules**: Validation rules, calculations, constraints
8. **Non-Functional Requirements**: Performance, security, etc.

## Analysis Checklist
When analyzing a PBI, determine:
- [ ] Which layers are affected? (Controller / Logic / DAO / Client)
- [ ] Are new entities needed?
- [ ] Are new DTOs needed?
- [ ] Are new endpoints needed?
- [ ] Are there validation rules?
- [ ] Are there business rules?
- [ ] Are external services involved?
- [ ] What error scenarios exist?
- [ ] What tests are needed?

## Mandatory Artifacts
For every implementation PBI:
- [ ] Sequence diagram (Mermaid)
- [ ] Given-When-Then scenarios
- [ ] AAA test matrix mapped from scenarios
- [ ] TDD cycle evidence (Red, Green, Refactor)

## AC Traceability Rule
Each acceptance criterion must map to:
1) one or more scenarios, and
2) one or more automated tests.

## Common PBI Patterns

### CRUD Feature
Entity → DAO (CRUD) → Logic (validation + mapping) → Controller (REST endpoints) → Tests

### Integration Feature  
External API analysis → Client (HTTP calls) → Logic (orchestration) → Controller → Tests

### Business Rule Feature
Rule analysis → Logic (rule implementation) → Update existing layers → Tests

### Query/Report Feature
Query design → DAO (custom queries) → Logic (aggregation) → Controller (new endpoint) → Tests
