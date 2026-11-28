package net.kdt.pojavlaunch.cleave;

import net.kdt.pojavlaunch.JMinecraftVersionList;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.value.DependentLibrary;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

/**
 * Quick Repair: finds missing or damaged game files and offers to fix them.
 *
 * <p>Scope is deliberately narrow so the tool can never destroy user data:
 * <ul>
 *   <li>It only inspects {@code versions/} and {@code libraries/}.</li>
 *   <li>It never touches {@code saves/}, {@code screenshots/}, options or configs.</li>
 *   <li>"Repair" only deletes files that are provably broken (zero bytes, or a JAR
 *       that cannot be opened as a ZIP). The existing downloader then re-fetches
 *       the missing pieces on the next launch, which is already how the launcher
 *       handles a partial download.</li>
 * </ul>
 */
public final class QuickRepair {

    public static final int KIND_MISSING_CLIENT = 0;
    public static final int KIND_CORRUPT_CLIENT = 1;
    public static final int KIND_MISSING_LIBRARY = 2;
    public static final int KIND_CORRUPT_LIBRARY = 3;
    public static final int KIND_MISSING_JSON = 4;

    public static final class Issue {
        public int kind;
        public String version;
        /** Path relative to the game directory, for display. */
        public String path;
        public File file;
        public String message;
    }

    public static final class Report {
        public final List<Issue> issues = new ArrayList<>();
        public int versionsChecked;
        public int filesChecked;

        public boolean isHealthy() {
            return issues.isEmpty();
        }

        /** Number of issues that {@link #repair(List)} can actually delete. */
        public int repairableCount() {
            int n = 0;
            for (Issue issue : issues) {
                if (issue.kind == KIND_CORRUPT_CLIENT || issue.kind == KIND_CORRUPT_LIBRARY) n++;
            }
            return n;
        }
    }

    private QuickRepair() {}

    // ── scan ──────────────────────────────────────────────────────────────

    public static Report scan() {
        Report report = new Report();
        File versionsRoot = new File(Tools.DIR_HOME_VERSION);
        File[] versions = versionsRoot.listFiles(File::isDirectory);
        if (versions == null) {
            report.versionsChecked = 0;
            return report;
        }

        for (File versionDir : versions) {
            String version = versionDir.getName();
            File json = new File(versionDir, version + ".json");
            if (!json.isFile()) {
                // A folder without its JSON is a leftover from an interrupted install.
                report.issues.add(issue(KIND_MISSING_JSON, version, "versions/" + version + "/" + version + ".json", json,
                        "Version metadata is missing"));
                continue;
            }

            JMinecraftVersionList.Version descriptor = null;
            try {
                descriptor = Tools.GLOBAL_GSON.fromJson(Tools.read(json), JMinecraftVersionList.Version.class);
            } catch (Throwable ignored) {
                report.issues.add(issue(KIND_MISSING_JSON, version,
                        "versions/" + version + "/" + version + ".json", json,
                        "Version metadata is unreadable"));
                continue;
            }
            report.versionsChecked++;

            // Client JAR: inherited (Fabric/Forge) versions share the parent's jar,
            // so only check versions that declare their own.
            if (descriptor != null && (descriptor.inheritsFrom == null || descriptor.inheritsFrom.isEmpty())) {
                File jar = new File(versionDir, version + ".jar");
                if (!jar.isFile()) {
                    report.issues.add(issue(KIND_MISSING_CLIENT, version,
                            "versions/" + version + "/" + version + ".jar", jar,
                            "Client JAR is missing"));
                } else if (jar.length() == 0L || !isReadableZip(jar)) {
                    report.issues.add(issue(KIND_CORRUPT_CLIENT, version,
                            "versions/" + version + "/" + version + ".jar", jar,
                            "Client JAR is damaged"));
                    report.filesChecked++;
                } else {
                    report.filesChecked++;
                }
            }

            // Libraries declared by this version.
            if (descriptor != null && descriptor.libraries != null) {
                for (DependentLibrary library : descriptor.libraries) {
                    report.filesChecked++;
                    String rel = libraryRelPath(library);
                    if (rel == null) continue;
                    File libFile = new File(Tools.DIR_HOME_LIBRARY, rel.substring("libraries/".length()));
                    if (!libFile.isFile()) {
                        // Not every library is required on every device (natives vary),
                        // so a missing library is reported but never auto-deleted.
                        report.issues.add(issue(KIND_MISSING_LIBRARY, version, rel, libFile,
                                "Library is missing"));
                    } else if (libFile.length() == 0L || !isReadableZip(libFile)) {
                        report.issues.add(issue(KIND_CORRUPT_LIBRARY, version, rel, libFile,
                                "Library is damaged"));
                    }
                }
            }
        }
        return report;
    }

    private static Issue issue(int kind, String version, String path, File file, String message) {
        Issue i = new Issue();
        i.kind = kind;
        i.version = version;
        i.path = path;
        i.file = file;
        i.message = message;
        return i;
    }

    /** Builds a maven-style relative path for a library, or null when it has no artifact. */
    private static String libraryRelPath(DependentLibrary library) {
        try {
            // Prefer the artifact path declared by Mojang: it is already maven-shaped
            // and handles classifiers such as "natives-linux".
            if (library.downloads != null && library.downloads.artifact != null
                    && library.downloads.artifact.path != null
                    && !library.downloads.artifact.path.isEmpty()) {
                return "libraries/" + library.downloads.artifact.path;
            }
            String name = library.name;
            if (name == null || name.isEmpty()) return null;
            String[] parts = name.split(":");
            if (parts.length < 3) return null;
            String group = parts[0].replace('.', '/');
            String artifact = parts[1];
            String version = parts[2];
            String fileName = artifact + "-" + version + ".jar";
            return "libraries/" + group + "/" + artifact + "/" + version + "/" + fileName;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Opens a JAR far enough to prove the ZIP central directory is intact. */
    private static boolean isReadableZip(File file) {
        try (ZipFile zip = new ZipFile(file)) {
            return zip.size() > 0;
        } catch (Throwable t) {
            return false;
        }
    }

    // ── repair ────────────────────────────────────────────────────────────

    public static final class RepairResult {
        public int deleted;
        public int failed;
    }

    /**
     * Deletes the provably-broken files from the report so the downloader can
     * replace them. Missing files are left alone — they are handled by the normal
     * download/verify pass when the game is launched.
     */
    public static RepairResult repair(Report report) {
        RepairResult result = new RepairResult();
        if (report == null) return result;
        for (Issue issue : report.issues) {
            if (issue.kind != KIND_CORRUPT_CLIENT && issue.kind != KIND_CORRUPT_LIBRARY) continue;
            try {
                if (issue.file != null && issue.file.isFile() && issue.file.delete()) {
                    result.deleted++;
                } else {
                    result.failed++;
                }
            } catch (Throwable t) {
                result.failed++;
            }
        }
        return result;
    }

    /** Human-readable title for an issue kind. */
    public static String titleFor(int kind) {
        switch (kind) {
            case KIND_MISSING_CLIENT: return "Missing client JAR";
            case KIND_CORRUPT_CLIENT: return "Damaged client JAR";
            case KIND_MISSING_LIBRARY: return "Missing library";
            case KIND_CORRUPT_LIBRARY: return "Damaged library";
            case KIND_MISSING_JSON: return "Missing version metadata";
            default: return "Problem";
        }
    }
}
