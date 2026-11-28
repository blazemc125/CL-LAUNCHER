package net.kdt.pojavlaunch.cleave;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;

import net.kdt.pojavlaunch.R;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * Discord account linking for CLEAVE Launcher.
 *
 * <p>This is a real OAuth2 <b>authorization-code + PKCE</b> flow against
 * {@code discord.com}. It links a Discord identity to the launcher for display and
 * community features only — it is deliberately <b>not</b> used for Minecraft
 * authentication, and it grants the minimum {@code identify} scope.
 *
 * <p><b>Configuration:</b> a client ID must exist before any of this can work,
 * because Discord requires the redirect URI to be registered per application. Set
 * {@code discord_client_id} (and, if different, {@code discord_redirect_uri}) in
 * {@code res/values/strings.xml}, or drop a {@code cleave_config.json} asset.
 * Without it the UI reports "not configured" instead of pretending to log in.
 *
 * <p>Tokens are stored in app-private SharedPreferences. No password is ever
 * collected or stored: the user authenticates on discord.com, never inside the app.
 */
public final class DiscordAuth {

    private static final String API = "https://discord.com/api/v10";
    private static final String AUTHORIZE = "https://discord.com/oauth2/authorize";
    private static final String SCOPE = "identify";

    private static final String PREFS = "cleave_discord";
    private static final String K_STATE = "oauth_state";
    private static final String K_VERIFIER = "oauth_verifier";
    private static final String K_TOKEN = "access_token";
    private static final String K_EXPIRES = "expires_at";
    private static final String K_USERNAME = "username";
    private static final String K_USER_ID = "user_id";
    private static final String K_AVATAR = "avatar";

    private DiscordAuth() {}

    // ── configuration ─────────────────────────────────────────────────────

    public static String clientId(Context context) {
        try {
            String value = context.getString(R.string.discord_client_id);
            return value == null ? "" : value.trim();
        } catch (Throwable t) {
            return "";
        }
    }

    public static String redirectUri(Context context) {
        try {
            String value = context.getString(R.string.discord_redirect_uri);
            if (value != null && !value.trim().isEmpty()) return value.trim();
        } catch (Throwable ignored) {}
        return "cleave://discord";
    }

