package com.irremotelab.app.ui.debug;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.irremotelab.app.IrRemoteLabApp;
import com.irremotelab.app.R;
import com.irremotelab.app.data.entity.InfraredCode;
import com.irremotelab.app.data.repository.IrRepository;
import com.irremotelab.app.databinding.FragmentDebugBinding;
import com.irremotelab.app.importer.FlipperCodeImporter;
import com.irremotelab.app.importer.ImportResult;
import com.irremotelab.app.importer.ImportedCode;
import com.irremotelab.app.importer.JsonCodeImporter;
import com.irremotelab.app.infrared.EncodingRequest;
import com.irremotelab.app.infrared.EncodedSignal;
import com.irremotelab.app.infrared.HexUtils;
import com.irremotelab.app.infrared.InfraredEncoder;
import com.irremotelab.app.infrared.InfraredManager;
import com.irremotelab.app.infrared.NecTiming;
import com.irremotelab.app.infrared.RawUtils;
import com.irremotelab.app.infrared.TransmitResult;
import com.irremotelab.app.infrared.protocol.NecDecoder;
import com.irremotelab.app.ui.common.IrTransmitter;
import com.irremotelab.app.utils.AppPrefs;
import com.irremotelab.app.utils.FileUtils;
import com.irremotelab.app.utils.UiUtils;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class DebugFragment extends Fragment {
    private static final String[] PROTOCOLS = {
            "NEC", "Extended NEC", "NEC2", "NEC-like 自定义长度", "RAW 原始脉冲", "Pronto HEX"
    };
    private static final String[] BIT_ORDERS = {"LSB First", "MSB First"};

    private FragmentDebugBinding binding;
    private InfraredManager infraredManager;
    private IrRepository repository;
    private EncodedSignal pendingSignal;
    private ActivityResultLauncher<String[]> openDocument;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDebugBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        IrRemoteLabApp app = (IrRemoteLabApp) requireActivity().getApplication();
        infraredManager = app.getInfraredManager();
        repository = app.getRepository();

        binding.etProtocol.setSimpleItems(PROTOCOLS);
        binding.etProtocol.setText(PROTOCOLS[0], false);
        binding.etBitOrder.setSimpleItems(BIT_ORDERS);
        binding.etBitOrder.setText(BIT_ORDERS[0], false);

        binding.chip36.setOnClickListener(v -> setFrequency(36000));
        binding.chip38.setOnClickListener(v -> setFrequency(38000));
        binding.chip40.setOnClickListener(v -> setFrequency(40000));
        binding.chip56.setOnClickListener(v -> setFrequency(56000));
        int defaultFrequency = AppPrefs.getDefaultFrequency(requireContext());
        binding.etFrequency.setText(String.valueOf(defaultFrequency));

        binding.btnGenerate.setOnClickListener(v -> generate());
        binding.btnSend.setOnClickListener(v -> send());
        binding.btnSave.setOnClickListener(v -> saveToLibrary());
        binding.btnCopyHex.setOnClickListener(v -> {
            EncodedSignal signal = ensureSignal();
            if (signal != null) {
                String hex = signal.hexData == null || signal.hexData.isEmpty()
                        ? signal.rawText() : signal.hexData;
                UiUtils.copy(requireContext(), "IR HEX", hex);
            }
        });
        binding.btnCopyRaw.setOnClickListener(v -> {
            EncodedSignal signal = ensureSignal();
            if (signal != null) {
                UiUtils.copy(requireContext(), "IR RAW", signal.rawText());
            }
        });
        binding.btnCopyJava.setOnClickListener(v -> {
            EncodedSignal signal = ensureSignal();
            if (signal != null) {
                UiUtils.copy(requireContext(), "IR Java",
                        RawUtils.toJavaArray("irPattern", signal.pattern, signal.frequency));
            }
        });
        binding.btnClear.setOnClickListener(v -> clear());
        binding.btnImport.setOnClickListener(v -> openDocument.launch(new String[]{
                "application/json", "text/plain", "application/octet-stream", "*/*"}));

        openDocument = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(), this::handleImportUri);

        binding.btnGenerate.post(this::generate);
    }

    private void setFrequency(int frequency) {
        binding.etFrequency.setText(String.valueOf(frequency));
    }

    private String text(EditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    private int integer(EditText editText, String label, int fallback) {
        String value = text(editText);
        if (value.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + " 必须是整数");
        }
    }

    private String protocolCode() {
        String display = binding.etProtocol.getText() == null
                ? "NEC" : binding.etProtocol.getText().toString();
        switch (display) {
            case "Extended NEC":
                return InfraredEncoder.PROTOCOL_EXTENDED_NEC;
            case "NEC2":
                return InfraredEncoder.PROTOCOL_NEC2;
            case "NEC-like 自定义长度":
                return InfraredEncoder.PROTOCOL_NEC_LIKE;
            case "RAW 原始脉冲":
                return InfraredEncoder.PROTOCOL_RAW;
            case "Pronto HEX":
                return InfraredEncoder.PROTOCOL_PRONTO;
            default:
                return InfraredEncoder.PROTOCOL_NEC;
        }
    }

    private EncodingRequest buildRequest() {
        EncodingRequest request = new EncodingRequest();
        request.protocol = protocolCode();
        request.frequency = integer(binding.etFrequency, "载波频率", 38000);
        if (request.frequency <= 0) {
            throw new IllegalArgumentException("载波频率必须大于 0");
        }
        request.hexData = text(binding.etHex);
        request.rawData = text(binding.etRaw);
        request.address = text(binding.etAddress);
        request.command = text(binding.etCommand);
        request.bitCount = integer(binding.etBitCount, "数据位数", 0);
        request.lsbFirst = !"MSB First".equals(binding.etBitOrder.getText() == null
                ? "" : binding.etBitOrder.getText().toString());
        request.repeatCount = Math.max(0, integer(binding.etRepeatCount, "重复次数", 0));
        request.repeatIntervalUs = Math.max(0,
                integer(binding.etRepeatInterval, "重复间隔", 0));
        request.timing = new NecTiming(
                integer(binding.etHeaderMark, "引导 Mark", 9000),
                integer(binding.etHeaderSpace, "引导 Space", 4500),
                integer(binding.etBit0Mark, "Bit 0 Mark", 560),
                integer(binding.etBit0Space, "Bit 0 Space", 565),
                integer(binding.etBit1Mark, "Bit 1 Mark", 560),
                integer(binding.etBit1Space, "Bit 1 Space", 1690),
                integer(binding.etStopMark, "结束 Mark", 560));
        return request;
    }

    private EncodedSignal ensureSignal() {
        if (pendingSignal == null) {
            return generate();
        }
        return pendingSignal;
    }

    private EncodedSignal generate() {
        try {
            EncodedSignal signal = InfraredEncoder.encode(buildRequest());
            pendingSignal = signal;
            if (!"RAW".equalsIgnoreCase(signal.protocol)
                    && !"Pronto HEX".equalsIgnoreCase(signal.protocol)) {
                binding.etHex.setText(signal.hexData);
            }
            binding.etRaw.setText(signal.rawText());
            binding.etFrequency.setText(String.valueOf(signal.frequency));
            binding.waveformView.setPattern(signal.pattern);
            binding.tvWaveSummary.setText(getString(R.string.debug_total,
                    signal.pattern.length, signal.totalDurationUs() / 1000.0, signal.bitCount));
            binding.tvDebugStatus.setText(signal.summary() + "\n" + signal.note);
            renderDecode(signal);
            return signal;
        } catch (RuntimeException e) {
            pendingSignal = null;
            binding.waveformView.setPattern(null);
            binding.tvWaveSummary.setText("生成失败");
            binding.tvDecodeResult.setText("—");
            showError("生成失败", e.getMessage());
            binding.tvDebugStatus.setText(getString(R.string.debug_invalid, e.getMessage()));
            return null;
        }
    }

    private void renderDecode(EncodedSignal signal) {
        NecDecoder.DecodedNec decoded = NecDecoder.decode(signal.pattern);
        if (decoded.valid) {
            binding.tvDecodeResult.setText(NecDecoder.describe(decoded));
        } else {
            binding.tvDecodeResult.setText("未识别为标准 NEC 结构：" + decoded.message
                    + "\nRAW 数据仍可保存为待研究编码。");
        }
    }

    private void send() {
        EncodedSignal signal = ensureSignal();
        if (signal == null) {
            return;
        }
        if (!infraredManager.hasEmitter()) {
            showError("无法发射", "本机没有红外发射器。仍可生成、复制和保存编码。");
            return;
        }
        binding.tvDebugStatus.setText("正在提交红外发射…");
        IrTransmitter.transmit(infraredManager, signal.frequency, signal.pattern, result -> {
            if (binding == null || !isAdded()) {
                return;
            }
            if (result.success) {
                binding.tvDebugStatus.setText("系统已接受红外发射：" + signal.summary()
                        + "\n注意：发射成功不代表目标电器收到或执行。");
                UiUtils.toast(requireContext(), getString(R.string.send_success));
            } else {
                binding.tvDebugStatus.setText("发射失败：" + result.message);
                showError("发射失败", result.message + "\n\n" + getString(R.string.send_caveat));
            }
        });
    }

    private void saveToLibrary() {
        EncodedSignal signal = ensureSignal();
        if (signal == null) {
            return;
        }
        EditText nameInput = new EditText(requireContext());
        nameInput.setHint("编码名称");
        String defaultName = "调试编码 " + new SimpleDateFormat("MMdd-HHmm", Locale.US)
                .format(new Date());
        nameInput.setText(defaultName);
        EditText functionInput = new EditText(requireContext());
        functionInput.setHint("功能，例如 POWER");
        functionInput.setText("DEBUG");
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(20 * getResources().getDisplayMetrics().density);
        layout.setPadding(padding, 0, padding, 0);
        layout.addView(nameInput);
        layout.addView(functionInput);
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.debug_save)
                .setView(layout)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_save, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String name = nameInput.getText().toString().trim();
                    if (name.isEmpty()) {
                        nameInput.setError("请输入名称");
                        return;
                    }
                    InfraredCode code = new InfraredCode();
                    code.name = name;
                    code.brand = "自定义";
                    code.deviceType = "实验";
                    code.deviceModel = "HDT22GFR";
                    code.function = functionInput.getText().toString().trim().toUpperCase(Locale.US);
                    code.protocol = signal.protocol;
                    code.frequency = signal.frequency;
                    code.frequencyVerified = false;
                    code.hexData = signal.hexData;
                    code.rawPattern = signal.pattern;
                    code.bitCount = signal.bitCount;
                    code.bitOrder = "MSB First".equals(binding.etBitOrder.getText().toString())
                            ? "MSB_FIRST" : "LSB_FIRST";
                    code.source = "编码调试";
                    code.license = "用户创建";
                    code.verified = false;
                    code.verificationStatus = "UNVERIFIED";
                    code.remark = signal.note;
                    repository.saveCode(code, new IrRepository.Callback<Long>() {
                        @Override
                        public void onSuccess(Long value) {
                            if (!isAdded()) {
                                return;
                            }
                            if (value != null && value > 0) {
                                UiUtils.toast(requireContext(), "已保存到码库");
                                dialog.dismiss();
                            } else {
                                UiUtils.toast(requireContext(), "码库中已存在相同编码");
                            }
                        }

                        @Override
                        public void onError(Exception error) {
                            if (isAdded()) {
                                UiUtils.toast(requireContext(), "保存失败：" + error.getMessage());
                            }
                        }
                    });
                }));
        dialog.show();
    }

    private void clear() {
        pendingSignal = null;
        binding.etProtocol.setText(PROTOCOLS[0], false);
        binding.etFrequency.setText("38000");
        binding.etAddress.setText("0x01");
        binding.etCommand.setText("0x03");
        binding.etHex.setText("01 FE 03 FC");
        binding.etRaw.setText("");
        binding.etBitCount.setText("32");
        binding.etRepeatCount.setText("0");
        binding.etRepeatInterval.setText("0");
        binding.etHeaderMark.setText("9000");
        binding.etHeaderSpace.setText("4500");
        binding.etBit0Mark.setText("560");
        binding.etBit0Space.setText("565");
        binding.etBit1Mark.setText("560");
        binding.etBit1Space.setText("1690");
        binding.etStopMark.setText("560");
        binding.etBitOrder.setText(BIT_ORDERS[0], false);
        binding.waveformView.setPattern(null);
        binding.tvWaveSummary.setText("尚未生成编码");
        binding.tvDecodeResult.setText("生成或粘贴 RAW 后点击“生成红外编码”进行解析。");
        binding.tvDebugStatus.setText(R.string.debug_cleared);
    }

    private void showError(String title, String message) {
        if (!isAdded()) {
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setMessage(message == null ? "未知错误" : message)
                .setPositiveButton(R.string.common_ok, null)
                .show();
    }

    private void handleImportUri(Uri uri) {
        if (uri == null) {
            UiUtils.toast(requireContext(), "已取消文件选择");
            return;
        }
        try {
            String content = FileUtils.readText(requireContext(), uri);
            new Thread(() -> {
                ImportResult result;
                String trimmed = content.trim();
                if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
                    result = JsonCodeImporter.importJson(content, "调试导入");
                } else {
                    result = FlipperCodeImporter.importIr(content);
                }
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> applyImported(result));
                }
            }).start();
        } catch (Exception e) {
            showError("导入失败", e.getMessage());
        }
    }

    private void applyImported(ImportResult result) {
        if (binding == null || !isAdded()) {
            return;
        }
        if (result.isEmpty()) {
            showError("导入失败", result.summary() + "\n"
                    + String.join("\n", result.errors));
            return;
        }
        ImportedCode code = result.codes.get(0);
        code.normalize();
        binding.etFrequency.setText(String.valueOf(code.frequency));
        binding.etHex.setText(code.hexData);
        binding.etRaw.setText(code.rawText());
        binding.etAddress.setText(code.address);
        binding.etCommand.setText(code.command);
        binding.etBitCount.setText(String.valueOf(code.bitCount));
        String display = "NEC";
        if ("EXTENDED_NEC".equalsIgnoreCase(code.protocol)) {
            display = "Extended NEC";
        } else if ("NEC2".equalsIgnoreCase(code.protocol)) {
            display = "NEC2";
        } else if ("NEC_LIKE".equalsIgnoreCase(code.protocol)) {
            display = "NEC-like 自定义长度";
        } else if ("RAW".equalsIgnoreCase(code.protocol)) {
            display = "RAW 原始脉冲";
        } else if ("PRONTO".equalsIgnoreCase(code.protocol)) {
            display = "Pronto HEX";
        }
        binding.etProtocol.setText(display, false);
        binding.tvDebugStatus.setText("已载入导入编码：" + code.name
                + "（共 " + result.codes.size() + " 条，首条已填入）");
        generate();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
