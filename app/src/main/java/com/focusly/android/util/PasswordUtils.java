package com.focusly.android.util;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Helper class for PBKDF2 password hashing and verification using Java's built-in crypto APIs.
 *
 * <p>Stored password format: {@code iterations:saltHex:hashHex}
 * where {@code iterations} is the PBKDF2 iteration count, {@code saltHex} is a 16-byte
 * random salt encoded in lowercase hexadecimal, and {@code hashHex} is a 256-bit derived key
 * encoded in lowercase hexadecimal.
 */
public final class PasswordUtils {

    private static final String PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA1";
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;
    private static final int DEFAULT_ITERATIONS = 10000;
    private static final String DELIMITER = ":";
    private static final char[] HEX_ARRAY = "0123456789abcdef".toCharArray();

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private PasswordUtils() {
    }

    /**
     * Hashes a plaintext password using PBKDF2 with a unique random salt.
     *
     * @param password plaintext password to hash
     * @return formatted hash string {@code iterations:saltHex:hashHex}
     */
    public static String hashPassword(String password) {
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Password must not be null or empty.");
        }

        byte[] salt = new byte[SALT_BYTES];
        SECURE_RANDOM.nextBytes(salt);

        byte[] hash = pbkdf2(password.toCharArray(), salt, DEFAULT_ITERATIONS, HASH_BITS);
        return DEFAULT_ITERATIONS + DELIMITER + bytesToHex(salt) + DELIMITER + bytesToHex(hash);
    }

    /**
     * Verifies a plaintext password against a stored PBKDF2 hash string.
     *
     * @param password   plaintext password entered by the user
     * @param storedHash stored hash in {@code iterations:saltHex:hashHex} format
     * @return {@code true} if the password matches the stored hash, {@code false} otherwise
     */
    public static boolean verifyPassword(String password, String storedHash) {
        if (password == null || password.isEmpty() || storedHash == null || storedHash.isEmpty()) {
            return false;
        }

        String[] parts = storedHash.split(DELIMITER);
        if (parts.length != 3) {
            return false;
        }

        try {
            int iterations = Integer.parseInt(parts[0]);
            if (iterations <= 0) {
                return false;
            }
            byte[] salt = hexToBytes(parts[1]);
            byte[] expectedHash = hexToBytes(parts[2]);
            if (salt.length == 0 || expectedHash.length == 0) {
                return false;
            }

            byte[] actualHash = pbkdf2(password.toCharArray(), salt, iterations, expectedHash.length * 8);
            return MessageDigest.isEqual(expectedHash, actualHash);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations, int keyLengthBits) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, keyLengthBits);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("PBKDF2 password hashing failed.", e);
        } finally {
            spec.clearPassword();
        }
    }

    private static String bytesToHex(byte[] bytes) {
        char[] hexChars = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int value = bytes[i] & 0xFF;
            hexChars[i * 2] = HEX_ARRAY[value >>> 4];
            hexChars[i * 2 + 1] = HEX_ARRAY[value & 0x0F];
        }
        return new String(hexChars);
    }

    private static byte[] hexToBytes(String hex) {
        if (hex == null || hex.length() % 2 != 0) {
            throw new IllegalArgumentException("Invalid hexadecimal string.");
        }
        int len = hex.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            int high = Character.digit(hex.charAt(i), 16);
            int low = Character.digit(hex.charAt(i + 1), 16);
            if (high == -1 || low == -1) {
                throw new IllegalArgumentException("Invalid hexadecimal character.");
            }
            data[i / 2] = (byte) ((high << 4) + low);
        }
        return data;
    }
}
