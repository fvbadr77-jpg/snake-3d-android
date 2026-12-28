package com.NokiaOld.snake;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Salted password hashes for device-local accounts. */
final class SnakePasswords {
    static final String SHA256 = "PBKDF2WithHmacSHA256";
    static final String SHA1 = "PBKDF2WithHmacSHA1";
    private static final String OWNER_HASH = "5e0dae737f7da9b6eff34e18b1702dfb7f631b91cf114e509addec59d848ca09";
    private SnakePasswords() {}

    static String hash(char[] password, String algorithm) throws GeneralSecurityException {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        byte[] key = derive(password, salt, algorithm);
        try { return algorithm + ":" + hex(salt) + ":" + hex(key); }
        finally { Arrays.fill(key, (byte) 0); }
    }
    private static byte[] derive(char[] password, byte[] salt, String algorithm) throws GeneralSecurityException {
        int iterations;
        if (SHA256.equals(algorithm)) iterations = 600000;
        else if (SHA1.equals(algorithm)) iterations = 1300000;
        else throw new GeneralSecurityException("Unsupported password hash");
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, 256);
        try { return SecretKeyFactory.getInstance(algorithm).generateSecret(spec).getEncoded(); }
        finally { spec.clearPassword(); }
    }
    static boolean verify(char[] password, String record) {
        if (record == null) return false;
        String[] parts = record.split(":", -1);
        if (parts.length != 3) return false;
        byte[] key = null;
        try {
            byte[] salt = unhex(parts[1]), expected = unhex(parts[2]);
            if (salt.length != 16 || expected.length != 32) return false;
            key = derive(password, salt, parts[0]);
            return MessageDigest.isEqual(key, expected);
        } catch (GeneralSecurityException | IllegalArgumentException e) { return false; }
        finally { if (key != null) Arrays.fill(key, (byte) 0); }
    }
    static boolean ownerCode(char[] code) {
        if (code.length != 13) return false;
        byte[] bytes = new byte[code.length];
        for (int i = 0; i < code.length; i++) {
            if (code[i] > 127) return false;
            bytes[i] = (byte) code[i];
        }
        try {
            return MessageDigest.isEqual(MessageDigest.getInstance("SHA-256").digest(bytes), unhex(OWNER_HASH));
        } catch (GeneralSecurityException e) { return false; }
        finally { Arrays.fill(bytes, (byte) 0); }
    }
    private static String hex(byte[] data) {
        char[] digits = "0123456789abcdef".toCharArray(), out = new char[data.length * 2];
        for (int i = 0; i < data.length; i++) {
            out[2 * i] = digits[(data[i] >>> 4) & 15];
            out[2 * i + 1] = digits[data[i] & 15];
        }
        return new String(out);
    }
    private static byte[] unhex(String value) {
        if ((value.length() & 1) != 0) throw new IllegalArgumentException();
        byte[] data = new byte[value.length() / 2];
        for (int i = 0; i < data.length; i++) {
            int high = Character.digit(value.charAt(i * 2), 16);
            int low = Character.digit(value.charAt(i * 2 + 1), 16);
            if (high < 0 || low < 0) throw new IllegalArgumentException();
            data[i] = (byte) ((high << 4) | low);
        }
        return data;
    }
}
