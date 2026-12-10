package com.irremotelab.app.ui.remote;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.irremotelab.app.R;
import com.irremotelab.app.data.entity.RemoteButtonWithCode;
import com.irremotelab.app.databinding.ItemRemoteButtonEditBinding;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RemoteButtonEditAdapter
        extends RecyclerView.Adapter<RemoteButtonEditAdapter.Holder> {
    public interface Listener {
        void onManage(RemoteButtonWithCode item);
    }

    private final List<RemoteButtonWithCode> items = new ArrayList<>();
    private final Listener listener;

    public RemoteButtonEditAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<RemoteButtonWithCode> values) {
        items.clear();
        if (values != null) {
            items.addAll(values);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemRemoteButtonEditBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        RemoteButtonWithCode item = items.get(position);
        ItemRemoteButtonEditBinding b = holder.binding;
        b.tvButtonName.setText(item.button.name);
        b.tvButtonIcon.setText(item.button.icon == null || item.button.icon.isEmpty()
                ? "●" : item.button.icon);
        b.tvButtonCode.setText(item.code == null
                ? "未绑定编码 · 点击管理绑定"
                : String.format(Locale.US, "%s · %s · %d Hz",
                item.code.name, item.code.protocol, item.code.frequency));
        b.tvButtonOrder.setText(String.valueOf(position + 1));
        int color;
        try {
            color = Color.parseColor(item.button.color);
        } catch (RuntimeException e) {
            color = ContextCompat.getColor(b.getRoot().getContext(), R.color.remote_button);
        }
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.RECTANGLE);
        background.setCornerRadius(dp(b.getRoot(), 14));
        background.setColor(color);
        b.tvButtonIcon.setBackground(background);
        b.btnManageButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onManage(item);
            }
        });
        b.getRoot().setOnClickListener(v -> {
            if (listener != null) {
                listener.onManage(item);
            }
        });
    }

    private float dp(android.view.View view, float value) {
        return value * view.getResources().getDisplayMetrics().density;
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemRemoteButtonEditBinding binding;

        Holder(ItemRemoteButtonEditBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
