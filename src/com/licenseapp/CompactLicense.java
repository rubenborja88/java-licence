package com.licenseapp;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;

/**
 * Short offline license: 9-byte payload + 6-byte HMAC = 15 raw bytes
 * (24 Base32 letters, hyphenated as XXXX-XXXX-XXXX-XXXX-XXXX-XXXX).
 * <p>
 * HMAC binds the device serial; the app must ship the same 32-byte secret
 * on the classpath as {@code /keys/hmac-secret.dat} (see build / README).
 */
public final class CompactLicense {

    public static final int PAYLOAD_LEN = 9;
    public static final int MAC_LEN     = 6;
    public static final int RAW_BYTES   = 15;
    public static final int MAX_SPAN_DAYS = 255;

    private CompactLicense() {}

    public static byte[] sign(byte[] secret32, String product, int licenseYear,
                              String deviceSerial, Date validFrom, Date validTo) throws Exception {
        if (secret32 == null || secret32.length < 32)
            throw new IllegalArgumentException("hmac-secret must be at least 32 bytes");
        byte[] payload = buildPayload(product, licenseYear, validFrom, validTo);
        byte[] mac6 = mac6(secret32, payload, deviceSerial);
        ByteArrayOutputStream bos = new ByteArrayOutputStream(RAW_BYTES);
        bos.write(payload);
        bos.write(mac6);
        return bos.toByteArray();
    }

    public static String formatKey(byte[] raw15) throws Exception {
        if (raw15.length != RAW_BYTES) throw new IllegalArgumentException("Expected " + RAW_BYTES + " bytes");
        return KeyCodec.hyphenate(KeyCodec.encode(raw15));
    }

    public static LicenseInfo toLicenseInfo(byte[] raw15, String deviceSerialOrNull) throws Exception {
        if (raw15.length != RAW_BYTES) throw new IllegalArgumentException("Bad compact license size");
        LicenseInfo base = parsePayload(slice(raw15, 0, PAYLOAD_LEN));
        if (deviceSerialOrNull != null && deviceSerialOrNull.length() > 0) {
            return new LicenseInfo(base.getProductCode(), base.getLicenseYear(),
                    LicenseSerializer.hashDeviceSerial(deviceSerialOrNull),
                    base.getValidFrom(), base.getValidTo());
        }
        return new LicenseInfo(base.getProductCode(), base.getLicenseYear(),
                "        ", base.getValidFrom(), base.getValidTo());
    }

    public static boolean verifyMac(byte[] secret32, byte[] raw15, String deviceSerial) throws Exception {
        if (raw15.length != RAW_BYTES) return false;
        byte[] payload = slice(raw15, 0, PAYLOAD_LEN);
        byte[] got = slice(raw15, PAYLOAD_LEN, RAW_BYTES);
        byte[] exp = mac6(secret32, payload, deviceSerial);
        return slowEq(got, exp);
    }

    private static byte[] mac6(byte[] secret32, byte[] payload, String deviceSerial) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret32, "HmacSHA256"));
        mac.update(payload);
        mac.update(deviceSerial.getBytes("UTF-8"));
        byte[] full = mac.doFinal();
        byte[] out = new byte[MAC_LEN];
        System.arraycopy(full, 0, out, 0, MAC_LEN);
        return out;
    }

    private static boolean slowEq(byte[] a, byte[] b) {
        if (a.length != b.length) return false;
        int d = 0;
        for (int i = 0; i < a.length; i++) d |= a[i] ^ b[i];
        return d == 0;
    }

    private static byte[] slice(byte[] src, int from, int to) {
        int n = to - from;
        byte[] out = new byte[n];
        System.arraycopy(src, from, out, 0, n);
        return out;
    }

    static byte[] buildPayload(String product, int licenseYear, Date validFrom, Date validTo) throws Exception {
        Date y0 = jan1Midnight(licenseYear);
        int startDay = daysBetween(y0, dayStart(validFrom));
        int endDay = daysBetween(y0, dayStart(validTo));
        if (startDay < 0 || startDay > 366)
            throw new IllegalArgumentException("valid-from is not in license year " + licenseYear);
        if (endDay < startDay || endDay - startDay > MAX_SPAN_DAYS)
            throw new IllegalArgumentException("validity window must be within license year and span <= " + MAX_SPAN_DAYS + " days");

        int span = endDay - startDay;

        ByteArrayOutputStream bos = new ByteArrayOutputStream(PAYLOAD_LEN);
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeBytes(pad(product, 4));
        dos.writeShort(licenseYear & 0xFFFF);
        dos.writeShort(startDay & 0xFFFF);
        dos.writeByte(span & 0xFF);
        dos.flush();
        byte[] p = bos.toByteArray();
        if (p.length != PAYLOAD_LEN) throw new IllegalStateException("payload size");
        return p;
    }

    private static LicenseInfo parsePayload(byte[] payload) throws Exception {
        DataInputStream dis = new DataInputStream(new ByteArrayInputStream(payload));
        byte[] pc = new byte[4];
        dis.readFully(pc);
        int year = dis.readUnsignedShort();
        int startDay = dis.readUnsignedShort();
        int span = dis.readUnsignedByte();
        String product = new String(pc, "ASCII").trim();
        Date y0 = jan1Midnight(year);
        Date from = addDays(y0, startDay);
        Date to = addDays(from, span);
        return new LicenseInfo(product, year, "        ", from, to);
    }

    private static String pad(String s, int len) {
        if (s == null) s = "";
        s = s.toUpperCase();
        if (s.length() >= len) return s.substring(0, len);
        StringBuilder sb = new StringBuilder(s);
        while (sb.length() < len) sb.append(' ');
        return sb.toString();
    }

    private static Date jan1Midnight(int year) {
        Calendar c = new GregorianCalendar(year, Calendar.JANUARY, 1, 0, 0, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTime();
    }

    private static Date dayStart(Date d) {
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTime();
    }

    private static int daysBetween(Date a, Date b) {
        long da = a.getTime() / 86400000L;
        long db = b.getTime() / 86400000L;
        return (int) (db - da);
    }

    private static Date addDays(Date start, int days) {
        Calendar c = Calendar.getInstance();
        c.setTime(start);
        c.add(Calendar.DATE, days);
        return c.getTime();
    }
}
