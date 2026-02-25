package com.apple.wallet.util;

import com.apple.wallet.model.dto.HpkeEnvelopeDto;
import com.apple.wallet.testdata.AppleSampleData;
import com.upokecenter.cbor.CBORObject;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link CborUtils}.
 *
 * <p>Uses sample data from:
 * docs/identity_verification_sample/identity_verification_sample/sample/hpke_envelope.cbor
 */
@DisplayName("CborUtils Tests")
class CborUtilsTest {

    // ════════════════════════════════════════════════════════
    //  Sample data from Apple's test vectors (hpke_envelope.cbor)
    // ════════════════════════════════════════════════════════

    /** The full HPKE envelope CBOR hex from hpke_envelope.cbor */
    private static final String SAMPLE_ENVELOPE_HEX =
            "a369616c676f726974686d6d4150504c452d48504b452d763166706172616d73"
          + "a4646d6f64650064706b456d584104a302d29ad9476c921fa45af130509e27e5"
          + "cce1f2271dbc9ca0eb65c4274096cccc3a838044735adbb15f54966ea9a725a7"
          + "8d7bcbecc5add7252ca4aeac0f86d767706b52486173685820b2c00f06b2df64"
          + "5691174f1331ade35141f17e19b3021d07560b4a71fc61818c68696e666f4861"
          + "7368582059a47fc9fa2402cfefa5e889183d4222cb15bb10807e53d90b4eef5e"
          + "b9ff1d966464617461591814";
    // Note: truncated at 'data' field start for readability - the test uses the full envelope

    /** Expected pkEm hex from pkem.txt */
    private static final String EXPECTED_PK_EM_HEX = AppleSampleData.PK_EM_HEX;

    /** Expected pkRHash hex */
    private static final String EXPECTED_PK_R_HASH_HEX = AppleSampleData.PK_R_HASH_HEX;

    /** Expected infoHash hex from info_hash.txt */
    private static final String EXPECTED_INFO_HASH_HEX = AppleSampleData.INFO_HASH_HEX;

    // ──────────────────────────────────────────────
    //  parseHpkeEnvelope() tests
    // ──────────────────────────────────────────────

    @Test
    @DisplayName("parseHpkeEnvelope - sample envelope - parses algorithm correctly")
    void parseHpkeEnvelope_sampleEnvelope_parsesAlgorithmCorrectly() {
        // Arrange
        byte[] envelopeBytes = loadSampleEnvelope();

        // Act
        HpkeEnvelopeDto dto = CborUtils.parseHpkeEnvelope(envelopeBytes);

        // Assert
        assertEquals("APPLE-HPKE-v1", dto.getAlgorithm());
    }

    @Test
    @DisplayName("parseHpkeEnvelope - sample envelope - parses mode correctly")
    void parseHpkeEnvelope_sampleEnvelope_parsesModeCorrectly() {
        // Arrange
        byte[] envelopeBytes = loadSampleEnvelope();

        // Act
        HpkeEnvelopeDto dto = CborUtils.parseHpkeEnvelope(envelopeBytes);

        // Assert
        assertEquals(0, dto.getMode(), "Mode should be 0 (Base mode)");
    }

    @Test
    @DisplayName("parseHpkeEnvelope - sample envelope - parses pkEm correctly")
    void parseHpkeEnvelope_sampleEnvelope_parsesPkEmCorrectly() {
        // Arrange
        byte[] envelopeBytes = loadSampleEnvelope();

        // Act
        HpkeEnvelopeDto dto = CborUtils.parseHpkeEnvelope(envelopeBytes);

        // Assert
        String pkEmHex = HexUtils.encode(dto.getPkEm());
        assertEquals(EXPECTED_PK_EM_HEX, pkEmHex);
    }

    @Test
    @DisplayName("parseHpkeEnvelope - sample envelope - parses pkRHash correctly")
    void parseHpkeEnvelope_sampleEnvelope_parsesPkRHashCorrectly() {
        // Arrange
        byte[] envelopeBytes = loadSampleEnvelope();

        // Act
        HpkeEnvelopeDto dto = CborUtils.parseHpkeEnvelope(envelopeBytes);

        // Assert
        String pkRHashHex = HexUtils.encode(dto.getPkRHash());
        assertEquals(EXPECTED_PK_R_HASH_HEX, pkRHashHex);
    }

