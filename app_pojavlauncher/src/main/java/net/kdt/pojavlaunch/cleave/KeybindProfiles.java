package net.kdt.pojavlaunch.cleave;

import net.kdt.pojavlaunch.Tools;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Named keybind (control layout) profiles.
 *
 * <p>The launcher's control layout lives in
 * {@code <game home>/controlmap/default.json}. This helper snapshots that file
 * into {@code <data>/cleave/keybinds/<name>.json} so a user can keep, for
 * example, a "Bedwars" and a "Survival" layout and switch between them.
 *
 * <p>Applying a profile always writes a timestamped safety copy of the layout it
 * replaces. Nothing is overwritten without the caller explicitly confirming, and
 * a corrupt profile is rejected before the live layout is touched.
 */
public final class KeybindProfiles {

    private KeybindProfiles() {}

    public static File profilesDir() {
        File dir = new File(new File(Tools.DIR_DATA, "cleave"), "keybinds");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private static File liveLayout() {
        return new File(Tools.CTRLDEF_FILE);
    }

    // ── list ──────────────────────────────────────────────────────────────

    public static List<String> listNames() {
        List<String> names = new ArrayList<>();
        File[] files = profilesDir().listFiles(f -> f.isFile() && f.getName().endsWith(".json"));
        if (files == null) return names;
        for (File f : files) {
            String n = f.getName();
            names.add(n.substring(0, n.length() - ".json".length()));
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public static File fileFor(String name) {
        return new File(profilesDir(), sanitize(name) + ".json");
    }

    // ── save / apply ──────────────────────────────────────────────────────

    /** Snapshot the current control layout as {@code name}. Existing profile is replaced. */
    public static void saveCurrent(String name) throws IOException {
        File live = liveLayout();
        if (!live.isFile()) throw new IOException("No control layout found yet. Open the launcher once first.");
        copy(live, fileFor(name));
    }

    /**
     * Applies a saved profile to the live control layout.
     *
     * @return the safety copy that was written before the switch.
     */
    public static File apply(String name) throws IOException {
        File profile = fileFor(name);
        if (!profile.isFile()) throw new IOException("Profile not found: " + name);

        // Validate before touching the live layout: a truncated JSON would make the
        // control editor fail to open and the user would lose their controls.
        String content = Tools.read(profile);
        if (content == null || content.trim().isEmpty() || !content.trim().startsWith("{")) {
            throw new IOException("That profile is not a valid control layout.");
        }

        File live = liveLayout();
        File safety = null;
        if (live.isFile()) {
            String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
                    .format(new java.util.Date());
            safety = new File(profilesDir(), "_before-" + sanitize(name) + "-" + stamp + ".json");
            copy(live, safety);
        }
        File parent = live.getParentFile();
        if (parent != null) parent.mkdirs();
        Tools.write(live.getAbsolutePath(), content);
        return safety;
    }

    /** Restores the live layout from a safety copy produced by {@link #apply(String)}. */
    public static void restoreSafetyCopy(File safety) throws IOException {
        if (safety == null || !safety.isFile()) throw new IOException("Safety copy is gone");
        copy(safety, liveLayout());
    }

    // ── manage ────────────────────────────────────────────────────────────

    public static void rename(String from, String to) throws IOException {
        File source = fileFor(from);
        File target = fileFor(to);
        if (!source.isFile()) throw new IOException("Profile not found: " + from);
        if (target.exists()) throw new IOException("A profile named \"" + to + "\" already exists");
        if (!source.renameTo(target)) {
            copy(source, target);
            source.delete();
        }
    }

    public static void duplicate(String from, String to) throws IOException {
        File source = fileFor(from);
        File target = fileFor(to);
        if (!source.isFile()) throw new IOException("Profile not found: " + from);
        if (target.exists()) throw new IOException("A profile named \"" + to + "\" already exists");
        copy(source, target);
    }

    public static void delete(String name) {
        File f = fileFor(name);
        if (f.isFile()) f.delete();
    }

    /** Copies a profile into the shared/exports folder and returns the exported file. */
    public static File exportTo(String name) throws IOException {
        File source = fileFor(name);
        if (!source.isFile()) throw new IOException("Profile not found: " + name);
        File exports = new File(new File(Tools.DIR_DATA, "cleave"), "exports");
        if (!exports.exists()) exports.mkdirs();
        File out = new File(exports, sanitize(name) + ".cleavekeys.json");
        copy(source, out);
        return out;
    }

    /** Imports a layout file chosen by the user (SAF copy) under {@code name}. */
    public static void importFrom(File source, String name) throws IOException {
        if (source == null || !source.isFile()) throw new IOException("Nothing to import");
        String content = Tools.read(source);
        if (content == null || !content.trim().startsWith("{")) {
            throw new IOException("That file is not a CLEAVE keybind profile.");
        }
        File target = fileFor(name);
        Tools.write(target.getAbsolutePath(), content);
    }

    // ── helpers ───────────────────────────────────────────────────────────

    private static void copy(File from, File to) throws IOException {
        File parent = to.getParentFile();
        if (parent != null) parent.mkdirs();
        try (FileInputStream in = new FileInputStream(from);
             FileOutputStream out = new FileOutputStream(to)) {
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    private static String sanitize(String name) {
        String cleaned = name == null ? "" : name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (cleaned.isEmpty()) cleaned = "profile";
        return cleaned.length() > 48 ? cleaned.substring(0, 48).trim() : cleaned;
    }
}
