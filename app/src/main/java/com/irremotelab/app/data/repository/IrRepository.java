package com.irremotelab.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.LiveData;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.irremotelab.app.data.database.AppDatabase;
import com.irremotelab.app.data.entity.InfraredCode;
import com.irremotelab.app.data.entity.RemoteButton;
import com.irremotelab.app.data.entity.RemoteButtonWithCode;
import com.irremotelab.app.data.entity.RemoteProfile;
import com.irremotelab.app.data.entity.TestRecord;
import com.irremotelab.app.data.entity.TestRecordWithCode;
import com.irremotelab.app.importer.FlipperCodeImporter;
import com.irremotelab.app.importer.ImportResult;
import com.irremotelab.app.importer.ImportedCode;
import com.irremotelab.app.importer.JsonCodeExporter;
import com.irremotelab.app.importer.JsonCodeImporter;
import com.irremotelab.app.infrared.CodeDeduplicator;
import com.irremotelab.app.utils.AppPrefs;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Single source of truth for Room data and built-in library seeding.
 */
public class IrRepository {
    private static volatile IrRepository instance;

    private final Context context;
    private final AppDatabase database;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private IrRepository(Context context) {
        this.context = context.getApplicationContext();
        this.database = AppDatabase.get(this.context);
    }

    public static IrRepository get(Context context) {
        if (instance == null) {
            synchronized (IrRepository.class) {
                if (instance == null) {
                    instance = new IrRepository(context);
                }
            }
        }
        return instance;
    }

    public interface Callback<T> {
        void onSuccess(T value);

        void onError(Exception error);
    }

    public static class ImportStats {
        public int inserted;
        public int duplicates;
        public int invalid;
        public final List<String> errors = new ArrayList<>();

        public String summary() {
            StringBuilder builder = new StringBuilder();
            builder.append("导入 ").append(inserted).append(" 条，跳过 ")
                    .append(duplicates).append(" 条重复，").append(invalid).append(" 条无效");
            return builder.toString();
        }
    }

