package net.kdt.pojavlaunch.cleave;

import net.kdt.pojavlaunch.Tools;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Backup and restore for CLEAVE Launcher.
 *
 * <p>Backups are plain ZIP archives written to
 * {@code <data>/cleave/backups/cleave-backup-YYYYMMDD-HHmmss.zip}. Each archive
 * stores files relative to the game directory so a restore is simply "unpack
 * into the game directory".
 *
 * <p>Two rules are enforced deliberately:
 * <ul>
 *   <li>A backup never contains the account folder — tokens must not end up in a
 *       file the user might share.</li>
 *   <li>A restore never deletes anything. It only adds or replaces the entries
 *       that exist inside the archive, and every extracted path is validated so a
 *       malicious archive cannot escape the game directory (ZipSlip).</li>
 * </ul>
 */
public final class BackupManager {

    /** Selectable content groups. */
    public static final String GROUP_WORLDS = "worlds";
    public static final String GROUP_CONFIGS = "configs";
    public static final String GROUP_PROFILES = "profiles";
    public static final String GROUP_INSTANCES = "instances";
    public static final String GROUP_RESOURCEPACKS = "resourcepacks";

    /**
     * Absolute or game-relative paths captured by each group.
     * Order matters only for readability of the log.
     */
    private static String[] pathsFor(String group) {
        switch (group) {
            case GROUP_WORLDS:
                return new String[]{"saves"};
            case GROUP_CONFIGS:
                return new String[]{"config", "options.txt", "servers.dat", "usercache.json"};
            case GROUP_PROFILES:
                return new String[]{"launcher_profiles.json"};
            case GROUP_INSTANCES:
                return new String[]{"custom_instances"};
            case GROUP_RESOURCEPACKS:
                return new String[]{"resourcepacks", "shaderpacks"};
            default:
                return new String[0];
        }
    }

    public static File backupsDir() {
        File dir = new File(new File(Tools.DIR_DATA, "cleave"), "backups");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public interface Progress {
        void onProgress(String currentPath);
    }

    // ── create ────────────────────────────────────────────────────────────

    /**
     * Creates a backup archive containing the requested groups.
     *
     * @return the created file, or {@code null} when nothing was captured.
     */
    public static File createBackup(List<String> groups, Progress progress) throws IOException {
        File gameDir = new File(Tools.DIR_GAME_HOME);
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        File out = new File(backupsDir(), "cleave-backup-" + stamp + ".zip");

        int written = 0;
        try (ZipOutputStream zos = new ZipOutputStream(
                new BufferedOutputStream(new FileOutputStream(out)))) {
            for (String group : groups) {
                for (String rel : pathsFor(group)) {
                    File target = new File(gameDir, rel);
                    if (!target.exists()) continue;
                    written += zipTree(zos, target, rel, progress);
                }
            }
            // Marker so a restore can tell a CLEAVE backup from any random zip.
            zos.putNextEntry(new ZipEntry("cleave-backup.json"));
            String meta = "{\"format\":1,\"app\":\"CLEAVE Launcher\","
                    + "\"created\":" + System.currentTimeMillis() + ","
                    + "\"groups\":\"" + join(groups) + "\"}";
            zos.write(meta.getBytes("UTF-8"));
            zos.closeEntry();
        }

        if (written == 0) {
            // Nothing matched on disk — do not leave an empty archive behind.
            out.delete();
            return null;
        }
        return out;
    }

    private static int zipTree(ZipOutputStream zos, File file, String entryRoot, Progress progress)
            throws IOException {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children == null) return 0;
            int count = 0;
            for (File child : children) {
                // Skip the game's own logs/caches: large, useless in a restore.
                String name = child.getName();
                if ("logs".equals(name) || "crash-reports".equals(name) || "debug".equals(name)) {
                    continue;
                }
                count += zipTree(zos, child, entryRoot + "/" + name, progress);
            }
            return count;
        }
        if (!file.isFile()) return 0;
        if (progress != null) progress.onProgress(entryRoot);
        zos.putNextEntry(new ZipEntry(entryRoot));
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
        }
        zos.closeEntry();
        return 1;
    }

    private static String join(List<String> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(values.get(i));
        }
        return sb.toString();
    }

    // ── list / delete ─────────────────────────────────────────────────────

    public static List<File> listBackups() {
        List<File> result = new ArrayList<>();
        File[] files = backupsDir().listFiles(f -> f.isFile() && f.getName().endsWith(".zip"));
        if (files == null) return result;
        for (File f : files) result.add(f);
        // Newest first.
        result.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return result;
    }

    public static boolean delete(File backup) {
        return backup != null && backup.isFile() && backup.delete();
    }

    public static String describe(File backup) {
        if (backup == null) return "—";
        long kb = Math.max(1L, backup.length() / 1024L);
        String size = kb >= 1024L
                ? String.format(Locale.US, "%.1f MB", kb / 1024f)
                : kb + " KB";
        return new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.US).format(new Date(backup.lastModified()))
                + "  •  " + size;
    }

    // ── restore ───────────────────────────────────────────────────────────

    /** Result of a restore, so the caller can report exactly what happened. */
    public static final class RestoreResult {
        public int entries;
        public int skipped;
        public boolean recognisedBackup;
    }

    /**
     * Extracts a backup into the game directory. Existing files are replaced only
     * when they are part of the archive; nothing else is touched.
     */
    public static RestoreResult restore(File backup, Progress progress) throws IOException {
        RestoreResult result = new RestoreResult();
        File gameDir = new File(Tools.DIR_GAME_HOME);
        String canonicalRoot = gameDir.getCanonicalPath();

        try (ZipInputStream zis = new ZipInputStream(
                new BufferedInputStream(new FileInputStream(backup)))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if (name == null || name.isEmpty()) continue;
                if ("cleave-backup.json".equals(name)) {
                    result.recognisedBackup = true;
                    continue;
                }
                File target = new File(gameDir, name);
                // ZipSlip guard: the resolved path must stay inside the game dir.
                String canonicalTarget = target.getCanonicalPath();
                if (!canonicalTarget.equals(canonicalRoot)
                        && !canonicalTarget.startsWith(canonicalRoot + File.separator)) {
                    result.skipped++;
                    continue;
                }
                if (entry.isDirectory()) {
                    target.mkdirs();
                    continue;
                }
                File parent = target.getParentFile();
                if (parent != null) parent.mkdirs();
                if (progress != null) progress.onProgress(name);
                try (FileOutputStream fos = new FileOutputStream(target)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = zis.read(buf)) > 0) fos.write(buf, 0, n);
                }
                result.entries++;
            }
        }
        return result;
    }

    /** True when the archive carries the CLEAVE marker file. */
    public static boolean isCleaveBackup(File backup) {
        if (backup == null || !backup.isFile()) return false;
        try (ZipInputStream zis = new ZipInputStream(
                new BufferedInputStream(new FileInputStream(backup)))) {
            ZipEntry entry;
            int guard = 0;
            while ((entry = zis.getNextEntry()) != null && guard++ < 4096) {
                if ("cleave-backup.json".equals(entry.getName())) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }
}
