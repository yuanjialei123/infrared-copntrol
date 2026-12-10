package com.irremotelab.app.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.irremotelab.app.IrRemoteLabApp;
import com.irremotelab.app.data.entity.TestRecordWithCode;
import com.irremotelab.app.data.repository.IrRepository;

import java.util.List;

public class HistoryViewModel extends AndroidViewModel {
    private final IrRepository repository;
    private final LiveData<List<TestRecordWithCode>> records;

    public HistoryViewModel(@NonNull Application application) {
        super(application);
        repository = ((IrRemoteLabApp) application).getRepository();
        records = repository.observeTestRecords();
    }

    public LiveData<List<TestRecordWithCode>> getRecords() {
        return records;
    }

    public void clear(IrRepository.Callback<Void> callback) {
        repository.clearTestRecords(callback);
    }
}
