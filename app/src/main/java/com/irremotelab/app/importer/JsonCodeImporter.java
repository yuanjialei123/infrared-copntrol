package com.irremotelab.app.importer;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.irremotelab.app.infrared.HexUtils;

import java.util.Locale;

/**
 * Imports the app schema as well as Manuals+ style command exports. It uses
 * field aliases because community IR databases vary considerably.
 */
public final class JsonCodeImporter {
    public static final String FORMAT_APP = "IR Remote Lab JSON";
    public static final String FORMAT_MANUALS_PLUS = "Manuals+ IRDB JSON";
    public static final String FORMAT_GENERIC = "通用 JSON";

    private JsonCodeImporter() {
    }

    public static class Defaults {
        public String source = "";
        public String brand = "";
        public String model = "";
        public String deviceType = "";
        public String sourceUrl = "";
        public String profile = "";
        public String license = "";
        public boolean verified = false;
    }

    public static ImportResult importJson(String json, String fallbackSource) {
        ImportResult result = new ImportResult();
        if (json == null || json.trim().isEmpty()) {
            result.addError("JSON 内容为空");
            return result;
        }
        JsonElement parsed;
        try {
            parsed = JsonParser.parseString(json);
        } catch (RuntimeException e) {
            result.addError("JSON 语法错误：" + e.getMessage());
            return result;
        }
        Defaults defaults = new Defaults();
        defaults.source = fallbackSource == null ? "" : fallbackSource;
        try {
            if (parsed.isJsonArray()) {
                result.detectedFormat = FORMAT_GENERIC;
                parseArray(parsed.getAsJsonArray(), defaults, result);
                return result;
            }
            if (!parsed.isJsonObject()) {
                result.addError("JSON 根节点必须是对象或数组");
                return result;
            }
            JsonObject root = parsed.getAsJsonObject();
            JsonObject codeRoot = root;
            if (root.has("remote") && root.get("remote").isJsonObject()) {
                codeRoot = root.getAsJsonObject("remote");
                defaults.sourceUrl = string(root, "url", "source_url", defaults.sourceUrl);
            }
            defaults.source = string(root, "source", "provider", defaults.source);
            defaults.brand = string(root, "manufacturer", "brand", defaults.brand);
            defaults.model = string(root, "targetModel", "device_model", "model", defaults.model);
            defaults.deviceType = string(root, "deviceType", "device_type", defaults.deviceType);
            defaults.license = string(root, "license", defaults.license);
            defaults.sourceUrl = string(root, "sourceUrl", "source_url", defaults.sourceUrl);
            defaults.verified = bool(root, "verified", false);

            if (root.has("schemaVersion") || (root.has("codes") && root.get("codes").isJsonArray())) {
                result.detectedFormat = FORMAT_APP;
                parseDocument(root, defaults, result);
            } else if (codeRoot.has("commands") && codeRoot.get("commands").isJsonArray()) {
                result.detectedFormat = FORMAT_MANUALS_PLUS;
                ManualsPlusImporter.parseInto(codeRoot, defaults, result);
            } else if (looksLikeCommand(root)) {
                result.detectedFormat = FORMAT_GENERIC;
                ImportedCode code = parseCommand(root, defaults);
                addIfValid(code, result);
            } else {
                result.detectedFormat = FORMAT_GENERIC;
                JsonArray found = findFirstArray(root, "codes", "commands", "buttons", "ir_codes");
                if (found != null) {
                    parseArray(found, defaults, result);
                } else {
                    result.addError("未找到 codes / commands 数组或单条编码字段");
                }
            }
        } catch (RuntimeException e) {
            result.addError("解析 JSON 失败：" + e.getMessage());
        }
        return result;
    }

    static void parseDocument(JsonObject root, Defaults defaults, ImportResult result) {
        String brand = string(root, "manufacturer", defaults.brand);
        String model = string(root, "targetModel", defaults.model);
        String sourceUrl = string(root, "sourceUrl", defaults.sourceUrl);
        boolean verified = bool(root, "verified", defaults.verified);
        JsonArray codes = root.getAsJsonArray("codes");
        if (codes == null) {
            result.addError("缺少 codes 数组");
            return;
        }
        for (JsonElement element : codes) {
            if (!element.isJsonObject()) {
                result.addError("codes 中存在非对象条目");
                continue;
            }
            Defaults local = new Defaults();
            local.source = defaults.source;
            local.brand = brand;
            local.model = model;
            local.deviceType = defaults.deviceType;
            local.sourceUrl = sourceUrl;
            local.license = defaults.license;
            local.verified = verified;
            ImportedCode code = parseCommand(element.getAsJsonObject(), local);
            addIfValid(code, result);
        }
    }

