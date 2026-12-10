package com.irremotelab.app.infrared.protocol;

import com.irremotelab.app.infrared.HexUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Decodes learned Pronto HEX (0000 format). The carrier frequency is part of
 * the data and must not be silently forced to 38 kHz.
 */
public final class ProntoEncoder {
    private static final double PRONTO_CLOCK_US = 0.241246;

    private ProntoEncoder() {
    }

    public static final class ProntoSignal {
        public final int frequencyHz;
        public final int[] pattern;
        public final int burstPairs;

        ProntoSignal(int frequencyHz, int[] pattern, int burstPairs) {
            this.frequencyHz = frequencyHz;
            this.pattern = pattern;
            this.burstPairs = burstPairs;
        }
    }

    public static ProntoSignal decode(String prontoHex) {
        if (prontoHex == null || prontoHex.trim().isEmpty()) {
            throw new IllegalArgumentException("Pronto HEX 为空");
        }
        List<String> tokens = HexUtils.splitTokens(prontoHex);
        if (tokens.size() < 6) {
            throw new IllegalArgumentException("Pronto HEX 数据过短");
        }
        List<Integer> words = new ArrayList<>();
        for (String token : tokens) {
            int value;
            try {
                value = Integer.parseInt(token, 16);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Pronto HEX 含有非法十六进制值：" + token);
            }
            if (value < 0 || value > 0xFFFF) {
                throw new IllegalArgumentException("Pronto 原始码字必须在 0x0000..0xFFFF");
            }
            words.add(value);
        }
        int intro = words.get(0);
        if (intro != 0x0000 && intro != 0x0100) {
            throw new IllegalArgumentException("不支持的 Pronto 类型："
                    + String.format(java.util.Locale.US, "%04X", intro));
        }
        int frequencyWord = words.get(1);
        if (frequencyWord == 0) {
            throw new IllegalArgumentException("Pronto 频率码字不能为 0");
        }
        int frequencyHz = (int) Math.round(1_000_000.0 / (frequencyWord * PRONTO_CLOCK_US));
        if (frequencyHz < 15000 || frequencyHz > 60000) {
            throw new IllegalArgumentException("Pronto 频率超出合理范围：" + frequencyHz + " Hz");
        }
        int sequence1Pairs = words.get(2);
        int sequence2Pairs = words.get(3);
        int expected = 4 + (sequence1Pairs + sequence2Pairs) * 2;
        if (expected > words.size()) {
            throw new IllegalArgumentException("Pronto 数据不完整：需要 " + expected
                    + " 个码字，实际 " + words.size());
        }
        double periodUs = 1_000_000.0 / frequencyHz;
        int count = (sequence1Pairs + sequence2Pairs) * 2;
        int[] pattern = new int[count];
        for (int i = 0; i < count; i++) {
            int raw = words.get(4 + i);
            if (raw <= 0) {
                throw new IllegalArgumentException("Pronto 时长不能为 0");
            }
            long duration = Math.round(raw * periodUs);
            if (duration <= 0 || duration > 1_200_000L) {
                throw new IllegalArgumentException("Pronto 时长超出范围");
            }
            pattern[i] = (int) duration;
        }
        return new ProntoSignal(frequencyHz, pattern, sequence1Pairs + sequence2Pairs);
    }
}
