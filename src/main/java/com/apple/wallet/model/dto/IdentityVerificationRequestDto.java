package com.apple.wallet.model.dto;

import java.io.Serializable;

/**
 * Request DTO for identity verification.
 * The iOS app sends the nonce and HPKE envelope (hex-encoded) to the server.
 */
public class IdentityVerificationRequestDto implements Serializable {

    private static final long serialVersionUID = 1L;

    /** The nonce used in the identity request (hex-encoded). */
    private String nonce;

    /** The HPKE envelope from PKIdentityDocument.encryptedData (hex-encoded CBOR). */
    private String hpkeEnvelope;

    /** The merchant ID configured in the Apple Developer portal. */
    private String merchantId;

    /** The team ID from the Apple Developer account. */
    private String teamId;

    /** Default constructor. */
    public IdentityVerificationRequestDto() {
    }

    /**
     * Full constructor.
     *
     * @param nonce        the nonce (hex-encoded)
     * @param hpkeEnvelope the HPKE envelope (hex-encoded CBOR)
     * @param merchantId   the merchant ID
     * @param teamId       the team ID
     */
    public IdentityVerificationRequestDto(String nonce, String hpkeEnvelope,
                                          String merchantId, String teamId) {
        this.nonce = nonce;
        this.hpkeEnvelope = hpkeEnvelope;
        this.merchantId = merchantId;
        this.teamId = teamId;
    }

    public String getNonce() {
        return nonce;
    }

    public void setNonce(String nonce) {
        this.nonce = nonce;
    }

    public String getHpkeEnvelope() {
        return hpkeEnvelope;
    }

    public void setHpkeEnvelope(String hpkeEnvelope) {
        this.hpkeEnvelope = hpkeEnvelope;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public void setMerchantId(String merchantId) {
        this.merchantId = merchantId;
    }

    public String getTeamId() {
        return teamId;
    }

    public void setTeamId(String teamId) {
        this.teamId = teamId;
    }
}
