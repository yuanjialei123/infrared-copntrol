package com.irremotelab.app.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.irremotelab.app.IrRemoteLabApp;
import com.irremotelab.app.data.entity.InfraredCode;
import com.irremotelab.app.data.repository.IrRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class LibraryViewModel extends AndroidViewModel {
    public static final int FILTER_ALL = 0;
    public static final int FILTER_UNVERIFIED = 1;
    public static final int FILTER_VERIFIED = 2;
    public static final int FILTER_FAVORITE = 3;

    private final IrRepository repository;
    private final MediatorLiveData<List<InfraredCode>> filtered = new MediatorLiveData<>();
    private List<InfraredCode> allCodes = new ArrayList<>();
    private int filterMode = FILTER_ALL;
    private String query = "";

    public LibraryViewModel(@NonNull Application application) {
        super(application);
        repository = ((IrRemoteLabApp) application).getRepository();
        filtered.addSource(repository.observeCodes(), codes -> {
            allCodes = codes == null ? new ArrayList<>() : codes;
            recompute();
        });
    }

    public LiveData<List<InfraredCode>> getFilteredCodes() {
        return filtered;
    }

    public List<InfraredCode> getAllCodes() {
        return allCodes;
    }

    public void setFilter(int filter) {
        filterMode = filter;
        recompute();
    }

    public void setQuery(String text) {
        query = text == null ? "" : text.trim().toLowerCase(Locale.US);
        recompute();
    }

    private void recompute() {
        List<InfraredCode> result = new ArrayList<>();
        for (InfraredCode code : allCodes) {
            if (filterMode == FILTER_UNVERIFIED && code.verified) {
                continue;
            }
            if (filterMode == FILTER_VERIFIED && !code.verified) {
                continue;
            }
            if (filterMode == FILTER_FAVORITE && !code.favorite) {
                continue;
            }
            if (!query.isEmpty()) {
                String haystack = (safe(code.name) + " " + safe(code.brand) + " "
                        + safe(code.deviceModel) + " " + safe(code.function) + " "
                        + safe(code.protocol) + " " + safe(code.source) + " "
                        + safe(code.sourceProfile) + " " + safe(code.hexData))
                        .toLowerCase(Locale.US);
                if (!haystack.contains(query)) {
                    continue;
                }
            }
            result.add(code);
        }
        filtered.setValue(result);
    }

    private static String safe(String text) {
        return text == null ? "" : text;
    }
}
