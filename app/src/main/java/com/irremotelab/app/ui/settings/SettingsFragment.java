package com.irremotelab.app.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;

import com.irremotelab.app.BuildConfig;
import com.irremotelab.app.IrRemoteLabApp;
import com.irremotelab.app.R;
import com.irremotelab.app.databinding.FragmentSettingsBinding;
import com.irremotelab.app.infrared.HardwareInfo;
import com.irremotelab.app.infrared.InfraredManager;
import com.irremotelab.app.ui.history.HistoryActivity;
import com.irremotelab.app.utils.AppPrefs;
import com.irremotelab.app.utils.ThemeUtils;
import com.irremotelab.app.utils.UiUtils;

public class SettingsFragment extends Fragment {
    private FragmentSettingsBinding binding;
    private InfraredManager infraredManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        infraredManager = ((IrRemoteLabApp) requireActivity().getApplication())
                .getInfraredManager();
        updateHardware();
        binding.btnSettingsRefresh.setOnClickListener(v -> {
            infraredManager.refresh();
            updateHardware();
            UiUtils.toast(requireContext(), "硬件状态已刷新");
        });
        binding.cardSettingsHistory.setOnClickListener(v ->
                startActivity(HistoryActivity.intent(requireContext())));
        binding.tvVersion.setText(getString(R.string.settings_version,
                BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")"));

        int theme = AppPrefs.getThemeMode(requireContext());
        if (theme == ThemeUtils.MODE_LIGHT) {
            binding.chipThemeLight.setChecked(true);
        } else if (theme == ThemeUtils.MODE_DARK) {
            binding.chipThemeDark.setChecked(true);
        } else {
            binding.chipThemeSystem.setChecked(true);
        }
        binding.chipThemeSystem.setOnClickListener(v -> setTheme(ThemeUtils.MODE_SYSTEM));
        binding.chipThemeLight.setOnClickListener(v -> setTheme(ThemeUtils.MODE_LIGHT));
        binding.chipThemeDark.setOnClickListener(v -> setTheme(ThemeUtils.MODE_DARK));

        int frequency = AppPrefs.getDefaultFrequency(requireContext());
        if (frequency == 36000) {
            binding.chipDefault36.setChecked(true);
        } else if (frequency == 40000) {
            binding.chipDefault40.setChecked(true);
        } else if (frequency == 56000) {
            binding.chipDefault56.setChecked(true);
        } else {
            binding.chipDefault38.setChecked(true);
        }
        binding.chipDefault36.setOnClickListener(v -> setFrequency(36000));
        binding.chipDefault38.setOnClickListener(v -> setFrequency(38000));
        binding.chipDefault40.setOnClickListener(v -> setFrequency(40000));
        binding.chipDefault56.setOnClickListener(v -> setFrequency(56000));
    }

    private void updateHardware() {
        HardwareInfo info = infraredManager.getHardwareInfo();
        binding.tvSettingsHardware.setText(info.emitterAvailable
                ? "✓ 支持红外发射" : "✕ 未检测到红外发射器");
        binding.tvSettingsHardware.setTextColor(requireContext().getColor(
                info.emitterAvailable ? R.color.verified_green : R.color.error));
        binding.tvSettingsRange.setText("载波范围：" + info.rangeText());
        binding.tvSettingsDevice.setText("设备：" + info.deviceText());
    }

    private void setTheme(int mode) {
        AppPrefs.setThemeMode(requireContext(), mode);
        AppCompatDelegate.setDefaultNightMode(ThemeUtils.toNightMode(mode));
        UiUtils.toast(requireContext(), "外观：" + ThemeUtils.label(mode));
        requireActivity().recreate();
    }

    private void setFrequency(int frequency) {
        AppPrefs.setDefaultFrequency(requireContext(), frequency);
        UiUtils.toast(requireContext(), "默认载波频率：" + frequency + " Hz");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
