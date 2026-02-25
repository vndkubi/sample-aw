```mermaid
sequenceDiagram
    autonumber
    participant Client as iOS App (Client)
    participant Controller as IdentityVerificationController
    participant Logic as IdentityVerificationLogic
    participant CBOR as CborUtils
    participant Session as SessionTranscriptBuilder
    participant HPKE as HpkeUtils
    participant Issuer as IssuerSignatureVerifier
    participant Device as DeviceSignatureVerifier

    Client->>Controller: POST /api/identity/verify<br/>{nonce, hpkeEnvelope}
    Controller->>Controller: Validate request (nonce & envelope not empty)
    Controller->>Logic: verifyIdentity(requestDto)

    Note over Logic: Step 1: Parse HPKE Envelope
    Logic->>CBOR: parseHpkeEnvelope(envelopeBytes)
    CBOR-->>Logic: HpkeEnvelope {algorithm, params, data}

    Note over Logic: Step 2: Build Session Transcript
    Logic->>Session: buildSessionTranscript(nonce, merchantId, teamId, pkRHash)
    Session-->>Logic: sessionTranscriptBytes (CBOR)

    Note over Logic: Step 3: Verify Info Hash
    Logic->>Logic: SHA256(sessionTranscript) == envelope.params.infoHash?
    alt Hash mismatch
        Logic-->>Controller: throw ValidationException
        Controller-->>Client: 400 Bad Request
    end

    Note over Logic: Step 4: Decrypt HPKE Envelope
    Logic->>HPKE: decrypt(encryptedData, privateKey, sessionTranscript, pkEm)
    HPKE-->>Logic: decryptedBytes (CBOR plaintext)

    Note over Logic: Step 5: Parse mDL Response
    Logic->>CBOR: parseMdlResponse(decryptedBytes)
    CBOR-->>Logic: MdlResponse {documents, issuerSigned, deviceSigned}

    Note over Logic: Step 6: Verify Issuer Signature
    Logic->>Issuer: verify(issuerAuth, issuerSignedItems, iacaCertificate)
    Issuer-->>Logic: verified = true/false
    alt Issuer signature invalid
        Logic-->>Controller: throw IdentityVerificationException
        Controller-->>Client: 400 Bad Request
    end

    Note over Logic: Step 7: Verify Device Signature
    Logic->>Device: verify(deviceSignature, sessionTranscript, deviceKey)
    Device-->>Logic: verified = true/false
    alt Device signature invalid
        Logic-->>Controller: throw IdentityVerificationException
        Controller-->>Client: 400 Bad Request
    end

    Note over Logic: Step 8: Extract Identity Elements
    Logic->>CBOR: extractElements(issuerSignedItems)
    CBOR-->>Logic: Map of identity elements

    Logic-->>Controller: IdentityVerificationResponseDto
    Controller-->>Client: 200 OK {verified, elements}
```