# -*- coding: utf-8 -*-
"""Build docs/JDK7-License-System-Guide.pdf (ASCII for built-in Helvetica)."""
from pathlib import Path

from fpdf import FPDF

OUT = Path(__file__).resolve().parent / "JDK7-License-System-Guide.pdf"


class GuidePDF(FPDF):
    def __init__(self):
        super().__init__(format="A4")

    def footer(self):
        self.set_y(-12)
        self.set_font("Helvetica", "I", 8)
        self.cell(0, 8, "Page %d" % self.page_no(), align="C")


def h1(pdf, t):
    pdf.ln(4)
    pdf.set_x(pdf.l_margin)
    pdf.set_font("Helvetica", "B", 14)
    pdf.multi_cell(0, 8, t)
    pdf.ln(2)


def h2(pdf, t):
    pdf.ln(3)
    pdf.set_x(pdf.l_margin)
    pdf.set_font("Helvetica", "B", 11)
    pdf.multi_cell(0, 6, t)
    pdf.ln(1)


def body(pdf, t):
    pdf.set_x(pdf.l_margin)
    pdf.set_font("Helvetica", "", 10)
    pdf.multi_cell(0, 5, t)
    pdf.ln(1)


def mono(pdf, t):
    pdf.set_x(pdf.l_margin)
    pdf.set_font("Courier", "", 9)
    pdf.multi_cell(0, 4, t)
    pdf.set_font("Helvetica", "", 10)
    pdf.ln(1)


