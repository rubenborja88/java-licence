package com.licenseapp.generator;

import com.licenseapp.CompactLicense;
import java.io.*;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Scanner;

/**
 * ===========================================================
 *  LICENSE GENERATOR - ADMIN TOOL  (do NOT ship with app)
 * ===========================================================
 *
 * genkeys: writes keys/hmac-secret.dat (32 bytes). Same file must ship in the
 * app as classpath resource /keys/hmac-secret.dat (see build.bat).
 *
 * Run modes:
 *   java -cp generator-tool\bin com.licenseapp.generator.GeneratorMain genkeys [outDir]
 *   java -cp generator-tool\bin com.licenseapp.generator.GeneratorMain
 */
public class GeneratorMain {

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("genkeys")) {
            String dir = args.length > 1 ? args[1] : ".";
            SecretTool.run(dir);
        } else {
            runGeneratorCLI();
        }
    }

    private static void runGeneratorCLI() throws Exception {
        Scanner sc = new Scanner(System.in);
        System.out.println("=== JDK7 Offline License Generator (compact key) ===");
        System.out.print("Path to hmac-secret.dat (e.g. keys"
                + File.separator + "hmac-secret.dat) [Enter = default]: ");
        String secretPath = sc.nextLine().trim();
        if (secretPath.isEmpty()) {
            secretPath = "keys" + File.separator + "hmac-secret.dat";
        }
        File sf = new File(secretPath);
        if (!sf.isFile()) {
            System.err.println("Not a file: " + sf.getAbsolutePath());
            System.err.println("Run: GeneratorMain genkeys   or point to your hmac-secret.dat");
            System.exit(1);
        }
        secretPath = sf.getPath();

        System.out.print("Product code (e.g. APP1): ");
        String product = sc.nextLine().trim().toUpperCase();

        System.out.print("License year (e.g. 2026): ");
        int year = Integer.parseInt(sc.nextLine().trim());

        System.out.print("Device serial ID: ");
        String serial = sc.nextLine().trim();

        System.out.print("Valid from (yyyy-MM-dd): ");
        String from = sc.nextLine().trim();

        System.out.print("Valid to   (yyyy-MM-dd): ");
        String to = sc.nextLine().trim();

        String key = LicenseKeyBuilder.generate(secretPath, product, year, serial, from, to);
        System.out.println();
        System.out.println("=== Generated License Key (6 groups, compact) ===");
        System.out.println(key);
        System.out.println();
        System.out.println("Send this key to the user for device: " + serial);
    }
}

class SecretTool {
    static void run(String outDir) throws Exception {
        System.out.println("Writing 32-byte HMAC secret for compact licenses...");
        byte[] secret = new byte[32];
        new SecureRandom().nextBytes(secret);

        File out = new File(outDir);
        out.mkdirs();
        File f = new File(out, "hmac-secret.dat");
        FileOutputStream fos = new FileOutputStream(f);
        fos.write(secret);
        fos.close();

        System.out.println("Secret written -> " + f.getAbsolutePath());
        System.out.println("  *** KEEP SECRET - NEVER SHIP WITH GENERATOR ***");
        System.out.println("  Copy to app classpath: keys/hmac-secret.dat  (resource /keys/hmac-secret.dat)");
        System.out.println("Done.");
    }
}

class LicenseKeyBuilder {

    static String generate(String secretPath, String productCode, int licenseYear,
                           String deviceSerial, String validFrom, String validTo) throws Exception {

        FileInputStream fis = new FileInputStream(secretPath);
        byte[] secret = new byte[fis.available()];
        int n = fis.read(secret);
        fis.close();
        if (n < 32)
            throw new IllegalArgumentException("hmac-secret.dat must be at least 32 bytes");

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        byte[] raw = CompactLicense.sign(secret, productCode, licenseYear, deviceSerial,
                sdf.parse(validFrom), sdf.parse(validTo));
        return CompactLicense.formatKey(raw);
    }
}
