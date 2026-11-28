package net.kdt.pojavlaunch.cleave;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import net.kdt.pojavlaunch.CsLinks;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * CLEAVE Tools — the single home for the advanced, non-destructive utilities:
 * playtime statistics, quick repair, instance cloning, backups, keybind profiles
 * and the offline changelog.
 *
 * <p>The UI is built in code on purpose: it keeps the screen consistent with the
 * launcher's dark/graphite palette without adding layout files, and it stays cheap
 * to inflate on low-end devices (one ScrollView, a handful of TextViews).
 */
public class CleaveToolsFragment extends Fragment {

    private static final String BG_CARD = "#121218";
    private static final String BG_PAGE = "#0B0B0E";
    private static final String ACCENT = "#00B0FF";
    private static final String TEXT_PRIMARY = "#F5F7FA";
    private static final String TEXT_SECONDARY = "#9AA3AF";

    public CleaveToolsFragment() {
        super();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull android.view.LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        Context context = inflater.getContext();
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(Color.parseColor(BG_PAGE));
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(context, 18);
        root.setPadding(pad, dp(context, 16), pad, dp(context, 32));
        scroll.addView(root);

        addHeader(context, root, "CLEAVE TOOLS",
                "Utilities for your instances, saves and controls. Nothing here changes your worlds unless you ask it to.");

        addCard(context, root, "Playtime statistics",
                "Total time, time per instance and per version, last played and recent sessions.",
                v -> showPlaytime());

        addCard(context, root, "Quick Repair",
                "Checks installed versions and libraries for missing or damaged files. Never touches worlds or screenshots.",
                v -> runScan());

        addCard(context, root, "Clone instance",
                "Duplicate an instance with its mods, configs and resource packs. The original is left untouched.",
                v -> showCloneDialog());

        addCard(context, root, "Backups",
                "Create, restore and delete backups of worlds, configs, profiles and resource packs.",
                v -> showBackupDialog());

        addCard(context, root, "Keybind profiles",
                "Save and switch control layouts. The current layout is copied before every switch.",
                v -> showKeybindDialog());

        addCard(context, root, "Discord account",
                "Link your Discord identity for community features. Never used for Minecraft login.",
                v -> showDiscord());

        addCard(context, root, "What's new",
                "Offline release history for CLEAVE Launcher.",
                v -> showChangelog());

        return scroll;
    }

    // ── playtime ──────────────────────────────────────────────────────────

    private void showPlaytime() {
        long total = PlaytimeTracker.totalMillis();
        long sessions = PlaytimeTracker.sessionCount();
        long last = PlaytimeTracker.lastPlayedMillis();

        StringBuilder sb = new StringBuilder();
        sb.append("Total playtime: ").append(PlaytimeTracker.formatDuration(total)).append('\n');
        sb.append("Sessions tracked: ").append(sessions).append('\n');
        sb.append("Last played: ").append(PlaytimeTracker.formatDate(last)).append("\n\n");

        // Per-instance breakdown, highest first.
        List<String[]> perInstance = new ArrayList<>();
        JSONArray all = PlaytimeTracker.sessions();
        List<String> seen = new ArrayList<>();
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            String inst = o.optString("instance", "");
            if (inst.isEmpty() || seen.contains(inst)) continue;
            seen.add(inst);
            perInstance.add(new String[]{inst, String.valueOf(PlaytimeTracker.millisForInstance(inst))});
        }
        perInstance.sort((a, b) -> Long.compare(Long.parseLong(b[1]), Long.parseLong(a[1])));
        if (!perInstance.isEmpty()) {
            sb.append("By instance\n");
            int limit = Math.min(perInstance.size(), 8);
            for (int i = 0; i < limit; i++) {
                sb.append("  • ").append(perInstance.get(i)[0]).append(" — ")
                        .append(PlaytimeTracker.formatDuration(Long.parseLong(perInstance.get(i)[1])))
                        .append('\n');
            }
            sb.append('\n');
        }

        if (all.length() > 0) {
            sb.append("Recent sessions\n");
            int shown = 0;
            for (int i = all.length() - 1; i >= 0 && shown < 5; i--, shown++) {
                JSONObject o = all.optJSONObject(i);
                if (o == null) continue;
                sb.append("  • ").append(PlaytimeTracker.formatDate(o.optLong("end", 0L)))
                        .append(" — ").append(PlaytimeTracker.formatDuration(o.optLong("duration", 0L)))
                        .append(" (").append(o.optString("instance", "—")).append(")\n");
            }
        } else {
            sb.append("No sessions recorded yet. Play once and your time appears here.");
        }

