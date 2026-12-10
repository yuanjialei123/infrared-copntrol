package com.irremotelab.app;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import com.irremotelab.app.data.repository.IrRepository;
import com.irremotelab.app.infrared.InfraredManager;
import com.irremotelab.app.utils.AppPrefs;
import com.irremotelab.app.utils.ThemeUtils;

public class IrRemoteLabApp extends Application {
    private IrRepository repository;
    private InfraredManager infraredManager;

    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(ThemeUtils.toNightMode(AppPrefs.getThemeMode(this)));
        repository = IrRepository.get(this);
        infraredManager = new InfraredManager(this);
        repository.ensureSeededAsync(null);
    }

    public IrRepository getRepository() {
        return repository;
    }

    public InfraredManager getInfraredManager() {
        if (infraredManager == null) {
            infraredManager = new InfraredManager(this);
        }
        return infraredManager;
    }
}