    @Test
    @DisplayName("parseHpkeEnvelope - sample envelope - parses infoHash correctly")
    void parseHpkeEnvelope_sampleEnvelope_parsesInfoHashCorrectly() {
        // Arrange
        byte[] envelopeBytes = loadSampleEnvelope();

        // Act
        HpkeEnvelopeDto dto = CborUtils.parseHpkeEnvelope(envelopeBytes);

        // Assert
        String infoHashHex = HexUtils.encode(dto.getInfoHash());
        assertEquals(EXPECTED_INFO_HASH_HEX, infoHashHex);
    }

    @Test
    @DisplayName("parseHpkeEnvelope - sample envelope - has non-empty encrypted data")
    void parseHpkeEnvelope_sampleEnvelope_hasNonEmptyEncryptedData() {
        // Arrange
        byte[] envelopeBytes = loadSampleEnvelope();

        // Act
        HpkeEnvelopeDto dto = CborUtils.parseHpkeEnvelope(envelopeBytes);

        // Assert
        assertNotNull(dto.getEncryptedData());
        assertTrue(dto.getEncryptedData().length > 0,
                "Encrypted data should not be empty");
    }

    @Test
    @DisplayName("parseHpkeEnvelope - invalid CBOR - throws exception")
    void parseHpkeEnvelope_invalidCbor_throwsException() {
        // Arrange
        byte[] invalidBytes = {0x00, 0x01, 0x02};

        // Act & Assert
        assertThrows(Exception.class, () -> CborUtils.parseHpkeEnvelope(invalidBytes));
    }

    // ──────────────────────────────────────────────
    //  getDocType() tests
    // ──────────────────────────────────────────────

    @Test
    @DisplayName("getDocType - document with docType - returns docType string")
    void getDocType_documentWithDocType_returnsDocTypeString() {
        // Arrange
        CBORObject doc = CBORObject.NewMap();
        doc.set("docType", CBORObject.FromObject("org.iso.18013.5.1.mDL"));

        // Act
        String docType = CborUtils.getDocType(doc);

        // Assert
        assertEquals("org.iso.18013.5.1.mDL", docType);
    }

    @Test
    @DisplayName("getDocType - document without docType - returns unknown")
    void getDocType_documentWithoutDocType_returnsUnknown() {
        // Arrange
        CBORObject doc = CBORObject.NewMap();

        // Act
        String docType = CborUtils.getDocType(doc);

        // Assert
        assertEquals("unknown", docType);
    }

    // ──────────────────────────────────────────────
    //  getFirstDocument() tests
    // ──────────────────────────────────────────────

    @Test
    @DisplayName("getFirstDocument - response with documents - returns first document")
    void getFirstDocument_responseWithDocuments_returnsFirstDocument() {
        // Arrange
        CBORObject doc = CBORObject.NewMap();
        doc.set("docType", CBORObject.FromObject("org.iso.18013.5.1.mDL"));

        CBORObject documents = CBORObject.NewArray();
        documents.Add(doc);

        CBORObject deviceResponse = CBORObject.NewMap();
        deviceResponse.set("documents", documents);

        // Act
        CBORObject result = CborUtils.getFirstDocument(deviceResponse);

        // Assert
        assertNotNull(result);
        assertEquals("org.iso.18013.5.1.mDL", result.get("docType").AsString());
    }

