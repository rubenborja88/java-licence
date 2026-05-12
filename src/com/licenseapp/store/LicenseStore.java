package com.licenseapp.store;

import javax.crypto.*;
import javax.crypto.spec.*;
import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.security.*;
import java.util.*;

/**
 * Stores encrypted license files on fixed local drives only (no USB/removable).
 * <ul>
 *   <li>If a second fixed partition exists (e.g. D:), saves there first, then backups on C:.</li>
 *   <li>If only C: exists (USB ignored), saves to multiple hidden folders on C:.</li>
 * </ul>
 * Read order prefers non-C: copies, then C: locations.
 */
public class LicenseStore {

    private static final String COMPANY   = "YourCompany";
    private static final String APP       = "YourApp";
    private static final String FILE_NAME = ".license.dat";

    private final String deviceSerial;

    public LicenseStore(String deviceSerial) {
        this.deviceSerial = deviceSerial;
    }

    /**
     * Folders to remove for full uninstall cleanup (no device serial).
     * Includes {@code .YourCompany} on fixed drives and under {@code %LOCALAPPDATA%} / {@code user.home},
     * plus {@code YourCompany} without a leading dot under LocalAppData and home (legacy layout).
     */
    public static List<File> companyDotFolderRoots() {
        List<File> roots = new ArrayList<File>();
        for (File r : DriveScanner.listLocalFixedRoots())
            roots.add(new File(r, "." + COMPANY));
        String local = System.getenv("LOCALAPPDATA");
        if (local != null && local.length() > 0) {
            roots.add(new File(local, "." + COMPANY));
            roots.add(new File(local, COMPANY));
        }
        String home = System.getProperty("user.home");
        if (home != null && home.length() > 0) {
            roots.add(new File(home, "." + COMPANY));
            roots.add(new File(home, COMPANY));
        }
        return roots;
    }

