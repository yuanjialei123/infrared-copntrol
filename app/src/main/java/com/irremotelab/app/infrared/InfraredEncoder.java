package com.irremotelab.app.infrared;

import com.irremotelab.app.infrared.protocol.ExtendedNecEncoder;
import com.irremotelab.app.infrared.protocol.NecEncoder;
import com.irremotelab.app.infrared.protocol.NecLikeEncoder;
import com.irremotelab.app.infrared.protocol.ProntoEncoder;
import com.irremotelab.app.infrared.protocol.RawEncoder;

import java.util.Locale;

/**
 * Facade for all protocol encoders. Pure Java so it can be unit tested on the
 * JVM without Android framework classes.
 */
public final class InfraredEncoder {
    public static final String PROTOCOL_NEC = "NEC";
    public static final String PROTOCOL_NEC2 = "NEC2";
    public static final String PROTOCOL_EXTENDED_NEC = "EXTENDED_NEC";
    public static final String PROTOCOL_NEC_LIKE = "NEC_LIKE";
    public static final String PROTOCOL_RAW = "RAW";
    public static final String PROTOCOL_PRONTO = "PRONTO";

    private InfraredEncoder() {
    }

    public static EncodedSignal encode(EncodingRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("编码参数为空");
        }
        int frequency = request.frequency > 0 ? request.frequency : 38000;
        String protocol = normalize(request.protocol);
        try {
            int[] pattern;
            String hex = request.hexData == null ? "" : request.hexData.trim();
            int bitCount = request.bitCount;
            String note = "";
            switch (protocol) {
                case PROTOCOL_RAW: {
                    String rawText = request.rawData != null && !request.rawData.trim().isEmpty()
                            ? request.rawData : request.hexData;
                    pattern = RawEncoder.encode(rawText);
                    bitCount = 0;
                    note = "RAW 原始脉冲，协议未知";
                    break;
                }
                case PROTOCOL_PRONTO: {
                    String prontoText = request.hexData != null && !request.hexData.trim().isEmpty()
                            ? request.hexData : request.rawData;
                    ProntoEncoder.ProntoSignal signal = ProntoEncoder.decode(prontoText);
                    pattern = signal.pattern;
                    frequency = signal.frequencyHz;
                    bitCount = 0;
                    note = "Pronto 内嵌载波频率 " + frequency + " Hz，已覆盖输入频率";
                    break;
                }
                case PROTOCOL_EXTENDED_NEC: {
                    if (!hex.isEmpty()) {
                        byte[] bytes = HexUtils.parseHexBytes(hex);
                        if (bitCount <= 0) {
                            bitCount = bytes.length * 8;
                        }
                        pattern = NecEncoder.encode(bytes, bitCount, request.lsbFirst,
                                request.timing == null ? NecTiming.defaults() : request.timing);
                    } else {
                        int address = HexUtils.parseInteger(request.address);
                        int command = HexUtils.parseInteger(request.command);
                        pattern = ExtendedNecEncoder.encode(address, command,
                                request.timing == null ? NecTiming.defaults() : request.timing,
                                request.lsbFirst);
                        hex = String.format(Locale.US, "%02X %02X %02X %02X",
                                address & 0xFF, (address >> 8) & 0xFF,
                                command & 0xFF, (command ^ 0xFF) & 0xFF);
                        bitCount = 32;
                        note = "16 位地址 + 指令 + 指令反码";
                    }
                    if (request.hexData != null && !request.hexData.trim().isEmpty()) {
                        note = "Extended NEC 自定义字节帧";
                    }
                    break;
                }
                case PROTOCOL_NEC:
                case PROTOCOL_NEC2: {
                    if (!hex.isEmpty()) {
                        byte[] bytes = HexUtils.parseHexBytes(hex);
                        if (bitCount <= 0) {
                            bitCount = bytes.length * 8;
                        }
                        pattern = NecEncoder.encode(bytes, bitCount, request.lsbFirst,
                                request.timing == null ? NecTiming.defaults() : request.timing);
                        note = "NEC 自定义 HEX 帧";
                    } else {
                        int address = HexUtils.parseInteger(request.address);
                        int command = HexUtils.parseInteger(request.command);
                        if (address < 0 || address > 0xFF || command < 0 || command > 0xFF) {
                            throw new IllegalArgumentException("标准 NEC 地址/指令须为 0..255；16 位地址请用 Extended NEC");
                        }
                        pattern = NecEncoder.standardFrame(address, command,
                                request.timing == null ? NecTiming.defaults() : request.timing,
                                request.lsbFirst);
                        hex = String.format(Locale.US, "%02X %02X %02X %02X",
                                address & 0xFF, (address ^ 0xFF) & 0xFF,
                                command & 0xFF, (command ^ 0xFF) & 0xFF);
                        bitCount = 32;
                        note = PROTOCOL_NEC2.equals(protocol)
                                ? "NEC2 时序；重复帧由发射参数控制"
                                : "标准 NEC，地址与指令自动附加反码";
                    }
                    break;
                }
                case PROTOCOL_NEC_LIKE: {
                    if (hex.isEmpty()) {
                        throw new IllegalArgumentException("NEC-like 编码必须提供完整 HEX 字节");
                    }
                    byte[] bytes = HexUtils.parseHexBytes(hex);
                    if (bitCount <= 0) {
                        bitCount = bytes.length * 8;
                    }
                    pattern = NecLikeEncoder.encode(hex, bitCount, request.lsbFirst,
                            request.timing == null ? NecTiming.defaults() : request.timing);
                    note = "NEC 类自定义长度帧，未假设地址结构";
                    break;
                }
                default:
                    throw new IllegalArgumentException("未知协议：" + request.protocol);
            }

            if (request.repeatCount > 0) {
                if (request.repeatCount > 20) {
                    throw new IllegalArgumentException("额外重复帧不能超过 20 次");
                }
                long estimated = (long) pattern.length * (request.repeatCount + 1)
                        + (request.repeatIntervalUs > 0 ? request.repeatCount : 0);
                if (estimated > InfraredValidator.MAX_PATTERN_ELEMENTS) {
                    throw new IllegalArgumentException("重复后脉冲数量超过安全限制");
                }
                pattern = RawUtils.repeat(pattern, request.repeatCount,
                        Math.max(0, request.repeatIntervalUs));
            }
            InfraredValidator.Result validation = InfraredValidator.validatePattern(pattern);
            if (!validation.isValid()) {
                throw new IllegalArgumentException(validation.errorSummary());
            }
            if (hex.isEmpty() && bitCount > 0) {
                hex = request.hexData == null ? "" : request.hexData.trim();
            }
            return new EncodedSignal(displayProtocol(protocol), frequency, pattern, hex, bitCount, note);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("生成红外编码失败：" + e.getMessage(), e);
        }
    }

    public static String normalize(String protocol) {
        if (protocol == null) {
            return PROTOCOL_NEC;
        }
        String value = protocol.trim().toUpperCase(Locale.US).replace('-', '_').replace(' ', '_');
        switch (value) {
            case "EXTENDED_NEC":
            case "NECEXT":
            case "NEC_EXT":
                return PROTOCOL_EXTENDED_NEC;
            case "NEC2":
                return PROTOCOL_NEC2;
            case "NEC_LIKE":
            case "NECLIKE":
            case "NEC_LIKE_48":
                return PROTOCOL_NEC_LIKE;
            case "RAW":
                return PROTOCOL_RAW;
            case "PRONTO":
            case "PRONTO_HEX":
                return PROTOCOL_PRONTO;
            default:
                return PROTOCOL_NEC;
        }
    }

    private static String displayProtocol(String normalized) {
        switch (normalized) {
            case PROTOCOL_EXTENDED_NEC:
                return "Extended NEC";
            case PROTOCOL_NEC2:
                return "NEC2";
            case PROTOCOL_NEC_LIKE:
                return "NEC-like";
            case PROTOCOL_RAW:
                return "RAW";
            case PROTOCOL_PRONTO:
                return "Pronto HEX";
            default:
                return "NEC";
        }
    }
}
