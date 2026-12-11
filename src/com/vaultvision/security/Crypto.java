package com.vaultvision.security;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Security primitives (all from the standard JDK, no extra libraries):
 * - AES-256-GCM encryption for personal details (name, address, phone, email, Aadhaar)
 * - HMAC-SHA256 "blind index" so duplicates can be detected without decrypting
 * - PBKDF2 one-way hashing for PINs (a PIN is verified, never decrypted)
 */
public final class Crypto {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final int PIN_ITERATIONS = 120_000;
    private static final int PIN_HASH_BITS = 256;

    private final SecretKeySpec encryptionKey;
    private final byte[] indexKey;

    public Crypto(String masterKeyBase64) {
        byte[] master;
        try {
            master = Base64.getDecoder().decode(masterKeyBase64);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("security.master_key is not valid Base64");
        }
        if (master.length != 32) {
            throw new IllegalArgumentException("security.master_key must be 32 bytes (Base64 of 32 random bytes)");
        }
        // Derive separate keys for separate purposes from one master key
        this.encryptionKey = new SecretKeySpec(hmac(master, "vault-vision/encryption"), "AES");
        this.indexKey = hmac(master, "vault-vision/blind-index");
    }

    public static String generateMasterKey() {
        byte[] key = new byte[32];
        RANDOM.nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }

    public String encrypt(String plainText) {
        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, encryptionKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] cipherText = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + cipherText.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(cipherText, 0, out, iv.length, cipherText.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encryption failed", e);
        }
    }

    public String decrypt(String base64) {
        try {
            byte[] in = Base64.getDecoder().decode(base64);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, encryptionKey, new GCMParameterSpec(GCM_TAG_BITS, in, 0, GCM_IV_BYTES));
            byte[] plain = cipher.doFinal(in, GCM_IV_BYTES, in.length - GCM_IV_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new DecryptionException();
        }
    }

    /** Deterministic keyed hash of a normalized value, used for uniqueness checks. */
    public String blindIndex(String normalizedValue) {
        return HexFormat.of().formatHex(hmac(indexKey, normalizedValue));
    }

    public static String newSalt() {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    public static String hashPin(char[] pin, String saltBase64) {
        try {
            PBEKeySpec spec = new PBEKeySpec(pin, Base64.getDecoder().decode(saltBase64), PIN_ITERATIONS, PIN_HASH_BITS);
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            spec.clearPassword();
            return Base64.getEncoder().encodeToString(hash);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PIN hashing failed", e);
        }
    }

    public static boolean verifyPin(char[] pin, String saltBase64, String expectedHashBase64) {
        byte[] actual = Base64.getDecoder().decode(hashPin(pin, saltBase64));
        byte[] expected = Base64.getDecoder().decode(expectedHashBase64);
        return MessageDigest.isEqual(actual, expected); // constant-time comparison
    }

    private static byte[] hmac(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC failed", e);
        }
    }

    /** Thrown when stored data can't be decrypted, e.g. the master key was changed. */
    public static class DecryptionException extends RuntimeException {

        private static final long serialVersionUID = 1L;
        public DecryptionException() {
            super("Stored data could not be decrypted (encryption key mismatch).");
        }
    }
}
