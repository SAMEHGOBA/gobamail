package com.samgoba.gobamail.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.samgoba.gobamail.sync.Notifier;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public abstract class BaseActivity extends AppCompatActivity {

    protected final ExecutorService io = Executors.newSingleThreadExecutor();
    protected final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Notifier.ensureChannels(this);
    }

    protected void bg(final Runnable r) {
        io.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    r.run();
                } catch (Throwable ignored) {
                }
            }
        });
    }

    protected void post(Runnable r) {
        ui.post(r);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }
}
