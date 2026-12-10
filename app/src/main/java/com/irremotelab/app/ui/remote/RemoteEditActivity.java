package com.irremotelab.app.ui.remote;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.LiveData;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.irremotelab.app.IrRemoteLabApp;
import com.irremotelab.app.R;
import com.irremotelab.app.data.entity.InfraredCode;
import com.irremotelab.app.data.entity.RemoteButton;
import com.irremotelab.app.data.entity.RemoteButtonWithCode;
import com.irremotelab.app.data.entity.RemoteProfile;
import com.irremotelab.app.data.repository.IrRepository;
import com.irremotelab.app.databinding.ActivityRemoteEditBinding;
import com.irremotelab.app.infrared.EncodingRequest;
import com.irremotelab.app.infrared.EncodedSignal;
import com.irremotelab.app.infrared.InfraredEncoder;
import com.irremotelab.app.utils.AppPrefs;
import com.irremotelab.app.utils.FileUtils;
import com.irremotelab.app.utils.UiUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class RemoteEditActivity extends AppCompatActivity {
    private static final String EXTRA_PROFILE_ID = "profile_id";
    private static final String STATE_PROFILE_ID = "state_profile_id";

    private ActivityRemoteEditBinding binding;
    private IrRepository repository;
    private RemoteButtonEditAdapter adapter;
    private long currentProfileId = -1;
    private RemoteProfile currentProfile;
    private LiveData<List<RemoteButtonWithCode>> buttonsLiveData;
    private String pendingExport;
    private ActivityResultLauncher<String[]> importPicker;
    private ActivityResultLauncher<String> createDocument;

    public static Intent intent(Context context, long profileId) {
        return new Intent(context, RemoteEditActivity.class)
                .putExtra(EXTRA_PROFILE_ID, profileId);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRemoteEditBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        repository = ((IrRemoteLabApp) getApplication()).getRepository();
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        adapter = new RemoteButtonEditAdapter(this::showButtonMenu);
        binding.recyclerButtons.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerButtons.setAdapter(adapter);

        binding.btnSaveRemote.setOnClickListener(v -> saveRemote());
        binding.btnNewRemote.setOnClickListener(v -> setNewMode());
        binding.btnAddButton.setOnClickListener(v -> {
            if (currentProfileId <= 0) {
                UiUtils.toast(this, "请先保存遥控器，再添加按键");
                return;
            }
            showButtonEditor(null);
        });
        binding.btnCopyRemote.setOnClickListener(v -> copyRemote());
        binding.btnDeleteRemote.setOnClickListener(v -> confirmDeleteRemote());
        binding.btnExportRemote.setOnClickListener(v -> exportRemote());
        binding.btnImportRemote.setOnClickListener(v ->
                importPicker.launch(new String[]{"application/json", "text/plain", "*/*"}));

        importPicker = registerForActivityResult(new ActivityResultContracts.OpenDocument(),
                this::handleImportUri);
        createDocument = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/json"),
                this::writeExport);

        long initialId = getIntent().getLongExtra(EXTRA_PROFILE_ID, -1);
        if (savedInstanceState != null) {
            currentProfileId = savedInstanceState.getLong(STATE_PROFILE_ID, -1);
            if (currentProfileId > 0) {
                loadProfile(currentProfileId, false);
            } else {
                currentProfileId = -1;
                currentProfile = null;
                updateActionButtons();
                updateStatus();
            }
        } else if (initialId > 0) {
            currentProfileId = initialId;
            loadProfile(initialId, true);
        } else {
            setNewMode();
        }
    }

    private void loadProfile(long id, boolean populate) {
        currentProfileId = id;
        repository.loadProfileAsync(id, new IrRepository.Callback<RemoteProfile>() {
            @Override
            public void onSuccess(RemoteProfile profile) {
                if (isFinishing()) {
                    return;
                }
                if (profile == null) {
                    setNewMode();
                    return;
                }
                currentProfile = profile;
                AppPrefs.setCurrentRemoteId(RemoteEditActivity.this, id);
                if (populate) {
                    populateForm(profile);
                }
                attachButtons(id);
                updateActionButtons();
                updateStatus();
            }

            @Override
            public void onError(Exception error) {
                showError("读取遥控器失败", error.getMessage());
            }
        });
    }

    private void attachButtons(long profileId) {
        if (buttonsLiveData != null) {
            buttonsLiveData.removeObservers(this);
        }
        buttonsLiveData = repository.observeButtons(profileId);
        buttonsLiveData.observe(this, items -> {
            adapter.submitList(items);
            binding.tvNoButtons.setVisibility(items == null || items.isEmpty()
                    ? android.view.View.VISIBLE : android.view.View.GONE);
            updateStatus();
        });
    }

    private void populateForm(RemoteProfile profile) {
        binding.etRemoteName.setText(profile.name);
        binding.etRemoteBrand.setText(profile.brand);
        binding.etRemoteModel.setText(profile.model);
        binding.etRemoteType.setText(profile.deviceType);
        binding.etRemoteFrequency.setText(String.valueOf(profile.defaultFrequency));
        binding.etRemoteRemark.setText(profile.remark);
    }

    private void updateActionButtons() {
        boolean saved = currentProfileId > 0 && currentProfile != null;
        boolean preset = currentProfile != null && currentProfile.isPreset;
        binding.btnCopyRemote.setEnabled(saved);
        binding.btnExportRemote.setEnabled(saved);
        binding.btnDeleteRemote.setEnabled(saved && !preset);
        binding.btnAddButton.setEnabled(saved);
        binding.btnDeleteRemote.setAlpha(preset ? 0.4f : 1f);
    }

    private void updateStatus() {
        if (currentProfileId <= 0) {
            binding.tvEditStatus.setText("新建遥控器：填写信息后保存，再添加按键。");
            binding.toolbar.setTitle("新建遥控器");
            binding.btnDeleteRemote.setEnabled(false);
        } else if (currentProfile != null) {
            binding.tvEditStatus.setText(currentProfile.isPreset
                    ? "内置 HDT22GFR 配置 · 所有按键默认未绑定；可复制后自由编辑。"
                    : "正在编辑：“" + currentProfile.name + "” · 频率 "
                    + currentProfile.defaultFrequency + " Hz");
            binding.toolbar.setTitle(R.string.remote_edit_title);
        }
    }

    private void setNewMode() {
        currentProfileId = -1;
        currentProfile = null;
        if (buttonsLiveData != null) {
            buttonsLiveData.removeObservers(this);
            buttonsLiveData = null;
        }
        adapter.submitList(new ArrayList<>());
        binding.etRemoteName.setText("");
        binding.etRemoteBrand.setText("");
        binding.etRemoteModel.setText("");
        binding.etRemoteType.setText("自定义");
        binding.etRemoteFrequency.setText("38000");
        binding.etRemoteRemark.setText("");
        binding.tvNoButtons.setVisibility(android.view.View.VISIBLE);
        binding.btnCopyRemote.setEnabled(false);
        binding.btnExportRemote.setEnabled(false);
        binding.btnDeleteRemote.setEnabled(false);
        binding.btnAddButton.setEnabled(false);
        updateStatus();
    }

    private void saveRemote() {
        String name = text(binding.etRemoteName);
        if (name.isEmpty()) {
            binding.etRemoteName.setError("请输入遥控器名称");
            binding.etRemoteName.requestFocus();
            return;
        }
        int frequency;
        try {
            frequency = Integer.parseInt(text(binding.etRemoteFrequency));
            if (frequency <= 0) {
                throw new NumberFormatException();
            }
        } catch (RuntimeException e) {
            binding.etRemoteFrequency.setError("请输入有效频率，例如 38000");
            return;
        }
        String brand = text(binding.etRemoteBrand);
        String model = text(binding.etRemoteModel);
        String type = text(binding.etRemoteType);
        String remark = text(binding.etRemoteRemark);
        if (currentProfileId > 0 && currentProfile == null) {
            UiUtils.toast(this, "正在读取遥控器，请稍后再保存");
            return;
        }
        if (currentProfileId <= 0 || currentProfile == null) {
            repository.createProfile(name, brand, model, type, frequency, remark,
                    new IrRepository.Callback<Long>() {
                        @Override
                        public void onSuccess(Long value) {
                            if (value == null || value <= 0) {
                                showError("保存失败", "数据库未返回有效 ID");
                                return;
                            }
                            currentProfileId = value;
                            AppPrefs.setCurrentRemoteId(RemoteEditActivity.this, value);
                            addDefaultButtons(value);
                            loadProfile(value, true);
                            UiUtils.toast(RemoteEditActivity.this,
                                    getString(R.string.remote_created));
                        }

                        @Override
                        public void onError(Exception error) {
                            showError("保存失败", error.getMessage());
                        }
                    });
        } else {
            currentProfile.name = name;
            currentProfile.brand = brand;
            currentProfile.model = model;
            currentProfile.deviceType = type;
            currentProfile.defaultFrequency = frequency;
            currentProfile.remark = remark;
            repository.updateProfile(currentProfile, new IrRepository.Callback<Void>() {
                @Override
                public void onSuccess(Void value) {
                    UiUtils.toast(RemoteEditActivity.this, getString(R.string.remote_saved));
                    updateStatus();
                }

                @Override
                public void onError(Exception error) {
                    showError("保存失败", error.getMessage());
                }
            });
        }
    }

    private void addDefaultButtons(long profileId) {
        String[][] defaults = {
                {"电源", "⏻", "#B3261E"},
                {"温度减", "−", "#244B7E"},
                {"温度加", "+", "#244B7E"},
                {"档位", "档", "#244B7E"}
        };
        for (String[] item : defaults) {
            repository.addButton(profileId, item[0], item[1], item[2], null);
        }
    }

    private void showButtonMenu(RemoteButtonWithCode item) {
        String[] options = {"绑定/更换码库编码", "解除编码绑定", "手动输入 HEX / RAW 编码",
                "编辑名称/图标/颜色", "上移", "下移", "删除按键"};
        new MaterialAlertDialogBuilder(this)
                .setTitle(item.button.name)
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            pickCode(item.button);
                            break;
                        case 1:
                            if (item.button.infraredCodeId == null) {
                                UiUtils.toast(this, "该按键尚未绑定编码");
                            } else {
                                repository.bindButton(item.button.id, null,
                                        new IrRepository.Callback<Void>() {
                                            @Override
                                            public void onSuccess(Void value) {
                                                UiUtils.toast(RemoteEditActivity.this,
                                                        "已解除绑定");
                                            }

                                            @Override
                                            public void onError(Exception error) {
                                                showError("解除绑定失败", error.getMessage());
                                            }
                                        });
                            }
                            break;
                        case 2:
                            showManualCodeDialog(item.button);
                            break;
                        case 3:
                            showButtonEditor(item);
                            break;
                        case 4:
                            repository.moveButton(item.button.id, true,
                                    moveCallback());
                            break;
                        case 5:
                            repository.moveButton(item.button.id, false,
                                    moveCallback());
                            break;
                        case 6:
                            confirmDeleteButton(item.button);
                            break;
                        default:
                            break;
                    }
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private IrRepository.Callback<Void> moveCallback() {
        return new IrRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void value) {
                // LiveData updates automatically.
            }

            @Override
            public void onError(Exception error) {
                showError("移动失败", error.getMessage());
            }
        };
    }

    private void pickCode(RemoteButton button) {
        repository.loadCodesAsync(new IrRepository.Callback<List<InfraredCode>>() {
            @Override
            public void onSuccess(List<InfraredCode> codes) {
                if (isFinishing()) {
                    return;
                }
                if (codes.isEmpty()) {
                    showError("码库为空", "请先在“红外码库”导入或恢复候选码。");
                    return;
                }
                String[] labels = new String[codes.size()];
                for (int i = 0; i < codes.size(); i++) {
                    InfraredCode code = codes.get(i);
                    labels[i] = String.format(Locale.US, "%s · %s · %d Hz · %s",
                            code.name, code.protocol, code.frequency,
                            code.verified ? "已验证" : "未验证");
                }
                new MaterialAlertDialogBuilder(RemoteEditActivity.this)
                        .setTitle("绑定“" + button.name + "”")
                        .setItems(labels, (dialog, which) -> {
                            InfraredCode code = codes.get(which);
                            repository.bindButton(button.id, code.id,
                                    new IrRepository.Callback<Void>() {
                                        @Override
                                        public void onSuccess(Void value) {
                                            UiUtils.toast(RemoteEditActivity.this,
                                                    "已绑定：" + code.name);
                                        }

                                        @Override
                                        public void onError(Exception error) {
                                            showError("绑定失败", error.getMessage());
                                        }
                                    });
                        })
                        .setNegativeButton(R.string.common_cancel, null)
                        .show();
            }

            @Override
            public void onError(Exception error) {
                showError("读取码库失败", error.getMessage());
            }
        });
    }

    private void showManualCodeDialog(RemoteButton button) {
        EditText protocol = field("协议：NEC / NEC_LIKE / RAW / PRONTO / EXTENDED_NEC", "NEC");
        EditText frequency = field("载波频率 Hz", String.valueOf(
                currentProfile == null ? 38000 : currentProfile.defaultFrequency));
        frequency.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText hex = multilineField("完整 HEX（Pronto 也填在这里）", "");
        EditText raw = multilineField("RAW 脉冲数组（空格/逗号分隔）", "");
        EditText bitCount = field("数据位数，例如 32；RAW 可填 0", "32");
        bitCount.setInputType(InputType.TYPE_CLASS_NUMBER);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), 0, dp(20), 0);
        layout.addView(protocol);
        layout.addView(frequency);
        layout.addView(hex);
        layout.addView(raw);
        layout.addView(bitCount);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("手动编码 → “" + button.name + "”")
                .setView(layout)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("生成并绑定", null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    try {
                        EncodingRequest request = new EncodingRequest();
                        request.protocol = protocol.getText().toString().trim();
                        request.frequency = Integer.parseInt(
                                frequency.getText().toString().trim());
                        request.hexData = hex.getText().toString().trim();
                        request.rawData = raw.getText().toString().trim();
                        request.bitCount = Integer.parseInt(
                                bitCount.getText().toString().trim());
                        EncodedSignal signal = InfraredEncoder.encode(request);
                        InfraredCode code = new InfraredCode();
                        code.name = button.name + " 手动编码";
                        code.brand = currentProfile == null ? "自定义" : currentProfile.brand;
                        code.deviceType = currentProfile == null ? "" : currentProfile.deviceType;
                        code.deviceModel = currentProfile == null ? "" : currentProfile.model;
                        code.function = button.name;
                        code.protocol = signal.protocol;
                        code.frequency = signal.frequency;
                        code.frequencyVerified = false;
                        code.hexData = signal.hexData;
                        code.rawPattern = signal.pattern;
                        code.bitCount = signal.bitCount;
                        code.bitOrder = "LSB_FIRST";
                        code.source = "手动输入";
                        code.license = "用户创建";
                        code.verified = false;
                        code.verificationStatus = "UNVERIFIED";
                        code.remark = "通过自定义遥控器按键手动输入";
                        repository.saveCodeAndBind(code, button.id,
                                new IrRepository.Callback<Long>() {
                                    @Override
                                    public void onSuccess(Long value) {
                                        UiUtils.toast(RemoteEditActivity.this,
                                                "编码已保存并绑定到“" + button.name + "”");
                                        dialog.dismiss();
                                    }

                                    @Override
                                    public void onError(Exception error) {
                                        showError("保存失败", error.getMessage());
                                    }
                                });
                    } catch (RuntimeException e) {
                        showError("编码无效", e.getMessage());
                    }
                }));
        dialog.show();
    }

    private EditText multilineField(String hint, String value) {
        EditText editText = field(hint, value);
        editText.setSingleLine(false);
        editText.setMinLines(2);
        editText.setGravity(android.view.Gravity.START | android.view.Gravity.TOP);
        editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editText.setTypeface(android.graphics.Typeface.MONOSPACE);
        return editText;
    }

    private void showButtonEditor(@Nullable RemoteButtonWithCode existing) {
        EditText name = field("按键名称", existing == null ? "" : existing.button.name);
        EditText icon = field("图标文字或 emoji", existing == null ? "●" : existing.button.icon);
        EditText color = field("颜色 #RRGGBB", existing == null ? "#244B7E" : existing.button.color);
        icon.setInputType(InputType.TYPE_CLASS_TEXT);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(20);
        layout.setPadding(padding, 0, padding, 0);
        layout.addView(name);
        layout.addView(icon);
        layout.addView(color);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? "添加按键" : "编辑按键")
                .setView(layout)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.remote_button_save, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String buttonName = name.getText().toString().trim();
                    if (buttonName.isEmpty()) {
                        name.setError("请输入按键名称");
                        return;
                    }
                    String iconText = icon.getText().toString().trim();
                    if (iconText.isEmpty()) {
                        iconText = "●";
                    }
                    String colorText = color.getText().toString().trim();
                    try {
                        Color.parseColor(colorText);
                    } catch (RuntimeException e) {
                        color.setError("颜色格式应为 #RRGGBB");
                        return;
                    }
                    if (existing == null) {
                        repository.addButton(currentProfileId, buttonName, iconText, colorText,
                                new IrRepository.Callback<Long>() {
                                    @Override
                                    public void onSuccess(Long value) {
                                        UiUtils.toast(RemoteEditActivity.this, "按键已添加");
                                        dialog.dismiss();
                                    }

                                    @Override
                                    public void onError(Exception error) {
                                        showError("添加失败", error.getMessage());
                                    }
                                });
                    } else {
                        existing.button.name = buttonName;
                        existing.button.icon = iconText;
                        existing.button.color = colorText;
                        repository.updateButton(existing.button,
                                new IrRepository.Callback<Void>() {
                                    @Override
                                    public void onSuccess(Void value) {
                                        UiUtils.toast(RemoteEditActivity.this, "按键已更新");
                                        dialog.dismiss();
                                    }

                                    @Override
                                    public void onError(Exception error) {
                                        showError("更新失败", error.getMessage());
                                    }
                                });
                    }
                }));
        dialog.show();
    }

    private EditText field(String hint, String value) {
        EditText editText = new EditText(this);
        editText.setHint(hint);
        editText.setText(value);
        editText.setSingleLine(true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(8);
        editText.setLayoutParams(params);
        return editText;
    }

    private void confirmDeleteButton(RemoteButton button) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("删除按键")
                .setMessage("确认删除按键“" + button.name + "”？")
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_delete, (dialog, which) ->
                        repository.deleteButton(button.id, new IrRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void value) {
                                UiUtils.toast(RemoteEditActivity.this,
                                        getString(R.string.remote_button_deleted));
                            }

                            @Override
                            public void onError(Exception error) {
                                showError("删除失败", error.getMessage());
                            }
                        }))
                .show();
    }

    private void copyRemote() {
        if (currentProfileId <= 0) {
            return;
        }
        repository.copyProfile(currentProfileId, new IrRepository.Callback<Long>() {
            @Override
            public void onSuccess(Long value) {
                if (value == null || value <= 0) {
                    return;
                }
                currentProfileId = value;
                AppPrefs.setCurrentRemoteId(RemoteEditActivity.this, value);
                loadProfile(value, true);
                UiUtils.toast(RemoteEditActivity.this, getString(R.string.remote_copied));
            }

            @Override
            public void onError(Exception error) {
                showError("复制失败", error.getMessage());
            }
        });
    }

    private void confirmDeleteRemote() {
        if (currentProfile == null || currentProfileId <= 0) {
            return;
        }
        if (currentProfile.isPreset) {
            showError("不可删除", "内置 HDT22GFR 配置不可删除；可复制后编辑。");
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.remote_delete)
                .setMessage("确认删除遥控器“" + currentProfile.name + "”及其按键？编码库中的编码不会被删除。")
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_delete, (dialog, which) ->
                        repository.deleteProfile(currentProfileId,
                                new IrRepository.Callback<Void>() {
                                    @Override
                                    public void onSuccess(Void value) {
                                        UiUtils.toast(RemoteEditActivity.this,
                                                getString(R.string.remote_deleted));
                                        finish();
                                    }

                                    @Override
                                    public void onError(Exception error) {
                                        showError("删除失败", error.getMessage());
                                    }
                                }))
                .show();
    }

    private void exportRemote() {
        if (currentProfileId <= 0) {
            return;
        }
        repository.exportRemoteJsonAsync(currentProfileId,
                new IrRepository.Callback<String>() {
                    @Override
                    public void onSuccess(String value) {
                        if (isFinishing()) {
                            return;
                        }
                        pendingExport = value;
                        String name = "ir_remote_"
                                + new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
                                .format(new Date()) + ".json";
                        createDocument.launch(name);
                    }

                    @Override
                    public void onError(Exception error) {
                        showError("导出失败", error.getMessage());
                    }
                });
    }

    private void writeExport(Uri uri) {
        if (uri == null || pendingExport == null) {
            return;
        }
        try {
            FileUtils.writeText(this, uri, pendingExport);
            UiUtils.toast(this, getString(R.string.remote_exported));
        } catch (Exception e) {
            showError("导出失败", e.getMessage());
        }
    }

    private void handleImportUri(Uri uri) {
        if (uri == null) {
            UiUtils.toast(this, "已取消文件选择");
            return;
        }
        try {
            String content = FileUtils.readText(this, uri);
            repository.importRemoteJson(content, new IrRepository.Callback<Long>() {
                @Override
                public void onSuccess(Long value) {
                    if (value == null || value <= 0) {
                        showError("导入失败", "未创建遥控器");
                        return;
                    }
                    currentProfileId = value;
                    AppPrefs.setCurrentRemoteId(RemoteEditActivity.this, value);
                    loadProfile(value, true);
                    UiUtils.toast(RemoteEditActivity.this, "遥控器配置已导入");
                }

                @Override
                public void onError(Exception error) {
                    showError("导入失败", error.getMessage());
                }
            });
        } catch (Exception e) {
            showError("读取文件失败", e.getMessage());
        }
    }

    private String text(android.widget.EditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void showError(String title, String message) {
        if (isFinishing()) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message == null ? "未知错误" : message)
                .setPositiveButton(R.string.common_ok, null)
                .show();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putLong(STATE_PROFILE_ID, currentProfileId);
        super.onSaveInstanceState(outState);
    }
}
