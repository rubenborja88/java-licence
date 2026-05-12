package com.licenseapp;

import com.licenseapp.store.LicenseStore;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.DosFileAttributeView;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Removes company data folders {@link LicenseStore#companyDotFolderRoots()} may target
 * (including {@code %LOCALAPPDATA%\YourCompany} and {@code .YourCompany}). No arguments.
 */
public class LicenseCleanup {

    public static void main(String[] args) {
        Set<String> seen = new LinkedHashSet<String>();
        List<String> removed = new ArrayList<String>();
        List<String> failed = new ArrayList<String>();

        for (File root : LicenseStore.companyDotFolderRoots()) {
            if (root == null) continue;
            String abs = root.getAbsolutePath();
            if (!seen.add(abs)) continue;
            if (!root.exists()) continue;
            if (deleteTree(root.toPath())) removed.add(abs);
            else failed.add(abs);
        }

        if (removed.isEmpty() && failed.isEmpty()) {
            System.out.println("No company data folders found at known locations.");
            return;
        }
        for (String p : removed) System.out.println("Removed: " + p);
        for (String p : failed) {
            System.err.println("Could not remove: " + p);
            System.err.println("  Close programs using that folder or Explorer inside it, then run again.");
        }
    }

    private static void clearDosLocks(Path p) {
        try {
            DosFileAttributeView v = Files.getFileAttributeView(p, DosFileAttributeView.class);
            if (v != null) {
                v.setReadOnly(false);
                v.setHidden(false);
                v.setSystem(false);
            }
        } catch (Exception ignored) {}
        try {
            File f = p.toFile();
            f.setWritable(true, false);
        } catch (Exception ignored) {}
    }

    private static boolean deleteTree(final Path root) {
        if (!Files.exists(root)) return true;
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    clearDosLocks(file);
                    Files.delete(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) throws IOException {
                    if (exc != null) throw exc;
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                    if (exc != null) throw exc;
                    clearDosLocks(dir);
                    Files.delete(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
