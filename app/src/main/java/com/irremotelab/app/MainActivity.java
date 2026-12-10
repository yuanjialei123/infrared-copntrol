package com.irremotelab.app;

import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.irremotelab.app.databinding.ActivityMainBinding;
import com.irremotelab.app.ui.debug.DebugFragment;
import com.irremotelab.app.ui.library.LibraryFragment;
import com.irremotelab.app.ui.remote.RemoteFragment;
import com.irremotelab.app.ui.settings.SettingsFragment;
import com.irremotelab.app.utils.AppPrefs;

public class MainActivity extends AppCompatActivity {
    private static final String STATE_TAB = "selected_tab";
    private static final String TAG_REMOTE = "tab_remote";
    private static final String TAG_DEBUG = "tab_debug";
    private static final String TAG_LIBRARY = "tab_library";
    private static final String TAG_SETTINGS = "tab_settings";

    private ActivityMainBinding binding;
    private int selectedTab = R.id.nav_remote;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        if (savedInstanceState != null) {
            selectedTab = savedInstanceState.getInt(STATE_TAB, R.id.nav_remote);
        }
        binding.bottomNavigation.setOnItemSelectedListener(item -> {
            selectedTab = item.getItemId();
            showTab(selectedTab);
            return true;
        });
        binding.bottomNavigation.getMenu().findItem(selectedTab).setChecked(true);
        showTab(selectedTab);
        showFirstRunNotice();
    }

    public void selectTab(int itemId) {
        binding.bottomNavigation.setSelectedItemId(itemId);
    }

    private void showTab(int itemId) {
        String targetTag;
        Fragment target;
        if (itemId == R.id.nav_debug) {
            targetTag = TAG_DEBUG;
            target = new DebugFragment();
        } else if (itemId == R.id.nav_library) {
            targetTag = TAG_LIBRARY;
            target = new LibraryFragment();
        } else if (itemId == R.id.nav_settings) {
            targetTag = TAG_SETTINGS;
            target = new SettingsFragment();
        } else {
            targetTag = TAG_REMOTE;
            target = new RemoteFragment();
        }
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction()
                .setReorderingAllowed(true);
        for (String tag : new String[]{TAG_REMOTE, TAG_DEBUG, TAG_LIBRARY, TAG_SETTINGS}) {
            Fragment existing = getSupportFragmentManager().findFragmentByTag(tag);
            if (existing != null && !tag.equals(targetTag)) {
                transaction.hide(existing);
            }
        }
        Fragment existingTarget = getSupportFragmentManager().findFragmentByTag(targetTag);
        if (existingTarget == null) {
            transaction.add(R.id.fragment_container, target, targetTag);
        } else {
            transaction.show(existingTarget);
        }
        transaction.commit();
    }

    private void showFirstRunNotice() {
        if (AppPrefs.isDisclaimerAccepted(this)) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("使用前请阅读")
                .setMessage("本应用用于红外遥控实验。内置两组美的候选码来自美的风扇类设备的公开数据，"
                        + "尚未验证是否适用于 HDT22GFR，不得视为已适配。\n\n"
                        + "红外是单向通讯，App 中的温度、开关状态均为本地估计；系统提示发射成功"
                        + "也不代表取暖器已经收到或执行。\n\n"
                        + "HDT22GFR 为 2200W 大功率设备，请勿无人值守测试或后台连续发码。")
                .setPositiveButton("我已了解", (dialog, which) ->
                        AppPrefs.setDisclaimerAccepted(MainActivity.this))
                .setCancelable(false)
                .show();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(STATE_TAB, selectedTab);
        super.onSaveInstanceState(outState);
    }
}
