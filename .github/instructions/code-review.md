# Code Review Instructions

## Purpose
Combine Copilot review with mandatory human validation before merge.

## Review Flow
1. Run automated checks and tests.
2. Request Copilot code review.
3. Triage Copilot comments (accept/reject with rationale).
4. Perform human review for architecture, product intent, and risk.
5. Re-run checks after changes.

## Required Human Validation
Copilot review is advisory and may miss issues; always verify:
- Business correctness against acceptance criteria.
- Security/privacy constraints.
- Backward compatibility and migration safety.
- Test quality (assertions are meaningful, not only coverage).

## Checklist
### Architecture
- [ ] `controller -> logic -> dao/client` direction respected
- [ ] No cross-layer shortcuts

### Behavior
- [ ] Every acceptance criterion has test evidence
- [ ] Scenario behavior (GWT) matches implementation

### Testing
- [ ] Red/Green/Refactor evidence exists in commit progression or PR notes
- [ ] Positive and negative paths covered
- [ ] Flaky tests avoided

### API and Errors
- [ ] HTTP status codes are semantically correct
- [ ] Validation and exception mapping are explicit and stable

### Security and Reliability
- [ ] No secret exposure in code/logs
- [ ] External client calls have timeout/error handling

### Maintainability
- [ ] Naming and style match repository patterns
- [ ] Changes are minimal and scoped to the PBI