    public static boolean isConfigured(Context context) {
        return !clientId(context).isEmpty();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ── login ─────────────────────────────────────────────────────────────

    /** Opens the Discord consent screen in the browser. */
    public static void beginLogin(Activity activity) throws Exception {
        String clientId = clientId(activity);
        if (clientId.isEmpty()) throw new IllegalStateException(
                "Discord login is not configured in this build. A Discord application client ID is required.");

        String verifier = randomUrlSafe(64);
        String challenge = sha256Base64Url(verifier);
        String state = randomUrlSafe(24);

        prefs(activity).edit()
                .putString(K_STATE, state)
                .putString(K_VERIFIER, verifier)
                .apply();

        String url = AUTHORIZE
                + "?response_type=code"
                + "&client_id=" + enc(clientId)
                + "&scope=" + enc(SCOPE)
                + "&redirect_uri=" + enc(redirectUri(activity))
                + "&code_challenge=" + enc(challenge)
                + "&code_challenge_method=S256"
                + "&state=" + enc(state)
                + "&prompt=consent";

        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        activity.startActivity(intent);
    }

    public static final class Result {
        public boolean success;
        public String username;
        public String userId;
        public String avatarUrl;
        public String error;
    }

    /**
     * Completes the flow once Discord redirects back to the app.
     * All network work happens on the calling (background) thread.
     */
    public static Result handleRedirect(Context context, Uri data) {
        Result result = new Result();
        try {
            String state = data.getQueryParameter("state");
            String code = data.getQueryParameter("code");
            String error = data.getQueryParameter("error");

            if (error != null) {
                result.error = "Discord returned: " + error;
                return result;
            }
            SharedPreferences p = prefs(context);
            String expectedState = p.getString(K_STATE, "");
            if (expectedState.isEmpty() || state == null || !expectedState.equals(state)) {
                result.error = "Login could not be verified (state mismatch). Please try again.";
                return result;
            }
            if (code == null || code.isEmpty()) {
                result.error = "Discord did not return an authorization code.";
                return result;
            }
            String verifier = p.getString(K_VERIFIER, "");
            if (verifier.isEmpty()) {
                result.error = "Login session expired. Please try again.";
                return result;
            }

            JSONObject tokenResponse = exchangeCode(context, code, verifier);
            String accessToken = tokenResponse.optString("access_token", "");
            if (accessToken.isEmpty()) {
                result.error = "Discord did not return an access token.";
                return result;
            }
            long expiresIn = tokenResponse.optLong("expires_in", 604800L);

            JSONObject user = fetchUser(accessToken);
            String username = user.optString("username", "");
            String globalName = user.optString("global_name", "");
            String discriminator = user.optString("discriminator", "");
            String display = globalName.isEmpty()
                    ? (discriminator.isEmpty() || "0".equals(discriminator)
                        ? username : username + "#" + discriminator)
                    : globalName;
            String userId = user.optString("id", "");
            String avatarHash = user.optString("avatar", "");

            String avatarUrl = avatarHash.isEmpty() || avatarHash.equals("null")
                    ? "" : "https://cdn.discordapp.com/avatars/" + userId + "/" + avatarHash + ".png?size=128";

            p.edit()
                    .putString(K_TOKEN, accessToken)
                    .putLong(K_EXPIRES, System.currentTimeMillis() + expiresIn * 1000L)
                    .putString(K_USERNAME, display)
                    .putString(K_USER_ID, userId)
                    .putString(K_AVATAR, avatarUrl)
                    .remove(K_STATE)
                    .remove(K_VERIFIER)
                    .apply();

            result.success = true;
            result.username = display;
            result.userId = userId;
            result.avatarUrl = avatarUrl;
            return result;
        } catch (Throwable t) {
            result.error = t.getMessage() == null ? t.toString() : t.getMessage();
            return result;
        }
    }

    private static JSONObject exchangeCode(Context context, String code, String verifier) throws Exception {
        String body = "client_id=" + enc(clientId(context))
                + "&grant_type=authorization_code"
                + "&code=" + enc(code)
                + "&redirect_uri=" + enc(redirectUri(context))
                + "&code_verifier=" + enc(verifier);

        HttpURLConnection conn = (HttpURLConnection) new URL(API + "/oauth2/token").openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(20000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        try (OutputStream out = conn.getOutputStream()) {
            out.write(body.getBytes("UTF-8"));
        }
        String response = read(conn);
        return new JSONObject(response);
    }

    private static JSONObject fetchUser(String accessToken) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(API + "/users/@me").openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("Authorization", "Bearer " + accessToken);
        return new JSONObject(read(conn));
    }

    private static String read(HttpURLConnection conn) throws Exception {
        int code = conn.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (stream != null) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"))) {
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
            }
        }
        if (code < 200 || code >= 300) {
            throw new IllegalStateException("Discord returned HTTP " + code);
        }
        return sb.toString();
    }

    // ── state ─────────────────────────────────────────────────────────────

    public static boolean isLinked(Context context) {
        return !prefs(context).getString(K_TOKEN, "").isEmpty();
    }

    public static boolean isExpired(Context context) {
        long expires = prefs(context).getLong(K_EXPIRES, 0L);
        return expires != 0L && System.currentTimeMillis() > expires;
    }

    public static String linkedUsername(Context context) {
        return prefs(context).getString(K_USERNAME, "");
    }

    public static String linkedAvatarUrl(Context context) {
        return prefs(context).getString(K_AVATAR, "");
    }

    public static String linkedUserId(Context context) {
        return prefs(context).getString(K_USER_ID, "");
    }

    /** Clears the stored identity and token. */
    public static void logout(Context context) {
        prefs(context).edit().clear().apply();
    }

    // ── crypto helpers ────────────────────────────────────────────────────

    private static String randomUrlSafe(int bytes) {
        byte[] buffer = new byte[bytes];
        new SecureRandom().nextBytes(buffer);
        return base64Url(buffer);
    }

    private static String sha256Base64Url(String value) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return base64Url(digest.digest(value.getBytes("US-ASCII")));
    }

    private static String base64Url(byte[] data) {
        return android.util.Base64.encodeToString(data,
                android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING);
    }

    private static String enc(String value) throws Exception {
        return URLEncoder.encode(value, "UTF-8");
    }

    @SuppressWarnings("unused")
    private static String lower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.US);
    }
}
