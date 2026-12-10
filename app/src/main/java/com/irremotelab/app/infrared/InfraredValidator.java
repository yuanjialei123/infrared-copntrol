package com.irremotelab.app.infrared;

import java.util.ArrayList;
import java.util.List;

public final class InfraredValidator {
    public static final int MAX_PATTERN_ELEMENTS = 2048;
    public static final long MAX_TOTAL_DURATION_US = 2_000_000L;
    public static final int MAX_SINGLE_DURATION_US = 1_200_000;

    private InfraredValidator() {
    }

    public static final class Result {
        public final List<String> errors = new ArrayList<>();
        public final List<String> warnings = new ArrayList<>();

        public boolean isValid() {
            return errors.isEmpty();
        }

        public String firstError() {
            return errors.isEmpty() ? "" : errors.get(0);
        }

        public String errorSummary() {
            if (errors.isEmpty()) {
                return "";
            }
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < errors.size(); i++) {
                if (i > 0) {
                    builder.append("；");
                }
                builder.append(errors.get(i));
            }
            return builder.toString();
        }
    }

    public static Result validatePattern(int[] pattern) {
        Result result = new Result();
        if (pattern == null || pattern.length == 0) {
            result.errors.add("脉冲数组为空");
            return result;
        }
        if (pattern.length > MAX_PATTERN_ELEMENTS) {
            result.errors.add("脉冲数量过多（" + pattern.length + "）");
        }
        long total = 0;
        for (int i = 0; i < pattern.length; i++) {
            int value = pattern[i];
            if (value <= 0) {
                result.errors.add("第 " + (i + 1) + " 个脉冲不是正数");
                break;
            }
            if (value > MAX_SINGLE_DURATION_US) {
                result.errors.add("第 " + (i + 1) + " 个脉冲过长");
                break;
            }
            total += value;
        }
        if (total > MAX_TOTAL_DURATION_US) {
            result.errors.add("总发送时长超过系统安全限制 2000 ms");
        }
        if ((pattern.length & 1) == 0) {
            result.warnings.add("脉冲数组长度为偶数，最后一项通常是结束 Mark；请确认 RAW 数据");
        }
        return result;
    }

    public static Result validateFrequency(int frequency, int minHz, int maxHz, boolean emitterAvailable) {
        Result result = new Result();
        if (!emitterAvailable) {
            result.errors.add("本机没有红外发射器");
            return result;
        }
        if (frequency <= 0) {
            result.errors.add("载波频率必须大于 0");
            return result;
        }
        if (minHz > 0 && maxHz > 0) {
            if (frequency < minHz || frequency > maxHz) {
                result.errors.add("本机不支持 " + frequency + " Hz（支持范围 "
                        + minHz + "–" + maxHz + " Hz）");
            }
        }
        return result;
    }

    public static Result validateAll(int frequency, int[] pattern, int minHz, int maxHz,
                                     boolean emitterAvailable) {
        Result result = validateFrequency(frequency, minHz, maxHz, emitterAvailable);
        Result patternResult = validatePattern(pattern);
        result.errors.addAll(patternResult.errors);
        result.warnings.addAll(patternResult.warnings);
        return result;
    }
}
