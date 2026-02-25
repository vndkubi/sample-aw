# AAA Test Matrix

| AC | Scenario | Test Name | Arrange | Act | Assert | Layer |
|----|----------|-----------|---------|-----|--------|-------|
| AC-1 | Happy path | method_condition_expectedResult | Seed valid inputs/mocks | Invoke method | Verify result + interactions | logic/controller |
| AC-1 | Validation failure | method_invalidInput_throwsValidationException | Build invalid request | Invoke method | Assert exception/status code | logic/controller |
| AC-2 | Not found | method_missingResource_throwsNotFound | Mock missing entity | Invoke method | Assert exception/status code | logic/controller |
