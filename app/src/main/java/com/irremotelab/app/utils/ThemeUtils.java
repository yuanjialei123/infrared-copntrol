package com.irremotelab.app.utils;

import androidx.appcompat.app.AppCompatDelegate;

public final class ThemeUtils {
    public static final int MODE_SYSTEM = 0;
    public static final int MODE_LIGHT = 1;
    public static final int MODE_DARK = 2;

    private ThemeUtils() {
    }

    public static int toNightMode(int mode) {
        switch (mode) {
            case MODE_LIGHT:
                return AppCompatDelegate.MODE_NIGHT_NO;
            case MODE_DARK:
                return AppCompatDelegate.MODE_NIGHT_YES;
            default:
                return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        }
    }

    public static String label(int mode) {
        switch (mode) {
            case MODE_LIGHT:
                return "浅色";
            case MODE_DARK:
                return "深色";
            default:
                return "跟随系统";
        }
    }
}
