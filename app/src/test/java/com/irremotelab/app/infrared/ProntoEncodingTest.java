package com.irremotelab.app.infrared;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.irremotelab.app.infrared.protocol.ProntoEncoder;

import org.junit.Test;

public class ProntoEncodingTest {
    @Test
    public void prontoCarrierAndDurationsAreDecodedFromHeader() {
        // 006D = 109 -> 1,000,000 / (109 * 0.241246) = 38029 Hz
        String pronto = "0000 006D 0004 0000 0156 00AB 0015 0041 0015 0015 0015 0041";
        ProntoEncoder.ProntoSignal signal = ProntoEncoder.decode(pronto);
        assertTrue(signal.frequencyHz >= 37900 && signal.frequencyHz <= 38100);
        assertEquals(8, signal.pattern.length);
        assertTrue(Math.abs(signal.pattern[0] - 8993) < 15);
        assertTrue(Math.abs(signal.pattern[1] - 4497) < 15);
        assertTrue(Math.abs(signal.pattern[2] - 552) < 10);
        assertTrue(Math.abs(signal.pattern[3] - 1709) < 15);
    }

    @Test
    public void prontoProtocolOverridesRequestedFrequency() {
        EncodingRequest request = new EncodingRequest();
        request.protocol = "PRONTO";
        request.frequency = 56000;
        request.hexData = "0000 006D 0002 0000 0156 00AB 0015 0041";
        EncodedSignal signal = InfraredEncoder.encode(request);
        assertEquals(38029, signal.frequency);
        assertEquals(4, signal.pattern.length);
    }

    @Test
    public void invalidProntoIsRejected() {
        try {
            ProntoEncoder.decode("0000 0000 0001 0000 0001 0001");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("频率"));
        }
        try {
            ProntoEncoder.decode("1234 006D 0001 0000 0001 0001");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("Pronto"));
        }
        try {
            ProntoEncoder.decode("0000 006D 0000 0000");
            org.junit.Assert.fail("Pronto 数据过短应抛出异常");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("过短"));
        }
    }
}
