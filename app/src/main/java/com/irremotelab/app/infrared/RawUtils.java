package com.irremotelab.app.infrared;

public final class RawUtils {
    private RawUtils() {
    }

    public static int[] parseRaw(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("RAW 脉冲数据为空");
        }
        String[] tokens = text.trim().split("[\\s,;]+");
        int[] values = new int[tokens.length];
        int count = 0;
        for (String token : tokens) {
            if (token.isEmpty()) {
                continue;
            }
            int value;
            try {
                value = Integer.parseInt(token.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("RAW 含有非法数字：" + token);
            }
            if (value <= 0) {
                throw new IllegalArgumentException("RAW 脉冲必须为正整数微秒：" + token);
            }
            values[count++] = value;
        }
        if (count == 0) {
            throw new IllegalArgumentException("RAW 脉冲数据为空");
        }
        if (count != values.length) {
            int[] trimmed = new int[count];
            System.arraycopy(values, 0, trimmed, 0, count);
            return trimmed;
        }
        return values;
    }

    public static String formatRaw(int[] pattern) {
        if (pattern == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder(pattern.length * 5);
        for (int i = 0; i < pattern.length; i++) {
            if (i > 0) {
                builder.append(", ");
            }
            builder.append(pattern[i]);
        }
        return builder.toString();
    }

    public static String toJavaArray(String variableName, int[] pattern, int frequency) {
        String name = variableName == null || variableName.trim().isEmpty()
                ? "irPattern" : variableName.trim();
        StringBuilder builder = new StringBuilder();
        builder.append("import android.content.Context;\n");
        builder.append("import android.hardware.ConsumerIrManager;\n\n");
        builder.append("int frequency = ").append(frequency).append(";\n");
        builder.append("int[] ").append(name).append(" = new int[]{");
        for (int i = 0; i < pattern.length; i++) {
            if (i > 0) {
                builder.append(", ");
                if (i % 12 == 0) {
                    builder.append("\n    ");
                }
            }
            builder.append(pattern[i]);
        }
        builder.append("};\n");
        builder.append("ConsumerIrManager ir = (ConsumerIrManager) getSystemService(Context.CONSUMER_IR_SERVICE);\n");
        builder.append("if (ir != null && ir.hasIrEmitter()) {\n");
        builder.append("    ir.transmit(frequency, ").append(name).append(");\n");
        builder.append("}");
        return builder.toString();
    }

    public static long totalDurationUs(int[] pattern) {
        long total = 0;
        if (pattern != null) {
            for (int value : pattern) {
                total += value;
            }
        }
        return total;
    }

    public static int[] repeat(int[] pattern, int extraRepeats, int gapUs) {
        if (pattern == null || pattern.length == 0) {
            throw new IllegalArgumentException("脉冲数组为空");
        }
        if (extraRepeats < 0) {
            throw new IllegalArgumentException("重复次数不能为负数");
        }
        if (extraRepeats == 0) {
            return pattern.clone();
        }
        int gap = Math.max(0, gapUs);
        int[] result = new int[pattern.length * (extraRepeats + 1) + (gap > 0 ? extraRepeats : 0)];
        int index = 0;
        for (int repeat = 0; repeat <= extraRepeats; repeat++) {
            if (repeat > 0 && gap > 0) {
                result[index++] = gap;
            }
            System.arraycopy(pattern, 0, result, index, pattern.length);
            index += pattern.length;
        }
        return result;
    }
}