    private <T> void execute(Callback<T> callback, Callable<T> callable) {
        executor.execute(() -> {
            try {
                T value = callable.call();
                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(value));
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    public void ensureSeededAsync(Callback<Integer> callback) {
        execute(callback, () -> {
            if (AppPrefs.isSeeded(context) && database.remoteProfileDao().count() > 0) {
                ensureCurrentProfile();
                return 0;
            }
            int inserted = 0;
            if (database.infraredCodeDao().count() == 0) {
                inserted += seedBuiltInSync();
            }
            if (database.remoteProfileDao().count() == 0) {
                createPresetProfileSync();
            }
            ensureCurrentProfile();
            AppPrefs.setSeeded(context, true);
            return inserted;
        });
    }

    private void ensureCurrentProfile() {
        long current = AppPrefs.getCurrentRemoteId(context);
        if (current > 0 && database.remoteProfileDao().getByIdSync(current) != null) {
            return;
        }
        RemoteProfile preset = database.remoteProfileDao().getPresetSync();
        if (preset == null) {
            List<RemoteProfile> all = database.remoteProfileDao().getAllSync();
            preset = all.isEmpty() ? null : all.get(0);
        }
        if (preset != null) {
            AppPrefs.setCurrentRemoteId(context, preset.id);
        }
    }

    public int seedBuiltInSync() throws Exception {
        String json;
        try (InputStream stream = context.getAssets().open("candidate_codes.json")) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = stream.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            json = output.toString(StandardCharsets.UTF_8.name());
        }
        ImportResult result = JsonCodeImporter.importJson(json, "IRext");
        int inserted = 0;
        for (ImportedCode imported : result.codes) {
            InfraredCode code = imported.toEntity();
            if (database.infraredCodeDao().findByNameAndProfile(code.name, code.sourceProfile) == null) {
                database.infraredCodeDao().insert(code);
                inserted++;
            }
        }
        return inserted;
    }

    private void createPresetProfileSync() {
        RemoteProfile profile = new RemoteProfile();
        profile.name = "美的 HDT22GFR";
        profile.brand = "Midea";
        profile.model = "HDT22GFR";
        profile.deviceType = "取暖器";
        profile.defaultFrequency = 38000;
        profile.verified = false;
        profile.createdAt = System.currentTimeMillis();
        profile.updatedAt = profile.createdAt;
        profile.remark = "欧式快热炉 2200W。所有按键默认未绑定，需通过候选码匹配验证后手动绑定。";
        profile.isPreset = true;
        long id = database.remoteProfileDao().insert(profile);
        profile.id = id;

        String[][] buttons = {
                {"电源", "⏻", "#B3261E"},
                {"温度减", "−", "#244B7E"},
                {"温度加", "+", "#244B7E"},
                {"档位", "档", "#244B7E"},
                {"定时", "时", "#244B7E"},
                {"ECO 节能", "叶", "#1B7F4B"},
                {"熄屏", "屏", "#37474F"}
        };
        for (int i = 0; i < buttons.length; i++) {
            RemoteButton button = new RemoteButton();
            button.remoteProfileId = id;
            button.name = buttons[i][0];
            button.icon = buttons[i][1];
            button.color = buttons[i][2];
            button.sortOrder = i;
            database.remoteButtonDao().insert(button);
        }
        AppPrefs.setCurrentRemoteId(context, id);
    }

    public void restoreBuiltInCodes(Callback<Integer> callback) {
        execute(callback, () -> {
            int inserted = seedBuiltInSync();
            if (database.remoteProfileDao().getPresetSync() == null
                    && database.remoteProfileDao().count() == 0) {
                createPresetProfileSync();
            }
            return inserted;
        });
    }

    public LiveData<List<InfraredCode>> observeCodes() {
        return database.infraredCodeDao().observeAll();
    }

    public LiveData<List<InfraredCode>> observeCodesByProfile(String profile) {
        return database.infraredCodeDao().observeBySourceProfile(profile);
    }

    public LiveData<List<RemoteProfile>> observeProfiles() {
        return database.remoteProfileDao().observeAll();
    }

    public LiveData<List<RemoteButtonWithCode>> observeButtons(long profileId) {
        return database.remoteButtonDao().observeForProfile(profileId);
    }

    public LiveData<List<TestRecordWithCode>> observeTestRecords() {
        return database.testRecordDao().observeAll();
    }

    public List<InfraredCode> getAllCodesSync() {
        return database.infraredCodeDao().getAllSync();
    }

    public void loadCodesAsync(Callback<List<InfraredCode>> callback) {
        execute(callback, () -> database.infraredCodeDao().getAllSync());
    }

    public void loadButtonsForProfileAsync(long profileId,
                                           Callback<List<RemoteButtonWithCode>> callback) {
        execute(callback, () -> database.remoteButtonDao().getForProfileSync(profileId));
    }

    public void loadTestRecordsAsync(Callback<List<TestRecordWithCode>> callback) {
        execute(callback, () -> database.testRecordDao().getAllSync());
    }

    public InfraredCode getCodeSync(long id) {
        return database.infraredCodeDao().getByIdSync(id);
    }

    public RemoteProfile getProfileSync(long id) {
        return database.remoteProfileDao().getByIdSync(id);
    }

    public void loadProfileAsync(long id, Callback<RemoteProfile> callback) {
        execute(callback, () -> database.remoteProfileDao().getByIdSync(id));
    }

    public List<RemoteProfile> getProfilesSync() {
        return database.remoteProfileDao().getAllSync();
    }

    public List<RemoteButtonWithCode> getButtonsSync(long profileId) {
        return database.remoteButtonDao().getForProfileSync(profileId);
    }

    public List<TestRecordWithCode> getTestRecordsSync() {
        return database.testRecordDao().getAllSync();
    }

    public void saveCode(InfraredCode code, Callback<Long> callback) {
        execute(callback, () -> {
            code.updatedAt = System.currentTimeMillis();
            if (code.createdAt <= 0) {
                code.createdAt = code.updatedAt;
            }
            if (isDuplicateSync(code, -1)) {
                return -1L;
            }
            return database.infraredCodeDao().insert(code);
        });
    }

    public void updateCode(InfraredCode code, Callback<Void> callback) {
        execute(callback, () -> {
            code.updatedAt = System.currentTimeMillis();
            database.infraredCodeDao().update(code);
            return null;
        });
    }

    public void deleteCode(long id, Callback<Void> callback) {
        execute(callback, () -> {
            InfraredCode code = database.infraredCodeDao().getByIdSync(id);
            if (code != null) {
                database.infraredCodeDao().delete(code);
            }
            return null;
        });
    }

    public void setCodeVerified(long id, boolean verified, Callback<Void> callback) {
        execute(callback, () -> {
            database.infraredCodeDao().setVerified(id, verified,
                    verified ? "VERIFIED" : "UNVERIFIED", System.currentTimeMillis());
            return null;
        });
    }

    /**
     * Records the carrier frequency that actually produced a successful POWER
     * response. This avoids binding a 36 kHz success but later sending 38 kHz.
     */
    public void setCodeFrequency(long id, int frequency, Callback<Void> callback) {
        execute(callback, () -> {
            database.infraredCodeDao().setFrequency(id, frequency, true,
                    System.currentTimeMillis());
            return null;
        });
    }

    public void toggleFavorite(long id, boolean favorite, Callback<Void> callback) {
        execute(callback, () -> {
            database.infraredCodeDao().setFavorite(id, favorite, System.currentTimeMillis());
            return null;
        });
    }

    private boolean isDuplicateSync(InfraredCode code, long ignoreId) {
        return CodeDeduplicator.isDuplicate(code,
                database.infraredCodeDao().getAllSync(), ignoreId);
    }

    public void importJson(String json, Callback<ImportStats> callback) {
        execute(callback, () -> {
            ImportResult result = JsonCodeImporter.importJson(json, "JSON 导入");
            ImportStats stats = insertImported(result);
            return stats;
        });
    }

    public void importFlipper(String text, Callback<ImportStats> callback) {
        execute(callback, () -> {
            ImportResult result = FlipperCodeImporter.importIr(text);
            ImportStats stats = insertImported(result);
            return stats;
        });
    }

    private ImportStats insertImported(ImportResult result) {
        ImportStats stats = new ImportStats();
        stats.errors.addAll(result.errors);
        stats.invalid = result.errors.size();
        for (ImportedCode imported : result.codes) {
            try {
                InfraredCode code = imported.toEntity();
                if (code.rawPattern == null || code.rawPattern.length == 0) {
                    stats.invalid++;
                    stats.errors.add(code.name + "：未能生成 RAW");
                    continue;
                }
                if (isDuplicateSync(code, -1)) {
                    stats.duplicates++;
                    continue;
                }
                database.infraredCodeDao().insert(code);
                stats.inserted++;
            } catch (RuntimeException e) {
                stats.invalid++;
                stats.errors.add("导入 “" + imported.name + "” 失败：" + e.getMessage());
            }
        }
        return stats;
    }

    public String exportLibraryJson() {
        List<InfraredCode> codes = database.infraredCodeDao().getAllSync();
        return JsonCodeExporter.exportCodes(codes, "Mixed", "HDT22GFR");
    }

    public void createProfile(String name, String brand, String model, String deviceType,
                              int frequency, String remark, Callback<Long> callback) {
        execute(callback, () -> {
            RemoteProfile profile = new RemoteProfile();
            profile.name = name;
            profile.brand = brand;
            profile.model = model;
            profile.deviceType = deviceType;
            profile.defaultFrequency = frequency;
            profile.remark = remark;
            profile.createdAt = System.currentTimeMillis();
            profile.updatedAt = profile.createdAt;
            return database.remoteProfileDao().insert(profile);
        });
    }

    public void updateProfile(RemoteProfile profile, Callback<Void> callback) {
        execute(callback, () -> {
            profile.updatedAt = System.currentTimeMillis();
            database.remoteProfileDao().update(profile);
            return null;
        });
    }

    public void deleteProfile(long id, Callback<Void> callback) {
        execute(callback, () -> {
            RemoteProfile profile = database.remoteProfileDao().getByIdSync(id);
            if (profile == null) {
                return null;
            }
            if (profile.isPreset) {
                throw new IllegalArgumentException("内置 HDT22GFR 遥控器不可删除，可复制后编辑");
            }
            database.remoteButtonDao().deleteForProfile(id);
            database.remoteProfileDao().delete(profile);
            ensureCurrentProfile();
            return null;
        });
    }

    public void copyProfile(long id, Callback<Long> callback) {
        execute(callback, () -> {
            RemoteProfile source = database.remoteProfileDao().getByIdSync(id);
            if (source == null) {
                throw new IllegalArgumentException("源遥控器不存在");
            }
            RemoteProfile copy = new RemoteProfile();
            copy.name = source.name + " 副本";
            copy.brand = source.brand;
            copy.model = source.model;
            copy.deviceType = source.deviceType;
            copy.defaultFrequency = source.defaultFrequency;
            copy.remark = source.remark;
            copy.verified = source.verified;
            copy.createdAt = System.currentTimeMillis();
            copy.updatedAt = copy.createdAt;
            long newId = database.remoteProfileDao().insert(copy);
            List<RemoteButtonWithCode> buttons = database.remoteButtonDao().getForProfileSync(id);
            for (RemoteButtonWithCode item : buttons) {
                RemoteButton button = new RemoteButton();
                button.remoteProfileId = newId;
                button.infraredCodeId = item.button.infraredCodeId;
                button.name = item.button.name;
                button.icon = item.button.icon;
                button.color = item.button.color;
                button.sortOrder = item.button.sortOrder;
                database.remoteButtonDao().insert(button);
            }
            return newId;
        });
    }

    public void addButton(long profileId, String name, String icon, String color,
                          Callback<Long> callback) {
        execute(callback, () -> {
            List<RemoteButton> buttons = database.remoteButtonDao().getButtonsSync(profileId);
            int sort = 0;
            for (RemoteButton button : buttons) {
                sort = Math.max(sort, button.sortOrder + 1);
            }
            RemoteButton button = new RemoteButton();
            button.remoteProfileId = profileId;
            button.name = name;
            button.icon = icon == null || icon.isEmpty() ? "●" : icon;
            button.color = color == null || color.isEmpty() ? "#244B7E" : color;
            button.sortOrder = sort;
            return database.remoteButtonDao().insert(button);
        });
    }

    public void updateButton(RemoteButton button, Callback<Void> callback) {
        execute(callback, () -> {
            database.remoteButtonDao().update(button);
            return null;
        });
    }

    public void deleteButton(long buttonId, Callback<Void> callback) {
        execute(callback, () -> {
            RemoteButton button = database.remoteButtonDao().getByIdSync(buttonId);
            if (button != null) {
                database.remoteButtonDao().delete(button);
            }
            return null;
        });
    }

    public void bindButton(long buttonId, Long codeId, Callback<Void> callback) {
        execute(callback, () -> {
            database.remoteButtonDao().bindCode(buttonId, codeId);
            return null;
        });
    }

    /**
     * Inserts a manually authored code (or reuses an identical one) and binds it
     * to a button in a single background transaction-like sequence.
     */
    public void saveCodeAndBind(InfraredCode code, long buttonId, Callback<Long> callback) {
        execute(callback, () -> {
            code.updatedAt = System.currentTimeMillis();
            if (code.createdAt <= 0) {
                code.createdAt = code.updatedAt;
            }
            InfraredCode existing = isDuplicateSync(code, -1)
                    ? findExistingSync(code) : null;
            long codeId = existing != null ? existing.id
                    : database.infraredCodeDao().insert(code);
            database.remoteButtonDao().bindCode(buttonId, codeId);
            return codeId;
        });
    }

    public void moveButton(long buttonId, boolean up, Callback<Void> callback) {
        execute(callback, () -> {
            RemoteButton button = database.remoteButtonDao().getByIdSync(buttonId);
            if (button == null) {
                return null;
            }
            List<RemoteButton> buttons = database.remoteButtonDao()
                    .getButtonsSync(button.remoteProfileId);
            int index = -1;
            for (int i = 0; i < buttons.size(); i++) {
                if (buttons.get(i).id == buttonId) {
                    index = i;
                    break;
                }
            }
            int target = up ? index - 1 : index + 1;
            if (index < 0 || target < 0 || target >= buttons.size()) {
                return null;
            }
            RemoteButton other = buttons.get(target);
            int temp = button.sortOrder;
            button.sortOrder = other.sortOrder;
            other.sortOrder = temp;
            if (button.sortOrder == other.sortOrder) {
                button.sortOrder = index;
                other.sortOrder = target;
            }
            database.remoteButtonDao().update(button);
            database.remoteButtonDao().update(other);
            return null;
        });
    }

    public void addTestRecord(long codeId, int frequency, int[] pattern,
                              String result, String remark, Callback<Long> callback) {
        execute(callback, () -> {
            TestRecord record = new TestRecord();
            record.infraredCodeId = codeId;
            record.targetDeviceModel = "HDT22GFR";
            record.frequency = frequency;
            record.rawPatternSnapshot = pattern == null ? new int[0] : pattern.clone();
            record.testedAt = System.currentTimeMillis();
            record.result = result == null ? "UNKNOWN" : result;
            record.remark = remark == null ? "" : remark;
            return database.testRecordDao().insert(record);
        });
    }

    public void clearTestRecords(Callback<Void> callback) {
        execute(callback, () -> {
            database.testRecordDao().clear();
            return null;
        });
    }

    public String exportTestRecordsJson() {
        return JsonCodeExporter.exportTestRecords(database.testRecordDao().getAllSync());
    }

    public String exportRemoteJson(long profileId) {
        RemoteProfile profile = database.remoteProfileDao().getByIdSync(profileId);
        if (profile == null) {
            throw new IllegalArgumentException("遥控器不存在");
        }
        return JsonCodeExporter.exportRemote(profile,
                database.remoteButtonDao().getForProfileSync(profileId));
    }

    public void exportRemoteJsonAsync(long profileId, Callback<String> callback) {
        execute(callback, () -> exportRemoteJson(profileId));
    }

    /**
     * Imports a remote configuration exported by this app. Codes are deduplicated
     * by HEX/protocol/frequency or by an identical raw pattern.
     */
    public void importRemoteJson(String json, Callback<Long> callback) {
        execute(callback, () -> {
            JsonElement parsed;
            try {
                parsed = JsonParser.parseString(json);
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("遥控器 JSON 语法错误：" + e.getMessage());
            }
            if (!parsed.isJsonObject()) {
                throw new IllegalArgumentException("遥控器配置根节点必须是对象");
            }
            JsonObject root = parsed.getAsJsonObject();
            if (!root.has("buttons") || !root.get("buttons").isJsonArray()) {
                throw new IllegalArgumentException("缺少 buttons 数组");
            }
            RemoteProfile profile = new RemoteProfile();
            profile.name = optString(root, "name", "导入的遥控器");
            profile.brand = optString(root, "brand", "");
            profile.model = optString(root, "model", "");
            profile.deviceType = optString(root, "deviceType", "");
            profile.defaultFrequency = root.has("defaultFrequency")
                    ? root.get("defaultFrequency").getAsInt() : 38000;
            profile.remark = optString(root, "remark", "遥控器配置导入");
            profile.createdAt = System.currentTimeMillis();
            profile.updatedAt = profile.createdAt;
            long profileId = database.remoteProfileDao().insert(profile);

            JsonArray buttons = root.getAsJsonArray("buttons");
            int order = 0;
            for (JsonElement element : buttons) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject buttonObject = element.getAsJsonObject();
                RemoteButton button = new RemoteButton();
                button.remoteProfileId = profileId;
                button.name = optString(buttonObject, "name", "按键 " + (order + 1));
                button.icon = optString(buttonObject, "icon", "●");
                button.color = optString(buttonObject, "color", "#244B7E");
                button.sortOrder = buttonObject.has("sortOrder")
                        ? buttonObject.get("sortOrder").getAsInt() : order;
                Long codeId = null;
                if (buttonObject.has("code") && buttonObject.get("code").isJsonObject()) {
                    JsonCodeImporter.Defaults defaults = new JsonCodeImporter.Defaults();
                    defaults.source = "遥控器配置导入";
                    defaults.brand = profile.brand;
                    defaults.model = profile.model;
                    ImportedCode imported = JsonCodeImporter.parseCommand(
                            buttonObject.getAsJsonObject("code"), defaults);
                    if (imported != null) {
                        InfraredCode code = imported.toEntity();
                        InfraredCode existing = isDuplicateSync(code, -1)
                                ? findExistingSync(code) : null;
                        if (existing != null) {
                            codeId = existing.id;
                        } else if (code.rawPattern != null && code.rawPattern.length > 0) {
                            codeId = database.infraredCodeDao().insert(code);
                        }
                    }
                }
                button.infraredCodeId = codeId;
                database.remoteButtonDao().insert(button);
                order++;
            }
            return profileId;
        });
    }

    private InfraredCode findExistingSync(InfraredCode code) {
        if (code.hexData != null && !code.hexData.isEmpty()) {
            InfraredCode found = database.infraredCodeDao().findDuplicate(
                    code.hexData, code.frequency, code.protocol);
            if (found != null) {
                return found;
            }
        }
        for (InfraredCode existing : database.infraredCodeDao().getAllSync()) {
            if (existing.frequency == code.frequency
                    && Arrays.equals(existing.rawPattern, code.rawPattern)
                    && existing.rawPattern != null && existing.rawPattern.length > 0) {
                return existing;
            }
        }
        return null;
    }

    private static String optString(JsonObject object, String key, String fallback) {
        if (object.has(key) && !object.get(key).isJsonNull()) {
            try {
                return object.get(key).getAsString();
            } catch (RuntimeException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    public void shutdown() {
        executor.shutdown();
    }
}
