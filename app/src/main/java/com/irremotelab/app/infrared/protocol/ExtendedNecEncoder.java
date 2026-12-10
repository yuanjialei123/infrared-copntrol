package com.irremotelab.app.infrared.protocol;

import com.irremotelab.app.infrared.NecTiming;

/**
 * Extended NEC uses a 16-bit address (low byte then high byte) and does not
 * invert the address. The command is still followed by its one's complement.
 */
public final class ExtendedNecEncoder {
    private ExtendedNecEncoder() {
    }

    public static int[] encode(int address16, int command, NecTiming timing, boolean lsbFirst) {
        if (address16 < 0 || address16 > 0xFFFF) {
            throw new IllegalArgumentException("Extended NEC 地址必须在 0x0000..0xFFFF");
        }
        int c = command & 0xFF;
        byte[] data = new byte[]{
                (byte) (address16 & 0xFF),
                (byte) ((address16 >> 8) & 0xFF),
                (byte) c,
                (byte) (c ^ 0xFF)
        };
        return NecEncoder.encode(data, 32, lsbFirst, timing);
    }
}