    private static void parseArray(JsonArray array, Defaults defaults, ImportResult result) {
        int index = 0;
        for (JsonElement element : array) {
            index++;
            if (!element.isJsonObject()) {
                result.addError("第 " + index + " 条不是 JSON 对象");
                continue;
            }
            ImportedCode code = parseCommand(element.getAsJsonObject(), defaults);
            if (code != null && (code.name == null || code.name.isEmpty())) {
                code.name = "导入编码 " + index;
            }
            addIfValid(code, result);
        }
    }

    static void addIfValid(ImportedCode code, ImportResult result) {
        if (code == null) {
            result.addError("编码字段不足，已跳过");
            return;
        }
        code.normalize();
        if (!code.hasSignal()) {
            result.addError("“" + code.name + "”缺少 HEX 或 RAW 数据，已跳过");
            return;
        }
        result.codes.add(code);
    }

    public static ImportedCode parseCommand(JsonObject object, Defaults defaults) {
        ImportedCode code = new ImportedCode();
        code.name = string(object, "name", "label", "title", "button", "");
        code.function = string(object, "function", "func", "key", code.name);
        code.protocol = string(object, "protocol", "proto", "encoding", "");
        code.brand = string(object, "brand", "manufacturer", defaults.brand);
        code.deviceType = string(object, "deviceType", "device_type", "category", defaults.deviceType);
        code.deviceModel = string(object, "deviceModel", "device_model", "model", defaults.model);
        code.address = asText(object, "address", "addr", "");
        code.command = asText(object, "command", "cmd", "code_value", "");
        code.hexData = string(object, "hexData", "hex_data", "hex", "pronto", "");
        if (code.hexData.isEmpty() && object.has("data")
                && object.get("data").isJsonPrimitive()
                && object.getAsJsonPrimitive("data").isString()) {
            String data = object.get("data").getAsString();
            if (!data.matches("[0-9\\s,;]+")) {
                code.hexData = data;
            }
        }
        code.source = string(object, "source", "provider", defaults.source);
        code.sourceUrl = string(object, "sourceUrl", "source_url", "url", defaults.sourceUrl);
        code.sourceProfile = string(object, "sourceProfile", "source_profile", "profile", defaults.profile);
        code.license = string(object, "license", defaults.license);
        code.verified = bool(object, "verified", defaults.verified);
        code.verificationStatus = code.verified ? "VERIFIED" : "UNVERIFIED";
        code.remark = string(object, "remark", "description", "notes", "");

        int[] raw = readIntArray(object, "rawPattern", "raw_pattern", "timings_us",
                "timings", "raw", "pattern", "bursts", "data");
        if (raw != null) {
            code.rawPattern = raw;
        }
        boolean hasFrequency = hasAny(object, "frequency", "carrier_hz", "carrier",
                "frequency_hz", "freq");
        code.frequency = readInt(object, 38000, "frequency", "carrier_hz", "carrier",
                "frequency_hz", "freq");
        code.frequencyVerified = bool(object, "frequencyVerified",
                hasFrequency && code.frequency > 0);
        code.bitOrder = string(object, "bitOrder", "bit_order", "endianness", "LSB_FIRST");
        code.bitCount = readInt(object, 0, "bitCount", "bit_count", "bits", "bit_length");
        code.repeatCount = readInt(object, 0, "repeatCount", "repeat_count", "repeat");
        code.repeatInterval = readInt(object, 0, "repeatInterval", "repeat_interval", "gap");
        if (code.bitCount <= 0 && !code.hexData.isEmpty()) {
            try {
                code.bitCount = HexUtils.parseHexBytes(code.hexData).length * 8;
            } catch (RuntimeException ignored) {
                // Leave as unknown rather than inventing a bit count.
            }
        }
        if (code.protocol == null || code.protocol.trim().isEmpty()) {
            if (raw != null) {
                code.protocol = "RAW";
            } else if (!code.hexData.isEmpty()) {
                code.protocol = "NEC";
            } else if (!code.address.isEmpty() || !code.command.isEmpty()) {
                code.protocol = "NEC";
            }
        }
        code.bitOrder = code.bitOrder.toUpperCase(Locale.US).replace('-', '_');
        if (code.name == null || code.name.trim().isEmpty()) {
            code.name = code.function == null || code.function.trim().isEmpty()
                    ? "导入编码" : code.function;
        }
        return code.hasSignal() ? code : null;
    }

