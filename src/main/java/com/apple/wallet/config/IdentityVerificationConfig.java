package com.apple.wallet.config;

import javax.annotation.PostConstruct;
import javax.enterprise.context.ApplicationScoped;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Configuration for Apple Wallet identity verification.
 *
 * <p>Supports two modes via the {@code IDENTITY_VERIFICATION_MODE} environment variable:
 * <ul>
 *   <li><b>SAMPLE</b> — Uses Apple's sample data for testing (STG environment).
 *       HPKE decryption is bypassed because Apple's sample data does not include the
 *       server private key. All other steps (CBOR parsing, signature verification,
 *       element extraction) run with real logic against real Apple test vectors.</li>
 *   <li><b>PRODUCTION</b> (default) — Uses the real server private key and IACA
 *       certificate loaded from file paths specified by environment variables.</li>
 * </ul>
 *
 * <h3>Environment Variables</h3>
 * <table>
 *   <tr><th>Variable</th><th>Mode</th><th>Description</th></tr>
 *   <tr><td>{@code IDENTITY_VERIFICATION_MODE}</td><td>ALL</td>
 *       <td>"SAMPLE" or "PRODUCTION" (default: PRODUCTION)</td></tr>
 *   <tr><td>{@code SERVER_PRIVATE_KEY_PATH}</td><td>PRODUCTION</td>
 *       <td>Absolute path to the PKCS#8 DER-encoded private key file</td></tr>
 *   <tr><td>{@code IACA_CERTIFICATE_PATH}</td><td>PRODUCTION</td>
 *       <td>Absolute path to the IACA root certificate (DER-encoded X.509)</td></tr>
 *   <tr><td>{@code SAMPLE_PLAINTEXT_PATH}</td><td>SAMPLE</td>
 *       <td>Path to plaintext_topics.cbor hex file (default: built-in Apple sample)</td></tr>
 * </table>
 *
 * @see <a href="https://developer.apple.com/documentation/passkit/verifying-wallet-identity-requests">
 *     Apple Docs: Verifying Wallet identity requests</a>
 */
@ApplicationScoped
public class IdentityVerificationConfig {

    private static final Logger LOGGER = Logger.getLogger(IdentityVerificationConfig.class.getName());

    /** Environment variable names. */
    private static final String ENV_MODE = "IDENTITY_VERIFICATION_MODE";
    private static final String ENV_PRIVATE_KEY_PATH = "SERVER_PRIVATE_KEY_PATH";
    private static final String ENV_IACA_CERT_PATH = "IACA_CERTIFICATE_PATH";
    private static final String ENV_SAMPLE_PLAINTEXT_PATH = "SAMPLE_PLAINTEXT_PATH";

    /** Default path to Apple sample plaintext (relative to project root). */
    private static final String DEFAULT_SAMPLE_PLAINTEXT =
            "docs/identity_verification_sample/identity_verification_sample/sample/plaintext_topics.cbor";

    private VerificationMode mode = VerificationMode.PRODUCTION;
    private byte[] serverPrivateKey;
    private byte[] iacaCertificate;
    private String samplePlaintextPath;

    /**
     * Verification mode enumeration.
     */
    public enum VerificationMode {
        /** Use Apple sample data — HPKE decrypt is bypassed. */
        SAMPLE,
        /** Use real keys and certificates — full production flow. */
        PRODUCTION
    }

    /**
     * Initializes configuration from environment variables.
     * Called automatically by CDI after bean construction.
     */
    @PostConstruct
    public void init() {
        // 1) Determine mode
        String modeEnv = getEnvOrDefault(ENV_MODE, "PRODUCTION");
        try {
            this.mode = VerificationMode.valueOf(modeEnv.toUpperCase());
        } catch (IllegalArgumentException e) {
            LOGGER.warning("Invalid " + ENV_MODE + "='" + modeEnv + "', defaulting to PRODUCTION");
            this.mode = VerificationMode.PRODUCTION;
        }

        LOGGER.info("Identity verification mode: " + this.mode);

        // 2) Load keys based on mode
        if (this.mode == VerificationMode.PRODUCTION) {
            loadProductionKeys();
        } else {
            loadSampleConfig();
        }
    }

