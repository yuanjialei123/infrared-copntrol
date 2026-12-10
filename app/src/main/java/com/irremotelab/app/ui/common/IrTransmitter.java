package com.irremotelab.app.ui.common;

import android.os.Handler;
import android.os.Looper;

import com.irremotelab.app.infrared.InfraredManager;
import com.irremotelab.app.infrared.TransmitResult;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Runs ConsumerIrManager.transmit off the UI thread so long raw patterns do not
 * freeze the interface.
 */
public final class IrTransmitter {
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private IrTransmitter() {
    }

    public interface Callback {
        void onResult(TransmitResult result);
    }

    public static void transmit(InfraredManager manager, int frequency, int[] pattern,
                                Callback callback) {
        EXECUTOR.execute(() -> {
            TransmitResult result = manager.transmit(frequency, pattern);
            if (callback != null) {
                MAIN.post(() -> callback.onResult(result));
            }
        });
    }
}
