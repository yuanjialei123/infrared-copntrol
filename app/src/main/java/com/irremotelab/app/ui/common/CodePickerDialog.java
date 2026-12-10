package com.irremotelab.app.ui.common;

import android.content.Context;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.irremotelab.app.R;
import com.irremotelab.app.data.entity.InfraredCode;
import com.irremotelab.app.data.repository.IrRepository;
import com.irremotelab.app.utils.UiUtils;

import java.util.List;
import java.util.Locale;

public final class CodePickerDialog {
    private CodePickerDialog() {
    }

    public interface OnCodeSelected {
        void onSelected(InfraredCode code);
    }

    public static void show(Fragment fragment, IrRepository repository, String title,
                            OnCodeSelected listener) {
        if (fragment.getContext() == null) {
            return;
        }
        Context context = fragment.getContext();
        repository.loadCodesAsync(new IrRepository.Callback<List<InfraredCode>>() {
            @Override
            public void onSuccess(List<InfraredCode> codes) {
                if (!fragment.isAdded()) {
                    return;
                }
                if (codes.isEmpty()) {
                    UiUtils.toast(context, "码库为空，请先导入或恢复内置候选码");
                    return;
                }
                String[] labels = new String[codes.size()];
                for (int i = 0; i < codes.size(); i++) {
                    InfraredCode code = codes.get(i);
                    labels[i] = String.format(Locale.US, "%s\n%s · %d Hz · %s",
                            code.name, code.protocol, code.frequency,
                            code.verified ? "已验证" : "未验证");
                }
                AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                        .setTitle(title == null ? "选择红外编码" : title)
                        .setItems(labels, (d, which) -> {
                            if (listener != null) {
                                listener.onSelected(codes.get(which));
                            }
                        })
                        .setNegativeButton(R.string.common_cancel, null)
                        .create();
                dialog.show();
            }

            @Override
            public void onError(Exception error) {
                UiUtils.toast(context, "读取码库失败：" + error.getMessage());
            }
        });
    }
}
