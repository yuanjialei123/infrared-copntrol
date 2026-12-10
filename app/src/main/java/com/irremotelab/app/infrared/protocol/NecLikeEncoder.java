package com.irremotelab.app.infrared.protocol;

import com.irremotelab.app.infrared.HexUtils;
import com.irremotelab.app.infrared.NecTiming;

/**
 * NEC-like frames reuse NEC timings but allow arbitrary byte lengths, for
 * example the 48-bit Midea candidate 01 FE 03 FC 03 FC.
 */
public final class NecLikeEncoder {
    private NecLikeEncoder() {
    }

    public static int[] encode(String hexData, int bitCount, boolean lsbFirst, NecTiming timing) {
        byte[] bytes = HexUtils.parseHexBytes(hexData);
        return NecEncoder.encode(bytes, bitCount, lsbFirst, timing);
    }
}
