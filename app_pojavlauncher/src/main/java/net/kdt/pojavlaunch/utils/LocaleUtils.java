package net.kdt.pojavlaunch.utils;


import static net.kdt.pojavlaunch.prefs.LauncherPreferences.DEFAULT_PREF;
import static net.kdt.pojavlaunch.prefs.LauncherPreferences.PREF_FORCE_ENGLISH;

import android.content.*;
import android.content.res.*;
import android.os.Build;
import android.os.LocaleList;

import androidx.preference.*;
import java.util.*;

/**
 * Applies the launcher's chosen language.
 *
 * <p>Resolution order:
 * <ol>
 *   <li>{@code launcher_language} = an explicit tag ("en", "hi", "de", …)</li>
 *   <li>{@code launcher_language} = "system" or unset → the device language</li>
 *   <li>legacy {@code force_english} = true → English</li>
 * </ol>
 * Only locales that actually ship translations are offered in Settings, so an
 * explicit tag can never leave the UI half-translated by accident beyond the
 * normal "untranslated strings fall back to English" behaviour of Android.
 */
public class LocaleUtils extends ContextWrapper {

    /** Preference key shared with the Settings dropdown. */
    public static final String PREF_LANGUAGE = "launcher_language";

    public LocaleUtils(Context base) {
        super(base);
    }

    /**
     * Returns a locale-configured context without wrapping it. Application and
     * BroadcastReceiver setup paths on recent Android releases require their base
     * context to remain a ContextImpl; returning a ContextWrapper here crashes
     * system-created receivers such as ShortcutPinReceiver.
     */
    public static Context setLocale(Context context) {
        if (DEFAULT_PREF == null) {
            DEFAULT_PREF = context.getSharedPreferences("cslauncher_settings", Context.MODE_PRIVATE);
            // Too early to initialize all prefs here, as this is called by PojavApplication
            // before storage checks are done and before the storage paths are initialized.
            // So only initialize PREF_FORCE_ENGLISH for the check below.
            PREF_FORCE_ENGLISH = DEFAULT_PREF.getBoolean("force_english", false);
        }

        Locale target = resolveLocale();
        if (target == null) return context; // keep the device default

        Resources resources = context.getResources();
        Configuration configuration = resources.getConfiguration();

        configuration.setLocale(target);
        Locale.setDefault(target);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            LocaleList localeList = new LocaleList(target);
            LocaleList.setDefault(localeList);
            configuration.setLocales(localeList);
        }

        resources.updateConfiguration(configuration, resources.getDisplayMetrics());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            context = context.createConfigurationContext(configuration);
        }

        return context;
    }

    /**
     * @return the locale to force, or null when the device default should be used.
     */
    private static Locale resolveLocale() {
        String tag = null;
        try {
            tag = DEFAULT_PREF == null ? null : DEFAULT_PREF.getString(PREF_LANGUAGE, "system");
        } catch (Throwable ignored) {}

        if (tag != null) {
            tag = tag.trim();
            if (!tag.isEmpty() && !"system".equalsIgnoreCase(tag)) {
                try {
                    Locale parsed = Locale.forLanguageTag(tag);
                    if (parsed != null && parsed.getLanguage() != null && !parsed.getLanguage().isEmpty()) {
                        return parsed;
                    }
                } catch (Throwable ignored) {}
            }
            // Explicit "system" wins over the legacy English flag.
            if ("system".equalsIgnoreCase(tag)) return null;
        }

        if (PREF_FORCE_ENGLISH) return Locale.ENGLISH;
        return null;
    }
}
