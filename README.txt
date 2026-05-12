# JDK7 Offline License System

Drop-in license classes for your existing Java desktop app.
Fully offline. Machine-bound. Yearly. JDK 7 compatible.

Full printable guide (integration, testing, keys, admin publishing):
  docs\JDK7-License-System-Guide.pdf
Regenerate after editing docs\generate-guide-pdf.py:
  python docs\generate-guide-pdf.py

───────────────────────────────────────────────────────────
## Project layout
───────────────────────────────────────────────────────────

  src\com\licenseapp\
    LicenseInfo.java          Data model
    KeyCodec.java             Base32 encode/decode
    LicenseSerializer.java    Device hash helper (SHA-256 prefix)
    CompactLicense.java       Short key: 9-byte payload + 6-byte HMAC
    LicenseManager.java       Main entry point for your app
    LicenseTest.java          Console test runner
    LicenseCleanup.java       CLI: remove all .YourCompany folders (no args)
    validator\
      LicenseValidator.java   Compact HMAC verification
    store\
      LicenseStore.java       Encrypted multi-drive storage
      DriveScanner.java       Fixed drive discovery
    guard\
      DateGuard.java          Anti date-rollback

  generator-tool\             ADMIN ONLY – never ship this
    src\com\licenseapp\generator\
      GeneratorMain.java      Writes hmac-secret.dat + interactive license generator

  keys\                       Created by build.bat
    hmac-secret.dat           KEEP SECRET (32 bytes; generator + app classpath)
  bin\keys\                   Copy of hmac-secret.dat for tests (/keys/hmac-secret.dat)

───────────────────────────────────────────────────────────
## Step 1 – Build everything (Windows terminal)
───────────────────────────────────────────────────────────

  build.bat

Scripts change directory to the project folder automatically (you can run them
from anywhere or by double-click).

This compiles all classes, generates keys\hmac-secret.dat (32 random bytes),
and copies it to bin\keys\ for classpath resource /keys/hmac-secret.dat.

License keys are compact: six groups of four (24 Base32 letters + hyphens),
for example APP1-2B3C-4D5E-6F7G-8H9J-KLMN.

Re-run build.bat after updates: regenerate hmac-secret.dat if you rotate secrets.

───────────────────────────────────────────────────────────
## Step 2 – Generate a license key
───────────────────────────────────────────────────────────

  java -cp generator-tool\bin com.licenseapp.generator.GeneratorMain

You will be prompted (first line is a file path, not the product name):

  Path to hmac-secret.dat : keys\hmac-secret.dat   (Enter = default)
  Product code            : APP1
  License year            : 2026
  Device serial ID        : DESKTOP-ABC123
  Valid from              : 2026-01-01
  Valid to                : 2026-12-31

Output shape (always this length):

  APP1-2B3C-4D5E-6F7G-8H9J-KLMN

Valid-from and valid-to must fall in the license year; maximum span is
255 days (generator enforces this for the compact format).

Keys must match exactly (strict Base32); no extra characters at the end.

───────────────────────────────────────────────────────────
## Step 3 – Run the console test
───────────────────────────────────────────────────────────

  test.bat "DESKTOP-ABC123" "APP1-2B3C-4D5E-6F7G-8H9J-KLMN"

Or manually:

  java -cp bin com.licenseapp.LicenseTest "DESKTOP-ABC123" "APP1-2B3C-4D5E-6F7G-8H9J-KLMN"

  Run after build.bat. hmac-secret.dat is copied to bin\keys\ so
  /keys/hmac-secret.dat resolves on the classpath.

Expected output:
  [TEST] Device Info
    Device serial  : DESKTOP-ABC123
    Device hash    : 3F9A2B1C

  [TEST] Parsing License Key
    Product code  : APP1
    ...

  [TEST] Validating License Key
    Result: VALID
    [PASS] HMAC verified, device bound, dates OK

  [TEST] Storing License (encrypted hidden files)
    Saved to 2 location(s)
    [PASS] License stored successfully

  [TEST] Date Rollback Guard
    Date valid: true
    [PASS] Last-run date recorded for today

  [TEST] LicenseManager Startup Simulation
    activate() -> ACTIVE
    [PASS] activate() returned ACTIVE
    startup()  -> ACTIVE
    [PASS] startup() returned ACTIVE

