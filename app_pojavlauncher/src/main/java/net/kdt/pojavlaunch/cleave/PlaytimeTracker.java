package net.kdt.pojavlaunch.cleave;

import android.content.Context;
import android.content.SharedPreferences;

import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Playtime tracker for CLEAVE Launcher.
 *
 * <p>A session is opened when the in-game activity resumes and closed when it is
 * destroyed. Everything is written to
 * {@code <data>/cleave/playtime.json} inside a small JSON document:
 *
 * <pre>
 * {
 *   "active":  { "instance": "...", "version": "...", "start": 1712000000000 },
 *   "sessions": [ { "instance": "...", "version": "...", "start": ..., "end": ..., "duration": ... } ]
 * }
 * </pre>
 *
 * <p>The store is intentionally append-only and capped at {@link #MAX_SESSIONS}
 * entries so it can never grow unbounded on a low-storage device. Every method is
 * defensive: a corrupt or unreadable file simply yields zeroed statistics instead
 * of crashing the launcher.
 */
public final class PlaytimeTracker {

    private static final String PREFS = "cleave_playtime";
    private static final String KEY_ACTIVE_START = "active_start";
    private static final String KEY_ACTIVE_INSTANCE = "active_instance";
    private static final String KEY_ACTIVE_VERSION = "active_version";

    private static final int MAX_SESSIONS = 300;
    /** A session left open for longer than this is treated as a crash, not playtime. */
    private static final long MAX_SANE_SESSION_MS = 12L * 60L * 60L * 1000L;

    private PlaytimeTracker() {}

    // ── storage ────────────────────────────────────────────────────────────

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static File storeFile() {
        File dir = new File(Tools.DIR_DATA, "cleave");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "playtime.json");
    }

    private static synchronized JSONObject loadDocument() {
        try {
            File f = storeFile();
            if (!f.isFile()) return emptyDocument();
            JSONObject root = new JSONObject(Tools.read(f));
            if (!root.has("sessions")) root.put("sessions", new JSONArray());
            return root;
        } catch (Throwable t) {
            return emptyDocument();
        }
    }

    private static JSONObject emptyDocument() {
        JSONObject root = new JSONObject();
        try {
            root.put("sessions", new JSONArray());
        } catch (Throwable ignored) {}
        return root;
    }

    private static void saveDocument(JSONObject root) {
        try {
            Tools.write(storeFile().getAbsolutePath(), root.toString());
        } catch (Throwable ignored) {
            // Statistics are nice-to-have; never let a write failure reach the UI.
        }
    }

    // ── session lifecycle ─────────────────────────────────────────────────

    /**
     * Opens a session. Safe to call repeatedly (for example on every resume) — an
     * already-open session is left untouched so backgrounding does not split playtime.
     */
    public static synchronized void startSession(Context context, String instanceName, String version) {
        try {
            SharedPreferences p = prefs(context);
            if (p.getLong(KEY_ACTIVE_START, 0L) != 0L) return; // already tracking

            String instance = instanceName == null || instanceName.trim().isEmpty()
                    ? resolveActiveInstanceName() : instanceName;
            String ver = version == null ? "" : version;

            p.edit()
                    .putLong(KEY_ACTIVE_START, System.currentTimeMillis())
                    .putString(KEY_ACTIVE_INSTANCE, instance)
                    .putString(KEY_ACTIVE_VERSION, ver)
                    .apply();
        } catch (Throwable ignored) {}
    }

    /** Closes the open session and appends it to the history. No-op when none is open. */
    public static synchronized void endSession(Context context) {
        try {
            SharedPreferences p = prefs(context);
            long start = p.getLong(KEY_ACTIVE_START, 0L);
            if (start == 0L) return;
            String instance = p.getString(KEY_ACTIVE_INSTANCE, "");
            String version = p.getString(KEY_ACTIVE_VERSION, "");

            p.edit()
                    .remove(KEY_ACTIVE_START)
                    .remove(KEY_ACTIVE_INSTANCE)
                    .remove(KEY_ACTIVE_VERSION)
                    .apply();

            long now = System.currentTimeMillis();
            long duration = now - start;
            // Guard against clock changes and against sessions that were left open
            // because the process was killed from the recent-apps list.
            if (duration <= 0L || duration > MAX_SANE_SESSION_MS) return;

            JSONObject root = loadDocument();
            JSONArray sessions = root.optJSONArray("sessions");
            if (sessions == null) {
                sessions = new JSONArray();
                root.put("sessions", sessions);
            }
            JSONObject entry = new JSONObject();
            entry.put("instance", instance == null ? "" : instance);
            entry.put("version", version == null ? "" : version);
            entry.put("start", start);
            entry.put("end", now);
            entry.put("duration", duration);
            sessions.put(entry);

            // Keep only the newest MAX_SESSIONS entries.
            if (sessions.length() > MAX_SESSIONS) {
                JSONArray trimmed = new JSONArray();
                int from = sessions.length() - MAX_SESSIONS;
                for (int i = from; i < sessions.length(); i++) trimmed.put(sessions.opt(i));
                root.put("sessions", trimmed);
            }
            saveDocument(root);
        } catch (Throwable ignored) {}
    }

    /** True while a session is open (used by the dashboard). */
    public static boolean isTracking(Context context) {
        try {
            return prefs(context).getLong(KEY_ACTIVE_START, 0L) != 0L;
        } catch (Throwable t) {
            return false;
        }
    }

    // ── queries ───────────────────────────────────────────────────────────

    public static JSONArray sessions() {
        JSONArray all = loadDocument().optJSONArray("sessions");
        return all == null ? new JSONArray() : all;
    }

    public static long totalMillis() {
        long total = 0L;
        JSONArray all = sessions();
        for (int i = 0; i < all.length(); i++) {
            total += all.optJSONObject(i) == null ? 0L : all.optJSONObject(i).optLong("duration", 0L);
        }
        return total;
    }

    public static long sessionCount() {
        return sessions().length();
    }

    /** Total tracked time for one instance name (case-insensitive match). */
    public static long millisForInstance(String instance) {
        if (instance == null) return 0L;
        long total = 0L;
        JSONArray all = sessions();
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            if (instance.equalsIgnoreCase(o.optString("instance", ""))) {
                total += o.optLong("duration", 0L);
            }
        }
        return total;
    }

    /** Total tracked time for one Minecraft version string. */
    public static long millisForVersion(String version) {
        if (version == null || version.isEmpty()) return 0L;
        long total = 0L;
        JSONArray all = sessions();
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            if (version.equalsIgnoreCase(o.optString("version", ""))) {
                total += o.optLong("duration", 0L);
            }
        }
        return total;
    }

    /** Timestamp of the most recent finished session, or 0 when there is none. */
    public static long lastPlayedMillis() {
        JSONArray all = sessions();
        long newest = 0L;
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            newest = Math.max(newest, o.optLong("end", 0L));
        }
        return newest;
    }

    /** Human-readable duration, e.g. "3h 12m" or "45m" or "38s". */
    public static String formatDuration(long millis) {
        if (millis <= 0L) return "0m";
        long totalMinutes = millis / 60000L;
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;
        if (hours > 0L) return hours + "h " + minutes + "m";
        if (totalMinutes > 0L) return totalMinutes + "m";
        return Math.max(1L, millis / 1000L) + "s";
    }

    public static String formatDate(long millis) {
        if (millis <= 0L) return "Never";
        try {
            return new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.US).format(new Date(millis));
        } catch (Throwable t) {
            return "—";
        }
    }

    /** Wipes all statistics. Used by the dashboard's "Reset" action. */
    public static synchronized void clearAll(Context context) {
        try {
            prefs(context).edit().clear().apply();
            File f = storeFile();
            if (f.isFile()) f.delete();
        } catch (Throwable ignored) {}
    }

    // ── internal ──────────────────────────────────────────────────────────

    /** Resolves the display name of the instance that is currently selected. */
    private static String resolveActiveInstanceName() {
        try {
            SharedPreferences p = LauncherPreferences.DEFAULT_PREF;
            if (p == null || LauncherProfiles.mainProfileJson == null) return "default";
            String key = p.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, "");
            MinecraftProfile profile = LauncherProfiles.mainProfileJson.profiles.get(key);
            if (profile != null && profile.name != null && !profile.name.isEmpty()) return profile.name;
            return key == null || key.isEmpty() ? "default" : key;
        } catch (Throwable t) {
            return "default";
        }
    }

    /** The Minecraft version of the currently selected instance, for per-version stats. */
    public static String resolveActiveVersion() {
        try {
            SharedPreferences p = LauncherPreferences.DEFAULT_PREF;
            if (p == null || LauncherProfiles.mainProfileJson == null) return "";
            String key = p.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, "");
            MinecraftProfile profile = LauncherProfiles.mainProfileJson.profiles.get(key);
            return profile == null || profile.lastVersionId == null ? "" : profile.lastVersionId;
        } catch (Throwable t) {
            return "";
        }
    }
}
