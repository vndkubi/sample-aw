# Code Readability & Maintainability Review

## Overall Assessment: ✅ Good — Some Improvements Recommended

The codebase follows clean architecture patterns, has clear naming, and includes Javadoc on all public methods. Below are specific observations and improvement suggestions.

---

## ✅ Strengths

| Area | Evidence |
|------|----------|
| **Separation of concerns** | 3-layer architecture: Controller → Logic → Utils. Each layer has a single responsibility. |
| **Javadoc coverage** | Every public method has Javadoc with `@param` and `@return`. CBOR/COSE structures are documented in `<pre>` blocks. |
| **Step-by-step orchestration** | `IdentityVerificationLogic.verifyIdentity()` uses numbered steps (1–8) with separator comments and logging. Easy to follow. |
| **Utility class hygiene** | All utility classes are `final` with `private` constructors. No accidental instantiation. |
| **Custom exceptions** | `IdentityVerificationException` and `ValidationException` have stable error codes. Exception hierarchy is clean. |
| **Consistent logging** | `java.util.logging` at `FINE` for flow tracing, `WARNING` for failures, `INFO` for entry/exit. |
| **Test quality** | Real Apple test vectors, no over-mocking, AAA pattern, GWT naming. |

---

## ⚠️ Improvement Suggestions

### 1. Replace Magic Numbers with Named Constants

**Problem:** CBOR/COSE keys use raw integers that are meaningless without context.

```java
// Current — what does 33 mean?
CBORObject x5chain = unprotectedHeaders.get(CBORObject.FromObject(33));

// Current — what do -2, -3 mean?
byte[] x = coseKey.get(CBORObject.FromObject(-2)).GetByteString();
byte[] y = coseKey.get(CBORObject.FromObject(-3)).GetByteString();
```

**Fix:** Add constants to `SignatureVerifier`:

```java
// COSE Header Labels (RFC 9052, Table 2)
private static final int COSE_HEADER_X5CHAIN = 33;

// COSE Key Parameters for EC2 (RFC 9053, Section 7.1.1)
private static final int COSE_KEY_X_COORD = -2;
private static final int COSE_KEY_Y_COORD = -3;
```

**Files affected:** `SignatureVerifier.java` lines 82, 265, 266

---

### 2. Use Constructor Injection in Logic Layer

**Problem:** `IdentityVerificationLogic` uses setters for `serverPrivateKey` and `iacaCertificate`. This allows the object to exist in an incomplete state.

```java
// Current — object can be used before keys are set
public void setServerPrivateKey(byte[] serverPrivateKey) { ... }
public void setIacaCertificate(byte[] iacaCertificate) { ... }
```

**Fix:** Use `@Inject` constructor or `@PostConstruct` to load keys from config/keystore:

```java
@ApplicationScoped
public class IdentityVerificationLogic {

    private final byte[] serverPrivateKey;
    private final byte[] iacaCertificate;

    @Inject
    public IdentityVerificationLogic(KeyStoreService keyStore) {
        this.serverPrivateKey = keyStore.getServerPrivateKey();
        this.iacaCertificate = keyStore.getIacaCertificate();
    }
}
```

> **Note:** Current setter approach is acceptable for the prototype/PBI stage. Refactor when key management is implemented.

---

### 3. Extract COSE_Sign1 Parsing into a Helper

**Problem:** `verifyIssuerSignature()` and `verifyDeviceSignature()` both manually extract `[protectedHeaders, unprotectedHeaders, payload, signature]` from COSE_Sign1 arrays.

**Fix:** Create a simple record/class:

```java
/** Parsed COSE_Sign1 components (RFC 9052 Section 4.2). */
private static class CoseSign1 {
    final byte[] protectedHeaders;
    final CBORObject unprotectedHeaders;
    final byte[] payload; // nullable for device signature
    final byte[] signature;

    static CoseSign1 parse(CBORObject coseSign1) { ... }
}
```

This reduces duplication and makes the signature methods shorter.

---

### 4. Add "Why" Comments to Crypto Operations

**Problem:** Comments say *what* the code does but not *why*. Freshers won't understand the cryptographic rationale.

```java
// Current
sigStructure.Add(new byte[0]);  // external_aad is empty

// Better
// external_aad (additional authenticated data) is empty because Apple Wallet
// does not use AAD in its COSE_Sign1 structures (see RFC 9052 §4.4)
sigStructure.Add(new byte[0]);
```

**Key places to add "why" comments:**
- Tag-24 unwrapping in `extractDeviceKey()` — explain ISO 18013-5 §9.1.2.4
- `rawToDerSignature()` — explain COSE vs JCA signature format difference
- HPKE parameters — explain why Apple chose these specific algorithms

---

### 5. Add Input Validation in Utility Methods

**Problem:** Some utility methods don't validate inputs, making debugging harder.

```java
// CborUtils.parseHpkeEnvelope — no null check on envelopeBytes
// HpkeUtils.decrypt — no null check on any parameter
// SignatureVerifier.extractDeviceKey — no null check on issuerAuth
```

**Fix:** Add `Objects.requireNonNull()` at the start of public utility methods:

```java
public static HpkeEnvelopeDto parseHpkeEnvelope(byte[] envelopeBytes) {
    Objects.requireNonNull(envelopeBytes, "envelopeBytes must not be null");
    // ...
}
```

---

### 6. Controller Validation Could Use Bean Validation

**Problem:** Manual `if` chains in `validateRequest()` are repetitive.

```java
// Current — 5 if/throw blocks
if (request.getNonce() == null || request.getNonce().trim().isEmpty()) {
    throw new ValidationException("Nonce is required");
}
```

**Fix (Jakarta Bean Validation):**

```java
public class IdentityVerificationRequestDto {
    @NotBlank(message = "Nonce is required")
    private String nonce;

    @NotBlank(message = "HPKE envelope is required")
    private String hpkeEnvelope;
    // ...
}
```

> **Note:** This requires adding `jakarta.validation-api` dependency and configuring the JAX-RS provider. Fine to keep manual validation for now.

---

### 7. Consider Logging Sensitive Data

**Warning:** `IdentityVerificationLogic` logs elements count but ensure identity data (name, birth date, My Number) is never logged at INFO/WARNING level. Check all log statements before production.

---

## Summary Priority

| Priority | Issue | Effort |
|----------|-------|--------|
| **High** | Named constants for COSE keys (#1) | 10 min |
| **High** | "Why" comments in crypto code (#4) | 20 min |
| **Medium** | Input validation in utils (#5) | 15 min |
| **Medium** | COSE_Sign1 parser helper (#3) | 30 min |
| **Low** | Constructor injection (#2) | When key management PBI |
| **Low** | Bean Validation (#6) | When validation PBI |
| **Low** | Sensitive data logging audit (#7) | Before production |
