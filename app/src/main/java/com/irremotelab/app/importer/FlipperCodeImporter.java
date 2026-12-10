package com.irremotelab.app.importer;

import com.irremotelab.app.infrared.HexUtils;
import com.irremotelab.app.infrared.NecTiming;
import com.irremotelab.app.infrared.RawUtils;
import com.irremotelab.app.infrared.protocol.ExtendedNecEncoder;
import com.irremotelab.app.infrared.protocol.NecEncoder;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Flipper IR file parser. Raw signals are preserved as raw. Parsed NEC and
 * NECext are converted using their actual address width; unrecognised parsed
 * protocols are rejected rather than decoded as NEC.
 */
public final class FlipperCodeImporter {
    private FlipperCodeImporter() {
    }

    public static ImportResult importIr(String text) {
        ImportResult result = new ImportResult();
        result.detectedFormat = "Flipper IR";
        if (text == null || text.trim().isEmpty()) {
            result.addError("Flipper IR 文件为空");
            return result;
        }
        Map<String, String> block = new LinkedHashMap<>();
        String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        int lineNumber = 0;
        for (String rawLine : lines) {
            lineNumber++;
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                flush(block, result, lineNumber);
                block = new LinkedHashMap<>();
                continue;
            }
            int colon = line.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String key = line.substring(0, colon).trim().toLowerCase(Locale.US);
            String value = line.substring(colon + 1).trim();
            if ("filetype".equals(key) || "version".equals(key)) {
                continue;
            }
            block.put(key, value);
        }
        flush(block, result, lineNumber);
        if (result.codes.isEmpty() && result.errors.isEmpty()) {
            result.addError("未在 Flipper IR 文件中找到信号");
        }
        return result;
    }

    private static void flush(Map<String, String> block, ImportResult result, int lineNumber) {
        if (block.isEmpty() || !block.containsKey("type")) {
            return;
        }
        try {
            String type = block.getOrDefault("type", "").toLowerCase(Locale.US);
            if (!"raw".equals(type) && !"parsed".equals(type)) {
                result.addError("第 " + lineNumber + " 行附近的 type 不支持：" + type);
                return;
            }
            ImportedCode code = new ImportedCode();
            code.name = block.getOrDefault("name", "Flipper 信号");
            code.source = "Flipper IR";
            code.license = "用户导入文件，许可证未声明";
            code.verified = false;
            String frequencyText = block.get("frequency");
            if (frequencyText != null) {
                code.frequency = Integer.parseInt(frequencyText.trim());
                code.frequencyVerified = true;
            } else {
                code.frequency = 38000;
                code.frequencyVerified = false;
            }
            String rawData = block.get("data");
            if ("raw".equals(type)) {
                if (rawData == null) {
                    result.addError("“" + code.name + "” type: raw 但缺少 data");
                    return;
                }
                code.protocol = "RAW";
                code.rawPattern = RawUtils.parseRaw(rawData);
                code.bitCount = 0;
                result.codes.add(code);
                return;
            }

            String protocol = block.getOrDefault("protocol", "");
            String lower = protocol.toLowerCase(Locale.US);
            String addressText = block.get("address");
            String commandText = block.get("command");
            if ("nec".equals(lower) || "nec2".equals(lower) || "necext".equals(lower)) {
                if (addressText == null || commandText == null) {
                    result.addError("“" + code.name + "” parsed NEC 缺少 address/command");
                    return;
                }
                int addressByte = parseLittleEndianByte(addressText);
                int commandByte = parseLittleEndianByte(commandText);
                int[] pattern;
                if ("necext".equals(lower)) {
                    int address16 = parseLittleEndian16(addressText);
                    pattern = ExtendedNecEncoder.encode(address16, commandByte,
                            NecTiming.defaults(), true);
                    code.protocol = "EXTENDED_NEC";
                    code.address = HexUtils.toHex16(address16);
                    code.hexData = String.format(Locale.US, "%02X %02X %02X %02X",
                            address16 & 0xFF, (address16 >> 8) & 0xFF,
                            commandByte & 0xFF, (commandByte ^ 0xFF) & 0xFF);
                } else {
                    int command = commandByte;
                    pattern = NecEncoder.standardFrame(addressByte, command,
                            NecTiming.defaults(), true);
                    code.protocol = "NEC2".equals(lower) ? "NEC2" : "NEC";
                    code.address = HexUtils.toHex8(addressByte);
                    code.hexData = String.format(Locale.US, "%02X %02X %02X %02X",
                            addressByte & 0xFF, (addressByte ^ 0xFF) & 0xFF,
                            commandByte & 0xFF, (commandByte ^ 0xFF) & 0xFF);
                }
                code.rawPattern = pattern;
                code.command = HexUtils.toHex8(commandByte);
                code.bitCount = 32;
                code.bitOrder = "LSB_FIRST";
                code.remark = "由 Flipper parsed 字段转换";
                result.codes.add(code);
                return;
            }
            if (rawData != null) {
                code.protocol = "RAW";
                code.rawPattern = RawUtils.parseRaw(rawData);
                code.remark = "Flipper parsed 协议 " + protocol + " 未内置，按 RAW 数据导入";
                result.codes.add(code);
                return;
            }
            result.addError("“" + code.name + "”使用暂不支持的 parsed 协议“" + protocol
                    + "”，请导出为 RAW");
        } catch (RuntimeException e) {
            result.addError("解析 Flipper 信号失败：" + e.getMessage());
        }
    }

    private static int parseLittleEndianByte(String text) {
        String cleaned = cleanHex(text);
        if (cleaned.length() < 2) {
            throw new IllegalArgumentException("Flipper 地址/指令过短");
        }
        return Integer.parseInt(cleaned.substring(0, 2), 16);
    }

    private static int parseLittleEndian16(String text) {
        String cleaned = cleanHex(text);
        if (cleaned.length() < 4) {
            return parseLittleEndianByte(text);
        }
        int low = Integer.parseInt(cleaned.substring(0, 2), 16);
        int high = Integer.parseInt(cleaned.substring(2, 4), 16);
        return low | (high << 8);
    }

    private static String cleanHex(String text) {
        String cleaned = text.trim().replaceAll("(?i)0x", "").replaceAll("[^0-9a-fA-F]", "");
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("Flipper 十六进制字段为空");
        }
        if ((cleaned.length() & 1) == 1) {
            cleaned = "0" + cleaned;
        }
        return cleaned;
    }
}
