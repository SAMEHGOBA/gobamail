package com.samgoba.gobamail.sync;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.samgoba.gobamail.data.Account;
import com.samgoba.gobamail.data.Db;

import java.util.List;
import java.util.concurrent.TimeUnit;

public class SyncScheduler {

    public static void syncNow(Context c) {
        Constraints k = new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
        OneTimeWorkRequest r = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setConstraints(k)
                .build();
        WorkManager.getInstance(c).enqueueUniqueWork("sync-now", ExistingWorkPolicy.REPLACE, r);
    }

    public static void apply(Context c, Account a) {
        WorkManager wm = WorkManager.getInstance(c);
        String name = "sync-account-" + a.id;
        if (a.syncMinutes <= 0) {
            wm.cancelUniqueWork(name);
            return;
        }
        long minutes = Math.max(15, a.syncMinutes);
        Constraints k = new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
        PeriodicWorkRequest r = new PeriodicWorkRequest.Builder(SyncWorker.class, minutes, TimeUnit.MINUTES)
                .setConstraints(k)
                .build();
        wm.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.UPDATE, r);
    }

    public static void applyAll(Context c) {
        List<Account> all = Db.get(c).accounts();
        for (Account a : all) apply(c, a);
    }

    public static void cancel(Context c, long accountId) {
        WorkManager.getInstance(c).cancelUniqueWork("sync-account-" + accountId);
    }
}
