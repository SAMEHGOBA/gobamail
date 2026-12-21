package com.samgoba.gobamail.sync;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.samgoba.gobamail.data.Account;
import com.samgoba.gobamail.data.Db;
import com.samgoba.gobamail.data.MessageRow;
import com.samgoba.gobamail.mail.MailEngine;

import java.util.ArrayList;
import java.util.List;

public class SyncWorker extends Worker {

    public SyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context ctx = getApplicationContext();
        Notifier.ensureChannels(ctx);
        Db db = Db.get(ctx);
        SharedPreferences sp = ctx.getSharedPreferences("sync", Context.MODE_PRIVATE);
        List<Account> accounts = db.accounts();
        long now = System.currentTimeMillis();
        long recent = now - 24L * 3600L * 1000L;
        for (Account a : accounts) {
            String firstKey = "first_" + a.id;
            boolean firstRun = !sp.getBoolean(firstKey, false);
            try {
                List<MessageRow> fresh = MailEngine.syncFolder(a, "INBOX", 40, db);
                List<MessageRow> unread = new ArrayList<>();
                for (MessageRow r : fresh) {
                    if (!r.seen && r.sentAt >= recent) unread.add(r);
                }
                if (a.notify && !firstRun && !unread.isEmpty()) Notifier.newMail(ctx, a, unread);
                sp.edit().putBoolean(firstKey, true).putLong("last_" + a.id, now).apply();
                sp.edit().putString("err_" + a.id, "").apply();
            } catch (Throwable t) {
                if (!firstRun) Notifier.syncProblem(ctx, a, MailEngine.explain(t));
                sp.edit().putString("err_" + a.id, MailEngine.explain(t)).apply();
            }
        }
        return Result.success();
    }
}
