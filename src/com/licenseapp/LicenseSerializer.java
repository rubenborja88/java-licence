package com.licenseapp;

import java.io.*;
import java.security.MessageDigest;
import java.util.Date;

/**
 * Serialises / deserialises license payload to/from a byte array.
 *
 * Wire layout (big-endian):
 *   [4 bytes]  product code ASCII (padded/trimmed to 4 chars)
 *   [2 bytes]  license year  (unsigned short)
 *   [8 bytes]  device hash   (first 8 hex chars of SHA-256(serial))
 *   [4 bytes]  validFrom     (Unix epoch days, int)
 *   [4 bytes]  validTo       (Unix epoch days, int)
 *  -- 22 bytes payload --
 *   [N bytes]  ECDSA-SHA256 signature (DER, ~70-72 bytes for secp256r1)
 */
public class LicenseSerializer {

    private static final int  PAYLOAD_SIZE = 22;
    private static final long DAY_MS       = 86_400_000L;

    public static byte[] serializePayload(LicenseInfo info) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(PAYLOAD_SIZE);
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeBytes(padOrTrim(info.getProductCode(), 4));
        dos.writeShort(info.getLicenseYear());
        dos.writeBytes(padOrTrim(info.getDeviceHash(), 8));
        dos.writeInt(toDays(info.getValidFrom()));
        dos.writeInt(toDays(info.getValidTo()));
        dos.flush();
        return bos.toByteArray();
    }

    public static LicenseInfo deserialize(byte[] raw) throws Exception {
        if (raw.length < PAYLOAD_SIZE)
            throw new IllegalArgumentException("License data too short");

        DataInputStream dis = new DataInputStream(new ByteArrayInputStream(raw));

        byte[] pc = new byte[4]; dis.readFully(pc);
        int year = dis.readShort() & 0xFFFF;
        byte[] dh = new byte[8]; dis.readFully(dh);
        Date validFrom = fromDays(dis.readInt());
        Date validTo   = fromDays(dis.readInt());

        LicenseInfo info = new LicenseInfo(
            new String(pc, "ASCII").trim(),
            year,
            new String(dh, "ASCII").trim(),
            validFrom, validTo);

        if (raw.length > PAYLOAD_SIZE) {
            byte[] sig = new byte[raw.length - PAYLOAD_SIZE];
            dis.readFully(sig);
            info.setSignature(sig);
        }
        return info;
    }

    /** SHA-256 of the device serial; returns the first 8 uppercase hex chars. */
    public static String hashDeviceSerial(String serial) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] hash = md.digest(serial.getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) sb.append(String.format("%02X", b & 0xFF));
        return sb.toString().substring(0, 8);
    }

    // ── helpers ────────────────────────────────────────────────────────────────

    private static String padOrTrim(String s, int len) {
        if (s == null) s = "";
        s = s.toUpperCase();
        if (s.length() >= len) return s.substring(0, len);
        StringBuilder sb = new StringBuilder(s);
        while (sb.length() < len) sb.append(' ');
        return sb.toString();
    }

    private static int  toDays(Date d)   { return (int)(d.getTime() / DAY_MS); }
    private static Date fromDays(int d)  { return new Date((long) d * DAY_MS); }
}
