package com.irremotelab.app.importer;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.irremotelab.app.data.entity.InfraredCode;
import com.irremotelab.app.data.entity.RemoteButtonWithCode;
import com.irremotelab.app.data.entity.RemoteProfile;
import com.irremotelab.app.data.entity.TestRecordWithCode;

import java.util.List;

public final class JsonCodeExporter {
    private JsonCodeExporter() {
    }

    public static String exportCodes(List<InfraredCode> codes, String manufacturer,
                                     String targetModel) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", 1);
        root.addProperty("manufacturer", manufacturer == null ? "" : manufacturer);
        root.addProperty("targetModel", targetModel == null ? "" : targetModel);
        root.addProperty("verified", false);
        root.addProperty("exportedAt", System.currentTimeMillis());
        JsonArray array = new JsonArray();
        for (InfraredCode code : codes) {
            JsonObject item = new JsonObject();
            item.addProperty("name", code.name);
            item.addProperty("brand", code.brand);
            item.addProperty("deviceType", code.deviceType);
            item.addProperty("deviceModel", code.deviceModel);
            item.addProperty("function", code.function);
            item.addProperty("protocol", code.protocol);
            item.addProperty("frequency", code.frequency);
            item.addProperty("frequencyVerified", code.frequencyVerified);
            item.addProperty("address", code.address);
            item.addProperty("command", code.command);
            item.addProperty("hexData", code.hexData);
            item.addProperty("bitCount", code.bitCount);
            item.addProperty("bitOrder", code.bitOrder);
            item.addProperty("repeatCount", code.repeatCount);
            item.addProperty("repeatInterval", code.repeatInterval);
            item.addProperty("source", code.source);
            item.addProperty("sourceUrl", code.sourceUrl);
            item.addProperty("sourceProfile", code.sourceProfile);
            item.addProperty("license", code.license);
            item.addProperty("verified", code.verified);
            item.addProperty("verificationStatus", code.verificationStatus);
            item.addProperty("remark", code.remark);
            if (code.rawPattern != null && code.rawPattern.length > 0) {
                JsonArray raw = new JsonArray();
                for (int value : code.rawPattern) {
                    raw.add(value);
                }
                item.add("rawPattern", raw);
            }
            array.add(item);
        }
        root.add("codes", array);
        return new GsonBuilder().setPrettyPrinting().create().toJson(root);
    }

    public static String exportRemote(RemoteProfile profile,
                                      List<RemoteButtonWithCode> buttons) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", 1);
        root.addProperty("type", "ir-remote-lab-remote");
        root.addProperty("name", profile.name);
        root.addProperty("brand", profile.brand);
        root.addProperty("model", profile.model);
        root.addProperty("deviceType", profile.deviceType);
        root.addProperty("defaultFrequency", profile.defaultFrequency);
        root.addProperty("verified", profile.verified);
        root.addProperty("remark", profile.remark);
        JsonArray array = new JsonArray();
        for (RemoteButtonWithCode item : buttons) {
            JsonObject button = new JsonObject();
            button.addProperty("name", item.button.name);
            button.addProperty("icon", item.button.icon);
            button.addProperty("color", item.button.color);
            button.addProperty("sortOrder", item.button.sortOrder);
            if (item.code != null) {
                JsonObject code = new JsonObject();
                code.addProperty("name", item.code.name);
                code.addProperty("protocol", item.code.protocol);
                code.addProperty("frequency", item.code.frequency);
                code.addProperty("hexData", item.code.hexData);
                code.addProperty("bitCount", item.code.bitCount);
                code.addProperty("bitOrder", item.code.bitOrder);
                code.addProperty("address", item.code.address);
                code.addProperty("command", item.code.command);
                if (item.code.rawPattern != null) {
                    JsonArray raw = new JsonArray();
                    for (int value : item.code.rawPattern) {
                        raw.add(value);
                    }
                    code.add("rawPattern", raw);
                }
                button.add("code", code);
            }
            array.add(button);
        }
        root.add("buttons", array);
        return new GsonBuilder().setPrettyPrinting().create().toJson(root);
    }

    public static String exportTestRecords(List<TestRecordWithCode> records) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", 1);
        root.addProperty("type", "ir-remote-lab-test-history");
        root.addProperty("targetModel", "HDT22GFR");
        JsonArray array = new JsonArray();
        for (TestRecordWithCode item : records) {
            JsonObject object = new JsonObject();
            object.addProperty("codeName", item.code == null ? "(已删除)" : item.code.name);
            object.addProperty("protocol", item.code == null ? "" : item.code.protocol);
            object.addProperty("hexData", item.code == null ? "" : item.code.hexData);
            object.addProperty("frequency", item.record.frequency);
            object.addProperty("testedAt", item.record.testedAt);
            object.addProperty("result", item.record.result);
            object.addProperty("remark", item.record.remark);
            array.add(object);
        }
        root.add("records", array);
        return new GsonBuilder().setPrettyPrinting().create().toJson(root);
    }
}
