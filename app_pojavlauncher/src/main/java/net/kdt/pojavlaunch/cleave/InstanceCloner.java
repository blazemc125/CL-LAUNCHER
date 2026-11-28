package net.kdt.pojavlaunch.cleave;

import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Duplicates an existing instance (modpack or custom profile).
 *
 * <p>The clone gets its own directory under {@code custom_instances/} and its own
 * entry in {@code launcher_profiles.json}, so the original is never modified.
 * Regenerable caches (logs, crash reports, temp folders) are skipped to keep the
 * copy fast and small on low-end devices.
 */
public final class InstanceCloner {

    /** Directories that are never worth copying. */
    private static final List<String> SKIP = Arrays.asList(
            "logs", "crash-reports", "debug", ".cache", "temp", "tmp");

    private InstanceCloner() {}

    public static final class Result {
        public String profileKey;
        public String profileName;
        public File directory;
        public long bytesCopied;
        public int filesCopied;
    }

    public interface Progress {
        void onProgress(String relativePath);
    }

    /** Lists profiles that actually have a browsable directory. */
    public static List<String> cloneableProfileKeys() {
        List<String> keys = new ArrayList<>();
        if (LauncherProfiles.mainProfileJson == null) return keys;
        for (String key : LauncherProfiles.mainProfileJson.profiles.keySet()) {
            MinecraftProfile p = LauncherProfiles.mainProfileJson.profiles.get(key);
            if (p != null && p.name != null && !p.name.isEmpty()) keys.add(key);
        }
        return keys;
    }

    public static String displayNameForKey(String key) {
        try {
            MinecraftProfile p = LauncherProfiles.mainProfileJson.profiles.get(key);
            return p == null || p.name == null ? key : p.name;
        } catch (Throwable t) {
            return key;
        }
    }

    /**
     * Clones the instance behind {@code sourceKey}.
     *
     * @param customName name for the copy; falls back to "&lt;original&gt; Copy".
     */
    public static Result clone(String sourceKey, String customName, Progress progress) throws IOException {
        if (LauncherProfiles.mainProfileJson == null) throw new IOException("Profiles are not loaded");
        MinecraftProfile source = LauncherProfiles.mainProfileJson.profiles.get(sourceKey);
        if (source == null) throw new IOException("That instance no longer exists");

        String baseName = source.name == null || source.name.isEmpty() ? "Instance" : source.name;
        String newName = customName == null || customName.trim().isEmpty()
                ? baseName + " Copy" : customName.trim();

        File instancesRoot = new File(Tools.DIR_GAME_NEW, "custom_instances");
        if (!instancesRoot.exists()) instancesRoot.mkdirs();

        String folder = sanitize(newName);
        File dest = uniqueDir(instancesRoot, folder);

        Result result = new Result();
        result.directory = dest;
        result.profileName = newName;

        // 1) Copy the content.
        File sourceDir = resolveGameDir(source);
        if (sourceDir != null && sourceDir.isDirectory() && !sourceDir.equals(dest)) {
            copyTree(sourceDir, dest, "", result, progress);
        } else {
            // Vanilla-style profile with no dedicated folder: give the clone an
            // empty instance directory so it can still diverge from the original.
            dest.mkdirs();
        }

        // 2) Register the clone as its own profile.
        MinecraftProfile clone = new MinecraftProfile();
        clone.name = newName;
        clone.type = source.type == null ? "custom" : source.type;
        clone.icon = source.icon;
        clone.lastVersionId = source.lastVersionId;
        clone.javaDir = source.javaDir;
        clone.javaArgs = source.javaArgs;
        clone.logConfig = source.logConfig;
        clone.logConfigIsXML = source.logConfigIsXML;
        clone.pojavRendererName = source.pojavRendererName;
        clone.controlFile = source.controlFile;
        clone.resolution = source.resolution;
        clone.background = source.background;
        String now = isoNow();
        clone.created = now;
        clone.lastUsed = now;
        // Always use a relative path: the game directory is re-rooted per device.
        clone.gameDir = "./custom_instances/" + dest.getName();

        String key = UUID.randomUUID().toString();
        LauncherProfiles.mainProfileJson.profiles.put(key, clone);
        LauncherProfiles.write();

        result.profileKey = key;
        return result;
    }

    private static String isoNow() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
                .format(new java.util.Date());
    }

    /** Resolves a profile's game directory to an absolute file (never returns a sibling). */
    private static File resolveGameDir(MinecraftProfile profile) {
        try {
            if (profile.gameDir == null || profile.gameDir.isEmpty()) return null;
            File f = new File(profile.gameDir);
            if (!f.isAbsolute()) f = new File(Tools.DIR_GAME_NEW, profile.gameDir);
            return f.getCanonicalFile();
        } catch (Throwable t) {
            return null;
        }
    }

    private static void copyTree(File src, File dst, String rel, Result result, Progress progress)
            throws IOException {
        if (!dst.exists() && !dst.mkdirs()) throw new IOException("Cannot create " + dst.getName());
        File[] children = src.listFiles();
        if (children == null) return;
        for (File child : children) {
            String name = child.getName();
            String childRel = rel.isEmpty() ? name : rel + "/" + name;
            if (child.isDirectory()) {
                if (SKIP.contains(name.toLowerCase(java.util.Locale.US))) continue;
                copyTree(child, new File(dst, name), childRel, result, progress);
            } else if (child.isFile()) {
                if (progress != null) progress.onProgress(childRel);
                try (FileInputStream in = new FileInputStream(child);
                     FileOutputStream out = new FileOutputStream(new File(dst, name))) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                result.bytesCopied += child.length();
                result.filesCopied++;
            }
        }
    }

    private static File uniqueDir(File root, String base) {
        File candidate = new File(root, base);
        int i = 2;
        while (candidate.exists()) {
            candidate = new File(root, base + "-" + i);
            i++;
        }
        return candidate;
    }

    private static String sanitize(String name) {
        String cleaned = name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (cleaned.isEmpty()) cleaned = "instance";
        return cleaned.length() > 48 ? cleaned.substring(0, 48).trim() : cleaned;
    }
}
