package com.irremotelab.app.importer;

import java.util.ArrayList;
import java.util.List;

public class ImportResult {
    public final List<ImportedCode> codes = new ArrayList<>();
    public final List<String> errors = new ArrayList<>();
    public String detectedFormat = "";

    public void addError(String message) {
        if (message != null && !message.trim().isEmpty()) {
            errors.add(message);
        }
    }

    public boolean isEmpty() {
        return codes.isEmpty();
    }

    public String summary() {
        return "识别格式：" + (detectedFormat.isEmpty() ? "未知" : detectedFormat)
                + "；解析 " + codes.size() + " 条"
                + (errors.isEmpty() ? "" : "；" + errors.size() + " 条问题");
    }
}
