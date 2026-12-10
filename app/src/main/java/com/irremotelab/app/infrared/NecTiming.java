package com.irremotelab.app.infrared;

/**
 * Timing parameters for NEC-family frames. All values are microseconds.
 */
public final class NecTiming {
    public static final int DEFAULT_HEADER_MARK = 9000;
    public static final int DEFAULT_HEADER_SPACE = 4500;
    public static final int DEFAULT_BIT_MARK = 560;
    public static final int DEFAULT_ZERO_SPACE = 565;
    public static final int DEFAULT_ONE_SPACE = 1690;
    public static final int DEFAULT_STOP_MARK = 560;

    public final int headerMarkUs;
    public final int headerSpaceUs;
    public final int zeroMarkUs;
    public final int zeroSpaceUs;
    public final int oneMarkUs;
    public final int oneSpaceUs;
    public final int stopMarkUs;

    public NecTiming(int headerMarkUs, int headerSpaceUs,
                     int zeroMarkUs, int zeroSpaceUs,
                     int oneMarkUs, int oneSpaceUs,
                     int stopMarkUs) {
        this.headerMarkUs = headerMarkUs;
        this.headerSpaceUs = headerSpaceUs;
        this.zeroMarkUs = zeroMarkUs;
        this.zeroSpaceUs = zeroSpaceUs;
        this.oneMarkUs = oneMarkUs;
        this.oneSpaceUs = oneSpaceUs;
        this.stopMarkUs = stopMarkUs;
    }

    public static NecTiming defaults() {
        return new NecTiming(
                DEFAULT_HEADER_MARK, DEFAULT_HEADER_SPACE,
                DEFAULT_BIT_MARK, DEFAULT_ZERO_SPACE,
                DEFAULT_BIT_MARK, DEFAULT_ONE_SPACE,
                DEFAULT_STOP_MARK);
    }

    public void validate() {
        requirePositive(headerMarkUs, "Header Mark");
        requirePositive(headerSpaceUs, "Header Space");
        requirePositive(zeroMarkUs, "Bit 0 Mark");
        requirePositive(zeroSpaceUs, "Bit 0 Space");
        requirePositive(oneMarkUs, "Bit 1 Mark");
        requirePositive(oneSpaceUs, "Bit 1 Space");
        requirePositive(stopMarkUs, "Stop Mark");
    }

    private static void requirePositive(int value, String name) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " 必须大于 0");
        }
    }
}