    @Test
    @DisplayName("getFirstDocument - response without documents - throws exception")
    void getFirstDocument_responseWithoutDocuments_throwsException() {
        // Arrange
        CBORObject deviceResponse = CBORObject.NewMap();

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> CborUtils.getFirstDocument(deviceResponse));
    }

    // ──────────────────────────────────────────────
    //  getIssuerAuth() / getDeviceSigned() tests
    // ──────────────────────────────────────────────

    @Test
    @DisplayName("getIssuerAuth - missing issuerSigned - throws exception")
    void getIssuerAuth_missingIssuerSigned_throwsException() {
        // Arrange
        CBORObject doc = CBORObject.NewMap();

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> CborUtils.getIssuerAuth(doc));
    }

    // ──────────────────────────────────────────────
    //  getDeviceSigned() tests
    // ──────────────────────────────────────────────

    @Test
    @DisplayName("getDeviceSigned - missing deviceSigned - throws exception")
    void getDeviceSigned_missingDeviceSigned_throwsException() {
        // Arrange
        CBORObject doc = CBORObject.NewMap();

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> CborUtils.getDeviceSigned(doc));
    }

    // ══════════════════════════════════════════════════
    //  parseDeviceResponse() edge cases
    // ══════════════════════════════════════════════════

    @Nested
    @DisplayName("parseDeviceResponse — edge cases")
    class ParseDeviceResponseEdgeCases {

        @Test
        @DisplayName("Given topics map without identity key, When parseDeviceResponse, Then throws IllegalArgumentException")
        void parseDeviceResponse_noIdentityKey_throwsIllegalArgumentException() {
            // Arrange — a CBOR map without "identity"
            CBORObject topics = CBORObject.NewMap();
            topics.set("other", CBORObject.FromObject("value"));
            byte[] bytes = topics.EncodeToBytes();

            // Act & Assert
            assertThrows(IllegalArgumentException.class,
                    () -> CborUtils.parseDeviceResponse(bytes));
        }

        @Test
        @DisplayName("Given topics map with identity as Map (not ByteString), When parseDeviceResponse, Then returns Map directly")
        void parseDeviceResponse_identityAsMap_returnsMapDirectly() {
            // Arrange — identity is already a CBOR map, not a ByteString
            CBORObject identityMap = CBORObject.NewMap();
            identityMap.set("documents", CBORObject.NewArray());

            CBORObject topics = CBORObject.NewMap();
            topics.set("identity", identityMap);
            byte[] bytes = topics.EncodeToBytes();

            // Act
            CBORObject result = CborUtils.parseDeviceResponse(bytes);

            // Assert — should return the map directly without decoding
            assertNotNull(result);
            assertNotNull(result.get("documents"));
        }

        @Test
        @DisplayName("Given topics map with identity as ByteString wrapping CBOR, When parseDeviceResponse, Then decodes ByteString")
        void parseDeviceResponse_identityAsByteString_decodesCborFromByteString() {
            // Arrange — identity is a ByteString containing CBOR-encoded DeviceResponse
            CBORObject innerResponse = CBORObject.NewMap();
            innerResponse.set("version", CBORObject.FromObject("1.0"));
            innerResponse.set("documents", CBORObject.NewArray());

            CBORObject topics = CBORObject.NewMap();
            // Wrap the inner response as a ByteString (CBOR bytes inside ByteString)
            topics.set("identity", CBORObject.FromObject(innerResponse.EncodeToBytes()));
            byte[] bytes = topics.EncodeToBytes();

            // Act
            CBORObject result = CborUtils.parseDeviceResponse(bytes);

            // Assert — should decode the ByteString to get the inner CBOR map
            assertNotNull(result);
            assertEquals("1.0", result.get("version").AsString());
        }
    }

    // ══════════════════════════════════════════════════
    //  extractElements() edge cases
    // ══════════════════════════════════════════════════

    @Nested
    @DisplayName("extractElements — edge cases")
    class ExtractElementsEdgeCases {

        @Test
        @DisplayName("Given document without issuerSigned, When extractElements, Then returns empty map")
        void extractElements_noIssuerSigned_returnsEmptyMap() {
            // Arrange
            CBORObject document = CBORObject.NewMap();
            document.set("docType", CBORObject.FromObject("mDL"));

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert
            assertTrue(elements.isEmpty(), "Should return empty map when issuerSigned is missing");
        }

        @Test
        @DisplayName("Given document with issuerSigned but no nameSpaces, When extractElements, Then returns empty map")
        void extractElements_noNameSpaces_returnsEmptyMap() {
            // Arrange
            CBORObject issuerSigned = CBORObject.NewMap();
            // no "nameSpaces" key

            CBORObject document = CBORObject.NewMap();
            document.set("issuerSigned", issuerSigned);

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert
            assertTrue(elements.isEmpty(), "Should return empty map when nameSpaces is missing");
        }

        @Test
        @DisplayName("Given item that cannot be decoded, When extractElements, Then skips invalid item")
        void extractElements_invalidItem_skipsItem() {
            // Arrange — build a document with an invalid IssuerSignedItem (a plain integer)
            CBORObject itemsArray = CBORObject.NewArray();
            itemsArray.Add(CBORObject.FromObject(42)); // Not a valid IssuerSignedItem

            CBORObject nameSpaces = CBORObject.NewMap();
            nameSpaces.set("org.iso.18013.5.1", itemsArray);

            CBORObject issuerSigned = CBORObject.NewMap();
            issuerSigned.set("nameSpaces", nameSpaces);

            CBORObject document = CBORObject.NewMap();
            document.set("issuerSigned", issuerSigned);

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert — invalid item should be skipped, resulting in empty map
            assertTrue(elements.isEmpty(), "Invalid items should be skipped");
        }

        @Test
        @DisplayName("Given tag-24 item with invalid CBOR bytes inside, When extractElements, Then catch block is reached and item is skipped")
        void extractElements_taggedItemWithCorruptCborBytes_skipsItem() {
            // Arrange — tag 24 wrapping garbage bytes that cannot be decoded as CBOR
            byte[] garbage = new byte[]{(byte) 0xFF, (byte) 0xFE, (byte) 0xFD};
            CBORObject corruptTaggedItem = CBORObject.FromObjectAndTag(garbage, 24);

            CBORObject itemsArray = CBORObject.NewArray();
            itemsArray.Add(corruptTaggedItem);

            CBORObject nameSpaces = CBORObject.NewMap();
            nameSpaces.set("org.test", itemsArray);

            CBORObject issuerSigned = CBORObject.NewMap();
            issuerSigned.set("nameSpaces", nameSpaces);

            CBORObject document = CBORObject.NewMap();
            document.set("issuerSigned", issuerSigned);

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert — corrupt item triggers catch block, item is skipped
            assertTrue(elements.isEmpty(),
                    "Corrupt tagged item should be caught and skipped");
        }

        @Test
        @DisplayName("Given item as plain ByteString (no tag 24), When extractElements, Then decodes correctly")
        void extractElements_byteStringItem_decodesCorrectly() {
            // Arrange — IssuerSignedItem encoded as ByteString (without tag 24)
            CBORObject innerItem = CBORObject.NewMap();
            innerItem.set("elementIdentifier", CBORObject.FromObject("test_field"));
            innerItem.set("elementValue", CBORObject.FromObject("test_value"));

            // Wrap as raw ByteString (not tagged)
            CBORObject byteStringItem = CBORObject.FromObject(innerItem.EncodeToBytes());

            CBORObject itemsArray = CBORObject.NewArray();
            itemsArray.Add(byteStringItem);

            CBORObject nameSpaces = CBORObject.NewMap();
            nameSpaces.set("org.test", itemsArray);

            CBORObject issuerSigned = CBORObject.NewMap();
            issuerSigned.set("nameSpaces", nameSpaces);

            CBORObject document = CBORObject.NewMap();
            document.set("issuerSigned", issuerSigned);

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert
            assertEquals("test_value", elements.get("org.test:test_field"));
        }

        @Test
        @DisplayName("Given item as plain CBOR Map, When extractElements, Then uses directly")
        void extractElements_mapItem_usesDirectly() {
            // Arrange — IssuerSignedItem as a plain CBOR map (no tag, no ByteString wrapping)
            CBORObject mapItem = CBORObject.NewMap();
            mapItem.set("elementIdentifier", CBORObject.FromObject("direct_field"));
            mapItem.set("elementValue", CBORObject.FromObject(42));

            CBORObject itemsArray = CBORObject.NewArray();
            itemsArray.Add(mapItem);

            CBORObject nameSpaces = CBORObject.NewMap();
            nameSpaces.set("org.test", itemsArray);

            CBORObject issuerSigned = CBORObject.NewMap();
            issuerSigned.set("nameSpaces", nameSpaces);

            CBORObject document = CBORObject.NewMap();
            document.set("issuerSigned", issuerSigned);

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert
            assertEquals(42, elements.get("org.test:direct_field"));
        }
    }

    // ══════════════════════════════════════════════════
    //  cborToJavaObject() coverage — via extractElements
    // ══════════════════════════════════════════════════

    @Nested
    @DisplayName("cborToJavaObject — all CBOR types via extractElements")
    class CborToJavaObjectTests {

        @Test
        @DisplayName("Given Boolean elementValue, When extracted, Then returns Java Boolean")
        void cborToJavaObject_boolean_returnsBoolean() {
            // Arrange
            CBORObject document = buildDocumentWithElement("bool_field", CBORObject.FromObject(true));

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert
            assertEquals(true, elements.get("ns:bool_field"));
        }

        @Test
        @DisplayName("Given ByteString elementValue, When extracted, Then returns hex string")
        void cborToJavaObject_byteString_returnsHexString() {
            // Arrange
            byte[] bytes = new byte[]{(byte) 0xCA, (byte) 0xFE};
            CBORObject document = buildDocumentWithElement("bytes_field", CBORObject.FromObject(bytes));

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert
            assertEquals("cafe", elements.get("ns:bytes_field"));
        }

        @Test
        @DisplayName("Given FloatingPoint elementValue, When extracted, Then returns Double")
        void cborToJavaObject_floatingPoint_returnsDouble() {
            // Arrange
            CBORObject document = buildDocumentWithElement("float_field", CBORObject.FromObject(3.14));

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert
            assertEquals(3.14, (double) elements.get("ns:float_field"), 0.001);
        }

        @Test
        @DisplayName("Given null elementValue, When extracted, Then returns null")
        void cborToJavaObject_null_returnsNull() {
            // Arrange
            CBORObject document = buildDocumentWithElement("null_field", CBORObject.Null);

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert
            assertNull(elements.get("ns:null_field"));
        }

        @Test
        @DisplayName("Given Array elementValue, When extracted, Then returns JSON string")
        void cborToJavaObject_array_returnsJsonString() {
            // Arrange
            CBORObject array = CBORObject.NewArray();
            array.Add(1);
            array.Add(2);
            CBORObject document = buildDocumentWithElement("array_field", array);

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert — complex types return JSON string representation
            assertNotNull(elements.get("ns:array_field"));
            assertTrue(elements.get("ns:array_field") instanceof String);
        }

        /**
         * Builds a minimal Document with a single IssuerSignedItem containing
         * the given elementIdentifier and elementValue.
         */
        private CBORObject buildDocumentWithElement(String elementId, CBORObject elementValue) {
            CBORObject item = CBORObject.NewMap();
            item.set("elementIdentifier", CBORObject.FromObject(elementId));
            item.set("elementValue", elementValue);

            // Wrap in tag 24 (standard IssuerSignedItem encoding)
            CBORObject taggedItem = CBORObject.FromObjectAndTag(item.EncodeToBytes(), 24);

            CBORObject itemsArray = CBORObject.NewArray();
            itemsArray.Add(taggedItem);

            CBORObject nameSpaces = CBORObject.NewMap();
            nameSpaces.set("ns", itemsArray);

            CBORObject issuerSigned = CBORObject.NewMap();
            issuerSigned.set("nameSpaces", nameSpaces);

            CBORObject document = CBORObject.NewMap();
            document.set("issuerSigned", issuerSigned);
            return document;
        }
    }

    // ══════════════════════════════════════════════════
    //  Real Apple sample data tests (plaintext_topics.cbor)
    // ══════════════════════════════════════════════════

    @Nested
    @DisplayName("parseDeviceResponse + extractElements — real Apple sample data")
    class RealDataTests {

        @Test
        @DisplayName("parseDeviceResponse - real plaintext - returns non-null DeviceResponse")
        void parseDeviceResponse_realPlaintext_returnsNonNull() {
            // Arrange
            byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();

            // Act
            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);

            // Assert
            assertNotNull(deviceResponse, "DeviceResponse should not be null");
        }

        @Test
        @DisplayName("parseDeviceResponse - real plaintext - has documents array")
        void parseDeviceResponse_realPlaintext_hasDocuments() {
            // Arrange
            byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();

            // Act
            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject documents = deviceResponse.get("documents");

            // Assert
            assertNotNull(documents, "DeviceResponse should contain 'documents'");
            assertTrue(documents.size() > 0, "Documents array should not be empty");
        }

        @Test
        @DisplayName("getFirstDocument - real DeviceResponse - docType is org.iso.18013.5.1.mDL")
        void getFirstDocument_realDeviceResponse_docTypeIsMdl() {
            // Arrange
            byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();
            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);

            // Act
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);
            String docType = CborUtils.getDocType(document);

            // Assert
            assertEquals(AppleSampleData.EXPECTED_DOC_TYPE, docType);
        }

        @Test
        @DisplayName("extractElements - real document - contains given_name = Jane")
        void extractElements_realDocument_containsGivenNameJane() {
            // Arrange
            byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();
            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert
            assertEquals(AppleSampleData.EXPECTED_GIVEN_NAME,
                    elements.get("org.iso.18013.5.1:given_name"),
                    "Should extract given_name = Jane from Apple sample data");
        }

        @Test
        @DisplayName("extractElements - real document - contains family_name = Doe")
        void extractElements_realDocument_containsFamilyNameDoe() {
            // Arrange
            byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();
            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert
            assertEquals(AppleSampleData.EXPECTED_FAMILY_NAME,
                    elements.get("org.iso.18013.5.1:family_name"),
                    "Should extract family_name = Doe from Apple sample data");
        }

        @Test
        @DisplayName("extractElements - real document - contains birth_date")
        void extractElements_realDocument_containsBirthDate() {
            // Arrange
            byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();
            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert
            assertTrue(elements.containsKey("org.iso.18013.5.1:birth_date"),
                    "Should contain birth_date element");
        }

        @Test
        @DisplayName("extractElements - real document - has multiple elements")
        void extractElements_realDocument_hasMultipleElements() {
            // Arrange
            byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();
            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);

            // Act
            Map<String, Object> elements = CborUtils.extractElements(document);

            // Assert
            assertTrue(elements.size() >= 3,
                    "Should have at least 3 elements (given_name, family_name, birth_date)");
        }

        @Test
        @DisplayName("getIssuerAuth - real document - returns non-null COSE_Sign1")
        void getIssuerAuth_realDocument_returnsNonNull() {
            // Arrange
            byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();
            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);

            // Act
            CBORObject issuerAuth = CborUtils.getIssuerAuth(document);

            // Assert
            assertNotNull(issuerAuth, "issuerAuth should not be null");
            assertEquals(4, issuerAuth.size(), "COSE_Sign1 should have 4 elements");
        }

        @Test
        @DisplayName("getDeviceSigned - real document - returns non-null structure")
        void getDeviceSigned_realDocument_returnsNonNull() {
            // Arrange
            byte[] plaintext = AppleSampleData.loadPlaintextTopicsBytes();
            CBORObject deviceResponse = CborUtils.parseDeviceResponse(plaintext);
            CBORObject document = CborUtils.getFirstDocument(deviceResponse);

            // Act
            CBORObject deviceSigned = CborUtils.getDeviceSigned(document);

            // Assert
            assertNotNull(deviceSigned, "deviceSigned should not be null");
            assertNotNull(deviceSigned.get("deviceAuth"), "deviceAuth should exist in deviceSigned");
        }
    }

    // ──────────────────────────────────────────────
    //  Helper methods
    // ──────────────────────────────────────────────

    /**
     * Loads the full sample HPKE envelope from the centralized test data.
     */
    private byte[] loadSampleEnvelope() {
        return AppleSampleData.loadEnvelopeBytes();
    }
}