        new AlertDialog.Builder(requireContext())
                .setTitle("Playtime")
                .setMessage(sb.toString().trim())
                .setPositiveButton("Close", null)
                .setNeutralButton("Reset", (d, w) -> confirmResetPlaytime())
                .show();
    }

    private void confirmResetPlaytime() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Reset playtime?")
                .setMessage("This deletes all recorded playtime statistics. Your worlds and instances are not affected.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset", (d, w) -> {
                    PlaytimeTracker.clearAll(requireContext());
                    toast("Playtime statistics cleared");
                })
                .show();
    }

    // ── quick repair ──────────────────────────────────────────────────────

    private void runScan() {
        toast("Checking game files…");
        new Thread(() -> {
            final QuickRepair.Report report = QuickRepair.scan();
            Tools.runOnUiThread(() -> {
                if (!isAdded()) return;
                showRepairReport(report);
            });
        }, "cleave-repair-scan").start();
    }

    private void showRepairReport(QuickRepair.Report report) {
        StringBuilder sb = new StringBuilder();
        sb.append("Versions checked: ").append(report.versionsChecked).append('\n');
        sb.append("Files inspected: ").append(report.filesChecked).append("\n\n");

        if (report.isHealthy()) {
            sb.append("Everything looks healthy. No missing or damaged game files were found.");
            new AlertDialog.Builder(requireContext())
                    .setTitle("Quick Repair")
                    .setMessage(sb.toString())
                    .setPositiveButton("Close", null)
                    .show();
            return;
        }

        int shown = 0;
        for (QuickRepair.Issue issue : report.issues) {
            if (shown++ >= 12) {
                sb.append("…and ").append(report.issues.size() - 12).append(" more\n");
                break;
            }
            sb.append("• ").append(QuickRepair.titleFor(issue.kind))
                    .append(" (").append(issue.version).append(")\n   ")
                    .append(issue.path).append('\n');
        }

        int repairable = report.repairableCount();
        sb.append("\nDamaged files that can be removed now: ").append(repairable);
        sb.append("\nMissing files are re-downloaded automatically the next time you launch the game (Settings → Verify game files must stay on).");

        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext())
                .setTitle("Quick Repair")
                .setMessage(sb.toString().trim())
                .setPositiveButton("Close", null);

        if (repairable > 0) {
            builder.setNeutralButton("Remove damaged", (d, w) -> confirmRepair(report));
        }
        builder.show();
    }

    private void confirmRepair(QuickRepair.Report report) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Remove damaged files?")
                .setMessage("Only damaged client JARs and libraries from the report above are deleted so the launcher can re-download them.\n\n"
                        + "Worlds, screenshots, options and configs are never touched.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (d, w) -> {
                    QuickRepair.RepairResult result = QuickRepair.repair(report);
                    LauncherPreferences.PREF_VERIFY_MANIFEST = true;
                    if (LauncherPreferences.DEFAULT_PREF != null) {
                        LauncherPreferences.DEFAULT_PREF.edit().putBoolean("verifyManifest", true).apply();
                    }
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Repair")
                            .setMessage("Removed " + result.deleted + " damaged file(s)"
                                    + (result.failed > 0 ? ", " + result.failed + " could not be removed." : ".")
                                    + "\n\nLaunch the game to re-download them. File verification has been turned on.")
                            .setPositiveButton("OK", null)
                            .show();
                })
                .show();
    }

    // ── clone ─────────────────────────────────────────────────────────────

    private void showCloneDialog() {
        List<String> keys = InstanceCloner.cloneableProfileKeys();
        if (keys.isEmpty()) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Clone instance")
                    .setMessage("No instances found yet. Create or import an instance first.")
                    .setPositiveButton("Close", null)
                    .show();
            return;
        }
        String[] labels = new String[keys.size()];
        for (int i = 0; i < keys.size(); i++) {
            labels[i] = InstanceCloner.displayNameForKey(keys.get(i));
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("Clone which instance?")
                .setItems(labels, (d, which) -> askCloneName(keys.get(which), labels[which]))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void askCloneName(String key, String sourceName) {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("Name for the copy");
        input.setText(sourceName + " Copy");

        new AlertDialog.Builder(requireContext())
                .setTitle("Name the clone")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clone", (d, w) -> {
                    String name = input.getText().toString().trim();
                    performClone(key, name);
                })
                .show();
    }

    private void performClone(String key, String name) {
        toast("Cloning instance… this can take a while for large modpacks");
        new Thread(() -> {
            try {
                InstanceCloner.Result result = InstanceCloner.clone(key, name, null);
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Instance cloned")
                            .setMessage("\"" + result.profileName + "\" is ready.\n\n"
                                    + result.filesCopied + " files copied ("
                                    + String.format(Locale.US, "%.1f MB", result.bytesCopied / 1048576f)
                                    + ").\nThe original instance was not modified.")
                            .setPositiveButton("OK", null)
                            .show();
                });
            } catch (Throwable t) {
                final String message = t.getMessage() == null ? t.toString() : t.getMessage();
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Clone failed")
                            .setMessage(message)
                            .setPositiveButton("Close", null)
                            .show();
                });
            }
        }, "cleave-clone").start();
    }

    // ── backups ───────────────────────────────────────────────────────────

    private void showBackupDialog() {
        List<File> backups = BackupManager.listBackups();
        String[] items = new String[backups.size() + 1];
        items[0] = "＋  Create a new backup";
        for (int i = 0; i < backups.size(); i++) {
            items[i + 1] = backups.get(i).getName() + "\n" + BackupManager.describe(backups.get(i));
        }

        new AlertDialog.Builder(requireContext())
                .setTitle("Backups")
                .setItems(items, (d, which) -> {
                    if (which == 0) confirmCreateBackup();
                    else showBackupActions(backups.get(which - 1));
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void confirmCreateBackup() {
        final String[] groups = {
                BackupManager.GROUP_WORLDS, BackupManager.GROUP_CONFIGS,
                BackupManager.GROUP_PROFILES, BackupManager.GROUP_INSTANCES,
                BackupManager.GROUP_RESOURCEPACKS};
        final String[] labels = {"Worlds", "Configs & options", "Launcher profiles",
                "Instances (modpacks)", "Resource & shader packs"};
        final boolean[] checked = {true, true, true, true, false};

        new AlertDialog.Builder(requireContext())
                .setTitle("Create backup")
                .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setMessage("Account tokens are never included in a backup.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Create", (d, w) -> {
                    List<String> selected = new ArrayList<>();
                    for (int i = 0; i < checked.length; i++) {
                        if (checked[i]) selected.add(groups[i]);
                    }
                    if (selected.isEmpty()) {
                        toast("Pick at least one group");
                        return;
                    }
                    performBackup(selected);
                })
                .show();
    }

    private void performBackup(List<String> groups) {
        toast("Creating backup…");
        new Thread(() -> {
            try {
                File created = BackupManager.createBackup(groups, null);
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    if (created == null) {
                        new AlertDialog.Builder(requireContext())
                                .setTitle("Nothing to back up")
                                .setMessage("The selected groups are empty on this device.")
                                .setPositiveButton("OK", null)
                                .show();
                        return;
                    }
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Backup created")
                            .setMessage(created.getName() + "\n" + BackupManager.describe(created))
                            .setPositiveButton("OK", null)
                            .show();
                });
            } catch (Throwable t) {
                final String message = t.getMessage() == null ? t.toString() : t.getMessage();
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Backup failed")
                            .setMessage(message)
                            .setPositiveButton("Close", null)
                            .show();
                });
            }
        }, "cleave-backup").start();
    }

    private void showBackupActions(File backup) {
        new AlertDialog.Builder(requireContext())
                .setTitle(backup.getName())
                .setMessage(BackupManager.describe(backup)
                        + (BackupManager.isCleaveBackup(backup) ? "" : "\n\n⚠ This file has no CLEAVE marker — it may not be a CLEAVE backup."))
                .setPositiveButton("Restore", (d, w) -> confirmRestore(backup))
                .setNeutralButton("Delete", (d, w) -> confirmDeleteBackup(backup))
                .setNegativeButton("Close", null)
                .show();
    }

    private void confirmRestore(File backup) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Restore this backup?")
                .setMessage("Files in the archive will replace the current ones. Nothing else is deleted — worlds that are not in the backup stay on your device.\n\nClose Minecraft before restoring.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restore", (d, w) -> performRestore(backup))
                .show();
    }

    private void performRestore(File backup) {
        toast("Restoring…");
        new Thread(() -> {
            try {
                BackupManager.RestoreResult result = BackupManager.restore(backup, null);
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Restore finished")
                            .setMessage(result.entries + " file(s) restored"
                                    + (result.skipped > 0 ? ", " + result.skipped + " unsafe path(s) skipped" : "")
                                    + "."
                                    + (result.recognisedBackup ? "" : "\n\nNote: this archive had no CLEAVE marker."))
                            .setPositiveButton("OK", null)
                            .show();
                });
            } catch (Throwable t) {
                final String message = t.getMessage() == null ? t.toString() : t.getMessage();
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Restore failed")
                            .setMessage(message)
                            .setPositiveButton("Close", null)
                            .show();
                });
            }
        }, "cleave-restore").start();
    }

    private void confirmDeleteBackup(File backup) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete backup?")
                .setMessage(backup.getName() + "\n\nThis only deletes the archive, not any game data.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> {
                    toast(BackupManager.delete(backup) ? "Backup deleted" : "Could not delete backup");
                })
                .show();
    }

    // ── keybind profiles ──────────────────────────────────────────────────

    private void showKeybindDialog() {
        List<String> names = KeybindProfiles.listNames();
        String[] items = new String[names.size() + 1];
        items[0] = "＋  Save current layout as…";
        for (int i = 0; i < names.size(); i++) items[i + 1] = names.get(i);

        new AlertDialog.Builder(requireContext())
                .setTitle("Keybind profiles")
                .setItems(items, (d, which) -> {
                    if (which == 0) askProfileName("Save current layout", "", name -> {
                        try {
                            KeybindProfiles.saveCurrent(name);
                            toast("Saved \"" + name + "\"");
                        } catch (Throwable t) {
                            toast(errorOf(t));
                        }
                    });
                    else showProfileActions(names.get(which - 1));
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showProfileActions(String name) {
        String[] actions = {"Apply", "Rename", "Duplicate", "Export", "Delete"};
        new AlertDialog.Builder(requireContext())
                .setTitle(name)
                .setItems(actions, (d, which) -> {
                    switch (which) {
                        case 0: confirmApply(name); break;
                        case 1: askProfileName("Rename profile", name, newName -> {
                            try {
                                KeybindProfiles.rename(name, newName);
                                toast("Renamed to \"" + newName + "\"");
                            } catch (Throwable t) {
                                toast(errorOf(t));
                            }
                        }); break;
                        case 2: askProfileName("Duplicate profile", name + " copy", newName -> {
                            try {
                                KeybindProfiles.duplicate(name, newName);
                                toast("Duplicated");
                            } catch (Throwable t) {
                                toast(errorOf(t));
                            }
                        }); break;
                        case 3: exportProfile(name); break;
                        case 4: confirmDeleteProfile(name); break;
                        default: break;
                    }
                })
                .setNegativeButton("Back", (d, w) -> showKeybindDialog())
                .show();
    }

    private void confirmApply(String name) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Apply \"" + name + "\"?")
                .setMessage("Your current control layout will be replaced. A safety copy is saved automatically first.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Apply", (d, w) -> {
                    try {
                        File safety = KeybindProfiles.apply(name);
                        String extra = safety != null
                                ? "\n\nPrevious layout saved as " + safety.getName()
                                : "";
                        new AlertDialog.Builder(requireContext())
                                .setTitle("Layout applied")
                                .setMessage("Open the control editor to see the change." + extra)
                                .setPositiveButton("OK", null)
                                .show();
                    } catch (Throwable t) {
                        toast(errorOf(t));
                    }
                })
                .show();
    }

    private void exportProfile(String name) {
        try {
            File exported = KeybindProfiles.exportTo(name);
            Uri uri = androidx.core.content.FileProvider.getUriForFile(
                    requireContext(),
                    requireContext().getPackageName() + ".provider",
                    exported);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("application/json");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Export keybind profile"));
        } catch (Throwable t) {
            toast(errorOf(t));
        }
    }

    private void confirmDeleteProfile(String name) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete \"" + name + "\"?")
                .setMessage("The saved profile is removed. Your current live layout is not affected.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> {
                    KeybindProfiles.delete(name);
                    toast("Profile deleted");
                })
                .show();
    }

    private interface NameCallback {
        void onName(String name);
    }

    private void askProfileName(String title, String initial, NameCallback callback) {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("Profile name");
        if (initial != null && !initial.isEmpty()) input.setText(initial);

        new AlertDialog.Builder(requireContext())
                .setTitle(title)
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("OK", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        toast("Enter a name");
                        return;
                    }
                    callback.onName(name);
                })
                .show();
    }

    // ── discord ───────────────────────────────────────────────────────────

    private void showDiscord() {
        if (!DiscordAuth.isConfigured(requireContext())) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Discord account")
                    .setMessage("Discord linking is not configured in this build.\n\n"
                            + "Discord requires every app to register its own OAuth2 application and redirect URI. "
                            + "To enable this feature, set discord_client_id in res/values/strings.xml to the client ID "
                            + "of a Discord application whose redirect list contains " + DiscordAuth.redirectUri(requireContext()) + ".\n\n"
                            + "This screen does not pretend to log you in — nothing was sent anywhere.")
                    .setPositiveButton("Close", null)
                    .setNeutralButton("Open Discord", (d, w) -> openUrl(CsLinks.DISCORD))
                    .show();
            return;
        }

        if (DiscordAuth.isLinked(requireContext())) {
            String name = DiscordAuth.linkedUsername(requireContext());
            String status = DiscordAuth.isExpired(requireContext())
                    ? "Session expired — link again to refresh."
                    : "Linked and active.";
            new AlertDialog.Builder(requireContext())
                    .setTitle("Discord account")
                    .setMessage("User: " + name + "\n" + status
                            + "\n\nDiscord is linked for community features only. "
                            + "Minecraft authentication always uses your Microsoft or offline account.")
                    .setNegativeButton("Unlink", (d, w) -> {
                        DiscordAuth.logout(requireContext());
                        toast("Discord account unlinked");
                    })
                    .setNeutralButton("Re-link", (d, w) -> startDiscordLogin())
                    .setPositiveButton("Close", null)
                    .show();
            return;
        }

        new AlertDialog.Builder(requireContext())
                .setTitle("Link Discord account")
                .setMessage("You will be sent to discord.com to approve access (scope: identify). "
                        + "CLEAVE never sees your Discord password. "
                        + "This is separate from Minecraft login and cannot be used to play.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Continue", (d, w) -> startDiscordLogin())
                .show();
    }

    private void startDiscordLogin() {
        try {
            DiscordAuth.beginLogin(requireActivity());
            toast("Complete the login in your browser");
        } catch (Throwable t) {
            toast(errorOf(t));
        }
    }

    // ── changelog ─────────────────────────────────────────────────────────

    private void showChangelog() {
        List<ChangelogStore.Entry> entries = ChangelogStore.load(requireContext());
        if (entries.isEmpty()) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("What's new")
                    .setMessage("The bundled changelog could not be read.")
                    .setPositiveButton("Close", null)
                    .show();
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("What's new")
                .setMessage(ChangelogStore.toPlainText(entries))
                .setPositiveButton("Close", null)
                .setNeutralButton("Release page", (d, w) -> openUrl(CsLinks.GITHUB_RELEASES))
                .show();
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            Toast.makeText(requireContext(), url, Toast.LENGTH_LONG).show();
        }
    }

    // ── ui helpers ────────────────────────────────────────────────────────

    private void addHeader(Context context, LinearLayout root, String title, String subtitle) {
        TextView t = new TextView(context);
        t.setText(title);
        t.setTextColor(Color.parseColor(TEXT_PRIMARY));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        t.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        t.setLetterSpacing(0.12f);
        root.addView(t);

        TextView s = new TextView(context);
        s.setText(subtitle);
        s.setTextColor(Color.parseColor(TEXT_SECONDARY));
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        s.setLineSpacing(dp(context, 3), 1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(context, 6);
        lp.bottomMargin = dp(context, 14);
        root.addView(s, lp);
    }

    private void addCard(Context context, LinearLayout root, String title, String subtitle,
                         View.OnClickListener listener) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(context, 14);
        card.setPadding(pad, pad, pad, pad);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(BG_CARD));
        bg.setCornerRadius(dp(context, 14));
        bg.setStroke(dp(context, 1), Color.parseColor("#1FFFFFFF"));
        card.setBackground(bg);
        card.setClickable(true);
        card.setFocusable(true);

        TextView t = new TextView(context);
        t.setText(title);
        t.setTextColor(Color.parseColor(TEXT_PRIMARY));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        card.addView(t);

        TextView s = new TextView(context);
        s.setText(subtitle);
        s.setTextColor(Color.parseColor(TEXT_SECONDARY));
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        s.setLineSpacing(dp(context, 2), 1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(context, 4);
        card.addView(s, lp);

        TextView chevron = new TextView(context);
        chevron.setText("›");
        chevron.setTextColor(Color.parseColor(ACCENT));
        chevron.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        chevron.setGravity(Gravity.END);
        card.addView(chevron);

        card.setOnClickListener(v -> {
            v.animate().scaleX(0.985f).scaleY(0.985f).setDuration(60)
                    .withEndAction(() -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(180).start();
                        listener.onClick(v);
                    }).start();
        });

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(context, 10);
        root.addView(card, cardLp);
    }

    private static int dp(Context context, int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics());
    }

    private void toast(String message) {
        try {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {}
    }

    private static String errorOf(Throwable t) {
        if (t == null) return "Unknown error";
        return t.getMessage() == null ? t.toString() : t.getMessage();
    }
}
