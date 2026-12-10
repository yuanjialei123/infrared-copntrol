package com.irremotelab.app.infrared.protocol;

import com.irremotelab.app.infrared.RawUtils;

public final class RawEncoder {
    private RawEncoder() {
    }

    public static int[] encode(String rawText) {
        return RawUtils.parseRaw(rawText);
    }
}