    /**
     * Loads private key and IACA certificate from file paths for production mode.
     */
    private void loadProductionKeys() {
        String keyPath = getEnvOrDefault(ENV_PRIVATE_KEY_PATH, null);
        if (keyPath != null) {
            try {
                this.serverPrivateKey = Files.readAllBytes(Paths.get(keyPath));
                LOGGER.info("Loaded server private key from: " + keyPath);
            } catch (IOException e) {
                LOGGER.log(Level.SEVERE, "Failed to load server private key from: " + keyPath, e);
            }
        } else {
            LOGGER.warning(ENV_PRIVATE_KEY_PATH + " not set — private key must be set programmatically");
        }

        String certPath = getEnvOrDefault(ENV_IACA_CERT_PATH, null);
        if (certPath != null) {
            try {
                this.iacaCertificate = Files.readAllBytes(Paths.get(certPath));
                LOGGER.info("Loaded IACA certificate from: " + certPath);
            } catch (IOException e) {
                LOGGER.log(Level.SEVERE, "Failed to load IACA certificate from: " + certPath, e);
            }
        } else {
            LOGGER.warning(ENV_IACA_CERT_PATH + " not set — IACA certificate must be set programmatically");
        }
    }

    /**
     * Configures sample mode defaults for STG testing.
     */
    private void loadSampleConfig() {
        this.samplePlaintextPath = getEnvOrDefault(ENV_SAMPLE_PLAINTEXT_PATH, DEFAULT_SAMPLE_PLAINTEXT);
        LOGGER.info("SAMPLE mode — plaintext path: " + this.samplePlaintextPath);
        LOGGER.info("SAMPLE mode — HPKE decryption will be bypassed, using Apple sample data");
    }

    // ═══════════════════════════════════════════════════
    //  Getters
    // ═══════════════════════════════════════════════════

    /** Returns the current verification mode. */
    public VerificationMode getMode() {
        return mode;
    }

    /** Returns true if running in SAMPLE mode (STG testing). */
    public boolean isSampleMode() {
        return mode == VerificationMode.SAMPLE;
    }

    /** Returns the server private key bytes (PRODUCTION mode). May be null if not configured. */
    public byte[] getServerPrivateKey() {
        return serverPrivateKey;
    }

    /** Returns the IACA certificate bytes (PRODUCTION mode). May be null if not configured. */
    public byte[] getIacaCertificate() {
        return iacaCertificate;
    }

    /** Returns the sample plaintext file path (SAMPLE mode). */
    public String getSamplePlaintextPath() {
        return samplePlaintextPath;
    }

    // ═══════════════════════════════════════════════════
    //  Setters (for testing or programmatic configuration)
    // ═══════════════════════════════════════════════════

    /** Sets the verification mode programmatically. */
    public void setMode(VerificationMode mode) {
        this.mode = mode;
    }

    /** Sets the server private key programmatically. */
    public void setServerPrivateKey(byte[] serverPrivateKey) {
        this.serverPrivateKey = serverPrivateKey;
    }

    /** Sets the IACA certificate programmatically. */
    public void setIacaCertificate(byte[] iacaCertificate) {
        this.iacaCertificate = iacaCertificate;
    }

    /** Sets the sample plaintext path programmatically. */
    public void setSamplePlaintextPath(String path) {
        this.samplePlaintextPath = path;
    }

    // ═══════════════════════════════════════════════════
    //  Utility
    // ═══════════════════════════════════════════════════

    /**
     * Reads an environment variable with a fallback default.
     * Also checks system properties as a secondary source (useful for tests).
     */
    private static String getEnvOrDefault(String name, String defaultValue) {
        // 1. Try environment variable
        String value = System.getenv(name);
        if (value != null && !value.trim().isEmpty()) {
            return value.trim();
        }
        // 2. Try system property (e.g., -DIDENTITY_VERIFICATION_MODE=SAMPLE)
        value = System.getProperty(name);
        if (value != null && !value.trim().isEmpty()) {
            return value.trim();
        }
        return defaultValue;
    }
}
