package com.irremotelab.app.ui.history;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.irremotelab.app.R;
import com.irremotelab.app.data.entity.TestRecordWithCode;
import com.irremotelab.app.databinding.ItemTestRecordBinding;
import com.irremotelab.app.utils.UiUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.Holder> {
    private final List<TestRecordWithCode> items = new ArrayList<>();

    public void submitList(List<TestRecordWithCode> records) {
        items.clear();
        if (records != null) {
            items.addAll(records);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemTestRecordBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        TestRecordWithCode item = items.get(position);
        ItemTestRecordBinding b = holder.binding;
        b.tvRecordTitle.setText(item.code == null ? "（编码已删除）" : item.code.name);
        b.tvRecordMeta.setText(String.format(Locale.US, "%s · %d Hz · 目标 %s",
                UiUtils.formatTime(item.record.testedAt), item.record.frequency,
                item.record.targetDeviceModel));
        b.tvRecordRemark.setText(item.record.remark == null || item.record.remark.isEmpty()
                ? "无备注" : item.record.remark);
        setResult(b.tvRecordResult, item.record.result);
    }

    private void setResult(TextView view, String result) {
        view.setText(UiUtils.resultLabel(result));
        if ("POWER".equals(result)) {
            view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.verified_green));
            view.setBackgroundResource(R.drawable.bg_status_verified);
        } else if ("NONE".equals(result)) {
            view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.error));
            view.setBackgroundResource(R.drawable.bg_status_unverified);
        } else {
            view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.candidate_blue));
            view.setBackgroundResource(R.drawable.bg_status_candidate);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemTestRecordBinding binding;

        Holder(ItemTestRecordBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
