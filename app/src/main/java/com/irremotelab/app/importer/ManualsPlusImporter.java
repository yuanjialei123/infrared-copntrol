package com.irremotelab.app.importer;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Map;

/**
 * Parser for Manuals+ IRDB exports. The public site may block automated access;
 * this parser exists so users can import a saved export without any network
 * permission. It recognises commands/timings_us/carrier_hz/source fields.
 */
public final class ManualsPlusImporter {
    private ManualsPlusImporter() {
    }

    public static ImportResult parse(String json) {
        return JsonCodeImporter.importJson(json, "Manuals+ IRDB");
    }

    static void parseInto(JsonObject root, JsonCodeImporter.Defaults outer,
                          ImportResult result) {
        JsonCodeImporter.Defaults defaults = new JsonCodeImporter.Defaults();
        defaults.brand = JsonCodeImporter.string(root, "manufacturer", "brand", outer.brand);
        defaults.model = JsonCodeImporter.string(root, "device_model", "model",
                "targetModel", outer.model);
        defaults.deviceType = JsonCodeImporter.string(root, "device_type", "category",
                "deviceType", outer.deviceType);
        defaults.source = JsonCodeImporter.string(root, "source", "provider", "Manuals+ IRDB");
        defaults.sourceUrl = JsonCodeImporter.string(root, "source_url", "url", outer.sourceUrl);
        defaults.profile = JsonCodeImporter.string(root, "profile", "profile_id",
                "source_profile", outer.profile);
        defaults.license = JsonCodeImporter.string(root, "license", outer.license);
        defaults.verified = false;

        JsonArray commands = null;
        for (String key : new String[]{"commands", "buttons", "ir_codes"}) {
            if (root.has(key) && root.get(key).isJsonArray()) {
                commands = root.getAsJsonArray(key);
                break;
            }
        }
        if (commands == null && root.has("commands") && root.get("commands").isJsonObject()) {
            JsonObject map = root.getAsJsonObject("commands");
            for (Map.Entry<String, JsonElement> entry : map.entrySet()) {
                if (!entry.getValue().isJsonObject()) {
                    continue;
                }
                JsonObject object = entry.getValue().getAsJsonObject();
                ImportedCode code = JsonCodeImporter.parseCommand(object, defaults);
                if (code != null && (code.name == null || code.name.trim().isEmpty())) {
                    code.name = entry.getKey();
                }
                JsonCodeImporter.addIfValid(code, result);
            }
            return;
        }
        if (commands == null) {
            result.addError("Manuals+ JSON 中缺少 commands 数组");
            return;
        }
        int index = 0;
        for (JsonElement element : commands) {
            index++;
            if (!element.isJsonObject()) {
                result.addError("第 " + index + " 条 command 不是对象");
                continue;
            }
            ImportedCode code = JsonCodeImporter.parseCommand(element.getAsJsonObject(), defaults);
            if (code != null) {
                if (code.brand.isEmpty()) {
                    code.brand = defaults.brand;
                }
                if (code.deviceModel.isEmpty()) {
                    code.deviceModel = defaults.model;
                }
                if (code.sourceProfile.isEmpty()) {
                    code.sourceProfile = defaults.profile;
                }
                if (code.name == null || code.name.trim().isEmpty()) {
                    code.name = "Manuals+ 指令 " + index;
                }
            }
            JsonCodeImporter.addIfValid(code, result);
        }
    }
}