    /**
     * Replaces any existing license files, then saves the new key to all chosen locations.
     * Removes every known {@code .license.dat} first so renewal (e.g. new year) cannot leave
     * an old copy on another drive. Returns absolute paths that were written (empty if none).
     */
    public List<String> saveLicense(String licenseKey) {
        for (File f : allKnownTargets()) {
            if (f.exists()) f.delete();
        }
        List<String> written = new ArrayList<String>();
        for (File f : writeTargets()) {
            File parent = f.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs())
                continue;
            try {
                writeFile(f, encrypt(licenseKey.getBytes("UTF-8")));
                hideFolderChain(f, 2);
                setHidden(f);
                written.add(f.getAbsolutePath());
            } catch (Exception ignored) {}
        }
        return written;
    }

    public String loadLicense() {
        for (File f : readTargets()) {
            String k = tryRead(f);
            if (k != null) return k;
        }
        return null;
    }

    public String scanForBackup() {
        for (File f : readTargets()) {
            String k = tryRead(f);
            if (k != null) return k;
        }
        return null;
    }

    public List<String> restoreFromBackup(String licenseKey) {
        return saveLicense(licenseKey);
    }

    public void deleteLicense() {
        for (File f : allKnownTargets()) if (f.exists()) f.delete();
    }

    public List<String> allStoragePaths() {
        List<String> out = new ArrayList<String>();
        for (File f : allKnownTargets()) out.add(f.getAbsolutePath());
        return out;
    }

    public List<String> existingLicensePaths() {
        List<String> r = new ArrayList<String>();
        for (File f : allKnownTargets()) {
            if (f.isFile() && f.length() > 0L) r.add(f.getAbsolutePath());
        }
        return r;
    }

    // --- target selection ---

    private List<File> allKnownTargets() {
        LinkedHashSet<File> set = new LinkedHashSet<File>();
        for (File f : readTargets()) set.add(f);
        for (File f : writeTargets()) set.add(f);
        return new ArrayList<File>(set);
    }

    /** Write: non-C fixed drives first, then C: fallbacks (or only C: fallbacks if no other fixed disk). */
    private List<File> writeTargets() {
        List<File> out = new ArrayList<File>();
        List<File> fixed = DriveScanner.listLocalFixedRoots();
        List<File> nonC = new ArrayList<File>();
        File cRoot = null;
        for (File r : fixed) {
            if (DriveScanner.isCRoot(r)) cRoot = r;
            else nonC.add(r);
        }
        if (!nonC.isEmpty()) {
            for (File r : nonC) out.add(licenseFileOnDriveRoot(r));
            out.addAll(cHiddenFallbacks(cRoot));
        } else {
            out.addAll(cHiddenFallbacks(cRoot));
        }
        return out;
    }

    /** Read: prefer non-C fixed drives, then C: locations. */
    private List<File> readTargets() {
        List<File> out = new ArrayList<File>();
        List<File> fixed = DriveScanner.listLocalFixedRoots();
        List<File> nonC = new ArrayList<File>();
        File cRoot = null;
        for (File r : fixed) {
            if (DriveScanner.isCRoot(r)) cRoot = r;
            else nonC.add(r);
        }
        for (File r : nonC) out.add(licenseFileOnDriveRoot(r));
        out.addAll(cHiddenFallbacks(cRoot));
        return out;
    }

    private static List<File> cHiddenFallbacks(File cRoot) {
        List<File> t = new ArrayList<File>();
        String local = System.getenv("LOCALAPPDATA");
        if (local != null && local.length() > 0)
            t.add(new File(local + File.separator + "." + COMPANY + File.separator + APP, FILE_NAME));
        String home = System.getProperty("user.home");
        if (home != null && home.length() > 0)
            t.add(new File(home + File.separator + "." + COMPANY + File.separator + APP, FILE_NAME));
        if (cRoot != null) t.add(licenseFileOnDriveRoot(cRoot));
        else t.add(licenseFileOnDriveRoot(new File("C:" + File.separator)));
        return t;
    }

    /** e.g. D:\.YourCompany\YourApp\.license.dat */
    private static File licenseFileOnDriveRoot(File driveRoot) {
        return new File(new File(new File(driveRoot, "." + COMPANY), APP), FILE_NAME);
    }

    private static void hideFolderChain(File licenseFile, int parentLevels) {
        File d = licenseFile.getParentFile();
        for (int i = 0; i < parentLevels && d != null; i++) {
            setHidden(d);
            d = d.getParentFile();
        }
    }

    private static void setHidden(File f) {
        try {
            Path p = f.toPath();
            DosFileAttributeView v = Files.getFileAttributeView(p, DosFileAttributeView.class);
            if (v != null) v.setHidden(true);
        } catch (Exception ignored) {}
    }

    // --- crypto (unchanged) ---

    private byte[][] deriveKeys() throws Exception {
        byte[] full = MessageDigest.getInstance("SHA-256")
                                   .digest(("LICENSE:" + deviceSerial).getBytes("UTF-8"));
        return new byte[][]{ Arrays.copyOfRange(full, 0, 16), full };
    }

    private byte[] encrypt(byte[] plain) throws Exception {
        byte[][] keys = deriveKeys();
        byte[] iv = new byte[16];
        new SecureRandom().nextBytes(iv);

        Cipher c = Cipher.getInstance("AES/CBC/PKCS5Padding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(keys[0], "AES"), new IvParameterSpec(iv));
        byte[] cipher = c.doFinal(plain);

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(bos);
        dos.write(iv);
        dos.writeInt(plain.length);
        dos.write(cipher);
        dos.flush();
        byte[] payload = bos.toByteArray();

        bos.write(hmac(keys[1], payload));
        return bos.toByteArray();
    }

    private byte[] decrypt(byte[] data) throws Exception {
        byte[][] keys = deriveKeys();
        int payLen = data.length - 32;
        if (payLen < 20) throw new IllegalArgumentException("File too short");

        byte[] payload   = Arrays.copyOfRange(data, 0, payLen);
        byte[] storedMac = Arrays.copyOfRange(data, payLen, data.length);
        if (!Arrays.equals(storedMac, hmac(keys[1], payload)))
            throw new SecurityException("Integrity check failed");

        DataInputStream dis = new DataInputStream(new ByteArrayInputStream(payload));
        byte[] iv = new byte[16]; dis.readFully(iv);
        int origLen = dis.readInt();
        byte[] cipher = new byte[payLen - 20]; dis.readFully(cipher);

        Cipher c = Cipher.getInstance("AES/CBC/PKCS5Padding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(keys[0], "AES"), new IvParameterSpec(iv));
        return Arrays.copyOf(c.doFinal(cipher), origLen);
    }

    private byte[] hmac(byte[] key, byte[] data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    private String tryRead(File f) {
        if (!f.exists()) return null;
        try {
            FileInputStream fis = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            fis.read(buf); fis.close();
            return new String(decrypt(buf), "UTF-8");
        } catch (Exception e) { return null; }
    }

    private void writeFile(File f, byte[] data) throws Exception {
        FileOutputStream fos = new FileOutputStream(f);
        fos.write(data); fos.close();
    }
}
