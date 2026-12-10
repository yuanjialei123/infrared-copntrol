package com.irremotelab.app.infrared;

import com.irremotelab.app.data.entity.InfraredCode;

public final class CodeSignalFactory {
    private CodeSignalFactory() {
    }

    public static EncodedSignal fromCode(InfraredCode code) {
        if (code == null) {
            throw new IllegalArgumentException("编码不存在");
        }
        if (code.rawPattern != null && code.rawPattern.length > 0) {
            return new EncodedSignal(code.protocol, code.frequency, code.rawPattern,
                    code.hexData, code.bitCount, "已存储 RAW");
        }
        EncodingRequest request = new EncodingRequest();
        request.protocol = code.protocol;
        request.frequency = code.frequency <= 0 ? 38000 : code.frequency;
        request.hexData = code.hexData;
        request.rawData = "RAW".equalsIgnoreCase(code.protocol) ? code.hexData : "";
        request.bitCount = code.bitCount;
        request.lsbFirst = !"MSB_FIRST".equalsIgnoreCase(code.bitOrder);
        request.repeatCount = Math.max(0, code.repeatCount);
        request.repeatIntervalUs = Math.max(0, code.repeatInterval);
        return InfraredEncoder.encode(request);
    }
}
