package com.irremotelab.app.infrared.protocol;

import com.irremotelab.app.infrared.HexUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reverse-parses a raw pulse train into NEC-family bytes. It deliberately
 * reports uncertainty instead of pretending every raw signal is valid NEC.
 */
public final class NecDecoder {
    private static final int MIN_HEADER_MARK = 6500;
    private static final int MAX_HEADER_MARK = 11500;
    private static final int MIN_HEADER_SPACE = 3200;
    private static final int MAX_HEADER_SPACE = 5800;
    private static final int MIN_BIT_MARK = 250;
    private static final int MAX_BIT_MARK = 1000;
    private static final int SPACE_ONE_THRESHOLD = 1000;
    private static final int MAX_DECODED_BITS = 256;

    private NecDecoder() {
    }

    public static final class DecodedNec {
        public final boolean valid;
        public final String message;
        public final byte[] data;
        public final int bitCount;
        public final boolean addressInverseValid;
        public final boolean commandInverseValid;
        public final String addressText;
        public final String commandText;
        public final String hexData;
        public final List<String> warnings = new ArrayList<>();

        DecodedNec(boolean valid, String message, byte[] data, int bitCount,
                   boolean addressInverseValid, boolean commandInverseValid,
                   String addressText, String commandText) {
            this.valid = valid;
            this.message = message;
            this.data = data;
            this.bitCount = bitCount;
            this.addressInverseValid = addressInverseValid;
            this.commandInverseValid = commandInverseValid;
            this.addressText = addressText;
            this.commandText = commandText;
            this.hexData = data == null ? "" : HexUtils.formatHexBytes(data);
        }
    }

    private static DecodedNec failure(String message) {
        return new DecodedNec(false, message, new byte[0], 0, false, false, "", "");
    }

    public static DecodedNec decode(int[] pattern) {
        if (pattern == null || pattern.length < 5) {
            return failure("RAW 数据过短，无法解析 NEC");
        }
        if (pattern[0] < MIN_HEADER_MARK || pattern[0] > MAX_HEADER_MARK) {
            return failure("引导 Mark 不符合 NEC 范围（实际 " + pattern[0] + " μs）");
        }
        if (pattern[1] < MIN_HEADER_SPACE || pattern[1] > MAX_HEADER_SPACE) {
            return failure("引导 Space 不符合 NEC 范围（实际 " + pattern[1] + " μs）");
        }
        List<Integer> bits = new ArrayList<>();
        int index = 2;
        while (index + 1 < pattern.length) {
            int mark = pattern[index];
            int space = pattern[index + 1];
            if (mark < MIN_BIT_MARK || mark > MAX_BIT_MARK) {
                return failure("第 " + (bits.size() + 1) + " 位 Mark 不符合 NEC 范围");
            }
            if (space <= 0) {
                return failure("数据位 Space 非法");
            }
            bits.add(space > SPACE_ONE_THRESHOLD ? 1 : 0);
            if (bits.size() > MAX_DECODED_BITS) {
                return failure("解码位数过多");
            }
            index += 2;
        }
        if (index != pattern.length - 1) {
            return failure("RAW 数组结构不完整，缺少结束 Mark");
        }
        int stop = pattern[pattern.length - 1];
        if (stop < MIN_BIT_MARK || stop > MAX_BIT_MARK) {
            return failure("结束 Mark 不符合 NEC 范围");
        }
        if (bits.size() < 16 || bits.size() % 8 != 0) {
            return failure("NEC 数据位数不是 8 的整数倍（" + bits.size() + " bit）");
        }
        byte[] data = new byte[bits.size() / 8];
        for (int i = 0; i < bits.size(); i++) {
            if (bits.get(i) == 1) {
                data[i / 8] |= (byte) (1 << (i % 8));
            }
        }
        boolean addrInv = data.length >= 2
                && ((data[0] ^ data[1]) & 0xFF) == 0xFF;
        boolean cmdInv = data.length >= 4
                && ((data[2] ^ data[3]) & 0xFF) == 0xFF;
        String addressText;
        if (data.length >= 2) {
            if (addrInv) {
                addressText = HexUtils.toHex8(data[0] & 0xFF);
            } else {
                addressText = HexUtils.toHex16((data[0] & 0xFF) | ((data[1] & 0xFF) << 8));
            }
        } else {
            addressText = "";
        }
        String commandText = data.length >= 3 ? HexUtils.toHex8(data[2] & 0xFF) : "";
        DecodedNec result = new DecodedNec(true, "解析成功", data, bits.size(),
                addrInv, cmdInv, addressText, commandText);
        if (!addrInv) {
            result.warnings.add("地址反码校验失败，可能是 Extended NEC 或自定义协议");
        }
        if (data.length >= 4 && !cmdInv) {
            result.warnings.add("指令反码校验失败，数据可能不是标准 NEC");
        }
        if (data.length > 4) {
            result.warnings.add("检测到 " + data.length + " 字节数据帧（" + bits.size()
                    + " bit），可能是厂商扩展帧");
        }
        if (bits.size() == 32 && addrInv && cmdInv) {
            result.warnings.add("标准 NEC 32 位结构，地址与指令反码均有效");
        }
        return result;
    }

    public static String describe(DecodedNec decoded) {
        if (decoded == null || !decoded.valid) {
            return decoded == null ? "未解析" : decoded.message;
        }
        StringBuilder builder = new StringBuilder();
        builder.append(String.format(Locale.US, "%d bit · %s", decoded.bitCount, decoded.hexData));
        if (!decoded.addressText.isEmpty()) {
            builder.append("\n地址：").append(decoded.addressText)
                    .append(decoded.addressInverseValid ? "（反码有效）" : "（反码无效/扩展）");
        }
        if (!decoded.commandText.isEmpty()) {
            builder.append("\n指令：").append(decoded.commandText)
                    .append(decoded.commandInverseValid ? "（反码有效）" : "（反码无效）");
        }
        for (String warning : decoded.warnings) {
            builder.append("\n• ").append(warning);
        }
        return builder.toString();
    }
}
