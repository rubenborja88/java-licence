package com.licenseapp;

/**
 * Custom Base32 codec + hyphen formatter for license keys.
 * Alphabet avoids I, O, 0, 1 to prevent misreading.
 */
public class KeyCodec {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int[]  DECODE_TABLE;
    private static final int    GROUP_SIZE = 4;

    static {
        DECODE_TABLE = new int[128];
        for (int i = 0; i < DECODE_TABLE.length; i++) DECODE_TABLE[i] = -1;
        for (int i = 0; i < ALPHABET.length(); i++)
            DECODE_TABLE[ALPHABET.charAt(i)] = i;
    }

    /** Encode raw bytes to Base32 string (no padding, no hyphens). */
    public static String encode(byte[] data) {
        StringBuilder sb = new StringBuilder();
        int buffer = 0, bitsLeft = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                bitsLeft -= 5;
                sb.append(ALPHABET.charAt((buffer >> bitsLeft) & 0x1F));
            }
        }
        if (bitsLeft > 0)
            sb.append(ALPHABET.charAt((buffer << (5 - bitsLeft)) & 0x1F));
        return sb.toString();
    }

    /** Decode Base32 string (hyphens stripped automatically) to raw bytes. */
    public static byte[] decode(String key) {
        String clean = strip(key);
        int outputLen = (clean.length() * 5) / 8;
        byte[] result = new byte[outputLen];
        int buffer = 0, bitsLeft = 0, idx = 0;
        for (int i = 0; i < clean.length() && idx < outputLen; i++) {
            char c = clean.charAt(i);
            if (c >= DECODE_TABLE.length || DECODE_TABLE[c] < 0)
                throw new IllegalArgumentException("Invalid character in key: " + c);
            buffer = (buffer << 5) | DECODE_TABLE[c];
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                bitsLeft -= 8;
                result[idx++] = (byte) ((buffer >> bitsLeft) & 0xFF);
            }
        }
        return result;
    }

    /**
     * Like {@link #decode(String)} but rejects extra or missing characters (no ignored
     * trailing garbage; input must be the exact canonical encoding).
     */
    public static byte[] decodeStrict(String key) {
        String clean = strip(key);
        if (clean.length() == 0)
            throw new IllegalArgumentException("Empty license key");
        byte[] raw = decode(key);
        if (!encode(raw).equals(clean))
            throw new IllegalArgumentException(
                    "License key must match exactly (remove spaces; do not add or drop characters).");
        return raw;
    }

    /** Insert a hyphen every GROUP_SIZE characters. */
    public static String hyphenate(String raw) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            if (i > 0 && i % GROUP_SIZE == 0) sb.append('-');
            sb.append(raw.charAt(i));
        }
        return sb.toString();
    }

    /** Remove hyphens and uppercase. */
    public static String strip(String key) {
        return key.replace("-", "").toUpperCase().trim();
    }
}
