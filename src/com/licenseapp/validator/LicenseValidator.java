package com.licenseapp.validator;

import com.licenseapp.*;

import java.io.*;
import java.util.Date;

/**
 * Validates compact HMAC license keys (24 Base32 letters + hyphens).
 * Requires {@code /keys/hmac-secret.dat} (32 bytes) on the classpath.
 */
public class LicenseValidator {

    public enum Result {
        VALID,
        INVALID_FORMAT,
        WRONG_PRODUCT,
        WRONG_DEVICE,
        NOT_YET_VALID,
        EXPIRED,
        BAD_SIGNATURE
    }

    private final String expectedProduct;
    private final byte[] hmacSecret;

    /**
     * @param expectedProduct      e.g. "APP1"
     * @param hmacSecretResource   classpath path, e.g. {@code /keys/hmac-secret.dat}
     */
    public LicenseValidator(String expectedProduct, String hmacSecretResource) throws Exception {
        this.expectedProduct = expectedProduct;
        this.hmacSecret      = loadSecret(hmacSecretResource);
    }

    public Result validate(String licenseKey, String deviceSerial) {
        if (licenseKey == null || licenseKey.trim().length() < 8)
            return Result.INVALID_FORMAT;

        byte[] raw;
        try { raw = KeyCodec.decodeStrict(licenseKey); }
        catch (Exception e) { return Result.INVALID_FORMAT; }

        if (raw.length != CompactLicense.RAW_BYTES)
            return Result.INVALID_FORMAT;

        LicenseInfo info;
        try { info = CompactLicense.toLicenseInfo(raw, deviceSerial); }
        catch (Exception e) { return Result.INVALID_FORMAT; }

        if (!expectedProduct.equalsIgnoreCase(info.getProductCode().trim()))
            return Result.WRONG_PRODUCT;

        Date now = new Date();
        if (info.getValidFrom() != null && now.before(info.getValidFrom()))
            return Result.NOT_YET_VALID;
        if (info.getValidTo() != null && now.after(info.getValidTo()))
            return Result.EXPIRED;

        try {
            if (!CompactLicense.verifyMac(hmacSecret, raw, deviceSerial))
                return Result.BAD_SIGNATURE;
        } catch (Exception e) {
            return Result.BAD_SIGNATURE;
        }

        return Result.VALID;
    }

    public LicenseInfo parse(String licenseKey) throws Exception {
        return parse(licenseKey, null);
    }

    public LicenseInfo parse(String licenseKey, String deviceSerial) throws Exception {
        byte[] raw = KeyCodec.decodeStrict(licenseKey);
        if (raw.length != CompactLicense.RAW_BYTES)
            throw new IllegalArgumentException("Only compact 15-byte licenses are supported");
        return CompactLicense.toLicenseInfo(raw, deviceSerial);
    }

    private static byte[] loadSecret(String resource) throws Exception {
        InputStream is = LicenseValidator.class.getResourceAsStream(resource);
        if (is == null)
            throw new IllegalStateException("HMAC secret not found: " + resource);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
        is.close();
        byte[] s = bos.toByteArray();
        if (s.length < 32)
            throw new IllegalStateException("hmac-secret.dat must be at least 32 bytes");
        return s;
    }
}
