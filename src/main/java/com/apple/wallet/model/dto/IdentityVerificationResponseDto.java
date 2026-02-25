package com.apple.wallet.model.dto;

import java.io.Serializable;
import java.util.Map;

/**
 * Response DTO for identity verification.
 * Contains the verification result and extracted identity elements.
 */
public class IdentityVerificationResponseDto implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Whether the identity was successfully verified. */
    private boolean verified;

    /** The document type (e.g., "org.iso.18013.5.1.mDL"). */
    private String docType;

    /**
     * The verified identity elements extracted from the mDL/My Number card.
     * Key = element name (e.g., "family_name", "given_name", "birth_date").
     * Value = element value as a string.
     */
    private Map<String, Object> elements;

    /** Default constructor. */
    public IdentityVerificationResponseDto() {
    }

    /**
     * Full constructor.
     *
     * @param verified whether verification succeeded
     * @param docType  the document type
     * @param elements the identity elements
     */
    public IdentityVerificationResponseDto(boolean verified, String docType,
                                           Map<String, Object> elements) {
        this.verified = verified;
        this.docType = docType;
        this.elements = elements;
    }

    public boolean isVerified() {
        return verified;
    }

    public void setVerified(boolean verified) {
        this.verified = verified;
    }

    public String getDocType() {
        return docType;
    }

    public void setDocType(String docType) {
        this.docType = docType;
    }

    public Map<String, Object> getElements() {
        return elements;
    }

    public void setElements(Map<String, Object> elements) {
        this.elements = elements;
    }
}
