package net.kdt.pojavlaunch;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import androidx.annotation.NonNull;

/**
 * CLEAVE Launcher — the launcher's community links in ONE place.
 *
 * <p>The About page, the home brand cluster and the launcher footer all
 * point at the same channels; keeping the URLs here means one edit updates
 * every button. {@link #open} tries the native app first (the YouTube /
 * Discord / Instagram app claims these URLs) and falls back to the browser.
 *
 * <p>Creator: JIGNESHGAMING. Tagline: "Minecraft Java, Anywhere."
 */
public final class CsLinks {

    /** Official CLEAVE Discord server. */
    public static final String DISCORD = "https://discord.gg/nyn75Un9MR";
    /** Official YouTube channel — JIGNESHGAMING. */
    public static final String YOUTUBE = "https://www.youtube.com/@JIGNESH_GAMING-k7j";
    /** Official Instagram profile — JIGNESHGAMING. */
    public static final String INSTAGRAM = "https://www.instagram.com/_jignesh_734";
    /** CLEAVE Launcher source repository (update checks read releases from here). */
    public static final String GITHUB = "https://github.com/blazemc125/CL-LAUNCHER";
    /** GitHub Releases API endpoint used by the About page "Check for Updates" button. */
    public static final String GITHUB_LATEST_RELEASE_API =
            "https://api.github.com/repos/blazemc125/CL-LAUNCHER/releases/latest";
    /** Human-facing releases page (changelog "release page" button). */
    public static final String GITHUB_RELEASES = GITHUB + "/releases";

    private CsLinks() {}

    public static void open(@NonNull Context ctx, @NonNull String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(ctx, "No app can open this link", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(ctx, "Could not open link", Toast.LENGTH_SHORT).show();
        }
    }
}
