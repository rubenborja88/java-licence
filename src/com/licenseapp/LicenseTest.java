package com.licenseapp;

import com.licenseapp.guard.DateGuard;
import com.licenseapp.store.DriveScanner;
import com.licenseapp.store.LicenseStore;
import com.licenseapp.validator.LicenseValidator;

import java.util.List;

/**
 * LicenseTest - console test runner.
 *
 * Tests the full license flow from the Windows terminal without needing
 * a GUI. Run after you have generated keys and a license key.
 *
 * Usage:
 *   java -cp bin com.licenseapp.LicenseTest <deviceSerial> <licenseKey>
 *
 * Example:
 *   java -cp bin com.licenseapp.LicenseTest "MY-SERIAL-001" "APP1-XXXX-XXXX-XXXX-XXXX-XXXX"
 */
public class LicenseTest {

    private static final String SEP = "=============================================================";

    public static void main(String[] args) throws Exception {

        // 1. Arguments
        if (args.length < 2) {
            System.out.println("Usage: java -cp bin com.licenseapp.LicenseTest <deviceSerial> <licenseKey>");
            System.out.println();
            System.out.println("Example:");
            System.out.println("  java -cp bin com.licenseapp.LicenseTest \"DESKTOP-ABC123\" \"APP1-XXXX-XXXX-XXXX-XXXX-XXXX\"");
            System.exit(1);
        }

        String deviceSerial = args[0];
        String licenseKey   = args[1];

        print("JDK7 Offline License System - Console Test");
        print(SEP);

        // 2. Show device info
        section("Device Info");
        System.out.println("  Device serial  : " + deviceSerial);
        System.out.println("  Device hash    : " + LicenseSerializer.hashDeviceSerial(deviceSerial));

        // 3. List fixed drives
        section("Fixed Drives Detected");
        List<String> drives = DriveScanner.listFixedDrives();
        for (String d : drives) System.out.println("  " + d);

        // 4. Parse license key (compact 15-byte wire)
        section("Parsing License Key");
        System.out.println("  Key: " + licenseKey);
        LicenseInfo info;
        try {
            byte[] raw = KeyCodec.decodeStrict(licenseKey);
            info = CompactLicense.toLicenseInfo(raw, deviceSerial);
            System.out.println("  Product code  : " + info.getProductCode());
            System.out.println("  License year  : " + info.getLicenseYear());
            System.out.println("  Device hash   : " + info.getDeviceHash());
            System.out.println("  Valid from    : " + info.getValidFrom());
            System.out.println("  Valid to      : " + info.getValidTo());
            System.out.println("  Format        : compact (" + CompactLicense.RAW_BYTES + " bytes, 6-byte HMAC)");
        } catch (Exception e) {
            fail("Could not parse key: " + e.getMessage());
            throw new IllegalArgumentException("Could not parse license key", e);
        }

        // 5. Validate (loads /keys/hmac-secret.dat from classpath)
        section("Validating License Key");
        String product = info.getProductCode().trim();
        LicenseValidator validator = new LicenseValidator(product, "/keys/hmac-secret.dat");
        LicenseValidator.Result result = validator.validate(licenseKey, deviceSerial);
        System.out.println("  Result: " + result);
        if (result != LicenseValidator.Result.VALID) {
            fail("Validation failed: " + describeResult(result));
            System.exit(1);
        }
        pass("HMAC verified, device bound, dates OK");

        // 6. Store the license (after validation; fixed drives only, see LicenseStore)
        section("Storing License (encrypted hidden files)");
        LicenseStore store = new LicenseStore(deviceSerial);
        System.out.println("  Candidate paths (fixed local drives; USB skipped):");
        for (String p : store.allStoragePaths()) System.out.println("    " + p);
        List<String> written = store.saveLicense(licenseKey);
        System.out.println("  Actually written (" + written.size() + "):");
        if (written.isEmpty()) System.out.println("    (none)");
        else for (String p : written) System.out.println("    " + p);
        if (written.isEmpty()) {
            warn("Could not write to any location (check disk space, antivirus, permissions).");
            String la = System.getenv("LOCALAPPDATA");
            if (la != null)
                warn("Explorer: View hidden items; folders like .YourCompany are hidden.");
        } else {
            pass("License stored successfully");
        }

        // 7. Load the license back
        section("Loading License from Primary Location");
        List<String> existing = store.existingLicensePaths();
        if (!existing.isEmpty()) {
            System.out.println("  Non-empty license files on disk:");
            for (String p : existing) System.out.println("    " + p);
        } else {
            System.out.println("  (No .license.dat files found yet on checked paths)");
        }
        String loaded = store.loadLicense();
        if (loaded == null) {
            warn("Could not load from any checked path (permissions or no file yet).");
        } else if (KeyCodec.strip(loaded).equals(KeyCodec.strip(licenseKey))) {
            pass("Loaded key matches original");
        } else {
            System.out.println("  Loaded : " + loaded);
            System.out.println("  Original: " + licenseKey);
            warn("Loaded key differs from original (whitespace?) - check manually");
        }

        // 8. Date guard
        section("Date Rollback Guard");
        DateGuard guard = new DateGuard(deviceSerial);
        boolean dateOk = guard.isDateValid();
        System.out.println("  Date valid: " + dateOk);
        if (dateOk) {
            guard.recordSuccessfulRun();
            pass("Last-run date recorded for today");
        } else {
            fail("Date guard blocked (system date may be before last recorded run)");
        }

        // 9. LicenseManager startup simulation (same product + key path as validation above)
        section("LicenseManager Startup Simulation");
        try {
            LicenseManager lm = new LicenseManager(deviceSerial, product, "/keys/hmac-secret.dat");

            // First: test activate() path
            LicenseManager.Status activateStatus = lm.activate(licenseKey);
            System.out.println("  activate() -> " + activateStatus);
            if (activateStatus == LicenseManager.Status.ACTIVE) {
                pass("activate() returned ACTIVE");
            } else {
                fail("activate() returned: " + activateStatus);
            }

            // Second: test startup() path (reads stored file)
            LicenseManager.Status startupStatus = lm.startup();
            System.out.println("  startup()  -> " + startupStatus);
            if (startupStatus == LicenseManager.Status.ACTIVE) {
                pass("startup() returned ACTIVE");
            } else {
                warn("startup() returned: " + startupStatus +
                     " (expected if file storage is unavailable in this environment)");
            }
        } catch (Exception e) {
            fail("LicenseManager error: " + e.getMessage());
        }

        // 10. Summary
        print("");
        print(SEP);
        print("Test complete. Review results above.");
        print(SEP);
    }

    // Console helpers

    private static void section(String title) {
        System.out.println();
        System.out.println("[TEST] " + title);
    }

    private static void pass(String msg)  { System.out.println("  [PASS] " + msg); }
    private static void fail(String msg)  { System.out.println("  [FAIL] " + msg); }
    private static void warn(String msg)  { System.out.println("  [WARN] " + msg); }
    private static void print(String msg) { System.out.println(msg); }

    private static String describeResult(LicenseValidator.Result r) {
        switch (r) {
            case INVALID_FORMAT: return "Key format is invalid";
            case WRONG_PRODUCT:  return "Product code does not match configured expected product";
            case WRONG_DEVICE:   return "Device serial does not match the license";
            case NOT_YET_VALID:  return "License is not valid yet (check valid-from date)";
            case EXPIRED:        return "License has expired";
            case BAD_SIGNATURE:  return "HMAC verification failed (wrong key or wrong device serial)";
            default:             return r.toString();
        }
    }
}
