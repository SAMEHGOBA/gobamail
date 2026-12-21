package com.samgoba.gobamail.sync;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.samgoba.gobamail.R;
import com.samgoba.gobamail.data.Account;
import com.samgoba.gobamail.data.MessageRow;
import com.samgoba.gobamail.ui.MainActivity;

import java.util.List;

public class Notifier {

    public static final String CH_MAIL = "new_mail";
    public static final String CH_PROBLEM = "sync_problem";

    public static void ensureChannels(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel mail = new NotificationChannel(CH_MAIL,
                c.getString(R.string.ch_mail), NotificationManager.IMPORTANCE_DEFAULT);
        mail.setDescription(c.getString(R.string.ch_mail_desc));
        nm.createNotificationChannel(mail);
        NotificationChannel prob = new NotificationChannel(CH_PROBLEM,
                c.getString(R.string.ch_problem), NotificationManager.IMPORTANCE_LOW);
        prob.setDescription(c.getString(R.string.ch_problem_desc));
        nm.createNotificationChannel(prob);
    }

    private static PendingIntent open(Context c, long accountId, String folder) {
        Intent i = new Intent(c, MainActivity.class);
        i.putExtra("account_id", accountId);
        i.putExtra("folder", folder);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(c, (int) (accountId * 31 + folder.hashCode()), i, flags);
    }

    public static void newMail(Context c, Account a, List<MessageRow> fresh) {
        if (fresh == null || fresh.isEmpty()) return;
        NotificationCompat.InboxStyle style = new NotificationCompat.InboxStyle();
        int shown = 0;
        for (MessageRow r : fresh) {
            if (shown >= 5) break;
            style.addLine(r.displayFrom() + ": " + r.displaySubject());
            shown++;
        }
        style.setBigContentTitle(a.label());
        style.setSummaryText(fresh.size() + " " + c.getString(R.string.new_messages));
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_MAIL)
                .setSmallIcon(R.drawable.ic_stat_mail)
                .setColor(a.color)
                .setContentTitle(a.label())
                .setContentText(fresh.get(0).displayFrom() + ": " + fresh.get(0).displaySubject())
                .setStyle(style)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open(c, a.id, "INBOX"));
        try {
            NotificationManagerCompat.from(c).notify((int) (1000 + a.id), b.build());
        } catch (SecurityException ignored) {
        }
    }

    public static void syncProblem(Context c, Account a, String text) {
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_PROBLEM)
                .setSmallIcon(R.drawable.ic_stat_mail)
                .setContentTitle(c.getString(R.string.sync_problem_title) + " " + a.label())
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open(c, a.id, "INBOX"));
        try {
            NotificationManagerCompat.from(c).notify((int) (2000 + a.id), b.build());
        } catch (SecurityException ignored) {
        }
    }

    public static void clear(Context c, long accountId) {
        NotificationManagerCompat.from(c).cancel((int) (1000 + accountId));
        NotificationManagerCompat.from(c).cancel((int) (2000 + accountId));
    }
}
