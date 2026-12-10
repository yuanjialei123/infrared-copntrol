package com.irremotelab.app.infrared;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.irremotelab.app.data.entity.InfraredCode;

import org.junit.Test;

import java.util.Arrays;

public class CodeDeduplicatorTest {
    @Test
    public void sameHexProtocolAndFrequencyIsDuplicate() {
        InfraredCode existing = code(1, "01 FE 03 FC", "NEC", 38000);
        InfraredCode candidate = code(2, "01fe03fc", "nec", 38000);
        assertTrue(CodeDeduplicator.isDuplicate(candidate,
                Arrays.asList(existing), -1));
    }

    @Test
    public void differentFrequencyIsNotDuplicate() {
        InfraredCode existing = code(1, "01 FE 03 FC", "NEC", 38000);
        InfraredCode candidate = code(2, "01 FE 03 FC", "NEC", 36000);
        assertFalse(CodeDeduplicator.isDuplicate(candidate,
                Arrays.asList(existing), -1));
    }

    @Test
    public void identicalRawPatternIsDuplicateWithoutHex() {
        InfraredCode existing = code(1, "", "RAW", 38000);
        existing.rawPattern = new int[]{9000, 4500, 560};
        InfraredCode candidate = code(2, "", "RAW", 38000);
        candidate.rawPattern = new int[]{9000, 4500, 560};
        assertTrue(CodeDeduplicator.isDuplicate(candidate,
                Arrays.asList(existing), -1));
    }

    @Test
    public void editedSelfIsNotDuplicate() {
        InfraredCode existing = code(1, "01 FE 03 FC", "NEC", 38000);
        InfraredCode edited = code(1, "01 FE 03 FC", "NEC", 38000);
        assertFalse(CodeDeduplicator.isDuplicate(edited,
                Arrays.asList(existing), edited.id));
    }

    private InfraredCode code(long id, String hex, String protocol, int frequency) {
        InfraredCode code = new InfraredCode();
        code.id = id;
        code.hexData = hex;
        code.protocol = protocol;
        code.frequency = frequency;
        return code;
    }
}
