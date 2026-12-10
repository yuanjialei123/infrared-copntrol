package com.irremotelab.app.ui.matching;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.irremotelab.app.R;
import com.irremotelab.app.data.entity.InfraredCode;
import com.irremotelab.app.data.entity.TestRecord;
import com.irremotelab.app.databinding.ItemCandidateTestBinding;
import com.irremotelab.app.infrared.HardwareInfo;
import com.irremotelab.app.utils.UiUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CandidateAdapter extends RecyclerView.Adapter<CandidateAdapter.Holder> {
    public interface Listener {
        void onTest(InfraredCode code, int frequency);

        void onMore(InfraredCode code);
    }

    private final List<InfraredCode> codes = new ArrayList<>();
    private final Map<Long, TestRecord> latestTests = new LinkedHashMap<>();
    private HardwareInfo hardwareInfo;
    private final Listener listener;

    public CandidateAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<InfraredCode> values, List<TestRecord> records,
                       HardwareInfo hardwareInfo) {
        codes.clear();
        if (values != null) {
            codes.addAll(values);
        }
        latestTests.clear();
        if (records != null) {
            for (TestRecord record : records) {
                TestRecord last = latestTests.get(record.infraredCodeId);
                if (last == null || record.testedAt > last.testedAt) {
                    latestTests.put(record.infraredCodeId, record);
                }
            }
        }
        this.hardwareInfo = hardwareInfo;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCandidateTestBinding binding = ItemCandidateTestBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new Holder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        InfraredCode code = codes.get(position);
        ItemCandidateTestBinding b = holder.binding;
        b.tvCandidateName.setText(code.name);
        b.tvCandidateMeta.setText(String.format(Locale.US,
                "%s · %s · %d bit · %s\n来源：%s Profile %s · 状态：%s",
                code.brand, code.protocol, code.bitCount, code.bitOrder,
                code.source, code.sourceProfile,
                code.verified ? "已验证" : "未验证（载波也未必已确认）"));
        b.tvCandidateHex.setText(code.hexData == null || code.hexData.isEmpty()
                ? "（无 HEX）" : code.hexData);
        String raw = code.rawPattern == null ? "" : java.util.Arrays.toString(code.rawPattern);
        b.tvCandidateRaw.setText("RAW: " + raw);

        boolean hasEmitter = hardwareInfo != null && hardwareInfo.emitterAvailable;
        configureFrequency(b.btnTest36, 36000, hasEmitter, code);
        configureFrequency(b.btnTest38, 38000, hasEmitter, code);
        configureFrequency(b.btnTest40, 40000, hasEmitter, code);
        b.btnTest36.setOnClickListener(v -> {
            if (listener != null) {
                listener.onTest(code, 36000);
            }
        });
        b.btnTest38.setOnClickListener(v -> {
            if (listener != null) {
                listener.onTest(code, 38000);
            }
        });
        b.btnTest40.setOnClickListener(v -> {
            if (listener != null) {
                listener.onTest(code, 40000);
            }
        });
        b.btnMore.setOnClickListener(v -> {
            if (listener != null) {
                listener.onMore(code);
            }
        });
        b.tvFrequencyHint.setText(hasEmitter
                ? "38kHz 为推定值；36/40kHz 为手动作业测试频率。每次点击仅发一组。"
                : "本机无红外发射器：仅可查看与记录，不能发射。");

        TestRecord latest = latestTests.get(code.id);
        if (latest != null) {
            b.tvLastTest.setVisibility(View.VISIBLE);
            b.tvLastTest.setText(String.format(Locale.US,
                    "最近测试：%s · %d Hz · %s%s",
                    UiUtils.formatTime(latest.testedAt), latest.frequency,
                    UiUtils.resultLabel(latest.result),
                    latest.remark == null || latest.remark.isEmpty()
                            ? "" : " · " + latest.remark));
        } else {
            b.tvLastTest.setVisibility(View.GONE);
        }
        setStatus(b.tvTestStatus, code, latest);
    }

    private void configureFrequency(TextView button, int frequency, boolean hasEmitter,
                                    InfraredCode code) {
        boolean supported = hasEmitter && hardwareInfo.isFrequencySupported(frequency);
        button.setEnabled(supported);
        String prefix = frequency / 1000 + "k\n";
        if (!hasEmitter) {
            button.setText(prefix + "无硬件");
        } else if (!supported) {
            button.setText(prefix + "不支持");
        } else {
            button.setText(prefix + "测试");
        }
        button.setAlpha(supported ? 1f : 0.45f);
    }

    private void setStatus(TextView view, InfraredCode code, TestRecord latest) {
        if (code.verified) {
            view.setText("已验证");
            view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.verified_green));
            view.setBackgroundResource(R.drawable.bg_status_verified);
        } else if (latest != null && "POWER".equals(latest.result)) {
            view.setText("开关机成功");
            view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.verified_green));
            view.setBackgroundResource(R.drawable.bg_status_verified);
        } else if (latest != null) {
            view.setText("已测试");
            view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.candidate_blue));
            view.setBackgroundResource(R.drawable.bg_status_candidate);
        } else {
            view.setText("尚未验证");
            view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.warning_amber));
            view.setBackgroundResource(R.drawable.bg_status_unverified);
        }
    }

    @Override
    public int getItemCount() {
        return codes.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemCandidateTestBinding binding;

        Holder(ItemCandidateTestBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
