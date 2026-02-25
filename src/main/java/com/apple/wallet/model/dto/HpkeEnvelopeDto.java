package com.apple.wallet.model.dto;

import java.io.Serializable;

/**
 * Internal DTO representing a parsed HPKE envelope.
 *
 * <p>Structure from Apple docs:
 * <pre>
 * HPKEEnvelope = {
 *     "algorithm": "APPLE-HPKE-v1",
 *     "params": HPKEParams,
 *     "data": bstr (encrypted data)
 * }
 *
 * HPKEParams = {
 *     "mode": 0,
 *     "pkEm": bstr (ephemeral sender public key),
 *     "pkRHash": bstr (SHA256 hash of recipient public key),
 *     "infoHash": bstr (SHA256 hash of HPKE info param)
 * }
 * </pre>
 */
public class HpkeEnvelopeDto implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Algorithm identifier, always "APPLE-HPKE-v1". */
    private String algorithm;

    /** HPKE mode, always 0 (Base mode). */
    private int mode;

    /** Ephemeral sender public key (raw bytes). */
    private byte[] pkEm;

    /** SHA256 hash of the recipient's public key (raw bytes). */
    private byte[] pkRHash;

    /** SHA256 hash of the HPKE info parameter (raw bytes). */
    private byte[] infoHash;

    /** The encrypted data blob (raw bytes). */
    private byte[] encryptedData;

    /** Default constructor. */
    public HpkeEnvelopeDto() {
    }

    public String getAlgorithm() {
        return algorithm;
    }

    public void setAlgorithm(String algorithm) {
        this.algorithm = algorithm;
    }

    public int getMode() {
        return mode;
    }

    public void setMode(int mode) {
        this.mode = mode;
    }

    public byte[] getPkEm() {
        return pkEm;
    }

    public void setPkEm(byte[] pkEm) {
        this.pkEm = pkEm;
    }

    public byte[] getPkRHash() {
        return pkRHash;
    }

    public void setPkRHash(byte[] pkRHash) {
        this.pkRHash = pkRHash;
    }

    public byte[] getInfoHash() {
        return infoHash;
    }

    public void setInfoHash(byte[] infoHash) {
        this.infoHash = infoHash;
    }

    public byte[] getEncryptedData() {
        return encryptedData;
    }

    public void setEncryptedData(byte[] encryptedData) {
        this.encryptedData = encryptedData;
    }
}
