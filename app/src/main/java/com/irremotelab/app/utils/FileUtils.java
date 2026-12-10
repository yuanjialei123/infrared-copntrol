package com.irremotelab.app.utils;

import android.content.Context;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public final class FileUtils {
    private static final int MAX_BYTES = 5 * 1024 * 1024;

    private FileUtils() {
    }

    public static String readText(Context context, Uri uri) throws Exception {
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IllegalArgumentException("无法打开所选文件");
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            int total = 0;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > MAX_BYTES) {
                    throw new IllegalArgumentException("文件超过 5 MB，已拒绝导入");
                }
                output.write(buffer, 0, read);
            }
            return output.toString(StandardCharsets.UTF_8.name());
        }
    }

    public static void writeText(Context context, Uri uri, String text) throws Exception {
        try (OutputStream output = context.getContentResolver().openOutputStream(uri, "wt")) {
            if (output == null) {
                throw new IllegalArgumentException("无法写入所选文件");
            }
            output.write(text.getBytes(StandardCharsets.UTF_8));
            output.flush();
        }
    }
}
