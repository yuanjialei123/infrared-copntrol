package com.irremotelab.app.ui.matching;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Toast;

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
import com.irremotelab.app.data.entity.RemoteButtonWithCode;
import com.irremotelab.app.data.entity.TestRecord;
import com.irremotelab.app.data.entity.TestRecordWithCode;
import com.irremotelab.app.data.repository.IrRepository;
import com.irremotelab.app.databinding.ActivityMatchingBinding;
import com.irremotelab.app.importer.JsonCodeExporter;
import com.irremotelab.app.infrared.CodeSignalFactory;
import com.irremotelab.app.infrared.EncodedSignal;
import com.irremotelab.app.infrared.HardwareInfo;
import com.irremotelab.app.infrared.InfraredManager;
import com.irremotelab.app.ui.common.IrTransmitter;
import com.irremotelab.app.ui.history.HistoryActivity;
import com.irremotelab.app.utils.AppPrefs;
import com.irremotelab.app.utils.FileUtils;
import com.irremotelab.app.utils.UiUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MatchingActivity extends AppCompatActivity {
    private static final int[] TEST_FREQUENCIES = {36000, 38000, 40000};
    private static final String[] RESULT_LABELS = {
            "完全无反应", "蜂鸣器有反应", "显示屏有反应", "开关机成功", "其他功能被触发", "暂不确定"
    };
    private static final String[] RESULT_VALUES = {
            "NONE", "BEEP", "DISPLAY", "POWER", "OTHER", "UNKNOWN"
    };

    private ActivityMatchingBinding binding;
    private IrRepository repository;
    private InfraredManager infraredManager;
    private CandidateAdapter adapter;
    private List<InfraredCode> allCodes = new ArrayList<>();
    private List<TestRecord> allRecords = new ArrayList<>();
    private boolean restoreTried;
    private String pendingExport;
    private ActivityResultLauncher<String> createDocument;

    public static Intent intent(Context context) {
        return new Intent(context, MatchingActivity.class);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMatchingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        IrRemoteLabApp app = (IrRemoteLabApp) getApplication();
        repository = app.getRepository();
        infraredManager = app.getInfraredManager();
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        adapter = new CandidateAdapter(new CandidateAdapter.Listener() {
            @Override
            public void onTest(InfraredCode code, int frequency) {
                performTest(code, frequency);
            }

            @Override
            public void onMore(InfraredCode code) {
                showActions(code);
            }
        });
        binding.recyclerCandidates.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerCandidates.setAdapter(adapter);
        binding.btnOpenHistory.setOnClickListener(v ->
                startActivity(HistoryActivity.intent(this)));
        binding.btnExportTests.setOnClickListener(v -> exportTests());

        createDocument = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/json"),
                this::writeExport);

        repository.observeCodes().observe(this, codes -> {
            List<InfraredCode> candidates = new ArrayList<>();
            if (codes != null) {
                for (InfraredCode code : codes) {
                    if (code.source != null && code.source.toLowerCase(Locale.US).contains("irext")) {
                        candidates.add(code);
                    }
                }
            }
            candidates.sort((a, b) -> {
                int pa = profileNumber(a.sourceProfile);
                int pb = profileNumber(b.sourceProfile);
                if (pa != pb) {
                    return Integer.compare(pa, pb);
                }
                return a.name.compareTo(b.name);
            });
            allCodes = candidates;
            if (candidates.isEmpty() && !restoreTried) {
                restoreTried = true;
                repository.restoreBuiltInCodes(new IrRepository.Callback<Integer>() {
                    @Override
                    public void onSuccess(Integer value) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (value != null && value > 0) {
                            UiUtils.toast(MatchingActivity.this, "已恢复内置候选码");
                        }
                    }

                    @Override
                    public void onError(Exception error) {
                        if (!isFinishing() && !isDestroyed()) {
                            showError("恢复候选码失败", error.getMessage());
                        }
                    }
                });
            }
            render();
        });
        repository.observeTestRecords().observe(this, records -> {
            allRecords = new ArrayList<>();
            if (records != null) {
                for (TestRecordWithCode item : records) {
                    allRecords.add(item.record);
                }
            }
            render();
        });
        updateHardwareNote();
    }

    private int profileNumber(String profile) {
        try {
            return Integer.parseInt(profile);
        } catch (RuntimeException e) {
            return 999999;
        }
    }

    private void render() {
        adapter.submit(allCodes, allRecords, infraredManager.getHardwareInfo());
        binding.tvEmpty.setVisibility(allCodes.isEmpty() ? View.VISIBLE : View.GONE);
        binding.recyclerCandidates.setVisibility(allCodes.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void updateHardwareNote() {
        HardwareInfo info = infraredManager.getHardwareInfo();
        if (info.emitterAvailable) {
            binding.tvHardwareNote.setText("本机红外：可用 · 载波 " + info.rangeText()
                    + "\n36 / 38 / 40 kHz 中不受支持的频率会自动禁用。");
            binding.tvHardwareNote.setTextColor(getColor(R.color.verified_green));
        } else {
            binding.tvHardwareNote.setText(getString(R.string.matching_no_hardware));
            binding.tvHardwareNote.setTextColor(getColor(R.color.error));
        }
    }

    private void performTest(InfraredCode code, int frequency) {
        if (!infraredManager.hasEmitter()) {
            showError("无法测试", getString(R.string.matching_no_hardware));
            return;
        }
        if (!infraredManager.isFrequencySupported(frequency)) {
            showError("频率不受支持", "本机不支持 " + frequency
                    + " Hz。请选择其他频率或使用支持该载波的手机。");
            return;
        }
        EncodedSignal signal;
        try {
            signal = CodeSignalFactory.fromCode(code);
        } catch (RuntimeException e) {
            showError("编码不可用", e.getMessage());
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("确认手动发射")
                .setMessage("将对准 HDT22GFR 发射 " + code.name + "，" + frequency
                        + " Hz。请确认人在现场并观察设备，不要连续快速发送。")
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("发射一次", (dialog, which) -> {
                    binding.tvHardwareNote.setText("正在发射 " + frequency + " Hz…");
                    IrTransmitter.transmit(infraredManager, frequency, signal.pattern, result -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        updateHardwareNote();
                        if (result.success) {
                            showResultDialog(code, frequency, signal.pattern);
                        } else {
                            showError("发射失败", result.message);
                        }
                    });
                })
                .show();
    }

    private void showResultDialog(InfraredCode code, int frequency, int[] pattern) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(20);
        content.setPadding(padding, 0, padding, 0);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);

        RadioGroup group = new RadioGroup(this);
        int checkedId = 1000 + RESULT_VALUES.length - 1;
        for (int i = 0; i < RESULT_LABELS.length; i++) {
            RadioButton button = new RadioButton(this);
            button.setId(1000 + i);
            button.setText(RESULT_LABELS[i]);
            button.setPadding(0, dp(6), 0, dp(6));
            group.addView(button);
            if (1000 + i == checkedId) {
                button.setChecked(true);
            }
        }
        content.addView(group);
        EditText remark = new EditText(this);
        remark.setHint(R.string.matching_remark_hint);
        remark.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        remark.setMinLines(2);
        content.addView(remark);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(code.name + " · " + frequency + " Hz 测试结果")
                .setView(scroll)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.matching_save_result, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    int index = group.indexOfChild(group.findViewById(
                            group.getCheckedRadioButtonId()));
                    if (index < 0 || index >= RESULT_VALUES.length) {
                        index = RESULT_VALUES.length - 1;
                    }
                    String result = RESULT_VALUES[index];
                    String note = remark.getText().toString().trim();
                    repository.addTestRecord(code.id, frequency, pattern, result, note,
                            new IrRepository.Callback<Long>() {
                                @Override
                                public void onSuccess(Long value) {
                                    if (isFinishing() || isDestroyed()) {
                                        return;
                                    }
                                    UiUtils.toast(MatchingActivity.this,
                                            getString(R.string.matching_record_saved));
                                    dialog.dismiss();
                                    if ("POWER".equals(result)) {
                                        repository.setCodeFrequency(code.id, frequency, null);
                                        showSuccessFollowUp(code, frequency);
                                    }
                                }

                                @Override
                                public void onError(Exception error) {
                                    showError("保存记录失败", error.getMessage());
                                }
                            });
                }));
        dialog.show();
    }

    private void showSuccessFollowUp(InfraredCode code, int frequency) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("开关机成功")
                .setMessage("已把本次成功频点 " + frequency
                        + " Hz 记录到该编码。仍建议重复验证稳定性，然后标记为已验证并绑定到 HDT22GFR 的电源键。")
                .setNegativeButton("稍后", null)
                .setNeutralButton(R.string.matching_bind, (dialog, which) -> showBindDialog(code))
                .setPositiveButton(R.string.matching_mark_verified, (dialog, which) ->
                        markVerified(code, true))
                .show();
    }

    private void showActions(InfraredCode code) {
        List<String> actions = new ArrayList<>();
        actions.add(code.verified ? "取消“已验证”标记" : "标记为已验证");
        actions.add(code.favorite ? "取消收藏" : "加入收藏");
        actions.add("绑定到当前遥控器按键");
        actions.add("查看同 Profile 其他功能编码");
        actions.add("查看测试历史");
        actions.add("导出测试结果");
        new MaterialAlertDialogBuilder(this)
                .setTitle(code.name)
                .setItems(actions.toArray(new String[0]), (dialog, which) -> {
                    switch (which) {
                        case 0:
                            markVerified(code, !code.verified);
                            break;
                        case 1:
                            repository.toggleFavorite(code.id, !code.favorite,
                                    new IrRepository.Callback<Void>() {
                                        @Override
                                        public void onSuccess(Void value) {
                                            UiUtils.toast(MatchingActivity.this,
                                                    code.favorite ? "已取消收藏" : "已加入收藏");
                                        }

                                        @Override
                                        public void onError(Exception error) {
                                            showError("操作失败", error.getMessage());
                                        }
                                    });
                            break;
                        case 2:
                            showBindDialog(code);
                            break;
                        case 3:
                            showSameProfile(code);
                            break;
                        case 4:
                            startActivity(HistoryActivity.intent(this));
                            break;
                        case 5:
                            exportTests();
                            break;
                        default:
                            break;
                    }
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void markVerified(InfraredCode code, boolean verified) {
        String title = verified ? "标记为已验证" : "取消已验证标记";
        String message = verified
                ? "仅当你在 HDT22GFR 真机上确认该编码可靠触发功能后才标记。\n\n确认标记“"
                + code.name + "”？"
                : "确认取消“" + code.name + "”的已验证标记？";
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_confirm, (dialog, which) ->
                        repository.setCodeVerified(code.id, verified,
                                new IrRepository.Callback<Void>() {
                                    @Override
                                    public void onSuccess(Void value) {
                                        UiUtils.toast(MatchingActivity.this,
                                                verified ? getString(R.string.matching_verified_done)
                                                        : "已取消已验证标记");
                                    }

                                    @Override
                                    public void onError(Exception error) {
                                        showError("操作失败", error.getMessage());
                                    }
                                }))
                .show();
    }

    private void showBindDialog(InfraredCode code) {
        long profileId = AppPrefs.getCurrentRemoteId(this);
        if (profileId <= 0) {
            showError("无法绑定", "请先在遥控器页面选择一个遥控器配置");
            return;
        }
        repository.loadButtonsForProfileAsync(profileId,
                new IrRepository.Callback<List<RemoteButtonWithCode>>() {
                    @Override
                    public void onSuccess(List<RemoteButtonWithCode> buttons) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (buttons.isEmpty()) {
                            showError("无法绑定", "当前遥控器没有按键");
                            return;
                        }
                        String[] labels = new String[buttons.size()];
                        for (int i = 0; i < buttons.size(); i++) {
                            RemoteButtonWithCode item = buttons.get(i);
                            labels[i] = item.button.name + (item.code == null
                                    ? "（未绑定）" : "（当前：" + item.code.name + "）");
                        }
                        new MaterialAlertDialogBuilder(MatchingActivity.this)
                                .setTitle("绑定到按键")
                                .setItems(labels, (dialog, which) -> {
                                    RemoteButtonWithCode item = buttons.get(which);
                                    repository.bindButton(item.button.id, code.id,
                                            new IrRepository.Callback<Void>() {
                                                @Override
                                                public void onSuccess(Void value) {
                                                    UiUtils.toast(MatchingActivity.this,
                                                            "已绑定到 " + item.button.name);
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
                        showError("读取按键失败", error.getMessage());
                    }
                });
    }

    private void showSameProfile(InfraredCode code) {
        if (code.sourceProfile == null || code.sourceProfile.isEmpty()) {
            UiUtils.toast(this, "该编码没有 Profile 信息");
            return;
        }
        List<InfraredCode> same = new ArrayList<>();
        for (InfraredCode item : allCodes) {
            if (code.sourceProfile.equals(item.sourceProfile)) {
                same.add(item);
            }
        }
        if (same.size() <= 1) {
            showError("暂无其他功能编码", "内置数据仅包含 Profile " + code.sourceProfile
                    + " 的电源指令；如导入更多 Manuals+ 数据，可在此查看。");
            return;
        }
        String[] labels = new String[same.size()];
        for (int i = 0; i < same.size(); i++) {
            labels[i] = same.get(i).name + " · " + same.get(i).function;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Profile " + code.sourceProfile)
                .setItems(labels, (dialog, which) -> showActions(same.get(which)))
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void exportTests() {
        repository.loadTestRecordsAsync(new IrRepository.Callback<List<TestRecordWithCode>>() {
            @Override
            public void onSuccess(List<TestRecordWithCode> records) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (records == null || records.isEmpty()) {
                    UiUtils.toast(MatchingActivity.this, "测试历史为空，无法导出");
                    return;
                }
                pendingExport = JsonCodeExporter.exportTestRecords(records);
                String name = "hdt22gfr_test_"
                        + new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date())
                        + ".json";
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
            UiUtils.toast(this, "测试结果已导出");
        } catch (Exception e) {
            showError("导出失败", e.getMessage());
        }
    }

    private void showError(String title, String message) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message == null ? "未知错误" : message)
                .setPositiveButton(R.string.common_ok, null)
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateHardwareNote();
        render();
    }
}
