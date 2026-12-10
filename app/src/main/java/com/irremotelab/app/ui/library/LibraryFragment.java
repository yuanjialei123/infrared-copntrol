package com.irremotelab.app.ui.library;

import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.irremotelab.app.IrRemoteLabApp;
import com.irremotelab.app.R;
import com.irremotelab.app.data.entity.InfraredCode;
import com.irremotelab.app.data.entity.RemoteButtonWithCode;
import com.irremotelab.app.data.repository.IrRepository;
import com.irremotelab.app.databinding.DialogCodeDetailBinding;
import com.irremotelab.app.databinding.FragmentLibraryBinding;
import com.irremotelab.app.importer.JsonCodeExporter;
import com.irremotelab.app.infrared.CodeSignalFactory;
import com.irremotelab.app.infrared.EncodedSignal;
import com.irremotelab.app.infrared.InfraredManager;
import com.irremotelab.app.infrared.TransmitResult;
import com.irremotelab.app.ui.common.IrTransmitter;
import com.irremotelab.app.ui.matching.MatchingActivity;
import com.irremotelab.app.utils.AppPrefs;
import com.irremotelab.app.utils.FileUtils;
import com.irremotelab.app.utils.UiUtils;
import com.irremotelab.app.viewmodel.LibraryViewModel;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class LibraryFragment extends Fragment {
    private FragmentLibraryBinding binding;
    private IrRepository repository;
    private InfraredManager infraredManager;
    private InfraredCodeAdapter adapter;
    private LibraryViewModel viewModel;
    private String pendingExport;
    private ActivityResultLauncher<String[]> jsonPicker;
    private ActivityResultLauncher<String[]> flipperPicker;
    private ActivityResultLauncher<String> createDocument;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentLibraryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        IrRemoteLabApp app = (IrRemoteLabApp) requireActivity().getApplication();
        repository = app.getRepository();
        infraredManager = app.getInfraredManager();
        viewModel = new ViewModelProvider(this).get(LibraryViewModel.class);

        adapter = new InfraredCodeAdapter(this::showDetail);
        binding.recyclerCodes.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerCodes.setAdapter(adapter);

        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.setQuery(s == null ? "" : s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        binding.chipAll.setOnClickListener(v ->
                viewModel.setFilter(LibraryViewModel.FILTER_ALL));
        binding.chipUnverified.setOnClickListener(v ->
                viewModel.setFilter(LibraryViewModel.FILTER_UNVERIFIED));
        binding.chipVerified.setOnClickListener(v ->
                viewModel.setFilter(LibraryViewModel.FILTER_VERIFIED));
        binding.chipFavorite.setOnClickListener(v ->
                viewModel.setFilter(LibraryViewModel.FILTER_FAVORITE));

        binding.cardCandidates.setOnClickListener(v ->
                startActivity(MatchingActivity.intent(requireContext())));
        binding.btnImportJson.setOnClickListener(v ->
                jsonPicker.launch(new String[]{"application/json", "text/plain", "*/*"}));
        binding.btnImportFlipper.setOnClickListener(v ->
                flipperPicker.launch(new String[]{"text/plain", "application/octet-stream", "*/*"}));
        binding.btnExport.setOnClickListener(v -> exportLibrary());
        binding.btnRestore.setOnClickListener(v -> confirmRestore());

        jsonPicker = registerForActivityResult(new ActivityResultContracts.OpenDocument(),
                this::handleJsonUri);
        flipperPicker = registerForActivityResult(new ActivityResultContracts.OpenDocument(),
                this::handleFlipperUri);
        createDocument = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/json"),
                this::writeExport);

        viewModel.getFilteredCodes().observe(getViewLifecycleOwner(), filtered -> {
            adapter.submitList(filtered);
            binding.tvCount.setText(getString(R.string.library_count,
                    filtered == null ? 0 : filtered.size()));
            boolean empty = filtered == null || filtered.isEmpty();
            binding.tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.recyclerCodes.setVisibility(empty ? View.GONE : View.VISIBLE);
        });
    }

    private void showDetail(InfraredCode code) {
        DialogCodeDetailBinding detail = DialogCodeDetailBinding.inflate(
                LayoutInflater.from(requireContext()));
        detail.tvDetailName.setText(code.name);
        detail.tvDetailMeta.setText(String.format(Locale.US,
                "%s · %s · %d Hz · %d bit · %s\n功能：%s · 型号：%s",
                code.brand, code.protocol, code.frequency, code.bitCount, code.bitOrder,
                code.function, code.deviceModel));
        detail.tvDetailHex.setText(code.hexData == null || code.hexData.isEmpty()
                ? "（无 HEX；请使用 RAW）" : code.hexData);
        detail.tvDetailRaw.setText(code.rawPattern == null || code.rawPattern.length == 0
                ? "（无 RAW）" : shortRaw(code.rawPattern));
        String source = "来源：" + code.source;
        if (code.sourceProfile != null && !code.sourceProfile.isEmpty()) {
            source += " · Profile " + code.sourceProfile;
        }
        if (code.sourceUrl != null && !code.sourceUrl.isEmpty()) {
            source += "\n" + code.sourceUrl;
        }
        if (code.license != null && !code.license.isEmpty()) {
            source += "\n许可：" + code.license;
        }
        detail.tvDetailSource.setText(source);
        detail.tvDetailRemark.setText(code.remark == null || code.remark.isEmpty()
                ? "状态：" + (code.verified ? "已验证" : "未验证") + " · 载波验证："
                + (code.frequencyVerified ? "是" : "否")
                : "状态：" + (code.verified ? "已验证" : "未验证") + " · 载波验证："
                + (code.frequencyVerified ? "是" : "否") + "\n" + code.remark);
        setDetailStatus(detail, code);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setView(detail.getRoot())
                .setNegativeButton(R.string.common_close, null)
                .create();

        detail.btnDetailSend.setOnClickListener(v -> sendCode(code));
        detail.btnDetailFavorite.setOnClickListener(v -> {
            repository.toggleFavorite(code.id, !code.favorite,
                    new IrRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void value) {
                            if (isAdded()) {
                                UiUtils.toast(requireContext(),
                                        code.favorite ? "已取消收藏" : "已加入收藏");
                            }
                            dialog.dismiss();
                        }

                        @Override
                        public void onError(Exception error) {
                            if (isAdded()) {
                                UiUtils.toast(requireContext(), "操作失败：" + error.getMessage());
                            }
                        }
                    });
        });
        detail.btnDetailBind.setOnClickListener(v -> bindCode(code, dialog));
        detail.btnDetailVerify.setOnClickListener(v -> confirmVerify(code, dialog));
        detail.btnDetailSameProfile.setOnClickListener(v -> showSameProfile(code, dialog));
        detail.btnDetailDelete.setOnClickListener(v -> confirmDelete(code, dialog));

        dialog.show();
    }

    private void setDetailStatus(DialogCodeDetailBinding detail, InfraredCode code) {
        if (code.verified) {
            detail.tvDetailStatus.setText(R.string.status_verified);
            detail.tvDetailStatus.setBackgroundResource(R.drawable.bg_status_verified);
            detail.tvDetailStatus.setTextColor(requireContext().getColor(R.color.verified_green));
        } else {
            detail.tvDetailStatus.setText(R.string.status_unverified);
            detail.tvDetailStatus.setBackgroundResource(R.drawable.bg_status_unverified);
            detail.tvDetailStatus.setTextColor(requireContext().getColor(R.color.warning_amber));
        }
    }

    private String shortRaw(int[] raw) {
        StringBuilder builder = new StringBuilder();
        int count = Math.min(raw.length, 80);
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                builder.append(", ");
            }
            builder.append(raw[i]);
        }
        if (raw.length > count) {
            builder.append(" … 共 ").append(raw.length).append(" 项");
        }
        return builder.toString();
    }

    private void sendCode(InfraredCode code) {
        EncodedSignal signal;
        try {
            signal = CodeSignalFactory.fromCode(code);
        } catch (RuntimeException e) {
            UiUtils.toast(requireContext(), "无法生成编码：" + e.getMessage());
            return;
        }
        if (!infraredManager.hasEmitter()) {
            UiUtils.toast(requireContext(), getString(R.string.common_hardware_unsupported));
            return;
        }
        IrTransmitter.transmit(infraredManager, signal.frequency, signal.pattern, result -> {
            if (!isAdded()) {
                return;
            }
            if (result.success) {
                UiUtils.toast(requireContext(), "已发送 · " + signal.summary());
            } else {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("发射失败")
                        .setMessage(result.message)
                        .setPositiveButton(R.string.common_ok, null)
                        .show();
            }
        });
    }

    private void bindCode(InfraredCode code, AlertDialog parent) {
        long profileId = AppPrefs.getCurrentRemoteId(requireContext());
        if (profileId <= 0) {
            UiUtils.toast(requireContext(), "请先在遥控器页面选择配置");
            return;
        }
        repository.loadButtonsForProfileAsync(profileId,
                new IrRepository.Callback<List<RemoteButtonWithCode>>() {
                    @Override
                    public void onSuccess(List<RemoteButtonWithCode> buttons) {
                        if (!isAdded()) {
                            return;
                        }
                        if (buttons.isEmpty()) {
                            UiUtils.toast(requireContext(), "当前遥控器没有按键，请先添加");
                            return;
                        }
                        String[] labels = new String[buttons.size()];
                        for (int i = 0; i < buttons.size(); i++) {
                            RemoteButtonWithCode item = buttons.get(i);
                            labels[i] = item.button.name + (item.code == null
                                    ? "（未绑定）" : "（已绑定 " + item.code.name + "）");
                        }
                        new MaterialAlertDialogBuilder(requireContext())
                                .setTitle("绑定“" + code.name + "”到按键")
                                .setItems(labels, (dialog, which) -> {
                                    RemoteButtonWithCode item = buttons.get(which);
                                    repository.bindButton(item.button.id, code.id,
                                            new IrRepository.Callback<Void>() {
                                                @Override
                                                public void onSuccess(Void value) {
                                                    if (isAdded()) {
                                                        UiUtils.toast(requireContext(),
                                                                "已绑定到 " + item.button.name);
                                                    }
                                                    parent.dismiss();
                                                }

                                                @Override
                                                public void onError(Exception error) {
                                                    if (isAdded()) {
                                                        UiUtils.toast(requireContext(),
                                                                "绑定失败：" + error.getMessage());
                                                    }
                                                }
                                            });
                                })
                                .setNegativeButton(R.string.common_cancel, null)
                                .show();
                    }

                    @Override
                    public void onError(Exception error) {
                        if (isAdded()) {
                            UiUtils.toast(requireContext(), "读取按键失败：" + error.getMessage());
                        }
                    }
                });
    }

    private void confirmVerify(InfraredCode code, AlertDialog parent) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("标记为已验证")
                .setMessage("只有在你于 HDT22GFR 真机上确认该编码确实触发了预期功能后，才应标记为已验证。"
                        + "候选码不能仅因为“已发送”就视为适配。\n\n确认标记“" + code.name + "”？")
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("确认标记", (dialog, which) ->
                        repository.setCodeVerified(code.id, true,
                                new IrRepository.Callback<Void>() {
                                    @Override
                                    public void onSuccess(Void value) {
                                        if (isAdded()) {
                                            UiUtils.toast(requireContext(), "已标记为已验证");
                                        }
                                        parent.dismiss();
                                    }

                                    @Override
                                    public void onError(Exception error) {
                                        if (isAdded()) {
                                            UiUtils.toast(requireContext(),
                                                    "标记失败：" + error.getMessage());
                                        }
                                    }
                                }))
                .show();
    }

    private void showSameProfile(InfraredCode code, AlertDialog parent) {
        if (code.sourceProfile == null || code.sourceProfile.isEmpty()) {
            UiUtils.toast(requireContext(), "该编码没有来源 Profile");
            return;
        }
        List<InfraredCode> same = new ArrayList<>();
        for (InfraredCode item : viewModel.getAllCodes()) {
            if (code.sourceProfile.equals(item.sourceProfile)) {
                same.add(item);
            }
        }
        if (same.size() <= 1) {
            UiUtils.toast(requireContext(), "该 Profile 暂无其他功能编码");
            return;
        }
        String[] labels = new String[same.size()];
        for (int i = 0; i < same.size(); i++) {
            labels[i] = same.get(i).name + " · " + same.get(i).function;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Profile " + code.sourceProfile + " 的其他编码")
                .setItems(labels, (dialog, which) -> {
                    parent.dismiss();
                    showDetail(same.get(which));
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void confirmDelete(InfraredCode code, AlertDialog parent) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.library_delete)
                .setMessage(getString(R.string.library_delete_confirm, code.name))
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_delete, (dialog, which) ->
                        repository.deleteCode(code.id, new IrRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void value) {
                                if (isAdded()) {
                                    UiUtils.toast(requireContext(), "编码已删除");
                                }
                                parent.dismiss();
                            }

                            @Override
                            public void onError(Exception error) {
                                if (isAdded()) {
                                    UiUtils.toast(requireContext(),
                                            "删除失败：" + error.getMessage());
                                }
                            }
                        }))
                .show();
    }

    private void confirmRestore() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.restore_builtin)
                .setMessage("将重新加入缺失的两组 IRext 美的候选码（不会删除现有编码）。")
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_confirm, (dialog, which) ->
                        repository.restoreBuiltInCodes(new IrRepository.Callback<Integer>() {
                            @Override
                            public void onSuccess(Integer value) {
                                if (isAdded()) {
                                    UiUtils.toast(requireContext(),
                                            value != null && value > 0
                                                    ? "已恢复 " + value + " 条候选码"
                                                    : "内置候选码已存在");
                                }
                            }

                            @Override
                            public void onError(Exception error) {
                                if (isAdded()) {
                                    UiUtils.toast(requireContext(),
                                            "恢复失败：" + error.getMessage());
                                }
                            }
                        }))
                .show();
    }

    private void handleJsonUri(Uri uri) {
        if (uri == null) {
            UiUtils.toast(requireContext(), "已取消文件选择");
            return;
        }
        try {
            String content = FileUtils.readText(requireContext(), uri);
            repository.importJson(content, new IrRepository.Callback<IrRepository.ImportStats>() {
                @Override
                public void onSuccess(IrRepository.ImportStats stats) {
                    if (isAdded()) {
                        showImportResult(stats);
                    }
                }

                @Override
                public void onError(Exception error) {
                    if (isAdded()) {
                        showError("导入失败", error.getMessage());
                    }
                }
            });
        } catch (Exception e) {
            showError("读取文件失败", e.getMessage());
        }
    }

    private void handleFlipperUri(Uri uri) {
        if (uri == null) {
            UiUtils.toast(requireContext(), "已取消文件选择");
            return;
        }
        try {
            String content = FileUtils.readText(requireContext(), uri);
            repository.importFlipper(content,
                    new IrRepository.Callback<IrRepository.ImportStats>() {
                        @Override
                        public void onSuccess(IrRepository.ImportStats stats) {
                            if (isAdded()) {
                                showImportResult(stats);
                            }
                        }

                        @Override
                        public void onError(Exception error) {
                            if (isAdded()) {
                                showError("导入失败", error.getMessage());
                            }
                        }
                    });
        } catch (Exception e) {
            showError("读取文件失败", e.getMessage());
        }
    }

    private void showImportResult(IrRepository.ImportStats stats) {
        StringBuilder message = new StringBuilder(stats.summary());
        int max = Math.min(8, stats.errors.size());
        for (int i = 0; i < max; i++) {
            message.append("\n• ").append(stats.errors.get(i));
        }
        if (stats.errors.size() > max) {
            message.append("\n…另有 ").append(stats.errors.size() - max).append(" 个问题");
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("导入结果")
                .setMessage(message.toString())
                .setPositiveButton(R.string.common_ok, null)
                .show();
    }

    private void exportLibrary() {
        repository.loadCodesAsync(new IrRepository.Callback<List<InfraredCode>>() {
            @Override
            public void onSuccess(List<InfraredCode> codes) {
                if (!isAdded()) {
                    return;
                }
                if (codes.isEmpty()) {
                    UiUtils.toast(requireContext(), "码库为空，无法导出");
                    return;
                }
                pendingExport = JsonCodeExporter.exportCodes(codes, "Mixed", "HDT22GFR");
                String name = "ir_remote_lab_codes_"
                        + new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date())
                        + ".json";
                createDocument.launch(name);
            }

            @Override
            public void onError(Exception error) {
                if (isAdded()) {
                    showError("导出失败", error.getMessage());
                }
            }
        });
    }

    private void writeExport(Uri uri) {
        if (uri == null || pendingExport == null) {
            return;
        }
        try {
            FileUtils.writeText(requireContext(), uri, pendingExport);
            UiUtils.toast(requireContext(), getString(R.string.export_success));
        } catch (Exception e) {
            showError("导出失败", e.getMessage());
        }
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

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
