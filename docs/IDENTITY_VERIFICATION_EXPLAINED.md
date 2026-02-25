# Apple Wallet Identity Verification

> 🇻🇳 **Tiếng Việt** | 🇺🇸 **English** | 🇯🇵 **日本語**
>
> Tài liệu này giải thích chi tiết flow identity verification, dành cho fresher.
> This document explains the identity verification flow in detail, for freshers.
> このドキュメントは、新人向けにidentity verificationフローを詳しく説明します。

---

## Table of Contents / Mục lục / 目次

1. [Overview / Tổng quan / 概要](#1-overview--tổng-quan--概要)
2. [Standards & References / Tài liệu tham khảo / 参考資料](#2-standards--references--tài-liệu-tham-khảo--参考資料)
3. [Architecture / Kiến trúc / アーキテクチャ](#3-architecture--kiến-trúc--アーキテクチャ)
4. [Flow (8 Steps) / Flow chi tiết / フロー詳細](#4-flow-8-steps--flow-chi-tiết--フロー詳細)
5. [File Guide / Giải thích từng file / ファイル説明](#5-file-guide--giải-thích-từng-file--ファイル説明)
6. [Sequence Diagrams](#6-sequence-diagrams)
7. [Glossary / Thuật ngữ / 用語集](#7-glossary--thuật-ngữ--用語集)
8. [Prerequisites & Preparation / Chuẩn bị / 準備事項](#8-prerequisites--preparation--chuẩn-bị--準備事項)
9. [Environment Setup: STG vs PROD / Môi trường / 環境設定](#9-environment-setup-stg-vs-prod--môi-trường--環境設定)
10. [Mobile STG Testing Guide / Hướng dẫn test mobile / モバイルSTGテスト](#10-mobile-stg-testing-guide--hướng-dẫn-test-mobile--モバイルstgテスト)
11. [Detailed Logic Flow for Code Review / Flow chi tiết để review / コードレビュー用フロー](#11-detailed-logic-flow-for-code-review--flow-chi-tiết-để-review--コードレビュー用フロー)
12. [Code Review Checklist / Checklist review code / コードレビューチェックリスト](#12-code-review-checklist--checklist-review-code--コードレビューチェックリスト)

---

## 1. Overview / Tổng quan / 概要

### 🇻🇳 Bài toán
Japan My Number card (マイナンバーカード) là thẻ căn cước công dân Nhật Bản. Apple đã tích hợp My Number card vào Apple Wallet (từ iOS 17.4). Khi user muốn xác minh danh tính (ví dụ: mở tài khoản ngân hàng), flow hoạt động:

1. **iOS app** tạo 1 `nonce` (số ngẫu nhiên) và gửi yêu cầu identity tới Apple Wallet
2. **Apple Wallet** đọc My Number card (qua NFC), mã hóa dữ liệu, ký điện tử, rồi trả về cho app
3. **iOS app** gửi dữ liệu đã mã hóa (HPKE envelope) lên **server của chúng ta**
4. **Server** giải mã, xác minh chữ ký, và trích xuất thông tin (tên, ngày sinh, My Number...)

**Tại sao phức tạp?**
- **Bảo mật:** Dữ liệu cá nhân phải được mã hóa end-to-end (HPKE) và ký điện tử 2 lần (issuer + device)
- **Tiêu chuẩn quốc tế:** Sử dụng ISO 18013-5 (tiêu chuẩn bằng lái xe điện tử), không phải format tự chế
- **Binary format:** Dùng CBOR (nhị phân) thay vì JSON, vì nhỏ gọn hơn cho NFC/Bluetooth

### 🇺🇸 Problem Statement
Japan My Number card (マイナンバーカード) is Japan's national ID card. Apple integrated My Number card into Apple Wallet (from iOS 17.4). When a user wants to verify their identity (e.g., opening a bank account):

1. **iOS app** creates a `nonce` (random number) and sends an identity request to Apple Wallet
2. **Apple Wallet** reads the My Number card (via NFC), encrypts data, signs it, and returns it to the app
3. **iOS app** sends the encrypted data (HPKE envelope) to **our server**
4. **Server** decrypts, verifies signatures, and extracts identity info (name, date of birth, My Number...)

**Why is it complex?**
- **Security:** Personal data must be end-to-end encrypted (HPKE) and digitally signed twice (issuer + device)
- **International standards:** Uses ISO 18013-5 (mobile driving licence standard), not a proprietary format
- **Binary format:** Uses CBOR (binary) instead of JSON, more compact for NFC/Bluetooth

### 🇯🇵 概要
Japan My Number card（マイナンバーカード）は日本の国民IDカードです。AppleはiOS 17.4からMy Number cardをApple Walletに統合しました。ユーザーが本人確認（例：銀行口座開設）を行う場合：

1. **iOSアプリ**が`nonce`（乱数）を生成し、Apple Walletにidentityリクエストを送信
2. **Apple Wallet**がMy Number card（NFC経由）を読み取り、データを暗号化・署名してアプリに返却
3. **iOSアプリ**が暗号化データ（HPKEエンベロープ）を**サーバー**に送信
4. **サーバー**が復号化、署名検証、本人情報（氏名、生年月日、マイナンバー等）を抽出

**なぜ複雑なのか？**
- **セキュリティ:** 個人データはエンドツーエンド暗号化（HPKE）+ デジタル署名2回（発行者 + デバイス）
- **国際標準:** ISO 18013-5（mDL規格）を使用（独自フォーマットではない）
- **バイナリ形式:** JSON代わりにCBOR（バイナリ）を使用、NFC/Bluetooth向けにコンパクト

---

## 2. Standards & References / Tài liệu tham khảo / 参考資料

| Document | Description (🇻🇳/🇺🇸/🇯🇵) | Link |
|----------|---------------------------|------|
| **Apple: Verifying Wallet identity requests** | Tài liệu chính / Main doc / メインドキュメント | [developer.apple.com](https://developer.apple.com/documentation/passkit/verifying-wallet-identity-requests) |
| **Apple: Adding identity verification** | Cách iOS app tạo request / iOS app request creation / iOSアプリのリクエスト作成 | [developer.apple.com](https://developer.apple.com/documentation/passkit/adding-identity-verification-support-to-your-app) |
| **ISO 18013-5:2021** | mDL — DeviceResponse, IssuerAuth, DeviceAuth | [iso.org](https://www.iso.org/standard/69084.html) |
| **RFC 9180: HPKE** | Mã hóa / Encryption / 暗号化 | [rfc-editor.org](https://www.rfc-editor.org/rfc/rfc9180) |
| **RFC 8949: CBOR** | Format nhị phân / Binary format / バイナリ形式 | [rfc-editor.org](https://www.rfc-editor.org/rfc/rfc8949) |
| **RFC 9052: COSE** | Chữ ký / Signing / 署名 | [rfc-editor.org](https://www.rfc-editor.org/rfc/rfc9052) |
| **Apple Sample Data** | Dữ liệu mẫu / Sample data / サンプルデータ | `docs/identity_verification_sample/` |

---

## 3. Architecture / Kiến trúc / アーキテクチャ

```
┌─────────────────┐     ┌─────────────┐     ┌──────────────┐
│   iOS App        │────▶│  Controller │────▶│    Logic     │
│ (sends nonce +  │     │  (JAX-RS)   │     │ (orchestrate)│
│  HPKE envelope) │     └──────┬──────┘     └──────┬───────┘
└─────────────────┘            │                   │
                               │              ┌────┴─────┐
                               │              │  Utils   │
                               │              ├─ CborUtils
                               │              ├─ HpkeUtils
                               │              ├─ SignatureVerifier
                               │              ├─ SessionTranscriptBuilder
                               │              └─ HexUtils
                               │
                        ┌──────┴──────────┐
                        │     DTOs        │
                        ├─ Request/Response│
                        └─ HpkeEnvelopeDto│
```

**Layer Rules / Quy tắc tầng / レイヤールール:**

| Layer | 🇻🇳 | 🇺🇸 | 🇯🇵 |
|-------|------|------|------|
| **Controller** | Chỉ validate input, gọi Logic, trả HTTP response | Only validates, calls Logic, returns HTTP response | 入力検証のみ、Logicを呼び出し、HTTPレスポンスを返す |
| **Logic** | Điều phối flow, không biết HTTP, gọi Utils | Orchestrates flow, no HTTP knowledge, calls Utils | フロー制御、HTTP非依存、Utilsを呼び出す |
| **Utils** | Pure functions, chỉ làm 1 việc cụ thể | Pure functions, each does one specific thing | 純粋関数、それぞれ1つの処理のみ担当 |

---

## 4. Flow (8 Steps) / Flow chi tiết / フロー詳細

### Step 1: Parse HPKE Envelope
**File:** `CborUtils.parseHpkeEnvelope()`

| | Description |
|---|---|
| 🇻🇳 | Parse CBOR binary → `HpkeEnvelopeDto`. Hãy tưởng tượng Apple gửi 1 hộp khóa: `pkEm` là khóa tạm, `pkRHash` là fingerprint khóa server, `infoHash` kiểm tra cả 2 bên cùng 1 session. |
| 🇺🇸 | Parse CBOR binary → `HpkeEnvelopeDto`. Think of it as Apple sending a locked box: `pkEm` is the temporary key, `pkRHash` is the server key fingerprint, `infoHash` verifies both sides are in the same session. |
| 🇯🇵 | CBORバイナリ → `HpkeEnvelopeDto`にパース。Appleが鍵付きの箱を送ると考えてください：`pkEm`は一時鍵、`pkRHash`はサーバー鍵のフィンガープリント、`infoHash`は双方が同じセッションにいることを検証。 |

```
HPKEEnvelope = {
    "algorithm": "APPLE-HPKE-v1",
    "params": { "mode": 0, "pkEm": <65 bytes>, "pkRHash": <32 bytes>, "infoHash": <32 bytes> },
    "data": <encrypted bytes>
}
```

### Step 2: Build Session Transcript
**File:** `SessionTranscriptBuilder.build()`

| | Description |
|---|---|
| 🇻🇳 | Tạo "biên nhận" phiên giao dịch. Giống biên nhận — cả iOS và server phải tạo ra cùng 1 kết quả. Nếu không khớp → man-in-the-middle attack. 2 field đầu là `nil` vì Apple dùng internet thay vì NFC/BLE trực tiếp. |
| 🇺🇸 | Build a session "receipt". Like a receipt — both iOS and server must produce the same result. If mismatch → man-in-the-middle attack. First two fields are `nil` because Apple uses internet instead of direct NFC/BLE. |
| 🇯🇵 | セッションの「受領書」を構築。受領書のように、iOSとサーバーの両方が同じ結果を生成する必要があります。不一致→中間者攻撃。最初の2フィールドは`nil`（AppleはNFC/BLEではなくインターネットを使用するため）。 |

```
SessionTranscript = [nil, nil, ["AppleIdentityPresentment_1.0", nonce, merchantId, teamId, pkRHash]]
```

### Step 3: Verify Info Hash
**File:** `IdentityVerificationLogic.verifyInfoHash()`

| | Description |
|---|---|
| 🇻🇳 | So sánh `SHA-256(transcript)` với `envelope.infoHash`. Nếu khác → nonce/merchantId/teamId bị sai hoặc bị thay đổi. |
| 🇺🇸 | Compare `SHA-256(transcript)` with `envelope.infoHash`. If different → nonce/merchantId/teamId is wrong or tampered with. |
| 🇯🇵 | `SHA-256(transcript)`と`envelope.infoHash`を比較。異なる場合→nonce/merchantId/teamIdが不正または改竄されている。 |

### Step 4: Decrypt HPKE Envelope
**File:** `HpkeUtils.decrypt()`

| | Description |
|---|---|
| 🇻🇳 | HPKE = mã hóa lai (KEM bất đối xứng + AEAD đối xứng). Apple dùng P-256 + HKDF-SHA256 + AES-128-GCM. `pkEm` = khóa tạm Apple, `serverPrivateKey` = khóa bí mật PKCS#8, `sessionTranscript` = info parameter. |
| 🇺🇸 | HPKE = Hybrid Public Key Encryption (asymmetric KEM + symmetric AEAD). Apple uses P-256 + HKDF-SHA256 + AES-128-GCM. `pkEm` = Apple's ephemeral key, `serverPrivateKey` = PKCS#8 private key, `sessionTranscript` = info parameter. |
| 🇯🇵 | HPKE = ハイブリッド公開鍵暗号（非対称KEM + 対称AEAD）。Appleが使用：P-256 + HKDF-SHA256 + AES-128-GCM。`pkEm` = Appleの一時鍵、`serverPrivateKey` = PKCS#8秘密鍵、`sessionTranscript` = infoパラメータ。 |

### Step 5: Parse mDL DeviceResponse
**File:** `CborUtils.parseDeviceResponse()`, `getFirstDocument()`, `getDocType()`

| | Description |
|---|---|
| 🇻🇳 | Dữ liệu giải mã chứa "Topics" → `identity` → `DeviceResponse`. Có `issuerSigned` (chữ ký chính phủ) và `deviceSigned` (chữ ký iPhone). 2 chữ ký đảm bảo: (1) dữ liệu do chính phủ phát hành, (2) đang trên đúng thiết bị. |
| 🇺🇸 | Decrypted data contains "Topics" → `identity` → `DeviceResponse`. Has `issuerSigned` (government signature) and `deviceSigned` (iPhone signature). Two signatures ensure: (1) data issued by government, (2) presented from correct device. |
| 🇯🇵 | 復号データは「Topics」→ `identity` → `DeviceResponse`を含む。`issuerSigned`（政府署名）と`deviceSigned`（iPhone署名）がある。2つの署名で保証：(1) データは政府が発行、(2) 正しいデバイスから提示。 |

### Step 6: Verify Issuer Signature
**File:** `SignatureVerifier.verifyIssuerSignature()`

| | Description |
|---|---|
| 🇻🇳 | Xác minh chữ ký COSE_Sign1 của cơ quan phát hành. Lấy certificate từ x5chain (header 33), build `Sig_structure`, verify ECDSA. COSE dùng raw `r\|\|s`, Java cần DER → `rawToDerSignature()` chuyển đổi. IACA root cert dùng verify cert chain. |
| 🇺🇸 | Verify the issuer's COSE_Sign1 signature. Extract certificate from x5chain (header 33), build `Sig_structure`, verify ECDSA. COSE uses raw `r\|\|s`, Java needs DER → `rawToDerSignature()` converts. IACA root cert verifies cert chain. |
| 🇯🇵 | 発行者のCOSE_Sign1署名を検証。x5chain（ヘッダー33）から証明書を取得、`Sig_structure`を構築、ECDSAを検証。COSEはraw `r\|\|s`形式、JavaはDERが必要→`rawToDerSignature()`で変換。IACルート証明書で証明書チェーンを検証。 |

### Step 7: Verify Device Signature
**File:** `SignatureVerifier.verifyDeviceSignature()`

| | Description |
|---|---|
| 🇻🇳 | Chứng minh iPhone đang present đúng dữ liệu. Khóa device nhúng trong MSO (cần unwrap tag-24). Build `DeviceAuthentication` → tag-24 CBOR → `Sig_structure` → verify ECDSA. Nếu copy dữ liệu sang thiết bị khác → fail. |
| 🇺🇸 | Proves the iPhone is presenting the correct data. Device key is embedded in the MSO (needs tag-24 unwrap). Build `DeviceAuthentication` → tag-24 CBOR → `Sig_structure` → verify ECDSA. If data copied to another device → fail. |
| 🇯🇵 | iPhoneが正しいデータを提示していることを証明。デバイス鍵はMSOに埋め込み（tag-24のアンラップが必要）。`DeviceAuthentication`構築 → tag-24 CBOR → `Sig_structure` → ECDSA検証。別デバイスにデータをコピー→失敗。 |

### Step 8: Extract Identity Elements
**File:** `CborUtils.extractElements()`

| | Description |
|---|---|
| 🇻🇳 | Trích xuất dữ liệu cá nhân từ `IssuerSignedItem`. Namespace: `org.iso.18013.5.1` (chung), `org.iso.23220.1.jp` (riêng Nhật). Mỗi item có `random` bytes chống replay. Unwrap tag-24 → đọc `elementIdentifier` + `elementValue`. |
| 🇺🇸 | Extract personal data from `IssuerSignedItem`. Namespaces: `org.iso.18013.5.1` (generic), `org.iso.23220.1.jp` (Japan-specific). Each item has `random` bytes for anti-replay. Unwrap tag-24 → read `elementIdentifier` + `elementValue`. |
| 🇯🇵 | `IssuerSignedItem`から個人データを抽出。名前空間：`org.iso.18013.5.1`（汎用）、`org.iso.23220.1.jp`（日本固有）。各項目に`random`バイト（リプレイ攻撃防止）。tag-24アンラップ → `elementIdentifier` + `elementValue`を読み取り。 |

---

## 5. File Guide / Giải thích từng file / ファイル説明

### Source Code (src/main/java/com/apple/wallet/)

| File | 🇻🇳 | 🇺🇸 | 🇯🇵 |
|------|------|------|------|
| `controller/IdentityVerificationController.java` | REST endpoint `POST /api/identity/verify`. Validate + gọi logic | REST endpoint. Validate + delegate to logic | RESTエンドポイント。検証 + ロジックに委譲 |
| `logic/IdentityVerificationLogic.java` | Điều phối 8 bước — "nhạc trưởng" | Orchestrates 8 steps — "conductor" | 8ステップを制御 —「指揮者」 |
| `util/CborUtils.java` | Parse CBOR: envelope, DeviceResponse, elements | Parse CBOR: envelope, DeviceResponse, elements | CBORパース：エンベロープ、DeviceResponse、要素 |
| `util/HpkeUtils.java` | Giải mã HPKE (Bouncy Castle) | HPKE decryption (Bouncy Castle) | HPKE復号化（Bouncy Castle） |
| `util/SignatureVerifier.java` | Verify ECDSA signatures (issuer + device) | Verify ECDSA signatures (issuer + device) | ECDSA署名検証（発行者 + デバイス） |
| `util/SessionTranscriptBuilder.java` | Build CBOR session transcript | Build CBOR session transcript | CBORセッショントランスクリプト構築 |
| `util/HexUtils.java` | Hex encode/decode | Hex encode/decode | Hexエンコード/デコード |
| `model/dto/*Dto.java` | Request / Response / Envelope DTOs | Request / Response / Envelope DTOs | リクエスト / レスポンス / エンベロープ DTO |
| `exception/*Exception.java` | Validation (→400), Verification (→400) | Validation (→400), Verification (→400) | バリデーション（→400）、検証（→400） |

### Test Code (src/test/java/com/apple/wallet/)

| File | Description |
|------|-------------|
| `testdata/AppleSampleData.java` | Constants from Apple sample data / Hằng số từ Apple / Appleサンプルデータ定数 |
| `controller/IdentityVerificationControllerTest.java` | Controller unit tests (mock Logic) / Unit test controller |
| `controller/IdentityVerificationControllerCdiTest.java` | CDI integration tests (Weld SE, real Logic) / CDI統合テスト |
| `logic/IdentityVerificationLogicTest.java` | Logic tests (only mock HpkeUtils.decrypt) / ロジックテスト |
| `util/*Test.java` | Utility tests with real Apple data / ユーティリティテスト |

---

## 6. Sequence Diagrams

### 6.1 Production Flow — Full 8-Step Verification

🇻🇳 Flow chính: iOS app → Controller → Logic → Utils (8 bước)
🇺🇸 Main flow: iOS app → Controller → Logic → Utils (8 steps)
🇯🇵 メインフロー：iOSアプリ → Controller → Logic → Utils（8ステップ）

```mermaid
sequenceDiagram
    participant iOS as iOS App
    participant Ctrl as Controller<br/>(JAX-RS)
    participant Logic as Logic<br/>(@ApplicationScoped)
    participant Cbor as CborUtils
    participant Hpke as HpkeUtils
    participant Sig as SignatureVerifier
    participant Trans as SessionTranscriptBuilder

    iOS->>Ctrl: POST /api/identity/verify<br/>{nonce, hpkeEnvelope, merchantId, teamId}
    Ctrl->>Ctrl: validateRequest()<br/>🇻🇳 Kiểm tra input / 🇺🇸 Validate / 🇯🇵 入力検証
    alt validation fails / Lỗi validation / バリデーション失敗
        Ctrl-->>iOS: ValidationException → 400
    end

    Ctrl->>Logic: verifyIdentity(request)
    activate Logic

    Note over Logic: Step 1: Parse HPKE envelope<br/>🇻🇳 Phân tích CBOR / 🇯🇵 CBORパース
    Logic->>Cbor: parseHpkeEnvelope(bytes)
    Cbor-->>Logic: HpkeEnvelopeDto

    Note over Logic: Step 2: Build session transcript<br/>🇻🇳 Tạo biên nhận / 🇯🇵 受領書構築
    Logic->>Trans: build(nonce, merchantId, teamId, pkRHash)
    Trans-->>Logic: sessionTranscript (CBOR bytes)

    Note over Logic: Step 3: Verify info hash<br/>🇻🇳 Kiểm tra hash / 🇯🇵 ハッシュ検証
    Logic->>Logic: SHA256(transcript) == infoHash?
    alt hash mismatch / Không khớp / 不一致
        Logic-->>Ctrl: ValidationException
    end

    Note over Logic: Step 4: Decrypt HPKE<br/>🇻🇳 Giải mã / 🇯🇵 復号化
    Logic->>Hpke: decrypt(data, privateKey, transcript, pkEm)
    Hpke-->>Logic: plaintext (CBOR Topics)

    Note over Logic: Step 5: Parse DeviceResponse<br/>🇻🇳 Phân tích mDL / 🇯🇵 mDLパース
    Logic->>Cbor: parseDeviceResponse(plaintext)
    Cbor-->>Logic: DeviceResponse

    Note over Logic: Step 6: Verify issuer signature<br/>🇻🇳 Chữ ký phát hành / 🇯🇵 発行者署名検証
    Logic->>Sig: verifyIssuerSignature(issuerAuth, iacaCert)
    Sig->>Sig: COSE_Sign1 → cert → ECDSA
    Sig-->>Logic: true/false
    alt invalid / Không hợp lệ / 無効
        Logic-->>Ctrl: IdentityVerificationException
    end

    Note over Logic: Step 7: Verify device signature<br/>🇻🇳 Chữ ký thiết bị / 🇯🇵 デバイス署名検証
    Logic->>Sig: extractDeviceKey(issuerAuth) + verifyDeviceSignature(...)
    Sig->>Sig: DeviceAuthentication → tag-24 → ECDSA
    Sig-->>Logic: true/false

    Note over Logic: Step 8: Extract elements<br/>🇻🇳 Trích xuất dữ liệu / 🇯🇵 データ抽出
    Logic->>Cbor: extractElements(document)
    Cbor-->>Logic: Map{given_name, family_name, birth_date, ...}

    deactivate Logic
    Logic-->>Ctrl: IdentityVerificationResponseDto
    Ctrl-->>iOS: 200 OK {verified: true, docType, elements}
```

### 6.2 CDI Integration Test Flow — Weld SE

🇻🇳 CDI test: Weld SE bootstrap, inject Logic thật, chỉ mock HpkeUtils.decrypt
🇺🇸 CDI test: Weld SE bootstrap, inject real Logic, only mock HpkeUtils.decrypt
🇯🇵 CDIテスト：Weld SEブートストラップ、本物のLogicを注入、HpkeUtils.decryptのみモック

```mermaid
sequenceDiagram
    participant Test as CDI Test<br/>(JUnit 5)
    participant Weld as Weld SE<br/>(CDI Container)
    participant Ctrl as Controller
    participant Logic as Logic<br/>(@ApplicationScoped)
    participant Mock as MockedStatic<br/>(HpkeUtils)
    participant Utils as Real Utils<br/>(Cbor/Sig/Trans)

    Note over Test,Weld: @BeforeAll — Bootstrap CDI<br/>🇻🇳 Khởi tạo / 🇺🇸 Initialize / 🇯🇵 初期化
    Test->>Weld: new Weld().disableDiscovery()<br/>.addBeanClass(Controller, Logic)
    Weld-->>Test: WeldContainer ready

    Note over Test,Utils: @BeforeEach — Get CDI beans<br/>🇻🇳 Lấy bean / 🇺🇸 Get beans / 🇯🇵 Bean取得
    Test->>Weld: container.select(Controller.class)
    Weld->>Ctrl: @Inject Logic → real proxy
    Weld-->>Test: CDI-managed controller
    Test->>Logic: setServerPrivateKey(dummy)

    Note over Test,Utils: @Test — Full flow<br/>🇻🇳 Chạy test / 🇺🇸 Run test / 🇯🇵 テスト実行
    Test->>Mock: mockStatic(HpkeUtils.class)

    Test->>Ctrl: verifyIdentity(request)
    Ctrl->>Logic: verifyIdentity(request)

    Logic->>Utils: parseHpkeEnvelope() ← REAL
    Logic->>Utils: buildTranscript() ← REAL
    Logic->>Logic: verifyInfoHash() ← REAL SHA-256
    Logic->>Mock: decrypt() ← MOCKED<br/>🇻🇳 Mock vì thiếu private key / 🇯🇵 秘密鍵なしのためモック
    Mock-->>Logic: Apple sample plaintext
    Logic->>Utils: verifyIssuerSignature() ← REAL ECDSA
    Logic->>Utils: verifyDeviceSignature() ← REAL ECDSA
    Logic->>Utils: extractElements() ← REAL

    Logic-->>Ctrl: ResponseDto
    Ctrl-->>Test: 200 OK {verified: true}

    Test->>Test: assertEquals(verified=true)<br/>assertEquals(given_name=Jane)

    Note over Test,Weld: @AfterAll — Shutdown<br/>🇻🇳 Đóng CDI / 🇯🇵 CDI終了
    Test->>Weld: container.close()
```

---

## 7. Glossary / Thuật ngữ / 用語集

| Term | 🇻🇳 Tiếng Việt | 🇺🇸 English | 🇯🇵 日本語 |
|------|-----------------|-------------|------------|
| **HPKE** | Mã hóa khóa công khai lai | Hybrid Public Key Encryption | ハイブリッド公開鍵暗号 |
| **CBOR** | Biểu diễn đối tượng nhị phân | Concise Binary Object Representation | 簡潔バイナリオブジェクト表現 |
| **COSE_Sign1** | Chữ ký CBOR đơn | Single-signer CBOR signature | CBORシングル署名 |
| **mDL** | Bằng lái xe di động | Mobile Driving Licence | モバイル運転免許証 |
| **MSO** | Đối tượng bảo mật di động | Mobile Security Object | モバイルセキュリティオブジェクト |
| **IACA** | CA phát hành | Issuing Authority Certificate Authority | 発行機関認証局 |
| **Tag-24** | CBOR nhúng | Embedded CBOR data | 埋め込みCBORデータ |
| **KEM** | Cơ chế đóng gói khóa | Key Encapsulation Mechanism | 鍵カプセル化メカニズム |
| **AEAD** | Mã hóa xác thực + dữ liệu kèm | Authenticated Encryption with Associated Data | 関連データ付き認証暗号化 |
| **P-256** | Đường cong elliptic 256-bit | 256-bit elliptic curve (secp256r1) | 256ビット楕円曲線 |
| **PKCS#8** | Format khóa bí mật | Private key encoding standard | 秘密鍵エンコーディング規格 |
| **x5chain** | Chuỗi chứng chỉ X.509 | X.509 certificate chain (COSE header 33) | X.509証明書チェーン |
| **Nonce** | Số dùng 1 lần | Number used once (anti-replay) | ワンタイム番号（リプレイ防止） |
| **AAD** | Dữ liệu xác thực kèm theo | Additional Authenticated Data | 追加認証データ |
| **Sig_structure** | Cấu trúc ký COSE | COSE signing structure (RFC 9052 §4.4) | COSE署名構造体 |

---

## Further Reading / Đọc thêm / 参考リンク

1. **Apple WWDC 2024:** "Verify identity documents with the Identity Verification API"
2. **ISO 18013-5 Draft:** Search "ISO 18013-5 draft" on GitHub
3. **Bouncy Castle Docs:** [bouncycastle.org/documentation.html](https://www.bouncycastle.org/documentation.html)
4. **CBOR Decoder:** [cbor.me](https://cbor.me/) — Decode CBOR hex → readable format
5. **COSE Playground:** [cose-wg.github.io](https://cose-wg.github.io/cose-playground/)

---

## 8. Prerequisites & Preparation / Chuẩn bị / 準備事項

> 🇻🇳 Danh sách những gì cần chuẩn bị TRƯỚC khi bắt đầu code.
> 🇺🇸 Checklist of what to prepare BEFORE coding.
> 🇯🇵 コーディング前に準備するもののチェックリスト。

### 8.1 Apple Developer Account Setup

| # | Item | 🇻🇳 Chi tiết | 🇺🇸 Details | 🇯🇵 詳細 |
|---|------|-------------|------------|----------|
| 1 | **Apple Developer Program** | Đăng ký tài khoản Apple Developer ($99/năm). Cần để tạo certificates, merchant ID, team ID | Enroll in Apple Developer Program ($99/year). Required for certificates, merchant ID, team ID | Apple Developer Programに登録（$99/年）。証明書、merchant ID、team IDの作成に必要 |
| 2 | **Merchant ID** | Tạo trên Apple Developer portal → Certificates, Identifiers & Profiles → Merchant IDs | Create on Apple Developer portal → Certificates, Identifiers & Profiles → Merchant IDs | Apple Developer portalで作成 → Certificates, Identifiers & Profiles → Merchant IDs |
| 3 | **Team ID** | Lấy từ Apple Developer account → Membership → Team ID (10 ký tự) | Get from Apple Developer account → Membership → Team ID (10 characters) | Apple Developerアカウント → Membership → Team ID（10文字） |
| 4 | **Server Private Key** | Tạo EC P-256 key pair. Export private key dạng PKCS#8 DER. Public key đăng ký với Apple | Generate EC P-256 key pair. Export private key as PKCS#8 DER. Register public key with Apple | EC P-256キーペアを生成。秘密鍵をPKCS#8 DERでエクスポート。公開鍵をAppleに登録 |
| 5 | **IACA Root Certificate** | Download từ cơ quan phát hành (Nhật Bản: [j-lis.go.jp](https://www.j-lis.go.jp/pn/mdociaca.html)) | Download from issuing authority (Japan: [j-lis.go.jp](https://www.j-lis.go.jp/pn/mdociaca.html)) | 発行機関からダウンロード（日本：[j-lis.go.jp](https://www.j-lis.go.jp/pn/mdociaca.html)） |

### 8.2 Generate Server Key Pair

```bash
# 1. Generate EC P-256 private key (PEM)
openssl ecparam -genkey -name prime256v1 -noout -out server_private_key.pem

# 2. Convert to PKCS#8 DER (required by our server code)
openssl pkcs8 -topk8 -inform PEM -outform DER -in server_private_key.pem -out server_private_key.der -nocrypt

# 3. Extract uncompressed public key (register this with Apple)
openssl ec -in server_private_key.pem -pubout -outform DER -out server_public_key.der

# 4. Get the hex of the uncompressed public key (for Apple registration)
openssl ec -in server_private_key.pem -pubout -text -noout | grep -A5 "pub:"
```

### 8.3 Technology Stack Requirements

| Technology | Version | 🇻🇳 Lí do | 🇺🇸 Why | 🇯🇵 理由 |
|-----------|---------|-----------|---------|----------|
| **Java** | 11+ | Cần `var`, `Optional`, `Files.readString()` | Needs `var`, `Optional`, `Files.readString()` | `var`、`Optional`、`Files.readString()`が必要 |
| **Jakarta EE** | 8 | CDI, JAX-RS, Bean Validation (`javax.*` namespace) | CDI, JAX-RS, Bean Validation (`javax.*` namespace) | CDI、JAX-RS、Bean Validation（`javax.*`名前空間） |
| **Bouncy Castle** | 1.78.1+ | HPKE API mới, ECDSA, X.509 certificate handling | New HPKE API, ECDSA, X.509 certificate handling | 新HPKE API、ECDSA、X.509証明書処理 |
| **CBOR Library** | com.upokecenter:cbor 4.5+ | Parse/encode CBOR. Hỗ trợ tag-24 | Parse/encode CBOR. Supports tag-24 | CBORのパース/エンコード。tag-24対応 |
| **Maven** | 3.8+ | Build + dependency management | Build + dependency management | ビルド + 依存関係管理 |

### 8.4 Apple Sample Data (for Testing)

> 🇻🇳 Apple cung cấp dữ liệu mẫu để test offline. Dữ liệu nằm trong `docs/identity_verification_sample/`.
> 🇺🇸 Apple provides sample data for offline testing. Located in `docs/identity_verification_sample/`.
> 🇯🇵 Appleはオフラインテスト用のサンプルデータを提供。`docs/identity_verification_sample/`に配置。

| File | Content | 🇻🇳 Ý nghĩa |
|------|---------|-------------|
| `hpke_envelope.cbor` | HPKE envelope hex | Dữ liệu mã hóa từ Apple Wallet |
| `plaintext_topics.cbor` | Decrypted DeviceResponse hex | Dữ liệu đã giải mã (Jane Doe, 1976-04-01) |
| `session_transcript.txt` | Expected session transcript hex | Biên nhận phiên — dùng để verify |
| `session_transcript_parameters.txt` | nonce, merchantId, teamId, pkRHash | Các tham số xây transcript |
| `info_hash.txt` | SHA-256 of session transcript | Hash để verify info |
| `pkem.txt` | Ephemeral sender public key | Khóa tạm thời từ Apple |
| `issuer_signature_validation.txt` | Issuer public key + signature | Khóa + chữ ký phát hành |
| `device_signature_validation.txt` | Device signature | Chữ ký thiết bị (iPhone) |

**⚠️ IMPORTANT:** Apple does NOT include the server private key in sample data. That's why HPKE decryption must be bypassed in SAMPLE mode.

---

## 9. Environment Setup: STG vs PROD / Môi trường / 環境設定

> 🇻🇳 Hướng dẫn cấu hình cho từng môi trường.
> 🇺🇸 Configuration guide for each environment.
> 🇯🇵 各環境の設定ガイド。

### 9.1 Environment Modes

The server uses **`IdentityVerificationConfig`** CDI bean to manage environment configuration. Mode is controlled by environment variable `IDENTITY_VERIFICATION_MODE`.

| Mode | 🇻🇳 | 🇺🇸 | 🇯🇵 |
|------|------|------|------|
| **SAMPLE** | Dùng cho STG. Bypass HPKE decrypt, dùng Apple sample data | For STG. Bypasses HPKE decrypt, uses Apple sample plaintext | STG用。HPKE復号をバイパス、Appleサンプルデータを使用 |
| **PRODUCTION** | Dùng cho PROD. Full flow với private key thật | For PROD. Full flow with real private key | PROD用。本物の秘密鍵でフルフロー |

### 9.2 Environment Variables

```bash
# ════════════════════════════════════
#  STG (SAMPLE mode)
# ════════════════════════════════════
export IDENTITY_VERIFICATION_MODE=SAMPLE
# Optional: custom path to plaintext_topics.cbor (default: docs/identity_verification_sample/.../plaintext_topics.cbor)
# export SAMPLE_PLAINTEXT_PATH=/path/to/plaintext_topics.cbor

# ════════════════════════════════════
#  PROD (PRODUCTION mode)
# ════════════════════════════════════
export IDENTITY_VERIFICATION_MODE=PRODUCTION
export SERVER_PRIVATE_KEY_PATH=/secure/keys/server_private_key.der
export IACA_CERTIFICATE_PATH=/secure/certs/iaca_root.cer
```

### 9.3 STG Testing with curl

> 🇻🇳 Test API trên STG bằng Apple sample data.
> 🇺🇸 Test the API on STG using Apple sample data.
> 🇯🇵 Appleサンプルデータを使用してSTGでAPIをテスト。

```bash
# Step 1: Start server in SAMPLE mode
export IDENTITY_VERIFICATION_MODE=SAMPLE
# Deploy WAR to application server (WildFly, Payara, etc.)

# Step 2: Call the API with Apple sample data
curl -X POST http://localhost:8080/apple-wallet/api/identity/verify \
  -H "Content-Type: application/json" \
  -d '{
    "nonce": "964c3e56a06061fa213fce2ba73217a6d359c2e65d44ec6b5b94f9c57eeeb3c045906344c7032e2609eb60533c35a98a75d0d2444ef9057c55cbb2d05d672a25",
    "hpkeEnvelope": "<hex from hpke_envelope.cbor>",
    "merchantId": "PassKit_Identity_Test_Merchant_ID",
    "teamId": "PassKit_Identity_Test_Team_ID"
  }'

# Expected response:
# {
#   "verified": true,
#   "docType": "org.iso.18013.5.1.mDL",
#   "elements": {
#     "org.iso.18013.5.1:given_name": "Jane",
#     "org.iso.18013.5.1:family_name": "Doe",
#     "org.iso.18013.5.1:birth_date": "1976-04-01",
#     ...
#   }
# }
```

### 9.4 How SAMPLE Mode Works (Internal)

```
┌──────────────────────────────────────────────────────────┐
│  SAMPLE mode — Steps that RUN vs BYPASS                  │
├──────────────────────────────────────────────────────────┤
│  Step 1: Parse HPKE Envelope        ✅ REAL              │
│  Step 2: Build Session Transcript   ✅ REAL              │
│  Step 3: Verify Info Hash           ✅ REAL (SHA-256)    │
│  Step 4: Decrypt HPKE Envelope      ⏭️ BYPASSED          │
│          → loads plaintext_topics.cbor from disk         │
│  Step 5: Parse DeviceResponse       ✅ REAL              │
│  Step 6: Verify Issuer Signature    ✅ REAL (ECDSA)     │
│  Step 7: Verify Device Signature    ✅ REAL (ECDSA)     │
│  Step 8: Extract Identity Elements  ✅ REAL              │
├──────────────────────────────────────────────────────────┤
│  7 of 8 steps run with real logic!                       │
│  Only HPKE decrypt is bypassed (no private key in sample)│
└──────────────────────────────────────────────────────────┘
```

> 🇻🇳 **Lý do bypass:** Apple không cung cấp private key trong sample data (vì lý do bảo mật). Tất cả các bước khác (CBOR parsing, signature verification, element extraction) đều chạy thật 100%.
> 🇺🇸 **Why bypass:** Apple does not include the private key in sample data (for security). All other steps (CBOR parsing, signature verification, element extraction) run 100% real.
> 🇯🇵 **バイパスの理由:** Appleはサンプルデータに秘密鍵を含めない（セキュリティ上の理由）。他のすべてのステップ（CBORパース、署名検証、要素抽出）は100%リアルで実行。

### 9.5 STG vs PROD Comparison

| Aspect | STG (SAMPLE) | PROD (PRODUCTION) |
|--------|-------------|-------------------|
| **Data source** | Apple sample (Jane Doe) | Real My Number card via Apple Wallet |
| **Private key** | Not needed | Required (PKCS#8 DER) |
| **IACA certificate** | Optional (skip chain validation) | Required (from j-lis.go.jp) |
| **HPKE decrypt** | Bypassed (load from file) | Real (Bouncy Castle HPKE) |
| **Signature verification** | Real ECDSA | Real ECDSA |
| **Nonce** | Fixed (from sample data) | Dynamic (generated by iOS app) |
| **Merchant ID** | `PassKit_Identity_Test_Merchant_ID` | Your registered merchant ID |
| **Team ID** | `PassKit_Identity_Test_Team_ID` | Your Apple Developer team ID |

---

## 10. Mobile STG Testing Guide / Hướng dẫn test mobile / モバイルSTGテスト

> 🇻🇳 Làm sao để test mobile (Apple SDK) trên STG mà không ảnh hưởng PROD?
> 🇺🇸 How to test mobile (Apple SDK) on STG without affecting PROD?
> 🇯🇵 モバイル（Apple SDK）をPRODに影響を与えずにSTGでテストする方法は？

### 10.1 Architecture: Separate STG from PROD

```
┌─────────────────────────────────────────────────────┐
│  iOS App (Development signed)                       │
│  ├── Xcode scheme: "STG"                            │
│  │   └── Server URL: https://stg-api.example.com   │
│  │       └── merchantId: "STG_Merchant_ID"          │
│  │           └── Uses: TEST certificates            │
│  ├── Xcode scheme: "PROD"                           │
│  │   └── Server URL: https://api.example.com        │
│  │       └── merchantId: "PROD_Merchant_ID"          │
│  │           └── Uses: PROD certificates            │
└─────────────────────────────────────────────────────┘
```

### 10.2 Strategies for Mobile STG Testing

#### Strategy A: Backend-Only Testing (No Mobile Needed)

| | Description |
|---|---|
| 🇻🇳 | **Không cần mobile.** Dùng curl/Postman gửi Apple sample data tới STG server. Server chạy SAMPLE mode. Phù hợp khi test backend logic. |
| 🇺🇸 | **No mobile needed.** Use curl/Postman to send Apple sample data to STG server. Server runs in SAMPLE mode. Best for testing backend logic. |
| 🇯🇵 | **モバイル不要。** curl/PostmanでAppleサンプルデータをSTGサーバーに送信。サーバーはSAMPLEモードで実行。バックエンドロジックのテストに最適。 |

```bash
# Use the exact same sample data as unit tests
curl -X POST https://stg-api.example.com/api/identity/verify \
  -H "Content-Type: application/json" \
  -d @test_request.json
```

#### Strategy B: iOS Simulator Testing

| | Description |
|---|---|
| 🇻🇳 | iOS Simulator KHÔNG hỗ trợ NFC/Apple Wallet identity. Phải dùng mock layer trong iOS app: tạo fake `PKIdentityDocument` trả về Apple sample data. |
| 🇺🇸 | iOS Simulator does NOT support NFC/Apple Wallet identity. Must use a mock layer in the iOS app: create a fake `PKIdentityDocument` returning Apple sample data. |
| 🇯🇵 | iOS SimulatorはNFC/Apple Wallet identityに対応していません。iOSアプリにモックレイヤーを作成：Appleサンプルデータを返すフェイクの`PKIdentityDocument`。 |

```swift
// iOS mock layer example (STG only)
#if STG
class MockIdentityProvider: IdentityProviding {
    func requestIdentity(nonce: Data) async throws -> PKIdentityDocument {
        // Load Apple sample data from bundle
        let envelopeData = loadSampleData("hpke_envelope.cbor")
        return MockPKIdentityDocument(encryptedData: envelopeData)
    }
}
#endif
```

#### Strategy C: Real Device Testing (Recommended for E2E)

| | Description |
|---|---|
| 🇻🇳 | Dùng iPhone thật + My Number card thật. **Cách tách STG khỏi PROD:** (1) Dùng Apple Developer sandbox, (2) Đăng ký merchant ID riêng cho STG, (3) Tạo key pair riêng cho STG, (4) Server STG dùng PRODUCTION mode nhưng với key/cert riêng. |
| 🇺🇸 | Use a real iPhone + real My Number card. **How to separate STG from PROD:** (1) Use Apple Developer sandbox, (2) Register a separate merchant ID for STG, (3) Generate a separate key pair for STG, (4) STG server runs PRODUCTION mode but with separate key/cert. |
| 🇯🇵 | 実機iPhone + 実物のMy Number cardを使用。**STGとPRODの分離方法：** (1) Apple Developerサンドボックスを使用、(2) STG用に別のmerchant IDを登録、(3) STG用に別のキーペアを生成、(4) STGサーバーはPRODUCTIONモードで実行（ただし別の鍵/証明書）。 |

### 10.3 Key Separation: STG vs PROD

```
┌─────────────────────────────────────────────────────────────────┐
│                    KEY SEPARATION MATRIX                        │
├────────────────────┬──────────────────┬────────────────────────┤
│  Asset             │  STG             │  PROD                  │
├────────────────────┼──────────────────┼────────────────────────┤
│  Server URL        │  stg-api.example │  api.example.com       │
│  EC P-256 Key Pair │  stg_key.der     │  prod_key.der          │
│  Merchant ID       │  stg_merchant_id │  prod_merchant_id      │
│  IACA Certificate  │  (same)          │  (same — from govt)    │
│  Apple Entitlement │  Development     │  Distribution          │
│  iOS app scheme    │  STG scheme      │  PROD scheme           │
└────────────────────┴──────────────────┴────────────────────────┘
```

> 🇻🇳 **Nguyên tắc:** STG và PROD KHÔNG BAO GIỜ dùng chung private key. Nếu key STG bị lộ → PROD không bị ảnh hưởng.
> 🇺🇸 **Principle:** STG and PROD NEVER share the same private key. If STG key is compromised → PROD is not affected.
> 🇯🇵 **原則:** STGとPRODは秘密鍵を絶対に共有しない。STG鍵が漏洩 → PRODに影響なし。

### 10.4 Testing Pyramid

```
        ┌─────────────┐
        │  E2E Tests   │  ← Real iPhone + STG server (Strategy C)
        │  (少数/Few)   │     Manual, slow, expensive
        ├─────────────┤
        │  CDI Tests   │  ← Weld SE + real Logic + mock HPKE (this project)
        │  (中程度)     │     Fast, real CDI injection, real signatures
        ├─────────────┤
        │  Unit Tests  │  ← Mock Logic, test Controller validation
        │  (多数/Many)  │     Fastest, isolated, comprehensive
        └─────────────┘
```

---

## 11. Detailed Logic Flow for Code Review / Flow chi tiết để review / コードレビュー用フロー

> 🇻🇳 Phần này giải thích CHI TIẾT từng bước, kèm LÝ DO tại sao phải làm như vậy. Khi code xong, so sánh code với phần này để đảm bảo đúng logic.
> 🇺🇸 This section explains each step IN DETAIL with the REASONING behind it. After coding, compare your code against this section to ensure correctness.
> 🇯🇵 このセクションは各ステップを詳細に説明し、その理由を含みます。コーディング後、このセクションとコードを比較して正確性を確認してください。

> ⚠️ **This is the reference project.** Other projects should use this document to compare logic and ensure consistency during code review.

### 11.1 Entry Point: Controller → Logic

**File:** `IdentityVerificationController.verifyIdentity()`
**Input:** `IdentityVerificationRequestDto { nonce, hpkeEnvelope, merchantId, teamId }`
**Output:** `Response 200 OK` with `IdentityVerificationResponseDto { verified, docType, elements }`

```
Controller responsibilities (ONLY these — nothing more):
  1. Validate request is not null
  2. Validate all 4 fields are non-blank (nonce, hpkeEnvelope, merchantId, teamId)
  3. Call logic.verifyIdentity(request)
  4. Return Response.ok(response)
  
  ❌ Controller must NOT: parse CBOR, verify signatures, or handle crypto
  ❌ Controller must NOT: catch exceptions (let ExceptionMapper handle them)
```

**Review checkpoint:** Does the controller do anything beyond validation + delegation? If yes → refactor.

### 11.2 Step 1: Parse HPKE Envelope

**File:** `CborUtils.parseHpkeEnvelope(byte[])`
**Why this step first?** The HPKE envelope contains the encrypted data AND the metadata (pkEm, pkRHash, infoHash) needed for all subsequent steps.

```
Input:  byte[] (CBOR-encoded HPKEEnvelope from Apple)
Output: HpkeEnvelopeDto { algorithm, mode, pkEm, pkRHash, infoHash, encryptedData }

CBOR Structure:
{
    "algorithm": "APPLE-HPKE-v1",     ← Must be this exact string
    "params": {
        "mode": 0,                     ← Base mode HPKE (no PSK, no Auth)
        "pkEm": bstr(65 bytes),        ← Ephemeral sender public key (uncompressed EC P-256)
        "pkRHash": bstr(32 bytes),     ← SHA-256 of recipient's uncompressed public key
        "infoHash": bstr(32 bytes)     ← SHA-256 of the session transcript
    },
    "data": bstr(N bytes)             ← The actual encrypted payload
}

🔍 Code Review Points:
  ✅ Are CBOR keys accessed via named constants (not magic strings)?
  ✅ Is the algorithm string checked/logged?
  ✅ Are all byte arrays extracted via GetByteString()?
  ✅ Does the DTO capture ALL fields from the CBOR structure?
```

**Why pkRHash?** It proves the sender (Apple) encrypted the data specifically for our server's public key. If someone swaps the envelope to a different recipient → pkRHash won't match.

**Why infoHash?** It's a SHA-256 hash of the session transcript. It proves both iOS and server agree on the nonce, merchantId, teamId. If anyone tampers with these → infoHash won't match.

### 11.3 Step 2: Build Session Transcript

**File:** `SessionTranscriptBuilder.build(nonce, merchantId, teamId, pkRHash)`
**Why this step?** The session transcript is a "receipt" that both iOS and server compute independently. If they don't produce the same result → someone tampered with the session.

```
Output: byte[] (CBOR-encoded SessionTranscript)

CBOR Structure:
SessionTranscript = [
    nil,                                    ← DeviceEngagementBytes (not used — Apple uses network, not NFC)
    nil,                                    ← EReaderKeyBytes (not used — same reason)
    [                                       ← AppleHandover:
        "AppleIdentityPresentment_1.0",     ←   Version string (must be exact)
        nonce,                              ←   The app-provided nonce (bytes, NOT hex string)
        merchantId,                         ←   Merchant ID (text string)
        teamId,                             ←   Team ID (text string)
        pkRHash                             ←   SHA-256 of recipient public key (bytes)
    ]
]

🔍 Code Review Points:
  ✅ First two elements are nil (not null strings, not empty arrays)
  ✅ Nonce is bytes (not hex string) — common mistake!
  ✅ merchantId/teamId are text strings (not bytes)
  ✅ pkRHash is bytes (directly from envelope, not re-hashed)
  ✅ Version string is exactly "AppleIdentityPresentment_1.0"
```

**Why nil, nil at the start?** ISO 18013-5 reserves these slots for NFC/BLE device engagement. Apple Wallet uses the internet instead, so they're nil. Apple defines its own "Apple Handover" format in the 3rd slot.

**Common mistake:** Using the hex STRING of the nonce instead of the raw BYTES. The nonce must be `HexUtils.decode(request.getNonce())` before passing to the builder.

### 11.4 Step 3: Verify Info Hash

**File:** `IdentityVerificationLogic.verifyInfoHash()`
**Why this step?** This is the critical integrity check. It ensures the envelope was created for THIS specific session.

```
Logic:
  computed = SHA-256(sessionTranscript)      ← We compute from our inputs
  expected = envelope.getInfoHash()          ← Apple embedded in the envelope

  if computed != expected → ValidationException("Session transcript hash mismatch")

🔍 Code Review Points:
  ✅ Using MessageDigest.isEqual() for constant-time comparison (not Arrays.equals())
  ✅ Hash algorithm is SHA-256 (not SHA-1, not MD5)
  ✅ Comparing computed hash with envelope's infoHash (not the other way around)
  ✅ Error message includes both expected and computed hashes (for debugging)
```

**Why constant-time comparison?** `MessageDigest.isEqual()` prevents timing attacks. An attacker could measure response time to guess the expected hash byte-by-byte if using `Arrays.equals()`.

**What fails if hash mismatches?**
- Wrong nonce → Someone replayed an old request
- Wrong merchantId/teamId → Someone sent to wrong server
- Wrong pkRHash → Envelope was encrypted for different key pair

### 11.5 Step 4: Decrypt HPKE Envelope

**File:** `HpkeUtils.decrypt()` (PRODUCTION) or `loadSamplePlaintext()` (SAMPLE)
**Why this step?** The encrypted data contains the actual identity information. Only our server can decrypt it.

```
PRODUCTION mode:
  HPKE parameters:
    Mode: Base (0)                          ← No pre-shared key, no sender auth
    KEM:  DHKEM(P-256, HKDF-SHA256)         ← Key encapsulation using P-256
    KDF:  HKDF-SHA256                       ← Key derivation function
    AEAD: AES-128-GCM                       ← Symmetric encryption
  
  Inputs:
    enc = pkEm                              ← Ephemeral sender public key (65 bytes)
    skR = serverPrivateKey                  ← Our PKCS#8 DER private key
    info = sessionTranscript                ← CBOR bytes (NOT the hash of it)
    aad = empty bytes                       ← No additional authenticated data
    ct = encryptedData                      ← The ciphertext from envelope

  Output: plaintext (CBOR Topics map)

SAMPLE mode:
  → Loads plaintext_topics.cbor hex from disk
  → Decodes hex to bytes
  → Returns bytes directly (bypasses HPKE)

🔍 Code Review Points:
  ✅ Using sessionTranscript bytes as info (not the hash, not a string)
  ✅ AAD is empty byte array (not null)
  ✅ Private key is PKCS#8 DER format (not PEM, not JWK)
  ✅ Bouncy Castle provider is registered (Security.addProvider)
  ✅ Key pair conversion: PKCS#8 → ECPrivateKey → Bouncy Castle EC parameters
```

**Why sessionTranscript as info?** HPKE uses the "info" parameter to derive encryption keys. Both sender (Apple) and recipient (server) must use the same info. By using the session transcript, HPKE binds the encrypted data to this specific session. Even if an attacker intercepts the ciphertext, they can't decrypt it without both the private key AND the correct session context.

**Common mistake:** Passing `infoHash` instead of `sessionTranscript` as the HPKE info parameter. The info hash is SHA-256(sessionTranscript) — used only for step 3 verification.

### 11.6 Step 5: Parse mDL DeviceResponse

**File:** `CborUtils.parseDeviceResponse()`, `getFirstDocument()`, `getDocType()`
**Why this step?** The decrypted plaintext is a "Topics" map containing the mDL document according to ISO 18013-5.

```
Decrypted data structure:
Topics = {
    "identity": DeviceResponse (CBOR bytes or CBOR object)
}

DeviceResponse = {
    "version": "1.0",
    "documents": [Document, ...],    ← Usually just 1 document
    "status": 0                       ← 0 = success
}

Document = {
    "docType": "org.iso.18013.5.1.mDL",
    "issuerSigned": {
        "nameSpaces": { ... },       ← The actual identity data
        "issuerAuth": COSE_Sign1     ← Government signature
    },
    "deviceSigned": {
        "nameSpaces": { ... },
        "deviceAuth": {
            "deviceSignature": COSE_Sign1  ← iPhone signature
        }
    }
}

🔍 Code Review Points:
  ✅ identity value might be ByteString (need to DecodeFromBytes) or Map
  ✅ documents array is checked for non-empty
  ✅ Using getFirstDocument() — we only process the first document
  ✅ docType extracted and included in response
```

**Why two signatures?** This is the key insight of ISO 18013-5:
- **issuerSigned** (Step 6) → Proves the data was issued by the govvernment (e.g., "This person's name IS John Doe, verified by Japan's IACA")
- **deviceSigned** (Step 7) → Proves the data is being presented from the authorized iPhone (not copied to another device)

Both must pass for full verification.

### 11.7 Step 6: Verify Issuer Signature

**File:** `SignatureVerifier.verifyIssuerSignature(issuerAuth, iacaCertificate)`
**Why this step?** Proves the identity data was genuinely issued by a trusted authority (government).

```
issuerAuth is a COSE_Sign1 = [protectedHeaders, unprotectedHeaders, payload, signature]
                                Index 0           Index 1              Index 2    Index 3

Sub-steps:
  6a. Decompose COSE_Sign1 into 4 parts
  6b. Extract X.509 cert from unprotectedHeaders[33] (x5chain)
  6c. Build Sig_structure = ["Signature1", protectedHeaders, b"", payload]
  6d. Convert COSE raw (r||s) signature to DER format
  6e. Verify ECDSA(SHA-256): Signature(sigStructure) using cert's public key
  6f. Verify cert chain: signingCert was issued by IACA root

🔍 Code Review Points:
  ✅ COSE_Sign1 indices are named constants (not magic numbers 0, 1, 2, 3)
  ✅ x5chain header is label 33 (COSE_HEADER_X5CHAIN constant)
  ✅ x5chain can be single bstr OR array — handle both cases
  ✅ Sig_structure uses empty bytes for external_aad (not null)
  ✅ rawToDerSignature() correctly splits r||s at midpoint
  ✅ Using BigInteger(1, bytes) to ensure positive interpretation
  ✅ IACA root cert is optional (null → skip chain validation, sig still verified)
```

**Why DER conversion?** COSE signatures use raw `r||s` format (two 32-byte integers concatenated). Java's `Signature` class expects DER format (ASN.1 SEQUENCE { INTEGER r, INTEGER s }). Without conversion → `SignatureException`.

**Why IACA certificate?** The signing certificate in the COSE_Sign1 claims to be from the government. The IACA (Issuing Authority CA) root certificate proves this claim by verifying the certificate chain. Without IACA → anyone could create a fake signing certificate.

### 11.8 Step 7: Verify Device Signature

**File:** `SignatureVerifier.verifyDeviceSignature(deviceSigned, sessionTranscript, docType, deviceKey)`
**Why this step?** Proves the iPhone that presented the data is the same iPhone that the government authorized.

```
Sub-steps:
  7a. Extract deviceAuth.deviceSignature (COSE_Sign1)
  7b. Get device public key from MSO (in issuerAuth payload):
      issuerAuth[2] → MSO bytes → unwrap tag-24 → mso["deviceKeyInfo"]["deviceKey"]
  7c. Build DeviceAuthentication:
      ["DeviceAuthentication", SessionTranscript, docType, DeviceNameSpaces]
  7d. Encode as tag-24 CBOR: #6.24(DeviceAuthentication.EncodeToBytes())
  7e. Build Sig_structure = ["Signature1", protectedHeaders, b"", deviceAuthBytes]
  7f. Verify ECDSA using device public key

🔍 Code Review Points:
  ✅ MSO payload unwraps tag-24 (CBOR_TAG_ENCODED = 24) before accessing map
  ✅ DeviceAuthentication array has exactly 4 elements
  ✅ SessionTranscript is decoded from bytes (not raw bytes) for the array
  ✅ DeviceNameSpaces defaults to empty map if null
  ✅ Final payload is tag-24 wrapped (FromObjectAndTag)
  ✅ COSE Key → ECPublicKey conversion handles both x and y coordinates
  ✅ Using P-256 curve (not P-384 or P-521)
```

**Why is tag-24 needed?** ISO 18013-5 mandates that certain payloads are wrapped in CBOR tag 24, meaning "this byte string contains another CBOR-encoded data item". This double-encoding is intentional for the MSO and DeviceAuthentication to ensure signature bytes exactly match.

**What if device signature fails?** It means either:
- The data was copied from one iPhone to another (cloning attempt)
- The session transcript doesn't match (replay attack attempt)
- The device key embedded in the MSO was modified

### 11.9 Step 8: Extract Identity Elements

**File:** `CborUtils.extractElements(document)`
**Why this step?** The verified identity data needs to be extracted into a usable format.

```
document["issuerSigned"]["nameSpaces"] = {
    "org.iso.18013.5.1": [             ← ISO standard namespace
        IssuerSignedItem,               ← Each item is tag-24 wrapped
        IssuerSignedItem,
        ...
    ],
    "org.iso.23220.1.jp": [            ← Japan-specific namespace
        IssuerSignedItem,
        ...
    ]
}

IssuerSignedItem (after unwrap tag-24) = {
    "digestID": int,                    ← Index in the MSO digest list
    "random": bstr,                     ← Random bytes (anti-replay)
    "elementIdentifier": "family_name", ← Field name
    "elementValue": "Doe"               ← Field value
}

Output: Map<String, Object> where key = "namespace:elementIdentifier"
  Example: "org.iso.18013.5.1:family_name" → "Doe"

🔍 Code Review Points:
  ✅ Each IssuerSignedItem may be tag-24 wrapped, ByteString, or Map — handle all 3
  ✅ Namespace is included in the key (prevents collisions between namespaces)
  ✅ CBOR types correctly converted: TextString→String, Integer→int, Boolean→boolean
  ✅ ByteString values hex-encoded (not raw bytes in JSON)
  ✅ Complex types (maps/arrays) use CBOR JSON representation
```

**Why random bytes in each item?** Anti-replay protection. Even if two people have the same name, their `IssuerSignedItem` CBOR bytes will differ (due to different random bytes), which means their individual digest entries in the MSO are unique.

---

## 12. Code Review Checklist / Checklist review code / コードレビューチェックリスト

> 🇻🇳 Dùng checklist này khi review code của project khác implement theo sample này.
> 🇺🇸 Use this checklist when reviewing code from other projects implementing this pattern.
> 🇯🇵 このパターンを実装する他プロジェクトのコードレビュー時にこのチェックリストを使用。

### 12.1 Architecture Checklist

- [ ] Controller only validates input and delegates to Logic
- [ ] Logic orchestrates 8 steps sequentially, no HTTP knowledge
- [ ] Utils are stateless pure functions (no side effects)
- [ ] DTOs are Serializable with proper getters/setters
- [ ] Exceptions extend BusinessException with error codes
- [ ] ExceptionMapper translates exceptions to HTTP status codes

### 12.2 Security Checklist

- [ ] Private key loaded from secure storage (not hardcoded, not in repo)
- [ ] IACA certificate from official source (government CA)
- [ ] Info hash verified BEFORE decryption (prevents oracle attacks)
- [ ] Both issuer AND device signatures verified (not just one)
- [ ] Constant-time hash comparison (`MessageDigest.isEqual()`)
- [ ] STG and PROD use separate key pairs
- [ ] SAMPLE mode disabled in production (`IDENTITY_VERIFICATION_MODE != SAMPLE`)

### 12.3 CBOR/COSE Checklist

- [ ] All CBOR map keys accessed via named constants
- [ ] COSE_Sign1 indices are constants: PROTECTED=0, UNPROTECTED=1, PAYLOAD=2, SIGNATURE=3
- [ ] Tag-24 unwrap handled for MSO payload and IssuerSignedItem
- [ ] x5chain header label is 33 (`COSE_HEADER_X5CHAIN`)
- [ ] Raw `r||s` → DER signature conversion for Java's Signature API
- [ ] CBOR tag 24 = `CBORObject.FromObjectAndTag(bytes, 24)` for DeviceAuthentication

### 12.4 Crypto Checklist

- [ ] HPKE: Mode=Base(0), KEM=P-256, KDF=HKDF-SHA256, AEAD=AES-128-GCM
- [ ] HPKE info parameter = sessionTranscript bytes (NOT infoHash)
- [ ] HPKE AAD = empty byte array (not null)
- [ ] ECDSA algorithm: SHA256withECDSA
- [ ] Bouncy Castle provider registered: `Security.addProvider(new BouncyCastleProvider())`
- [ ] EC curve: P-256 (secp256r1 / prime256v1)
- [ ] Private key format: PKCS#8 DER-encoded

### 12.5 Testing Checklist

- [ ] Unit tests with Mockito: mock only HpkeUtils.decrypt
- [ ] CDI integration tests with Weld SE: real Logic injection
- [ ] Real Apple sample data used (not invented test data)
- [ ] Negative tests: wrong nonce, wrong merchantId, bad CBOR, decrypt failure
- [ ] Signature failure tests: bad IACA cert, fake device sig
- [ ] Validation tests: null request, empty fields, blank fields
- [ ] Test names follow: `methodName_condition_expectedResult`
- [ ] Tests use AAA pattern (Arrange / Act / Assert)

---
