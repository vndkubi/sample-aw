# Repository Copilot Instructions - Apple Wallet

## Project Profile
- Java 11 + Jakarta EE 8 + Maven + JUnit 5
- 3-layer architecture:
	- `controller` (JAX-RS API)
	- `logic` (business orchestration/rules)
	- `dao/client` (database + external integrations)

## Primary Working Mode
When user asks to implement a PBI, use this order:
1. Read PBI and acceptance criteria.
2. Research existing code and patterns before proposing changes.
3. Propose a concise implementation approach.
4. Produce behavior artifacts:
	 - Sequence diagram (Mermaid)
	 - Scenarios (Given-When-Then)
	 - AAA test cases mapped from scenarios
5. Execute TDD (Red → Green → Refactor).
6. Implement bottom-up (Model → DAO/Client → Logic → Controller).
7. Validate tests and trace each acceptance criterion to test evidence.

## Prompting Quality Rules
- Start broad, then add precise constraints.
- Avoid ambiguity: reference concrete files/symbols.
- Provide examples whenever possible.
- Break large tasks into small verifiable steps.
- Keep conversation scope focused; reset/branch if topic changes.

## Codebase Research Rules
- First inspect related packages, existing endpoints, and existing tests.
- Reuse established patterns and naming over inventing new style.
- Prefer minimal diffs and avoid unrelated refactors.

## Coding Standards
- Use Java 11 features where they improve clarity (`var`, `Optional`, Stream API).
- Use Jakarta EE 8 APIs: JAX-RS, CDI, JPA, JSON-B, Bean Validation.
- Use constructor injection (`@Inject`) for new classes where practical.
- Public methods should include short Javadoc.
- Use `java.util.logging` or existing project logger style.

## Testing Standards
- Every new/changed logic behavior must be covered by tests.
- Use JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`).
- Test names: `methodName_condition_expectedResult`.
- Keep AAA sections explicit in tests.
- Do not skip negative/error-path tests.

## API and Error Handling
- Follow REST status semantics (`200`, `201`, `204`, `400`, `404`, `409`, `5xx`).
- Translate exceptions at layer boundaries.
- Use custom exceptions with stable error codes.

## Copilot Memory Notes
- Keep instructions stable and concise; avoid duplicating temporary context.
- Prefer durable conventions in this file; ephemeral task details belong in PR/issue discussion.
