package com.irremotelab.app.infrared;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.irremotelab.app.importer.ImportResult;
import com.irremotelab.app.importer.ImportedCode;
import com.irremotelab.app.importer.JsonCodeImporter;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class CandidateDataTest {
    @Test
    public void builtInCandidatesMatchSpecificationExactly() throws Exception {
        File asset = new File("src/main/assets/candidate_codes.json");
        if (!asset.exists()) {
            asset = new File("app/src/main/assets/candidate_codes.json");
        }
        assertTrue("candidate_codes.json not found", asset.exists());
        String json = new String(Files.readAllBytes(asset.toPath()), StandardCharsets.UTF_8);
        ImportResult result = JsonCodeImporter.importJson(json, "IRext");
        assertEquals(2, result.codes.size());

        ImportedCode candidate1 = result.codes.get(0);
        ImportedCode candidate2 = result.codes.get(1);
        assertEquals("Midea Candidate 01", candidate1.name);
        assertEquals("9476", candidate1.sourceProfile);
        assertEquals("NEC", candidate1.protocol);
        assertEquals(32, candidate1.bitCount);
        assertFalse(candidate1.verified);
        assertFalse(candidate1.frequencyVerified);

        assertEquals("Midea Candidate 02", candidate2.name);
        assertEquals("9686", candidate2.sourceProfile);
        assertEquals("NEC_LIKE", candidate2.protocol);
        assertEquals(48, candidate2.bitCount);
        assertFalse(candidate2.verified);

        int[] expected1 = expectedRaw("01 FE 03 FC");
        int[] expected2 = expectedRaw("01 FE 03 FC 03 FC");
        assertEquals(67, expected1.length);
        assertEquals(99, expected2.length);
        assertArrayEquals(expected1, candidate1.rawPattern);
        assertArrayEquals(expected2, candidate2.rawPattern);
        assertEquals(68060, RawUtils.totalDurationUs(candidate1.rawPattern));
        assertEquals(95060, RawUtils.totalDurationUs(candidate2.rawPattern));
    }

    private int[] expectedRaw(String hex) {
        byte[] bytes = HexUtils.parseHexBytes(hex);
        int[] result = new int[2 + bytes.length * 8 * 2 + 1];
        int index = 0;
        result[index++] = 9000;
        result[index++] = 4500;
        for (byte value : bytes) {
            for (int bit = 0; bit < 8; bit++) {
                boolean one = (((value & 0xFF) >> bit) & 1) == 1;
                result[index++] = 560;
                result[index++] = one ? 1690 : 565;
            }
        }
        result[index] = 560;
        return result;
    }
}
