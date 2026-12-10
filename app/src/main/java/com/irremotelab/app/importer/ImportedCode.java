package com.irremotelab.app.importer;

import com.irremotelab.app.data.entity.InfraredCode;
import com.irremotelab.app.infrared.EncodingRequest;
import com.irremotelab.app.infrared.EncodedSignal;
import com.irremotelab.app.infrared.HexUtils;
import com.irremotelab.app.infrared.InfraredEncoder;
import com.irremotelab.app.infrared.RawUtils;

import java.util.Locale;

/**
 * Platform-independent imported code model. Importers never mark data verified
 * unless the source explicitly does, and never invent a carrier frequency.
 */
public class ImportedCode {
    public String name = "";
    public String brand = "";
    public String deviceType = "";
    public String deviceModel = "";
    public String function = "";
    public String protocol = "";
    public int frequency = 38000;
    public boolean frequencyVerified = false;
    public String address = "";
    public String command = "";
    public String hexData = "";
    public int[] rawPattern = new int[0];
    public int bitCount = 0;
    public String bitOrder = "LSB_FIRST";
    public int repeatCount = 0;
    public int repeatInterval = 0;
    public String source = "";
    public String sourceUrl = "";
    public String sourceProfile = "";
    public String license = "";
    public boolean verified = false;
    public String verificationStatus = "UNVERIFIED";
    public String remark = "";

    public ImportedCode() {
    }

    public ImportedCode(String name, String protocol, int frequency) {
        this.name = name;
        this.protocol = protocol;
        this.frequency = frequency;
    }

    public boolean hasSignal() {
        return (rawPattern != null && rawPattern.length > 0)
                || (hexData != null && !hexData.trim().isEmpty())
                || (protocol.equalsIgnoreCase("PRONTO") && hexData != null);
    }

    /**
     * Fills rawPattern from HEX/NEC parameters where possible. Returns this for
     * fluent importer use.
     */
    public ImportedCode normalize() {
        if (rawPattern == null) {
            rawPattern = new int[0];
        }
        if (name == null || name.trim().isEmpty()) {
            name = "未命名编码";
        }
        if (frequency <= 0) {
            frequency = 38000;
            frequencyVerified = false;
        }
        if (bitOrder == null || bitOrder.trim().isEmpty()) {
            bitOrder = "LSB_FIRST";
        }
        if (rawPattern.length == 0 && hexData != null && !hexData.trim().isEmpty()) {
            try {
                EncodingRequest request = new EncodingRequest();
                request.protocol = InfraredEncoder.normalize(protocol);
                request.frequency = frequency;
                request.hexData = hexData;
                request.bitCount = bitCount;
                request.lsbFirst = !"MSB_FIRST".equalsIgnoreCase(bitOrder);
                request.repeatCount = Math.max(0, repeatCount);
                request.repeatIntervalUs = Math.max(0, repeatInterval);
                EncodedSignal signal = InfraredEncoder.encode(request);
                rawPattern = signal.pattern;
                frequency = signal.frequency;
                if (hexData.isEmpty()) {
                    hexData = signal.hexData;
                }
            } catch (RuntimeException ignored) {
                // Keep the imported data for manual research instead of dropping it.
                remark = appendRemark(remark, "未能自动生成 RAW：" + ignored.getMessage());
            }
        }
        if ((hexData == null || hexData.trim().isEmpty()) && rawPattern.length > 0
                && !"RAW".equalsIgnoreCase(protocol)) {
            // Do not fabricate a byte representation for an arbitrary raw frame.
            hexData = "";
        }
        return this;
    }

    private static String appendRemark(String original, String extra) {
        if (extra == null || extra.trim().isEmpty()) {
            return original == null ? "" : original;
        }
        if (original == null || original.trim().isEmpty()) {
            return extra;
        }
        return original + "\n" + extra;
    }

    public InfraredCode toEntity() {
        normalize();
        InfraredCode code = new InfraredCode();
        code.name = name;
        code.brand = brand == null ? "" : brand;
        code.deviceType = deviceType == null ? "" : deviceType;
        code.deviceModel = deviceModel == null ? "" : deviceModel;
        code.function = function == null ? "" : function;
        code.protocol = protocol == null ? "" : protocol;
        code.frequency = frequency;
        code.frequencyVerified = frequencyVerified;
        code.address = address == null ? "" : address;
        code.command = command == null ? "" : command;
        code.hexData = normalizeHexForStorage(hexData, protocol);
        code.rawPattern = rawPattern;
        code.bitCount = bitCount;
        code.bitOrder = bitOrder;
        code.repeatCount = repeatCount;
        code.repeatInterval = repeatInterval;
        code.source = source == null ? "" : source;
        code.sourceUrl = sourceUrl == null ? "" : sourceUrl;
        code.sourceProfile = sourceProfile == null ? "" : sourceProfile;
        code.license = license == null ? "" : license;
        code.verified = verified;
        code.verificationStatus = verified ? "VERIFIED" : "UNVERIFIED";
        code.createdAt = System.currentTimeMillis();
        code.updatedAt = code.createdAt;
        code.remark = remark == null ? "" : remark;
        return code;
    }

    private static String normalizeHexForStorage(String hex, String protocol) {
        if (hex == null || hex.trim().isEmpty()) {
            return "";
        }
        if ("PRONTO".equalsIgnoreCase(protocol)) {
            return hex.trim().toUpperCase(Locale.US);
        }
        try {
            return HexUtils.formatHexBytes(HexUtils.parseHexBytes(hex));
        } catch (RuntimeException e) {
            return hex.trim().toUpperCase(Locale.US);
        }
    }

    public String rawText() {
        return RawUtils.formatRaw(rawPattern);
    }
}
