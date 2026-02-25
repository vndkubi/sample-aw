# Scenario Template (Given-When-Then)

## AC-<id>: <acceptance criterion text>

### Scenario 1: Happy path
- Given <initial context>
- When <action>
- Then <expected result>

### Scenario 2: Validation failure
- Given <invalid context>
- When <action>
- Then <validation error + status>

### Scenario 3: Not found / conflict / external failure (as applicable)
- Given <edge condition>
- When <action>
- Then <error response and behavior>
