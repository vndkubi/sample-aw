package com.apple.wallet.util;

import com.apple.wallet.model.dto.HpkeEnvelopeDto;
import com.upokecenter.cbor.CBORObject;
import com.upokecenter.cbor.CBORType;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Utility class for CBOR encoding and decoding operations.
 *
 * <p>Apple Wallet identity verification uses CBOR (Concise Binary Object Representation)
 * for encoding the HPKE envelope, session transcript, and mDL response data.
 *
 * <p>CBOR is a binary format similar to JSON, defined in RFC 8949.
 */
public final class CborUtils {

    private static final Logger LOGGER = Logger.getLogger(CborUtils.class.getName());

    // ── HPKE Envelope CBOR Keys ──
    private static final String KEY_ALGORITHM = "algorithm";
    private static final String KEY_PARAMS = "params";
    private static final String KEY_DATA = "data";
    private static final String KEY_MODE = "mode";
    private static final String KEY_PK_EM = "pkEm";
    private static final String KEY_PK_R_HASH = "pkRHash";
    private static final String KEY_INFO_HASH = "infoHash";

    // ── Topics & DeviceResponse CBOR Keys ──
    private static final String KEY_IDENTITY = "identity";
    private static final String KEY_DOCUMENTS = "documents";
    private static final String KEY_DOC_TYPE = "docType";

    // ── Document Structure CBOR Keys ──
    private static final String KEY_ISSUER_SIGNED = "issuerSigned";
    private static final String KEY_NAME_SPACES = "nameSpaces";
    private static final String KEY_ISSUER_AUTH = "issuerAuth";
    private static final String KEY_DEVICE_SIGNED = "deviceSigned";

    // ── IssuerSignedItem CBOR Keys ──
    private static final String KEY_ELEMENT_ID = "elementIdentifier";
    private static final String KEY_ELEMENT_VALUE = "elementValue";

    /** CBOR tag 24 means "encoded CBOR data item" (RFC 8949 §3.4.5.1). */
    private static final int CBOR_TAG_ENCODED = 24;

    private CborUtils() {
        // Utility class — no instances allowed
    }

    /**
     * Parses the HPKE envelope from CBOR-encoded bytes.
     *
     * <p>Expected CBOR structure:
     * <pre>
     * {
     *   "algorithm": "APPLE-HPKE-v1",
     *   "params": {
     *     "mode": 0,
     *     "pkEm": bstr,
     *     "pkRHash": bstr,
     *     "infoHash": bstr
     *   },
     *   "data": bstr
     * }
     * </pre>
     *
     * @param envelopeBytes the CBOR-encoded HPKE envelope bytes
     * @return parsed HpkeEnvelopeDto
     * @throws IllegalArgumentException if the CBOR structure is invalid
     */
    public static HpkeEnvelopeDto parseHpkeEnvelope(byte[] envelopeBytes) {
        LOGGER.fine("Parsing HPKE envelope from CBOR bytes");

        CBORObject envelope = CBORObject.DecodeFromBytes(envelopeBytes);

        // Extract top-level fields
        String algorithm = envelope.get(KEY_ALGORITHM).AsString();
        byte[] encryptedData = envelope.get(KEY_DATA).GetByteString();

        // Extract params
        CBORObject params = envelope.get(KEY_PARAMS);
        int mode = params.get(KEY_MODE).AsInt32();
        byte[] pkEm = params.get(KEY_PK_EM).GetByteString();
        byte[] pkRHash = params.get(KEY_PK_R_HASH).GetByteString();
        byte[] infoHash = params.get(KEY_INFO_HASH).GetByteString();

        // Build DTO
        HpkeEnvelopeDto dto = new HpkeEnvelopeDto();
        dto.setAlgorithm(algorithm);
        dto.setMode(mode);
        dto.setPkEm(pkEm);
        dto.setPkRHash(pkRHash);
        dto.setInfoHash(infoHash);
        dto.setEncryptedData(encryptedData);

        LOGGER.fine("HPKE envelope parsed successfully. Algorithm: " + algorithm);
        return dto;
    }

    /**
     * Parses the decrypted plaintext topics CBOR to extract the mDL DeviceResponse.
     *
     * <p>Expected structure:
     * <pre>
     * Topics = {
     *   "identity": DeviceResponse (CBOR bytes)
     * }
     * </pre>
     *
     * @param decryptedBytes the decrypted CBOR bytes
     * @return the CBOR DeviceResponse object
     */
    public static CBORObject parseDeviceResponse(byte[] decryptedBytes) {
        LOGGER.fine("Parsing decrypted topics CBOR");

        CBORObject topics = CBORObject.DecodeFromBytes(decryptedBytes);
        CBORObject identity = topics.get(KEY_IDENTITY);

        if (identity == null) {
            throw new IllegalArgumentException("Missing 'identity' key in decrypted topics");
        }

        // If the identity value is a byte string, decode it as CBOR
        if (identity.getType() == CBORType.ByteString) {
            return CBORObject.DecodeFromBytes(identity.GetByteString());
        }

        return identity;
    }

