package com.licenseapp.guard;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Detects OS date rollback by tracking the last successful run date.
 * Each record is HMAC-protected so it cannot be silently edited.
 */
public class DateGuard {

    private static final String COMPANY   = "YourCompany";
    private static final String APP       = "YourApp";
    private static final String FILE_NAME = ".lastrun";
    private static final String DATE_FMT  = "yyyy-MM-dd";

    private final String deviceSerial;

    public DateGuard(String deviceSerial) {
        this.deviceSerial = deviceSerial;
    }

    /** Returns false if the OS date moved backward since the last run. */
    public boolean isDateValid() {
        String stored = loadLatestDate();
        if (stored == null) return true;
        try {
            SimpleDateFormat sdf = new SimpleDateFormat(DATE_FMT);
            return !stripTime(new Date()).before(sdf.parse(stored));
        } catch (Exception e) { return false; }
    }

    /** Call after every successful app launch. */
    public void recordSuccessfulRun() {
        String today = new SimpleDateFormat(DATE_FMT).format(stripTime(new Date()));
        for (File f : allLocations()) {
            try {
                f.getParentFile().mkdirs();
                PrintWriter pw = new PrintWriter(new FileWriter(f));
                pw.println(today);
                pw.println(computeHmac(today));
                pw.close();
                setHidden(f);
            } catch (Exception ignored) {}
        }
    }

    public void delete() {
        for (File f : allLocations()) if (f.exists()) f.delete();
    }

    // ── Private helpers ────────────────────────────────────────────────────────

    private String loadLatestDate() {
        Date latest = null; String latestStr = null;
        for (File f : allLocations()) {
            String d = tryRead(f);
            if (d == null) continue;
            try {
                Date parsed = new SimpleDateFormat(DATE_FMT).parse(d);
                if (latest == null || parsed.after(latest)) { latest = parsed; latestStr = d; }
            } catch (Exception ignored) {}
        }
        return latestStr;
    }

    private String tryRead(File f) {
        if (!f.exists()) return null;
        try {
            BufferedReader br = new BufferedReader(new FileReader(f));
            String date = br.readLine(); String mac = br.readLine(); br.close();
            if (date == null || mac == null) return null;
            date = date.trim(); mac = mac.trim();
            return computeHmac(date).equals(mac) ? date : null;
        } catch (Exception e) { return null; }
    }

    private String computeHmac(String date) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(deviceSerial.getBytes("UTF-8"), "HmacSHA256"));
        byte[] raw = mac.doFinal((deviceSerial + "|" + date).getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (byte b : raw) sb.append(String.format("%02x", b & 0xFF));
        return sb.toString();
    }

    private List<File> allLocations() {
        List<File> l = new ArrayList<File>();
        l.add(new File("C:\\ProgramData\\YourCompany\\YourApp", FILE_NAME));
        l.add(new File("C:\\Users\\Public\\YourCompany\\YourApp", FILE_NAME));
        File[] roots = File.listRoots();
        if (roots != null)
            for (File r : roots)
                if (!r.getAbsolutePath().toLowerCase().startsWith("c"))
                    l.add(new File(r.getAbsolutePath() + ".YourCompany\\YourApp", FILE_NAME));
        return l;
    }

    private void setHidden(File f) {
        try { Runtime.getRuntime().exec(new String[]{"attrib", "+H", "+S", f.getAbsolutePath()}); }
        catch (Exception ignored) {}
    }

    private Date stripTime(Date d) {
        Calendar c = Calendar.getInstance(); c.setTime(d);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND,      0); c.set(Calendar.MILLISECOND, 0);
        return c.getTime();
    }
}
