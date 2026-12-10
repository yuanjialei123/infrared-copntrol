package com.irremotelab.app.infrared;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class HardwareInfo {
    public final boolean emitterAvailable;
    public final String manufacturer;
    public final String model;
    public final int minFrequency;
    public final int maxFrequency;
    public final boolean rangeReported;
    public final List<Integer> reportedFrequencies;

    public HardwareInfo(boolean emitterAvailable, String manufacturer, String model,
                        int minFrequency, int maxFrequency, boolean rangeReported,
                        List<Integer> reportedFrequencies) {
        this.emitterAvailable = emitterAvailable;
        this.manufacturer = manufacturer == null ? "" : manufacturer;
        this.model = model == null ? "" : model;
        this.minFrequency = minFrequency;
        this.maxFrequency = maxFrequency;
        this.rangeReported = rangeReported;
        this.reportedFrequencies = reportedFrequencies == null
                ? new ArrayList<>() : new ArrayList<>(reportedFrequencies);
    }

    public static HardwareInfo unavailable(String manufacturer, String model) {
        return new HardwareInfo(false, manufacturer, model, 0, 0, false,
                Collections.emptyList());
    }

    public boolean isFrequencySupported(int frequency) {
        if (!emitterAvailable || frequency <= 0) {
            return false;
        }
        if (!rangeReported) {
            // A few devices do not expose carrier ranges; try a conservative band
            // and let ConsumerIrManager report the final failure.
            return frequency >= 30000 && frequency <= 60000;
        }
        return frequency >= minFrequency && frequency <= maxFrequency;
    }

    public String rangeText() {
        if (!emitterAvailable) {
            return "无红外发射器";
        }
        if (!rangeReported || minFrequency <= 0 || maxFrequency <= 0) {
            return "系统未报告载波范围";
        }
        return String.format(Locale.US, "%d – %d Hz", minFrequency, maxFrequency);
    }

    public String deviceText() {
        String name = (manufacturer + " " + model).trim();
        return name.isEmpty() ? "未知设备" : name;
    }
}