    /**
     * Extracts identity elements from the IssuerSignedItems in the mDL response.
     *
     * <p>The mDL response structure (ISO 18013-5):
     * <pre>
     * Document = {
     *   "docType": string,
     *   "issuerSigned": {
     *     "nameSpaces": {
     *       "org.iso.18013.5.1": [IssuerSignedItem, ...],
     *       "org.iso.23220.1": [IssuerSignedItem, ...]
     *     },
     *     "issuerAuth": COSE_Sign1
     *   },
     *   "deviceSigned": { ... }
     * }
     * </pre>
     *
     * @param document the CBOR Document object
     * @return a map of element name → element value
     */
    public static Map<String, Object> extractElements(CBORObject document) {
        LOGGER.fine("Extracting identity elements from document");

        Map<String, Object> elements = new LinkedHashMap<>();

        CBORObject issuerSigned = document.get(KEY_ISSUER_SIGNED);
        if (issuerSigned == null) {
            return elements;
        }

        CBORObject nameSpaces = issuerSigned.get(KEY_NAME_SPACES);
        if (nameSpaces == null) {
            return elements;
        }

        // Iterate over all namespaces (e.g., "org.iso.18013.5.1", "org.iso.23220.1.jp")
        for (CBORObject nsKey : nameSpaces.getKeys()) {
            String nameSpace = nsKey.AsString();
            CBORObject itemsArray = nameSpaces.get(nsKey);

            LOGGER.fine("Processing namespace: " + nameSpace);

            for (int i = 0; i < itemsArray.size(); i++) {
                CBORObject item = itemsArray.get(i);

                // Each IssuerSignedItem is a CBOR Tagged object (tag 24 = encoded CBOR)
                CBORObject decodedItem = decodeIssuerSignedItem(item);
                if (decodedItem == null) {
                    continue;
                }

                String elementId = decodedItem.get(KEY_ELEMENT_ID).AsString();
                CBORObject elementValue = decodedItem.get(KEY_ELEMENT_VALUE);

                elements.put(nameSpace + ":" + elementId, cborToJavaObject(elementValue));
            }
        }

        LOGGER.fine("Extracted " + elements.size() + " identity elements");
        return elements;
    }

    /**
     * Decodes an IssuerSignedItem which may be wrapped in a CBOR tag 24.
     *
     * @param item the raw CBOR item
     * @return decoded CBOR map, or null if decoding fails
     */
    private static CBORObject decodeIssuerSignedItem(CBORObject item) {
        try {
            // Tag 24 means "encoded CBOR data item" (RFC 8949 §3.4.5.1)
            if (item.isTagged() && item.getMostInnerTag().ToInt32Checked() == CBOR_TAG_ENCODED) {
                return CBORObject.DecodeFromBytes(item.GetByteString());
            }
            // If it's a byte string without tag, try decoding as CBOR
            if (item.getType() == CBORType.ByteString) {
                return CBORObject.DecodeFromBytes(item.GetByteString());
            }
            // Already a map
            if (item.getType() == CBORType.Map) {
                return item;
            }
        } catch (Exception e) {
            LOGGER.warning("Failed to decode IssuerSignedItem: " + e.getMessage());
        }
        return null;
    }

    /**
     * Converts a CBOR value to a Java object for the response.
     *
     * @param cborValue the CBOR value
     * @return a Java-friendly value (String, Number, Boolean, byte[], etc.)
     */
    private static Object cborToJavaObject(CBORObject cborValue) {
        if (cborValue == null || cborValue.isNull()) {
            return null;
        }
        switch (cborValue.getType()) {
            case TextString:
                return cborValue.AsString();
            case Integer:
                return cborValue.AsInt32();
            case Boolean:
                return cborValue.AsBoolean();
            case ByteString:
                return HexUtils.encode(cborValue.GetByteString());
            case FloatingPoint:
                return cborValue.AsDouble();
            default:
                // For complex types (maps, arrays), return the CBOR JSON representation
                return cborValue.ToJSONString();
        }
    }

    /**
     * Gets the docType from a Document CBOR object.
     *
     * @param document the CBOR Document
     * @return the document type string
     */
    public static String getDocType(CBORObject document) {
        CBORObject docType = document.get(KEY_DOC_TYPE);
        return docType != null ? docType.AsString() : "unknown";
    }

    /**
     * Gets the first Document from a DeviceResponse.
     *
     * <p>DeviceResponse = { "version": "1.0", "documents": [Document], "status": 0 }
     *
     * @param deviceResponse the CBOR DeviceResponse
     * @return the first Document CBOR object
     */
    public static CBORObject getFirstDocument(CBORObject deviceResponse) {
        CBORObject documents = deviceResponse.get(KEY_DOCUMENTS);
        if (documents == null || documents.size() == 0) {
            throw new IllegalArgumentException("No documents found in DeviceResponse");
        }
        return documents.get(0);
    }

    /**
     * Gets the issuerAuth (COSE_Sign1) from a Document.
     *
     * @param document the CBOR Document
     * @return the issuerAuth CBOR object
     */
    public static CBORObject getIssuerAuth(CBORObject document) {
        CBORObject issuerSigned = document.get(KEY_ISSUER_SIGNED);
        if (issuerSigned == null) {
            throw new IllegalArgumentException("Missing issuerSigned in document");
        }
        return issuerSigned.get(KEY_ISSUER_AUTH);
    }

    /**
     * Gets the deviceSigned structure from a Document.
     *
     * @param document the CBOR Document
     * @return the deviceSigned CBOR object
     */
    public static CBORObject getDeviceSigned(CBORObject document) {
        CBORObject deviceSigned = document.get(KEY_DEVICE_SIGNED);
        if (deviceSigned == null) {
            throw new IllegalArgumentException("Missing deviceSigned in document");
        }
        return deviceSigned;
    }
}
