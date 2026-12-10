package com.irremotelab.app.ui.history;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.irremotelab.app.R;
import com.irremotelab.app.data.entity.TestRecordWithCode;
import com.irremotelab.app.data.repository.IrRepository;
import com.irremotelab.app.databinding.ActivityHistoryBinding;
import com.irremotelab.app.importer.JsonCodeExporter;
import com.irremotelab.app.utils.FileUtils;
import com.irremotelab.app.utils.UiUtils;
import com.irremotelab.app.viewmodel.HistoryViewModel;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryActivity extends AppCompatActivity {
    private ActivityHistoryBinding binding;
    private HistoryViewModel viewModel;
    private HistoryAdapter adapter;
    private List<TestRecordWithCode> currentRecords = new ArrayList<>();
    private String pendingExport;
    private ActivityResultLauncher<String> createDocument;

    public static Intent intent(Context context) {
        return new Intent(context, HistoryActivity.class);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityHistoryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        viewModel = new ViewModelProvider(this).get(HistoryViewModel.class);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        adapter = new HistoryAdapter();
        binding.recyclerHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerHistory.setAdapter(adapter);
        createDocument = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/json"),
                this::writeExport);
        binding.btnClearHistory.setOnClickListener(v -> confirmClear());
        binding.btnExportHistory.setOnClickListener(v -> exportHistory());
        viewModel.getRecords().observe(this, records -> {
            currentRecords = records == null ? new ArrayList<>() : records;
            adapter.submitList(currentRecords);
            binding.tvHistoryEmpty.setVisibility(currentRecords.isEmpty()
                    ? View.VISIBLE : View.GONE);
            binding.recyclerHistory.setVisibility(currentRecords.isEmpty()
                    ? View.GONE : View.VISIBLE);
        });
    }

    private void confirmClear() {
        if (currentRecords.isEmpty()) {
            UiUtils.toast(this, "历史已为空");
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.history_clear)
                .setMessage(R.string.history_clear_confirm)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_delete, (dialog, which) ->
                        viewModel.clear(new IrRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void value) {
                                UiUtils.toast(HistoryActivity.this,
                                        getString(R.string.history_cleared));
                            }

                            @Override
                            public void onError(Exception error) {
                                UiUtils.toast(HistoryActivity.this,
                                        "清空失败：" + error.getMessage());
                            }
                        }))
                .show();
    }

    private void exportHistory() {
        if (currentRecords.isEmpty()) {
            UiUtils.toast(this, "测试历史为空，无法导出");
            return;
        }
        pendingExport = JsonCodeExporter.exportTestRecords(currentRecords);
        String name = "hdt22gfr_test_"
                + new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date())
                + ".json";
        createDocument.launch(name);
    }

    private void writeExport(Uri uri) {
        if (uri == null || pendingExport == null) {
            return;
        }
        try {
            FileUtils.writeText(this, uri, pendingExport);
            UiUtils.toast(this, "测试历史已导出");
        } catch (Exception e) {
            UiUtils.toast(this, "导出失败：" + e.getMessage());
        }
    }
}
