package net.kdt.pojavlaunch.cleave;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

/**
 * Receives the OAuth2 redirect from discord.com ({@code cleave://discord?code=…})
 * and finishes the token exchange on a background thread.
 *
 * <p>The activity is intentionally invisible: it shows only a toast and closes, so
 * the user lands back on the launcher without an extra screen in the stack.
 */
public class DiscordAuthActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Uri data = getIntent() == null ? null : getIntent().getData();
        if (data == null) {
            Toast.makeText(this, "Discord login was cancelled.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        Toast.makeText(this, "Finishing Discord login…", Toast.LENGTH_SHORT).show();
        final Uri redirect = data;
        new Thread(() -> {
            final DiscordAuth.Result result = DiscordAuth.handleRedirect(this, redirect);
            runOnUiThread(() -> {
                if (result.success) {
                    Toast.makeText(this, "Linked Discord account: " + result.username, Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, "Discord login failed: " + result.error, Toast.LENGTH_LONG).show();
                }
                finish();
            });
        }, "cleave-discord-oauth").start();
    }
}
