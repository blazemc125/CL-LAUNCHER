package net.kdt.pojavlaunch.cleave;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads the bundled {@code assets/changelog.json} so the launcher can show its own
 * release history without any network call.
 *
 * <p>The asset is generated from the repository CHANGELOG, so it is always
 * available offline and cannot be spoofed by a third party.
 */
public final class ChangelogStore {

    public static final class Entry {
        public String version;
        public String date;
        public List<String> items = new ArrayList<>();
    }

    private ChangelogStore() {}

    public static List<Entry> load(Context context) {
        List<Entry> entries = new ArrayList<>();
        try (InputStream in = context.getAssets().open("changelog.json")) {
            byte[] buf = new byte[8192];
            StringBuilder sb = new StringBuilder();
            int n;
            while ((n = in.read(buf)) > 0) sb.append(new String(buf, 0, n, "UTF-8"));
            JSONObject root = new JSONObject(sb.toString());
            JSONArray versions = root.optJSONArray("versions");
            if (versions == null) return entries;
            for (int i = 0; i < versions.length(); i++) {
                JSONObject o = versions.optJSONObject(i);
                if (o == null) continue;
                Entry entry = new Entry();
                entry.version = o.optString("version", "");
                entry.date = o.optString("date", "");
                JSONArray items = o.optJSONArray("items");
                if (items != null) {
                    for (int j = 0; j < items.length(); j++) {
                        String s = items.optString(j, "");
                        if (!s.isEmpty()) entry.items.add(s);
                    }
                }
                entries.add(entry);
            }
        } catch (Throwable ignored) {
            // Missing/unreadable asset just means "no changelog", never a crash.
        }
        return entries;
    }

    /** Plain-text rendering used by the dialog and the share/copy action. */
    public static String toPlainText(List<Entry> entries) {
        StringBuilder sb = new StringBuilder();
        for (Entry e : entries) {
            sb.append("v").append(e.version);
            if (!e.date.isEmpty()) sb.append("  ·  ").append(e.date);
            sb.append('\n');
            for (String item : e.items) sb.append("• ").append(item).append('\n');
            sb.append('\n');
        }
        return sb.toString().trim();
    }
}
