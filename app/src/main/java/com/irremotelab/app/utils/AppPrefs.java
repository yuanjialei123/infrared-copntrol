package com.irremotelab.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

public final class AppPrefs {
    private static final String FILE = "ir_remote_lab_prefs";
    private static final String KEY_CURRENT_REMOTE = "current_remote_id";
    private static final String KEY_THEME = "theme_mode";
    private static final String KEY_DEFAULT_FREQUENCY = "default_frequency";
    private static final String KEY_SEEDED = "seeded_v1";
    private static final String KEY_DISCLAIMER_ACCEPTED = "disclaimer_accepted";
    private static final String KEY_LAST_RESULT = "last_test_result";

    private AppPrefs() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static long getCurrentRemoteId(Context context) {
        return prefs(context).getLong(KEY_CURRENT_REMOTE, -1L);
    }

    public static void setCurrentRemoteId(Context context, long id) {
        prefs(context).edit().putLong(KEY_CURRENT_REMOTE, id).apply();
    }

    public static int getThemeMode(Context context) {
        return prefs(context).getInt(KEY_THEME, 0);
    }

    public static void setThemeMode(Context context, int mode) {
        prefs(context).edit().putInt(KEY_THEME, mode).apply();
    }

    public static int getDefaultFrequency(Context context) {
        return prefs(context).getInt(KEY_DEFAULT_FREQUENCY, 38000);
    }

    public static void setDefaultFrequency(Context context, int frequency) {
        prefs(context).edit().putInt(KEY_DEFAULT_FREQUENCY, frequency).apply();
    }

    public static boolean isSeeded(Context context) {
        return prefs(context).getBoolean(KEY_SEEDED, false);
    }

    public static void setSeeded(Context context, boolean seeded) {
        prefs(context).edit().putBoolean(KEY_SEEDED, seeded).apply();
    }

    public static boolean isDisclaimerAccepted(Context context) {
        return prefs(context).getBoolean(KEY_DISCLAIMER_ACCEPTED, false);
    }

    public static void setDisclaimerAccepted(Context context) {
        prefs(context).edit().putBoolean(KEY_DISCLAIMER_ACCEPTED, true).apply();
    }

    public static String getLastResult(Context context) {
        return prefs(context).getString(KEY_LAST_RESULT, "");
    }

    public static void setLastResult(Context context, String result) {
        prefs(context).edit().putString(KEY_LAST_RESULT, result).apply();
    }
}
