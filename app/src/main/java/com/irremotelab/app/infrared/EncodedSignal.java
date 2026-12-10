package com.irremotelab.app.infrared;

import java.util.Locale;

public final class EncodedSignal {
    public final String protocol;
    public final int frequency;
    public final int[] pattern;
    public final String hexData;
    public final int bitCount;
    public final String note;

    public EncodedSignal(String protocol, int frequency, int[] pattern,
                         String hexData, int bitCount, String note) {
        this.protocol = protocol;
        this.frequency = frequency;
        this.pattern = pattern == null ? new int[0] : pattern.clone();
        this.hexData = hexData == null ? "" : hexData;
        this.bitCount = bitCount;
        this.note = note == null ? "" : note;
    }

    public long totalDurationUs() {
        return RawUtils.totalDurationUs(pattern);
    }

    public String rawText() {
        return RawUtils.formatRaw(pattern);
    }

    public String summary() {
        return String.format(Locale.US, "%s · %d Hz · %d bit · %d pulses · %.1f ms",
                protocol, frequency, bitCount, pattern.length, totalDurationUs() / 1000.0);
    }
}