    static boolean looksLikeCommand(JsonObject object) {
        return hasAny(object, "timings_us", "timings", "raw", "rawPattern", "pattern",
                "hex", "hexData", "pronto")
                && (hasAny(object, "name", "label", "protocol", "timings_us", "hex", "hexData"));
    }

    static JsonArray findFirstArray(JsonObject object, String... keys) {
        for (String key : keys) {
            if (object.has(key) && object.get(key).isJsonArray()) {
                return object.getAsJsonArray(key);
            }
        }
        return null;
    }

    static boolean hasAny(JsonObject object, String... keys) {
        for (String key : keys) {
            if (object.has(key) && !object.get(key).isJsonNull()) {
                return true;
            }
        }
        return false;
    }

    static String string(JsonObject object, String key, String fallback) {
        return string(object, key, null, null, fallback);
    }

    static String string(JsonObject object, String key1, String key2, String fallback) {
        return string(object, key1, key2, null, fallback);
    }

    static String string(JsonObject object, String key1, String key2, String key3, String fallback) {
        return string(object, key1, key2, key3, null, fallback);
    }

    static String string(JsonObject object, String key1, String key2, String key3,
                         String key4, String fallback) {
        for (String key : new String[]{key1, key2, key3, key4}) {
            if (key == null) {
                continue;
            }
            if (object.has(key)) {
                JsonElement element = object.get(key);
                if (!element.isJsonNull()) {
                    String value = element.isJsonPrimitive()
                            ? element.getAsString() : element.toString();
                    if (value != null && !value.trim().isEmpty()) {
                        return value.trim();
                    }
                }
            }
        }
        return fallback;
    }

    static String asText(JsonObject object, String key1, String key2, String fallback) {
        return asText(object, key1, key2, null, fallback);
    }

    static String asText(JsonObject object, String key1, String key2, String key3,
                         String fallback) {
        for (String key : new String[]{key1, key2, key3}) {
            if (key == null) {
                continue;
            }
            if (object.has(key) && !object.get(key).isJsonNull()) {
                return object.get(key).isJsonPrimitive()
                        ? object.get(key).getAsString() : object.get(key).toString();
            }
        }
        return fallback;
    }

    static int readInt(JsonObject object, int fallback, String... keys) {
        for (String key : keys) {
            if (object.has(key) && !object.get(key).isJsonNull()) {
                try {
                    if (object.get(key).isJsonPrimitive()) {
                        String raw = object.get(key).getAsString().trim();
                        if (raw.startsWith("0x") || raw.startsWith("0X")) {
                            return Integer.parseInt(raw.substring(2), 16);
                        }
                        return (int) Double.parseDouble(raw);
                    }
                } catch (RuntimeException ignored) {
                    // fall through
                }
            }
        }
        return fallback;
    }

    static boolean bool(JsonObject object, String key, boolean fallback) {
        if (!object.has(key) || object.get(key).isJsonNull()) {
            return fallback;
        }
        try {
            return object.get(key).getAsBoolean();
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    static int[] readIntArray(JsonObject object, String... keys) {
        for (String key : keys) {
            if (!object.has(key) || object.get(key).isJsonNull()) {
                continue;
            }
            JsonElement element = object.get(key);
            int[] array = readNumericArray(element);
            if (array != null && array.length > 0) {
                return array;
            }
        }
        return null;
    }

    private static int[] readNumericArray(JsonElement element) {
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            int[] values = new int[array.size()];
            int count = 0;
            for (JsonElement item : array) {
                if (item.isJsonPrimitive()) {
                    try {
                        values[count] = (int) Double.parseDouble(item.getAsString());
                        count++;
                    } catch (RuntimeException e) {
                        return null;
                    }
                } else {
                    return null;
                }
            }
            if (count == 0) {
                return null;
            }
            int[] result = new int[count];
            System.arraycopy(values, 0, result, 0, count);
            return result;
        }
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            for (String key : new String[]{"timings_us", "timings", "data", "pattern", "values"}) {
                if (object.has(key)) {
                    int[] nested = readNumericArray(object.get(key));
                    if (nested != null) {
                        return nested;
                    }
                }
            }
        }
        return null;
    }
}
