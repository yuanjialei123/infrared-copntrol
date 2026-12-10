package com.irremotelab.app.importer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.irremotelab.app.infrared.HexUtils;

import org.junit.Test;

public class ImportersTest {
    @Test
    public void importsAppSchemaAndBuildsRawPattern() {
        String json = "{\n"
                + "  \"schemaVersion\": 1,\n"
                + "  \"manufacturer\": \"Midea\",\n"
                + "  \"targetModel\": \"HDT22GFR\",\n"
                + "  \"codes\": [{\n"
                + "    \"name\": \"Test NEC\",\n"
                + "    \"protocol\": \"NEC\",\n"
                + "    \"frequency\": 38000,\n"
                + "    \"hexData\": \"01 FE 03 FC\",\n"
                + "    \"bitCount\": 32,\n"
                + "    \"verified\": false\n"
                + "  }]\n"
                + "}";
        ImportResult result = JsonCodeImporter.importJson(json, "test");
        assertEquals(1, result.codes.size());
        ImportedCode code = result.codes.get(0);
        assertEquals("Midea", code.brand);
        assertEquals("HDT22GFR", code.deviceModel);
        assertEquals(67, code.rawPattern.length);
        assertFalse(code.verified);
        assertEquals("NEC", code.protocol);
    }

    @Test
    public void importsManualsPlusCommandsWithTimings() {
        int[] timings = {9000, 4500, 560, 1690, 560, 565, 560, 565};
        String json = "{\n"
                + "  \"manufacturer\": \"Midea\",\n"
                + "  \"source\": \"Manuals+ IRDB\",\n"
                + "  \"commands\": [{\n"
                + "    \"name\": \"Power\",\n"
                + "    \"protocol\": \"NEC\",\n"
                + "    \"carrier_hz\": 38000,\n"
                + "    \"function\": \"POWER\",\n"
                + "    \"timings_us\": " + java.util.Arrays.toString(timings).replace(" ", "") + "\n"
                + "  }]\n"
                + "}";
        ImportResult result = JsonCodeImporter.importJson(json, "Manuals+");
        assertEquals(1, result.codes.size());
        ImportedCode code = result.codes.get(0);
        assertEquals(8, code.rawPattern.length);
        assertEquals(9000, code.rawPattern[0]);
        assertEquals(38000, code.frequency);
        assertTrue(code.frequencyVerified);
        assertFalse(code.verified);
        assertEquals("Manuals+ IRDB", code.source);
    }

    @Test
    public void missingCarrierDefaultsTo38kButStaysUnverified() {
        String json = "{\"commands\":[{\"name\":\"Power\",\"protocol\":\"NEC\","
                + "\"timings_us\":[9000,4500,560,1690]}]}";
        ImportResult result = JsonCodeImporter.importJson(json, "test");
        assertEquals(1, result.codes.size());
        assertEquals(38000, result.codes.get(0).frequency);
        assertFalse(result.codes.get(0).frequencyVerified);
    }

    @Test
    public void importsFlipperRawFile() {
        String ir = "Filetype: IR signals file\n"
                + "Version: 1\n"
                + "#\n"
                + "name: Raw Power\n"
                + "type: raw\n"
                + "frequency: 38000\n"
                + "duty_cycle: 0.330000\n"
                + "data: 9000 4500 560 1690 560 565 560\n";
        ImportResult result = FlipperCodeImporter.importIr(ir);
        assertEquals(1, result.codes.size());
        ImportedCode code = result.codes.get(0);
        assertEquals("Raw Power", code.name);
        assertEquals("RAW", code.protocol);
        assertEquals(7, code.rawPattern.length);
        assertTrue(code.frequencyVerified);
    }

    @Test
    public void importsFlipperParsedNecWithAddressWidth() {
        String ir = "#\n"
                + "name: NEC Power\n"
                + "type: parsed\n"
                + "protocol: NEC\n"
                + "address: 01 00 00 00\n"
                + "command: 03 00 00 00\n"
                + "frequency: 38000\n"
                + "duty_cycle: 0.330000\n";
        ImportResult result = FlipperCodeImporter.importIr(ir);
        assertEquals(1, result.codes.size());
        ImportedCode code = result.codes.get(0);
        assertEquals("NEC", code.protocol);
        assertEquals("0x01", code.address);
        assertEquals("0x03", code.command);
        assertEquals(67, code.rawPattern.length);
        assertEquals("01 FE 03 FC", HexUtils.formatHexBytes(HexUtils.parseHexBytes(code.hexData)));
    }

    @Test
    public void unsupportedParsedProtocolIsNotSilentlyTreatedAsNec() {
        String ir = "#\n"
                + "name: Samsung Power\n"
                + "type: parsed\n"
                + "protocol: Samsung32\n"
                + "address: 07 00 00 00\n"
                + "command: 02 00 00 00\n"
                + "frequency: 38000\n";
        ImportResult result = FlipperCodeImporter.importIr(ir);
        assertTrue(result.codes.isEmpty());
        assertFalse(result.errors.isEmpty());
        assertTrue(result.errors.get(0).contains("Samsung32"));
    }
}
