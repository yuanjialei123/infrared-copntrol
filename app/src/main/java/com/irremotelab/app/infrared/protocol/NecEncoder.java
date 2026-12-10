package com.irremotelab.app.infrared.protocol;

import com.irremotelab.app.infrared.NecTiming;

/**
 * Pure-Java NEC frame encoder. Bit order is configurable per request; NEC
 * transmissions use least-significant-bit-first order by convention.
 */
public final class NecEncoder {
    private NecEncoder() {
    }

    public static int[] encode(byte[] bytes, int bitCount, boolean lsbFirst, NecTiming timing) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("NEC 数据字节为空");
        }
        if (bitCount <= 0) {
            bitCount = bytes.length * 8;
        }
        if (bitCount > bytes.length * 8) {
            throw new IllegalArgumentException("数据位数超过字节容量");
        }
        if (bitCount > 512) {
            throw new IllegalArgumentException("自定义 NEC 位数过大");
        }
        timing.validate();

        int[] pattern = new int[2 + bitCount * 2 + 1];
        int index = 0;
        pattern[index++] = timing.headerMarkUs;
        pattern[index++] = timing.headerSpaceUs;
        for (int bit = 0; bit < bitCount; bit++) {
            int value = bytes[bit / 8] & 0xFF;
            int shift = lsbFirst ? (bit % 8) : (7 - (bit % 8));
            boolean one = ((value >> shift) & 1) == 1;
            pattern[index++] = one ? timing.oneMarkUs : timing.zeroMarkUs;
            pattern[index++] = one ? timing.oneSpaceUs : timing.zeroSpaceUs;
        }
        pattern[index] = timing.stopMarkUs;
        return pattern;
    }

    public static int[] standardFrame(int address, int command, NecTiming timing, boolean lsbFirst) {
        int a = address & 0xFF;
        int c = command & 0xFF;
        byte[] data = new byte[]{(byte) a, (byte) (a ^ 0xFF), (byte) c, (byte) (c ^ 0xFF)};
        return encode(data, 32, lsbFirst, timing);
    }
}
