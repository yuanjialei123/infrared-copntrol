package com.irremotelab.app.infrared;

import android.content.Context;
import android.hardware.ConsumerIrManager;
import android.os.Build;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Thin Android wrapper around ConsumerIrManager. All validation is done before
 * the framework call and every transmitter exception is converted to a result.
 */
public final class InfraredManager {
    private final Context context;
    private HardwareInfo hardwareInfo;

    public InfraredManager(Context context) {
        this.context = context.getApplicationContext();
        this.hardwareInfo = detect();
    }

    public HardwareInfo getHardwareInfo() {
        return hardwareInfo;
    }

    public HardwareInfo refresh() {
        hardwareInfo = detect();
        return hardwareInfo;
    }

    private HardwareInfo detect() {
        String manufacturer = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER;
        String model = Build.MODEL == null ? "" : Build.MODEL;
        ConsumerIrManager ir = getIrManager();
        if (ir == null) {
            return HardwareInfo.unavailable(manufacturer, model);
        }
        boolean emitter;
        try {
            emitter = ir.hasIrEmitter();
        } catch (RuntimeException e) {
            emitter = false;
        }
        if (!emitter) {
            return HardwareInfo.unavailable(manufacturer, model);
        }
        int min = 0;
        int max = 0;
        List<Integer> frequencies = new ArrayList<>();
        boolean reported = false;
        try {
            ConsumerIrManager.CarrierFrequencyRange[] ranges = ir.getCarrierFrequencies();
            if (ranges != null && ranges.length > 0) {
                reported = true;
                for (ConsumerIrManager.CarrierFrequencyRange range : ranges) {
                    if (range == null) {
                        continue;
                    }
                    int rangeMin = range.getMinFrequency();
                    int rangeMax = range.getMaxFrequency();
                    if (rangeMin > 0 && rangeMax >= rangeMin) {
                        if (min == 0 || rangeMin < min) {
                            min = rangeMin;
                        }
                        if (rangeMax > max) {
                            max = rangeMax;
                        }
                        frequencies.add(rangeMin);
                        frequencies.add(rangeMax);
                    }
                }
            }
        } catch (RuntimeException ignored) {
            reported = false;
        }
        if (reported && (min <= 0 || max <= 0)) {
            reported = false;
        }
        Collections.sort(frequencies);
        return new HardwareInfo(true, manufacturer, model, min, max, reported, frequencies);
    }

    private ConsumerIrManager getIrManager() {
        try {
            return (ConsumerIrManager) context.getSystemService(Context.CONSUMER_IR_SERVICE);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public boolean hasEmitter() {
        return hardwareInfo != null && hardwareInfo.emitterAvailable;
    }

    public boolean isFrequencySupported(int frequency) {
        return hardwareInfo != null && hardwareInfo.isFrequencySupported(frequency);
    }

    public TransmitResult transmit(int frequency, int[] pattern) {
        int pulseCount = pattern == null ? 0 : pattern.length;
        long duration = RawUtils.totalDurationUs(pattern);
        if (!hasEmitter()) {
            return TransmitResult.failure("本机没有红外发射器", frequency, pulseCount, duration);
        }
        InfraredValidator.Result validation = InfraredValidator.validateAll(
                frequency, pattern, hardwareInfo.minFrequency, hardwareInfo.maxFrequency, true);
        if (!validation.isValid()) {
            return TransmitResult.failure("参数校验失败：" + validation.errorSummary(),
                    frequency, pulseCount, duration);
        }
        if (hardwareInfo.rangeReported && !hardwareInfo.isFrequencySupported(frequency)) {
            return TransmitResult.failure("本机不支持 " + frequency + " Hz 载波",
                    frequency, pulseCount, duration);
        }
        ConsumerIrManager ir = getIrManager();
        if (ir == null) {
            return TransmitResult.failure("无法获取红外服务", frequency, pulseCount, duration);
        }
        try {
            ir.transmit(frequency, pattern);
            return TransmitResult.success(frequency, pulseCount, duration);
        } catch (SecurityException e) {
            return TransmitResult.failure("缺少 TRANSMIT_IR 权限或被系统拒绝",
                    frequency, pulseCount, duration);
        } catch (IllegalArgumentException e) {
            return TransmitResult.failure("系统拒绝红外参数：" + e.getMessage(),
                    frequency, pulseCount, duration);
        } catch (RuntimeException e) {
            String message = e.getMessage();
            if (message == null || message.trim().isEmpty()) {
                message = e.getClass().getSimpleName();
            }
            return TransmitResult.failure("红外发射异常：" + message,
                    frequency, pulseCount, duration);
        }
    }
}