def main():
    pdf = GuidePDF()
    pdf.set_auto_page_break(True, 16)
    pdf.add_page()

    pdf.set_font("Helvetica", "B", 16)
    pdf.multi_cell(0, 8, "JDK7 Offline License System")
    pdf.set_x(pdf.l_margin)
    pdf.set_font("Helvetica", "", 11)
    pdf.multi_cell(0, 6, "Technical guide: integration, validation, keys, and admin publishing")
    pdf.ln(4)

    body(
        pdf,
        "This document describes the sample offline license stack in jdk7-license-unified: "
        "compact HMAC license keys, encrypted multi-drive storage, date rollback guard, "
        "and an admin-only generator. Target runtime: Java 7+ (project builds with -source 1.7).",
    )

    h1(pdf, "1. What the project contains")
    body(
        pdf,
        "Runtime (ship with your desktop app): package com.licenseapp and subpackages "
        "(validator, store, guard). Entry point: LicenseManager. Resource: hmac-secret.dat "
        "on the classpath as /keys/hmac-secret.dat.",
    )
    body(
        pdf,
        "Admin-only (do NOT ship with the customer app): generator-tool with GeneratorMain "
        "and the ability to create hmac-secret.dat and human-readable license keys.",
    )
    mono(
        pdf,
        "src/com/licenseapp/     LicenseManager, LicenseStore, LicenseValidator, ...\n"
        "generator-tool/         GeneratorMain (admin)\n"
        "keys/hmac-secret.dat    32-byte secret (must match app classpath copy)",
    )

    h1(pdf, "2. How to integrate the license classes")
    h2(pdf, "2.1 Copy sources and secret into your project")
    body(
        pdf,
        "Copy the folder src/com/licenseapp/ (entire tree) into your product source tree. "
        "Keep package names as com.licenseapp unless you refactor imports.",
    )
    body(
        pdf,
        "Place hmac-secret.dat inside your built artifact so the JVM can load the resource "
        "path /keys/hmac-secret.dat (for example JAR root keys/hmac-secret.dat or "
        "classes/keys/hmac-secret.dat next to your classes).",
    )

    h2(pdf, "2.2 Obtain a stable device serial")
    body(
        pdf,
        "The library expects a string that identifies the machine (examples: WMI-based "
        "serial, Windows MachineGuid, or your own stable ID). The sample uses a placeholder "
        "DeviceIdProvider in comments; you must supply a real implementation in your app.",
    )
    mono(
        pdf,
        'String serial = yourDeviceIdProvider.getDeviceSerial();\n'
        'LicenseManager lm = new LicenseManager(serial);\n'
        "// or: new LicenseManager(serial, \"APP1\", \"/keys/hmac-secret.dat\");",
    )

    h2(pdf, "2.3 Startup and activation flow")
    body(
        pdf,
        "On every launch call startup(). If it returns ACTIVATION_REQUIRED, prompt the user "
        "for the license key string and call activate(key). Handle other Status values "
        "(EXPIRED, WRONG_DEVICE, BAD_SIGNATURE, DATE_ROLLBACK, etc.) with clear UI messages.",
    )
    mono(
        pdf,
        "LicenseManager.Status s = lm.startup();\n"
        "if (s == LicenseManager.Status.ACTIVE) { /* run app */ }\n"
        "else if (s == LicenseManager.Status.ACTIVATION_REQUIRED) {\n"
        "  s = lm.activate(userEnteredKey);\n"
        "}",
    )

    h2(pdf, "2.4 Product code and resource path")
    body(
        pdf,
        "Edit LicenseManager defaults PRODUCT_CODE and HMAC_SECRET_RESOURCE for your product, "
        "or use the three-argument constructor so one codebase can build multiple SKUs.",
    )

    h2(pdf, "2.5 Branding and storage paths")
    body(
        pdf,
        "Before release, change COMPANY and APP in LicenseStore.java and the same strings "
        "in DateGuard.java so hidden folders and ProgramData paths match your company name. "
        "This avoids collisions with other demos and matches delete-license cleanup.",
    )

    h1(pdf, "3. How validation works (same as tests)")
    body(
        pdf,
        "LicenseValidator loads the shared secret from the classpath, parses the compact key "
        "(Base32 groups), recomputes the truncated HMAC over payload plus device serial, "
        "checks product code, validity dates, and license year rules.",
    )

    h2(pdf, "3.1 Console test (recommended smoke test)")
    body(pdf, "From the project root after a successful build.bat:")
    mono(
        pdf,
        "test.bat \"DESKTOP-ABC123\" \"APP1-2B3C-4D5E-6F7G-8H9J-KLMN\"\n"
        "REM or:\n"
        "java -cp bin com.licenseapp.LicenseTest \"SERIAL\" \"KEY\"",
    )
    body(
        pdf,
        "LicenseTest prints: device hash, fixed drives, parsed fields, validator Result, "
        "paths where saveLicense wrote, DateGuard behavior, and a LicenseManager startup "
        "simulation. Expect VALID and PASS lines when serial and key match the generator input.",
    )

    h2(pdf, "3.2 Preconditions for tests")
    body(
        pdf,
        "Run build.bat so bin/ contains classes and bin/keys/hmac-secret.dat. Generate a key "
        "with the same hmac-secret.dat and the same device serial you pass to LicenseTest.",
    )

    h1(pdf, "4. License keys: format, generation, and checkout")
    h2(pdf, "4.1 Key format")
    body(
        pdf,
        "Keys are six groups of four characters, letters A-Z and digits 2-7 (Base32), "
        "separated by hyphens. Example shape: APP1-2B3C-4D5E-6F7G-8H9J-KLMN. "
        "Strict decoding rejects trailing garbage or wrong length.",
    )

    h2(pdf, "4.2 How the admin generates a key")
    body(pdf, "Admin machine, project built:")
    mono(
        pdf,
        "java -cp generator-tool\\bin com.licenseapp.generator.GeneratorMain",
    )
    body(
        pdf,
        "Prompts: path to hmac-secret.dat (default keys/hmac-secret.dat), product code, "
        "license year, customer device serial, valid-from and valid-to dates. "
        "Rules: dates must fall in the license year; maximum span is 255 days for the compact format.",
    )

    h2(pdf, "4.3 How the customer gets and uses the key")
    body(
        pdf,
        "Email or deliver the single-line key to the customer. They paste it into your "
        "activation dialog; activate() validates and saveLicense() writes encrypted copies.",
    )

    h2(pdf, "4.4 Where the key lives after activation (checkout / recovery)")
    body(
        pdf,
        "The plaintext key is not stored on disk. Encrypted blobs are written to .license.dat "
        "under hidden .YourCompany/YourApp directories (see README). loadLicense() decrypts "
        "and returns the key string in memory for validator use.",
    )
    body(
        pdf,
        "To verify storage: enable Show hidden items in Explorer, inspect paths printed by "
        "LicenseTest, or scan store.allStoragePaths() in diagnostics builds. "
        "For uninstall/reset: delete-license.bat (removes company folders) or "
        "LicenseManager.deactivate() from the app.",
    )

    h1(pdf, "5. What the administrator must do to publish")
    h2(pdf, "5.1 One-time secret generation")
    body(
        pdf,
        "Run build.bat (includes genkeys) or explicitly: GeneratorMain genkeys [outputDir]. "
        "This writes a new 32-byte hmac-secret.dat. Treat it as highly confidential.",
    )

    h2(pdf, "5.2 Protect the secret")
    body(
        pdf,
        "Anyone with hmac-secret.dat can forge keys for that product line. Store it offline, "
        "access-controlled. Never commit production secrets to public repositories. "
        "Obfuscate or encrypt the resource inside shipping binaries if your threat model requires.",
    )

    h2(pdf, "5.3 Build the customer application")
    body(
        pdf,
        "Embed the SAME hmac-secret.dat bytes the admin uses for signing (classpath "
        "/keys/hmac-secret.dat). Do not ship generator-tool, GeneratorMain sources, or "
        "private tooling with the customer build.",
    )

    h2(pdf, "5.4 Operational workflow per customer")
    body(
        pdf,
        "1) Customer sends device serial (your app shows it on activation screen). "
        "2) Admin runs GeneratorMain, enters serial, product, year, validity window. "
        "3) Admin sends the generated key to the customer. "
        "4) Customer activates; app writes encrypted backups to fixed drives.",
    )

    h2(pdf, "5.5 Renewal and rotation")
    body(
        pdf,
        "New year or new contract: issue a new key; saveLicense already deletes old "
        ".license.dat copies everywhere before writing the new key. "
        "If you rotate hmac-secret.dat, all previously issued keys become invalid until "
        "re-issued with the new secret embedded in the app.",
    )

    h1(pdf, "6. LicenseManager.Status reference")
    body(
        pdf,
        "Map each value to user-facing text in your UI. NOT_YET_VALID from the validator "
        "maps to ACTIVATION_REQUIRED at the manager layer.",
    )
    mono(
        pdf,
        "ACTIVE                 License OK; allow app use\n"
        "ACTIVATION_REQUIRED    No stored key or not yet valid\n"
        "DATE_ROLLBACK          System clock before last recorded run\n"
        "EXPIRED                Past valid-to date\n"
        "WRONG_DEVICE           Key bound to another machine hash\n"
        "WRONG_PRODUCT          Product code in key does not match app\n"
        "BAD_SIGNATURE          HMAC check failed (wrong secret or corrupt key)\n"
        "INVALID_FORMAT         Base32 / structure invalid\n",
    )

    h1(pdf, "7. Build and helper scripts (Windows)")
    mono(
        pdf,
        "build.bat           compile, genkeys copy, bin/keys/hmac-secret.dat\n"
        "test.bat            run LicenseTest with serial + key\n"
        "delete-license.bat  remove company storage folders (no args)\n",
    )

    h1(pdf, "8. Security summary (short)")
    body(
        pdf,
        "Compact keys use truncated HMAC-SHA256 (not asymmetric crypto). "
        "Storage uses AES-128-CBC plus HMAC for tamper detection. "
        "DateGuard records last successful run with HMAC tied to device serial. "
        "No network, no dongle; offline only.",
    )

    h1(pdf, "9. Troubleshooting")
    body(
        pdf,
        "Java says could not find main class: run build.bat so bin/ contains compiled classes. "
        "LicenseTest validation fails: confirm device serial matches generator input, "
        "hmac-secret.dat is identical in generator-tool run and app classpath, "
        "and the key string was copy-pasted without spaces or line breaks.",
    )
    body(
        pdf,
        "saveLicense writes zero paths: check antivirus, disk space, and write permission "
        "under %LOCALAPPDATA% and user profile. Explorer must show hidden items to see "
        ".YourCompany folders.",
    )

    h1(pdf, "10. Customization checklist before production")
    body(
        pdf,
        "- PRODUCT_CODE / constructor product string\n"
        "- HMAC_SECRET_RESOURCE path if not default\n"
        "- COMPANY / APP in LicenseStore and DateGuard\n"
        "- Real DeviceIdProvider integration\n"
        "- UI strings for all LicenseManager.Status values\n"
        "- Legal text and support contact in activation UI",
    )

    h1(pdf, "11. Delete all license keys (reset / uninstall)")
    body(
        pdf,
        "Use this when you need to wipe every stored license folder this build knows about "
        "(same COMPANY name as in LicenseStore.java, default YourCompany). "
        "Close any program or Explorer window that has those folders open first.",
    )
    h2(pdf, "11.1 Command")
    mono(
        pdf,
        "delete-license.bat\n"
        "REM from project root after build.bat; or:\n"
        "java -cp bin com.licenseapp.LicenseCleanup",
    )
    body(
        pdf,
        "delete-license.bat sets classpath to bin only, runs com.licenseapp.LicenseCleanup with "
        "no arguments. If LicenseCleanup.class is missing, the script runs build.bat once.",
    )
    h2(pdf, "11.2 What gets removed")
    body(
        pdf,
        "LicenseCleanup deletes each existing root returned by LicenseStore.companyDotFolderRoots(): "
        "the entire .YourCompany tree on each fixed local drive (e.g. D:\\.YourCompany, C:\\.YourCompany), "
        "plus under %LOCALAPPDATA% and user home both .YourCompany and YourCompany (no leading dot, "
        "for alternate paths such as ...\\Local\\YourCompany). "
        "It removes the whole company folder, not only .license.dat.",
    )
    h2(pdf, "11.3 What is not removed")
    body(
        pdf,
        "DateGuard or other data under ProgramData / Users\\Public is not covered by this script "
        "unless you extend LicenseCleanup. Rename COMPANY/APP before shipping so cleanup matches your brand.",
    )
    h2(pdf, "11.4 PowerShell classpath reminder")
    body(
        pdf,
        "In PowerShell, semicolon in -cp is special; always quote the classpath, e.g. "
        "java -cp \"bin\" com.licenseapp.LicenseTest ... Same idea if you add keys to the path.",
    )

    h1(pdf, "Appendix A: Recovered prompts (prior Cursor agent session)")
    body(
        pdf,
        "Below are the user requests recovered from the saved agent transcript for this project. "
        "They explain how the product evolved and what to search in code or README.",
    )
    mono(
        pdf,
        "- Build error: unmappable character Cp1252 in GeneratorMain.java\n"
        "- Garbled characters after build.bat echo (UTF-8 vs console code page)\n"
        "- GeneratorMain: FileNotFoundException when path to secret was wrong\n"
        "- License key too long; wanted short prefix-style key\n"
        "- PowerShell: java -cp bin;keys ... treated wrong; Usage from java\n"
        "- Public key / classpath path errors; fix project\n"
        "- LicenseTest: variable info might not have been initialized\n"
        "- Where is the license file stored on disk?\n"
        "- Validation / tamper / key length follow-ups\n"
        "- Store license on non-C drive when possible; hidden folders; print save path\n"
        "- New license year must replace existing file everywhere\n"
        "- Command to delete all license keys on drives\n"
        "- delete-license.bat only; remove .YourCompany folders app generated\n"
        "- LicenseCleanup main class not found; Local\\YourCompany not removed\n"
        "- Screenshot: verify folder still present\n"
        "- Request for PDF guide (integration, validation, keys, admin)\n",
    )

    pdf.output(str(OUT))
    print("Wrote", OUT)


if __name__ == "__main__":
    main()
