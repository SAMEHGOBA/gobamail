package com.samgoba.gobamail.ui;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import androidx.core.content.FileProvider;

import com.samgoba.gobamail.data.Account;
import com.samgoba.gobamail.data.Db;
import com.samgoba.gobamail.mail.MailEngine;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

public class Atts {

    public static class Saved {
        public String display = "";
        public Uri uri;
    }

    public static Saved save(Context c, Account a, String folder, long uid, Db.AttachRow at) throws Exception {
        Saved s = new Saved();
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Downloads.DISPLAY_NAME, at.filename);
            v.put(MediaStore.Downloads.MIME_TYPE, at.mime);
            Uri target = c.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (target == null) throw new IOException("مش قادر أعمل ملف في مجلد التنزيلات");
            OutputStream out = c.getContentResolver().openOutputStream(target);
            if (out == null) throw new IOException("مش قادر أكتب الملف");
            try {
                MailEngine.downloadAttachment(a, folder, uid, at.partPath, out);
            } finally {
                out.close();
            }
            s.uri = target;
            s.display = "Download/" + at.filename;
            return s;
        }
        File dir = c.getExternalFilesDir("attachments");
        if (dir == null) dir = c.getFilesDir();
        if (!dir.exists()) dir.mkdirs();
        File f = new File(dir, at.filename);
        FileOutputStream out = new FileOutputStream(f);
        try {
            MailEngine.downloadAttachment(a, folder, uid, at.partPath, out);
        } finally {
            out.close();
        }
        s.uri = FileProvider.getUriForFile(c, c.getPackageName() + ".files", f);
        s.display = f.getAbsolutePath();
        return s;
    }

    public static void open(Context c, Uri uri, String mime) {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, mime == null ? "*/*" : mime);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i);
        } catch (Throwable t) {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType(mime == null ? "*/*" : mime);
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            c.startActivity(Intent.createChooser(send, "فتح بـ"));
        }
    }
}
