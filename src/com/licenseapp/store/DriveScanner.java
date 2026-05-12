package com.licenseapp.store;

import javax.swing.filechooser.FileSystemView;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Lists local fixed drives and filters out removable / optical / floppy where possible.
 */
public final class DriveScanner {

    private DriveScanner() {}

    /** Human-readable list of fixed local drive roots (for diagnostics). */
    public static List<String> listFixedDrives() {
        List<String> out = new ArrayList<String>();
        for (File r : listLocalFixedRoots())
            out.add(r.getAbsolutePath());
        return out;
    }

    /**
     * Fixed local disk roots (best-effort: excludes removable, CD/DVD, floppy).
     * On non-Windows or if Swing is unavailable, falls back to all {@link File#listRoots()}.
     */
    public static List<File> listLocalFixedRoots() {
        List<File> out = new ArrayList<File>();
        try {
            FileSystemView fsv = FileSystemView.getFileSystemView();
            for (File root : File.listRoots()) {
                if (root == null) continue;
                if (!root.exists()) continue;
                if (!fsv.isDrive(root)) continue;
                if (fsv.isFloppyDrive(root)) continue;
                String desc = fsv.getSystemTypeDescription(root);
                if (desc != null) {
                    String d = desc.toLowerCase(Locale.US);
                    if (d.contains("removable")) continue;
                    if (d.contains("cd") || d.contains("dvd") || d.contains("bd-")) continue;
                    if (d.contains("network")) continue;
                }
                out.add(root);
            }
        } catch (Throwable t) {
            for (File root : File.listRoots()) {
                if (root != null && root.exists()) out.add(root);
            }
        }
        Collections.sort(out, new Comparator<File>() {
            public int compare(File a, File b) {
                return a.getAbsolutePath().compareToIgnoreCase(b.getAbsolutePath());
            }
        });
        return out;
    }

    public static boolean isCRoot(File root) {
        if (root == null) return false;
        String p = root.getAbsolutePath().toUpperCase(Locale.US);
        return p.startsWith("C:\\") || "C:\\".equals(p) || p.equals("C:/");
    }
}
