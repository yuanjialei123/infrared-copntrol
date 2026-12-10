package com.irremotelab.app.infrared;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.irremotelab.app.infrared.protocol.NecEncoder;

import org.junit.Test;

public class ValidationTest {
    @Test
    public void emptyRawIsRejected() {
        assertFalse(InfraredValidator.validatePattern(new int[0]).isValid());
        assertFalse(InfraredValidator.validatePattern(null).isValid());
    }

    @Test
    public void nonPositiveAndOversizedRawAreRejected() {
        assertFalse(InfraredValidator.validatePattern(new int[]{9000, -1}).isValid());
        assertFalse(InfraredValidator.validatePattern(
                new int[]{9000, 0, 560}).isValid());
        int[] tooLong = new int[2050];
        java.util.Arrays.fill(tooLong, 100);
        assertFalse(InfraredValidator.validatePattern(tooLong).isValid());
    }

    @Test
    public void frequencyOutsideHardwareRangeIsRejected() {
        assertTrue(InfraredValidator.validateFrequency(38000, 30000, 40000, true).isValid());
        assertFalse(InfraredValidator.validateFrequency(56000, 30000, 40000, true).isValid());
        assertFalse(InfraredValidator.validateFrequency(38000, 30000, 40000, false).isValid());
    }

    @Test
    public void noHardwareStillAllowsCodeGenerationButNotTransmission() {
        HardwareInfo unavailable = HardwareInfo.unavailable("Test", "No-IR");
        assertFalse(unavailable.isFrequencySupported(38000));
        int[] pattern = NecEncoder.standardFrame(1, 3, NecTiming.defaults(), true);
        assertEquals67(pattern);
        InfraredValidator.Result result = InfraredValidator.validateAll(
                38000, pattern, 0, 0, false);
        assertFalse(result.isValid());
        assertTrue(result.errorSummary().contains("没有红外发射器"));
    }

    private void assertEquals67(int[] pattern) {
        org.junit.Assert.assertEquals(67, pattern.length);
    }

    @Test
    public void hardwareRangesAreRespected() {
        HardwareInfo info = new HardwareInfo(true, "Test", "IR",
                30000, 40000, true, java.util.Collections.singletonList(38000));
        assertTrue(info.isFrequencySupported(36000));
        assertTrue(info.isFrequencySupported(38000));
        assertTrue(info.isFrequencySupported(40000));
        assertFalse(info.isFrequencySupported(56000));
        assertFalse(info.isFrequencySupported(29000));
        assertTrue(info.rangeText().contains("30000"));
    }

    @Test
    public void systemWithoutReportedRangeUsesConservativeBand() {
        HardwareInfo info = new HardwareInfo(true, "Test", "IR",
                0, 0, false, java.util.Collections.emptyList());
        assertTrue(info.isFrequencySupported(38000));
        assertFalse(info.isFrequencySupported(20000));
        assertTrue(info.rangeText().contains("未报告"));
    }

    @Test
    public void missingEmitterHardwareInfoReportsUnavailable() {
        HardwareInfo info = HardwareInfo.unavailable("Pixel", "9");
        assertFalse(info.emitterAvailable);
        assertTrue(info.rangeText().contains("无红外"));
    }
}
