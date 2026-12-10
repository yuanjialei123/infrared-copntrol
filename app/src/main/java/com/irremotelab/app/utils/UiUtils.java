package com.irremotelab.app.utils;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class UiUtils {
    private UiUtils() {
    }

    public static void copy(Context context, String label, String text) {
        ClipboardManager manager = (ClipboardManager) context.getSystemService(
                Context.CLIPBOARD_SERVICE);
        if (manager != null) {
            manager.setPrimaryClip(ClipData.newPlainText(label, text));
        }
        Toast.makeText(context, "已复制到剪贴板", Toast.LENGTH_SHORT).show();
    }

    public static void toast(Context context, String text) {
        Toast.makeText(context, text == null ? "" : text, Toast.LENGTH_SHORT).show();
    }

    public static String formatTime(long timestamp) {
        if (timestamp <= 0) {
            return "—";
        }
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
                .format(new Date(timestamp));
    }

    public static String resultLabel(String result) {
        if (result == null) {
            return "暂不确定";
        }
        switch (result) {
            case "NONE":
                return "完全无反应";
            case "BEEP":
                return "蜂鸣器有反应";
            case "DISPLAY":
                return "显示屏有反应";
            case "POWER":
                return "开关机成功";
            case "OTHER":
                return "其他功能被触发";
            default:
                return "暂不确定";
        }
    }
}
