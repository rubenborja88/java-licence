package com.licenseapp;

import com.licenseapp.guard.DateGuard;
import com.licenseapp.store.LicenseStore;
import com.licenseapp.validator.LicenseValidator;

/**
 * LicenseManager - single entry point for your desktop application.
 *
 * Call startup() on every app launch.
 * Call activate(key) when the user enters a license key.
 *
 * How to integrate:
 *   String serial = new DeviceIdProvider().getDeviceSerial();
 *   LicenseManager lm = new LicenseManager(serial);
 *   LicenseManager.Status s = lm.startup();
 *   if (s == LicenseManager.Status.ACTIVE) { ... launch app ... }
 *
 * Use {@link #LicenseManager(String, String, String)} when your product code
 * is not the default constant below.
 */
public class LicenseManager {

    public enum Status {
        ACTIVE,
        ACTIVATION_REQUIRED,
        DATE_ROLLBACK,
        EXPIRED,
        WRONG_DEVICE,
        WRONG_PRODUCT,
        BAD_SIGNATURE,
        INVALID_FORMAT
    }

    // Change these two constants to match your app (used by one-arg constructor).
    private static final String PRODUCT_CODE         = "APP1";
    private static final String HMAC_SECRET_RESOURCE = "/keys/hmac-secret.dat";

    private final String          deviceSerial;
    private final LicenseStore    store;
    private final DateGuard       dateGuard;
    private final LicenseValidator validator;

    public LicenseManager(String deviceSerial) throws Exception {
        this(deviceSerial, PRODUCT_CODE, HMAC_SECRET_RESOURCE);
    }

    /**
     * @param productCode           must match the product embedded in license keys (e.g. APP1, KPEE)
     * @param hmacSecretResource    classpath resource, e.g. {@code /keys/hmac-secret.dat}
     */
    public LicenseManager(String deviceSerial, String productCode, String hmacSecretResource) throws Exception {
        this.deviceSerial = deviceSerial;
        this.store        = new LicenseStore(deviceSerial);
        this.dateGuard    = new DateGuard(deviceSerial);
        this.validator    = new LicenseValidator(productCode, hmacSecretResource);
    }

    /** Run on every app launch. Handles auto-restore from backup drives. */
    public Status startup() {
        if (!dateGuard.isDateValid()) return Status.DATE_ROLLBACK;

        String key = store.loadLicense();

        if (key == null) {
            key = store.scanForBackup();
            if (key != null) store.restoreFromBackup(key);
        }

        if (key == null) return Status.ACTIVATION_REQUIRED;

        Status s = toStatus(validator.validate(key, deviceSerial));
        if (s == Status.ACTIVE) dateGuard.recordSuccessfulRun();
        return s;
    }

    /** Call when the user submits a license key; valid keys replace every stored copy. */
    public Status activate(String licenseKey) {
        LicenseValidator.Result r = validator.validate(licenseKey, deviceSerial);
        if (r == LicenseValidator.Result.VALID) {
            store.saveLicense(licenseKey);
            dateGuard.recordSuccessfulRun();
            return Status.ACTIVE;
        }
        return toStatus(r);
    }

    /** Remove all local license files (for uninstall / reset). */
    public void deactivate() {
        store.deleteLicense();
        dateGuard.delete();
    }

    private Status toStatus(LicenseValidator.Result r) {
        switch (r) {
            case VALID:          return Status.ACTIVE;
            case INVALID_FORMAT: return Status.INVALID_FORMAT;
            case WRONG_PRODUCT:  return Status.WRONG_PRODUCT;
            case WRONG_DEVICE:   return Status.WRONG_DEVICE;
            case NOT_YET_VALID:  return Status.ACTIVATION_REQUIRED;
            case EXPIRED:        return Status.EXPIRED;
            case BAD_SIGNATURE:  return Status.BAD_SIGNATURE;
            default:             return Status.INVALID_FORMAT;
        }
    }
}
