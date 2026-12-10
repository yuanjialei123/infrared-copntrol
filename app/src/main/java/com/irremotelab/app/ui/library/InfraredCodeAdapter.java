package com.irremotelab.app.ui.library;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.irremotelab.app.R;
import com.irremotelab.app.data.entity.InfraredCode;
import com.irremotelab.app.databinding.ItemInfraredCodeBinding;
import com.irremotelab.app.infrared.RawUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class InfraredCodeAdapter extends RecyclerView.Adapter<InfraredCodeAdapter.Holder> {
    public interface OnItemClick {
        void onClick(InfraredCode code);
    }

    private final List<InfraredCode> items = new ArrayList<>();
    private final OnItemClick listener;

    public InfraredCodeAdapter(OnItemClick listener) {
        this.listener = listener;
    }

    public void submitList(List<InfraredCode> codes) {
        items.clear();
        if (codes != null) {
            items.addAll(codes);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemInfraredCodeBinding binding = ItemInfraredCodeBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new Holder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        InfraredCode code = items.get(position);
        holder.binding.tvName.setText(code.name);
        String meta = String.format(Locale.US, "%s · %s · %d Hz · %d bit · %s",
                code.brand == null || code.brand.isEmpty() ? "未知品牌" : code.brand,
                code.protocol, code.frequency, code.bitCount, code.bitOrder);
        holder.binding.tvMeta.setText(meta);
        String hex = code.hexData;
        if (hex == null || hex.isEmpty()) {
            int[] raw = code.rawPattern;
            if (raw != null && raw.length > 0) {
                int count = Math.min(raw.length, 8);
                StringBuilder builder = new StringBuilder("RAW: ");
                for (int i = 0; i < count; i++) {
                    if (i > 0) {
                        builder.append(", ");
                    }
                    builder.append(raw[i]);
                }
                if (raw.length > count) {
                    builder.append(" … (").append(raw.length).append(" pulses)");
                }
                hex = builder.toString();
            } else {
                hex = "无编码数据";
            }
        }
        holder.binding.tvHex.setText(hex);
        String source = code.source == null ? "" : code.source;
        if (code.sourceProfile != null && !code.sourceProfile.isEmpty()) {
            source += " · Profile " + code.sourceProfile;
        }
        if (code.deviceType != null && !code.deviceType.isEmpty()) {
            source += " · " + code.deviceType;
        }
        holder.binding.tvSource.setText(source);
        holder.binding.tvFavorite.setVisibility(code.favorite ? View.VISIBLE : View.GONE);
        setStatus(holder.binding.tvStatus, code);
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onClick(code);
            }
        });
    }

    private void setStatus(TextView view, InfraredCode code) {
        if (code.verified) {
            view.setText("已验证");
            view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.verified_green));
            view.setBackgroundResource(R.drawable.bg_status_verified);
        } else if (code.source != null && code.source.toLowerCase(Locale.US).contains("irext")) {
            view.setText("候选 · 未验证");
            view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.candidate_blue));
            view.setBackgroundResource(R.drawable.bg_status_candidate);
        } else {
            view.setText("未验证");
            view.setTextColor(ContextCompat.getColor(view.getContext(), R.color.warning_amber));
            view.setBackgroundResource(R.drawable.bg_status_unverified);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemInfraredCodeBinding binding;

        Holder(ItemInfraredCodeBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
