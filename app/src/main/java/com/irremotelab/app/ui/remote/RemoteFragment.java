package com.irremotelab.app.ui.remote;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.irremotelab.app.IrRemoteLabApp;
import com.irremotelab.app.MainActivity;
import com.irremotelab.app.R;
import com.irremotelab.app.data.entity.InfraredCode;
import com.irremotelab.app.data.entity.RemoteButton;
import com.irremotelab.app.data.entity.RemoteButtonWithCode;
import com.irremotelab.app.data.entity.RemoteProfile;
import com.irremotelab.app.data.repository.IrRepository;
import com.irremotelab.app.databinding.FragmentRemoteBinding;
import com.irremotelab.app.infrared.CodeSignalFactory;
import com.irremotelab.app.infrared.EncodedSignal;
import com.irremotelab.app.infrared.HardwareInfo;
import com.irremotelab.app.infrared.InfraredManager;
import com.irremotelab.app.infrared.TransmitResult;
import com.irremotelab.app.ui.common.CodePickerDialog;
import com.irremotelab.app.ui.common.IrTransmitter;
import com.irremotelab.app.ui.history.HistoryActivity;
import com.irremotelab.app.ui.matching.MatchingActivity;
import com.irremotelab.app.utils.AppPrefs;
import com.irremotelab.app.utils.UiUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RemoteFragment extends Fragment {
    private FragmentRemoteBinding binding;
    private IrRepository repository;
    private InfraredManager infraredManager;
    private LiveData<List<RemoteButtonWithCode>> buttonsLiveData;
    private List<RemoteProfile> profiles = new ArrayList<>();
    private RemoteProfile currentProfile;
    private int temperatureC = 26;
    private boolean localPowerOn = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentRemoteBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        IrRemoteLabApp app = (IrRemoteLabApp) requireActivity().getApplication();
        repository = app.getRepository();
        infraredManager = app.getInfraredManager();

        binding.btnRefreshHardware.setOnClickListener(v -> {
            infraredManager.refresh();
            updateHardware();
            UiUtils.toast(requireContext(), "硬件状态已刷新");
        });
        binding.btnSwitchRemote.setOnClickListener(v -> showRemotePicker());
        binding.btnRemoteConfig.setOnClickListener(v -> showRemotePicker());
        binding.btnManageRemote.setOnClickListener(v -> openRemoteEditor());
        binding.cardCustom.setOnClickListener(v -> openRemoteEditor());
        binding.cardMatching.setOnClickListener(v ->
                startActivity(MatchingActivity.intent(requireContext())));
        binding.cardHistory.setOnClickListener(v ->
                startActivity(HistoryActivity.intent(requireContext())));
        binding.cardDebug.setOnClickListener(v -> {
            if (requireActivity() instanceof MainActivity) {
                ((MainActivity) requireActivity()).selectTab(R.id.nav_debug);
            }
        });

        binding.btnPower.setOnClickListener(v -> onFixedButton("电源"));
        binding.btnPower.setOnLongClickListener(v -> {
            RemoteButtonWithCode item = findButton("电源");
            pickAndBind(item == null ? null : item.button);
            return true;
        });
        binding.btnTempDown.setOnClickListener(v -> onTemperatureButton(-1));
        binding.btnTempDown.setOnLongClickListener(v -> {
            RemoteButtonWithCode item = findButton("温度减");
            pickAndBind(item == null ? null : item.button);
            return true;
        });
        binding.btnTempUp.setOnClickListener(v -> onTemperatureButton(1));
        binding.btnTempUp.setOnLongClickListener(v -> {
            RemoteButtonWithCode item = findButton("温度加");
            pickAndBind(item == null ? null : item.button);
            return true;
        });

        updateHardware();
        updateTemperature();
        repository.observeProfiles().observe(getViewLifecycleOwner(), list -> {
            profiles = list == null ? new ArrayList<>() : list;
            if (profiles.isEmpty()) {
                return;
            }
            long selectedId = AppPrefs.getCurrentRemoteId(requireContext());
            RemoteProfile selected = null;
            for (RemoteProfile profile : profiles) {
                if (profile.id == selectedId) {
                    selected = profile;
                    break;
                }
            }
            if (selected == null) {
                selected = profiles.get(0);
                AppPrefs.setCurrentRemoteId(requireContext(), selected.id);
            }
            bindProfile(selected);
        });
    }

    private void updateHardware() {
        HardwareInfo info = infraredManager.getHardwareInfo();
        binding.tvHardwareDevice.setText(String.format(Locale.US, "%s · %s",
                info.deviceText(), "Android " + android.os.Build.VERSION.RELEASE));
        if (info.emitterAvailable) {
            binding.tvHardwareStatus.setText(R.string.hardware_available);
            binding.tvCarrierRange.setText(info.rangeText());
            binding.tvHardwareBadge.setText("IR");
            binding.tvHardwareBadge.setBackgroundResource(R.drawable.bg_status_verified);
            binding.tvHardwareBadge.setTextColor(ContextCompat.getColor(requireContext(),
                    R.color.verified_green));
        } else {
            binding.tvHardwareStatus.setText(R.string.hardware_unavailable);
            binding.tvCarrierRange.setText("仍可使用码库管理、编码生成与导入功能");
            binding.tvHardwareBadge.setText("IR");
            binding.tvHardwareBadge.setBackgroundResource(R.drawable.bg_status_unverified);
            binding.tvHardwareBadge.setTextColor(ContextCompat.getColor(requireContext(),
                    R.color.warning_amber));
        }
    }

    private void bindProfile(RemoteProfile profile) {
        if (profile == null) {
            return;
        }
        boolean changed = currentProfile == null || currentProfile.id != profile.id;
        currentProfile = profile;
        binding.tvCurrentRemote.setText(profile.name);
        if (!changed && buttonsLiveData != null) {
            return;
        }
        temperatureC = 26;
        localPowerOn = false;
        updateTemperature();
        if (buttonsLiveData != null) {
            buttonsLiveData.removeObservers(getViewLifecycleOwner());
        }
        buttonsLiveData = repository.observeButtons(profile.id);
        buttonsLiveData.observe(getViewLifecycleOwner(), this::renderButtons);
    }

    private void renderButtons(List<RemoteButtonWithCode> items) {
        if (binding == null) {
            return;
        }
        binding.dynamicButtonContainer.removeAllViews();
        RemoteButtonWithCode power = null;
        RemoteButtonWithCode tempUp = null;
        RemoteButtonWithCode tempDown = null;
        List<RemoteButtonWithCode> dynamic = new ArrayList<>();
        int boundCount = 0;
        boolean allVerified = items != null && !items.isEmpty();
        if (items != null) {
            for (RemoteButtonWithCode item : items) {
                if (item.code != null) {
                    boundCount++;
                    if (!item.code.verified) {
                        allVerified = false;
                    }
                } else {
                    allVerified = false;
                }
                if ("电源".equals(item.button.name)) {
                    power = item;
                } else if ("温度加".equals(item.button.name)) {
                    tempUp = item;
                } else if ("温度减".equals(item.button.name)) {
                    tempDown = item;
                } else {
                    dynamic.add(item);
                }
            }
        }
        binding.tvPowerBindingStatus.setText(power == null
                ? "电源键未在当前遥控器中配置"
                : (power.code == null ? "电源 · 未配置编码（点击绑定）"
                : "电源 · " + power.code.name + " · 本地估计"
                + (localPowerOn ? "开" : "关")));
        binding.btnTempUp.setText("温度加\n" + bindingLabel(tempUp));
        binding.btnTempDown.setText("温度减\n" + bindingLabel(tempDown));
        updateMatchingStatus(boundCount, items == null ? 0 : items.size(), allVerified);
        renderDynamicButtons(dynamic);
    }

    private String bindingLabel(RemoteButtonWithCode item) {
        if (item == null) {
            return "键未配置";
        }
        return item.code == null ? "未配置" : "已绑定";
    }

    private void updateMatchingStatus(int boundCount, int total, boolean allVerified) {
        if ((currentProfile != null && currentProfile.verified)
                || (allVerified && total > 0 && boundCount == total)) {
            binding.tvMatchingStatus.setText(R.string.matching_status_verified);
            binding.tvMatchingStatus.setBackgroundResource(R.drawable.bg_status_verified);
            binding.tvMatchingStatus.setTextColor(ContextCompat.getColor(requireContext(),
                    R.color.verified_green));
        } else if (boundCount > 0) {
            binding.tvMatchingStatus.setText(R.string.matching_status_partial);
            binding.tvMatchingStatus.setBackgroundResource(R.drawable.bg_status_candidate);
            binding.tvMatchingStatus.setTextColor(ContextCompat.getColor(requireContext(),
                    R.color.candidate_blue));
        } else {
            binding.tvMatchingStatus.setText(R.string.matching_status_unverified);
            binding.tvMatchingStatus.setBackgroundResource(R.drawable.bg_status_unverified);
            binding.tvMatchingStatus.setTextColor(ContextCompat.getColor(requireContext(),
                    R.color.warning_amber));
        }
    }

    private void renderDynamicButtons(List<RemoteButtonWithCode> items) {
        if (items.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText("当前遥控器还没有其他按键，可在“管理”中添加。");
            empty.setTextColor(ContextCompat.getColor(requireContext(),
                    R.color.remote_panel_muted));
            empty.setTextSize(12);
            empty.setPadding(0, dp(12), 0, dp(4));
            binding.dynamicButtonContainer.addView(empty);
            return;
        }
        int index = 0;
        while (index < items.size()) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.topMargin = dp(10);
            row.setLayoutParams(rowParams);
            for (int column = 0; column < 2; column++) {
                if (index >= items.size()) {
                    View spacer = new View(requireContext());
                    LinearLayout.LayoutParams spacerParams = new LinearLayout.LayoutParams(
                            0, 1, 1f);
                    if (column == 1) {
                        spacerParams.leftMargin = dp(8);
                    } else {
                        spacerParams.rightMargin = dp(8);
                    }
                    spacer.setLayoutParams(spacerParams);
                    row.addView(spacer);
                    continue;
                }
                RemoteButtonWithCode item = items.get(index++);
                MaterialButton button = new MaterialButton(requireContext());
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        0, dp(66), 1f);
                if (column == 0) {
                    params.rightMargin = dp(8);
                } else {
                    params.leftMargin = dp(8);
                }
                button.setLayoutParams(params);
                button.setAllCaps(false);
                button.setCornerRadius(dp(16));
                button.setTextSize(12);
                button.setTextColor(Color.WHITE);
                button.setInsetTop(0);
                button.setInsetBottom(0);
                button.setPadding(dp(8), dp(6), dp(8), dp(6));
                button.setGravity(Gravity.CENTER);
                try {
                    button.setBackgroundTintList(ColorStateList.valueOf(
                            Color.parseColor(item.button.color)));
                } catch (RuntimeException ignored) {
                    button.setBackgroundTintList(ColorStateList.valueOf(
                            ContextCompat.getColor(requireContext(), R.color.remote_button)));
                }
                String status = item.code == null
                        ? "未配置" : item.code.protocol + " · " + item.code.frequency + " Hz";
                button.setText(item.button.icon + "  " + item.button.name + "\n" + status);
                button.setOnClickListener(v -> {
                    if (item.code == null) {
                        pickAndBind(item.button);
                    } else {
                        sendCode(item, null);
                    }
                });
                button.setOnLongClickListener(v -> {
                    pickAndBind(item.button);
                    return true;
                });
                row.addView(button);
            }
            binding.dynamicButtonContainer.addView(row);
        }
    }

    private RemoteButtonWithCode findButton(String name) {
        List<RemoteButtonWithCode> items = buttonsLiveData == null
                ? null : buttonsLiveData.getValue();
        if (items == null) {
            return null;
        }
        for (RemoteButtonWithCode item : items) {
            if (name.equals(item.button.name)) {
                return item;
            }
        }
        return null;
    }

    private void onFixedButton(String name) {
        RemoteButtonWithCode item = findButton(name);
        if (item == null) {
            UiUtils.toast(requireContext(), "当前遥控器没有“" + name + "”按键");
            return;
        }
        if (item.code == null) {
            pickAndBind(item.button);
            return;
        }
        sendCode(item, () -> {
            localPowerOn = !localPowerOn;
            List<RemoteButtonWithCode> current = buttonsLiveData == null
                    ? null : buttonsLiveData.getValue();
            renderButtons(current);
        });
    }

    private void onTemperatureButton(int delta) {
        String name = delta > 0 ? "温度加" : "温度减";
        RemoteButtonWithCode item = findButton(name);
        if (item == null) {
            UiUtils.toast(requireContext(), "当前遥控器没有“" + name + "”按键");
            return;
        }
        if (item.code == null) {
            pickAndBind(item.button);
            return;
        }
        sendCode(item, () -> {
            temperatureC = Math.max(5, Math.min(35, temperatureC + delta));
            updateTemperature();
        });
    }

    private void updateTemperature() {
        if (binding == null) {
            return;
        }
        binding.tvTemperature.setText(getString(R.string.temperature_unit, temperatureC));
    }

    private void sendCode(RemoteButtonWithCode item, Runnable onSuccess) {
        if (item == null || item.code == null) {
            pickAndBind(item == null ? null : item.button);
            return;
        }
        EncodedSignal signal;
        try {
            signal = CodeSignalFactory.fromCode(item.code);
        } catch (RuntimeException e) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("编码不可用")
                    .setMessage("无法生成该按键的红外脉冲：" + e.getMessage())
                    .setPositiveButton(R.string.common_ok, null)
                    .show();
            return;
        }
        if (!infraredManager.hasEmitter()) {
            UiUtils.toast(requireContext(), getString(R.string.common_hardware_unsupported));
            return;
        }
        IrTransmitter.transmit(infraredManager, signal.frequency, signal.pattern, result -> {
            if (!isAdded() || binding == null) {
                return;
            }
            if (result.success) {
                if (onSuccess != null) {
                    onSuccess.run();
                }
                UiUtils.toast(requireContext(), "已发射 " + item.button.name
                        + " · 系统已接受（电器是否响应需现场确认）");
            } else {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("发射失败")
                        .setMessage(result.message + "\n\n" + getString(R.string.send_caveat))
                        .setPositiveButton(R.string.common_ok, null)
                        .show();
            }
        });
    }

    private void pickAndBind(RemoteButton button) {
        if (button == null) {
            UiUtils.toast(requireContext(), "当前遥控器没有该按键，请先在“管理”中添加");
            return;
        }
        CodePickerDialog.show(this, repository, "绑定到“" + button.name + "”", code -> {
            repository.bindButton(button.id, code.id, new IrRepository.Callback<Void>() {
                @Override
                public void onSuccess(Void value) {
                    if (isAdded()) {
                        UiUtils.toast(requireContext(), "已绑定：" + code.name);
                    }
                }

                @Override
                public void onError(Exception error) {
                    if (isAdded()) {
                        UiUtils.toast(requireContext(), "绑定失败：" + error.getMessage());
                    }
                }
            });
        });
    }

    private void showRemotePicker() {
        if (profiles.isEmpty()) {
            UiUtils.toast(requireContext(), "暂无遥控器配置");
            return;
        }
        String[] names = new String[profiles.size()];
        int selected = 0;
        for (int i = 0; i < profiles.size(); i++) {
            names[i] = profiles.get(i).name + (profiles.get(i).isPreset ? "（内置）" : "");
            if (currentProfile != null && profiles.get(i).id == currentProfile.id) {
                selected = i;
            }
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.remote_select)
                .setSingleChoiceItems(names, selected, null)
                .setNegativeButton(R.string.common_cancel, null)
                .setNeutralButton(R.string.remote_manage, (d, which) -> openRemoteEditor())
                .setPositiveButton(R.string.common_confirm, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    int checked = dialog.getListView().getCheckedItemPosition();
                    if (checked >= 0 && checked < profiles.size()) {
                        RemoteProfile profile = profiles.get(checked);
                        AppPrefs.setCurrentRemoteId(requireContext(), profile.id);
                        bindProfile(profile);
                        dialog.dismiss();
                    }
                }));
        dialog.show();
    }

    private void openRemoteEditor() {
        startActivity(RemoteEditActivity.intent(requireContext(),
                currentProfile == null ? -1 : currentProfile.id));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            infraredManager.refresh();
            updateHardware();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
