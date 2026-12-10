package com.irremotelab.app.infrared;

public final class TransmitResult {
    public final boolean success;
    public final String message;
    public final int frequency;
    public final int pulseCount;
    public final long totalDurationUs;

    private TransmitResult(boolean success, String message, int frequency,
                           int pulseCount, long totalDurationUs) {
        this.success = success;
        this.message = message;
        this.frequency = frequency;
        this.pulseCount = pulseCount;
        this.totalDurationUs = totalDurationUs;
    }

    public static TransmitResult success(int frequency, int pulseCount, long durationUs) {
        return new TransmitResult(true, "红外指令已提交给系统", frequency, pulseCount, durationUs);
    }

    public static TransmitResult failure(String message, int frequency, int pulseCount, long durationUs) {
        return new TransmitResult(false, message, frequency, pulseCount, durationUs);
    }
}
