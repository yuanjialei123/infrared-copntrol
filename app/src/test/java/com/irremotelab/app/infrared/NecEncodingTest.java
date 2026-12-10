package com.irremotelab.app.infrared;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.irremotelab.app.infrared.protocol.ExtendedNecEncoder;
import com.irremotelab.app.infrared.protocol.NecDecoder;
import com.irremotelab.app.infrared.protocol.NecEncoder;

import org.junit.Test;

public class NecEncodingTest {
    @Test
    public void standardNecFrameHas67Pulses() {
        int[] pattern = NecEncoder.standardFrame(0x01, 0x03, NecTiming.defaults(), true);
        assertEquals(67, pattern.length);
        assertEquals(9000, pattern[0]);
        assertEquals(4500, pattern[1]);
        assertEquals(560, pattern[2]);
        assertEquals(1690, pattern[3]);
        assertEquals(560, pattern[pattern.length - 1]);
        assertTrue(InfraredValidator.validatePattern(pattern).isValid());
    }

    @Test
    public void standardNecBytesAreAddressAndCommandComplements() {
        int[] pattern = NecEncoder.standardFrame(0x01, 0x03, NecTiming.defaults(), true);
        NecDecoder.DecodedNec decoded = NecDecoder.decode(pattern);
        assertTrue(decoded.valid);
        assertEquals("01 FE 03 FC", decoded.hexData);
        assertEquals("0x01", decoded.addressText);
        assertEquals("0x03", decoded.commandText);
        assertTrue(decoded.addressInverseValid);
        assertTrue(decoded.commandInverseValid);
    }

    @Test
    public void extendedNecUses16BitAddress() {
        int[] pattern = ExtendedNecEncoder.encode(0x1234, 0x56, NecTiming.defaults(), true);
        assertEquals(67, pattern.length);
        NecDecoder.DecodedNec decoded = NecDecoder.decode(pattern);
        assertTrue(decoded.valid);
        assertEquals(32, decoded.bitCount);
        assertEquals("0x1234", decoded.addressText);
        assertEquals("0x56", decoded.commandText);
        assertFalse(decoded.addressInverseValid);
        assertTrue(decoded.commandInverseValid);
    }

    @Test
    public void necLike48BitFrameHas99Pulses() {
        byte[] bytes = HexUtils.parseHexBytes("01 FE 03 FC 03 FC");
        int[] pattern = NecEncoder.encode(bytes, 48, true, NecTiming.defaults());
        assertEquals(99, pattern.length);
        NecDecoder.DecodedNec decoded = NecDecoder.decode(pattern);
        assertTrue(decoded.valid);
        assertEquals(48, decoded.bitCount);
        assertEquals("01 FE 03 FC 03 FC", decoded.hexData);
        assertTrue(decoded.commandInverseValid);
    }

    @Test
    public void lsbFirstBitOrderIsAppliedPerByte() {
        byte[] bytes = new byte[]{(byte) 0x01, (byte) 0xFE, 0x03, (byte) 0xFC};
        int[] lsb = NecEncoder.encode(bytes, 32, true, NecTiming.defaults());
        int[] msb = NecEncoder.encode(bytes, 32, false, NecTiming.defaults());
        // 0x01 LSB-first starts with a one; MSB-first starts with seven zeros.
        assertEquals(1690, lsb[3]);
        assertEquals(565, msb[3]);
        assertEquals(565, msb[5]);
        assertEquals(1690, msb[17]);
    }

    @Test
    public void nec2ProtocolGeneratesSameNecTimingFrame() {
        EncodingRequest request = new EncodingRequest();
        request.protocol = "NEC2";
        request.address = "0x01";
        request.command = "0x03";
        EncodedSignal signal = InfraredEncoder.encode(request);
        assertEquals("NEC2", signal.protocol);
        assertEquals(67, signal.pattern.length);
    }

    @Test
    public void customBitCountAndMsbArePreservedInWaveform() {
        byte[] bytes = HexUtils.parseHexBytes("01 FE 03 FC");
        int[] pattern = NecEncoder.encode(bytes, 32, false, NecTiming.defaults());
        assertEquals(67, pattern.length);
        NecDecoder.DecodedNec decoded = NecDecoder.decode(pattern);
        assertTrue(decoded.valid);
        assertEquals(32, decoded.bitCount);
        // MSB-first frame read by the LSB-oriented decoder yields byte-reversed
        // values. This confirms the bit order was actually applied.
        assertEquals("0x80", decoded.addressText);
        assertEquals("0xC0", decoded.commandText);
    }

    @Test
    public void rawValidationRejectsNonPositiveValues() {
        InfraredValidator.Result result = InfraredValidator.validatePattern(new int[]{9000, 4500, 0, 560});
        assertFalse(result.isValid());
        assertTrue(result.firstError().contains("正数"));
    }

    @Test
    public void commandInverseMismatchIsReported() {
        int[] pattern = NecEncoder.encode(
                HexUtils.parseHexBytes("01 FE 03 00"), 32, true, NecTiming.defaults());
        NecDecoder.DecodedNec decoded = NecDecoder.decode(pattern);
        assertTrue(decoded.valid);
        assertFalse(decoded.commandInverseValid);
        assertTrue(NecDecoder.describe(decoded).contains("反码无效"));
    }

    @Test
    public void hexIssuesFailClearly() {
        try {
            HexUtils.parseHexBytes("01 F");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("偶数"));
        }
        try {
            HexUtils.parseHexBytes("GG");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("非法"));
        }
    }

    @Test
    public void repeatAddsGapAndFrames() {
        int[] base = NecEncoder.standardFrame(0x01, 0x03, NecTiming.defaults(), true);
        int[] repeated = RawUtils.repeat(base, 2, 10000);
        assertEquals(67 * 3 + 2, repeated.length);
        assertArrayEquals(base, java.util.Arrays.copyOfRange(repeated, 0, 67));
        assertEquals(10000, repeated[67]);
    }
}