───────────────────────────────────────────────────────────
## Step 4 – Integrate into your app
───────────────────────────────────────────────────────────

Copy src\com\licenseapp\ into your existing project source.
Copy hmac-secret.dat onto your classpath as keys/hmac-secret.dat
(next to your .class files or inside your JAR) so resource /keys/hmac-secret.dat loads.

In your app startup:

  String serial = new DeviceIdProvider().getDeviceSerial();
  LicenseManager lm = new LicenseManager(serial);
  LicenseManager.Status status = lm.startup();

  if (status == LicenseManager.Status.ACTIVE) {
      // run the app
  } else if (status == LicenseManager.Status.ACTIVATION_REQUIRED) {
      // show license key input dialog
      LicenseManager.Status s = lm.activate(userEnteredKey);
      if (s == LicenseManager.Status.ACTIVE) { /* run */ }
  } else if (status == LicenseManager.Status.DATE_ROLLBACK) {
      // warn user about system clock
  } else if (status == LicenseManager.Status.EXPIRED) {
      // tell user to get a new yearly license
  }

Customise the two constants in LicenseManager.java for your app:
  PRODUCT_CODE          = "APP1"           <- must match keys you issue
  HMAC_SECRET_RESOURCE  = "/keys/hmac-secret.dat"

Or construct with an explicit product (same classpath resource):
  new LicenseManager(deviceSerial, "KPEE", "/keys/hmac-secret.dat")

───────────────────────────────────────────────────────────
## Where the activated license is stored (Windows)
───────────────────────────────────────────────────────────

The key string is encrypted into a hidden file named .license.dat
(see LicenseStore.java COMPANY / APP constants, default YourCompany / YourApp).

Primary paths (first existing file wins when loading; save writes all that succeed).
Activating a new key (e.g. new year) deletes every known .license.dat first, then writes
the new key everywhere so no stale copy remains on another drive.

  If another fixed local drive exists (not USB): first
    D:\.YourCompany\YourApp\.license.dat   (example; letter varies)
  then backups on C:, all under hidden folders:
    %LOCALAPPDATA%\.YourCompany\YourApp\.license.dat
    %USERPROFILE%\.YourCompany\YourApp\.license.dat
    C:\.YourCompany\YourApp\.license.dat

If the machine has only C: (removable USB is ignored), files are written only
to the three C: locations above (hidden .YourCompany folders).

In Explorer: View -> show Hidden items. The .license.dat file is encrypted.

───────────────────────────────────────────────────────────
## Delete all license storage folders (reset / uninstall)
───────────────────────────────────────────────────────────

From the project folder (after build.bat), no arguments:

  delete-license.bat

Or:

  java -cp bin com.licenseapp.LicenseCleanup

This recursively deletes company folders the cleanup list covers: each fixed drive
`\.YourCompany`, and under `%LOCALAPPDATA%` and `user.home` both `.YourCompany` and
`YourCompany` (no dot, for older or alternate paths such as
`%LOCALAPPDATA%\YourCompany`). Rename `YourCompany` / `YourApp` in `LicenseStore`
(and match in `DateGuard` if you use it) before shipping so the script matches your product.

It does not remove `DateGuard` paths under `ProgramData` or `Users\Public` (no
leading dot). Use `LicenseManager.deactivate()` or extend cleanup if you need those.

───────────────────────────────────────────────────────────
## Security notes
───────────────────────────────────────────────────────────

- Compact license: 48-bit truncated HMAC-SHA256 over payload + device serial;
  anyone who obtains hmac-secret.dat from your app can forge keys (obfuscate
  the file in real products). Asymmetric (EC/RSA) long keys are not used here.
- AES-128-CBC storage: .license.dat is unreadable on other machines
- HMAC-SHA256 on stored files: tamper detection
- Date guard: HMAC-protected last-run records across all drives
- Auto-restore: survives Windows reinstall if D: backup exists
- No BIOS, no MBR, no internet, no USB dongle
