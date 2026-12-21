package com.samgoba.gobamail.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class Db extends SQLiteOpenHelper {
    private static final String NAME = "gobamail.db";
    private static final int VERSION = 1;
    private static Db instance;

    public static synchronized Db get(Context c) {
        if (instance == null) instance = new Db(c.getApplicationContext());
        return instance;
    }

    public Db(Context c) {
        super(c, NAME, null, VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE accounts(_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "email TEXT, display_name TEXT, signature TEXT, color INTEGER," +
                "imap_host TEXT, imap_port INTEGER, imap_ssl INTEGER, imap_starttls INTEGER," +
                "smtp_host TEXT, smtp_port INTEGER, smtp_ssl INTEGER, smtp_starttls INTEGER," +
                "username TEXT, password TEXT, sync_minutes INTEGER, notify INTEGER, created_at INTEGER)");
        db.execSQL("CREATE TABLE messages(_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "account_id INTEGER, folder TEXT, uid INTEGER, message_id TEXT, thread_key TEXT," +
                "subject TEXT, from_name TEXT, from_addr TEXT, to_addrs TEXT, cc_addrs TEXT," +
                "sent_at INTEGER, snippet TEXT, seen INTEGER, flagged INTEGER, has_attachments INTEGER," +
                "body_text TEXT, body_html TEXT, body_loaded INTEGER, deleted INTEGER," +
                "UNIQUE(account_id, folder, uid))");
        db.execSQL("CREATE INDEX idx_msg_folder ON messages(account_id, folder, sent_at)");
        db.execSQL("CREATE TABLE attachments(_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "msg_id INTEGER, part_path TEXT, filename TEXT, mime TEXT, size INTEGER, saved_uri TEXT)");
        db.execSQL("CREATE TABLE drafts(_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "account_id INTEGER, to_addrs TEXT, cc_addrs TEXT, bcc_addrs TEXT, subject TEXT," +
                "body TEXT, in_reply_to TEXT, refs TEXT, updated_at INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
    }

    // ---------------- accounts ----------------

    public synchronized List<Account> accounts() {
        List<Account> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT * FROM accounts ORDER BY _id", null);
        try {
            while (c.moveToNext()) out.add(accountFrom(c));
        } finally {
            c.close();
        }
        return out;
    }

    public synchronized Account account(long id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT * FROM accounts WHERE _id=?",
                new String[]{String.valueOf(id)});
        try {
            return c.moveToFirst() ? accountFrom(c) : null;
        } finally {
            c.close();
        }
    }

    public synchronized long saveAccount(Account a) {
        ContentValues v = new ContentValues();
        v.put("email", a.email);
        v.put("display_name", a.displayName);
        v.put("signature", a.signature);
        v.put("color", a.color);
        v.put("imap_host", a.imapHost);
        v.put("imap_port", a.imapPort);
        v.put("imap_ssl", a.imapSsl ? 1 : 0);
        v.put("imap_starttls", a.imapStartTls ? 1 : 0);
        v.put("smtp_host", a.smtpHost);
        v.put("smtp_port", a.smtpPort);
        v.put("smtp_ssl", a.smtpSsl ? 1 : 0);
        v.put("smtp_starttls", a.smtpStartTls ? 1 : 0);
        v.put("username", a.username);
        v.put("password", a.password);
        v.put("sync_minutes", a.syncMinutes);
        v.put("notify", a.notify ? 1 : 0);
        v.put("created_at", a.createdAt);
        if (a.id > 0) {
            getWritableDatabase().update("accounts", v, "_id=?", new String[]{String.valueOf(a.id)});
            return a.id;
        }
        return getWritableDatabase().insert("accounts", null, v);
    }

    public synchronized void deleteAccount(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("accounts", "_id=?", new String[]{String.valueOf(id)});
        db.delete("messages", "account_id=?", new String[]{String.valueOf(id)});
        db.delete("drafts", "account_id=?", new String[]{String.valueOf(id)});
    }

    private Account accountFrom(Cursor c) {
        Account a = new Account();
        a.id = c.getLong(c.getColumnIndexOrThrow("_id"));
        a.email = str(c, "email");
        a.displayName = str(c, "display_name");
        a.signature = str(c, "signature");
        a.color = c.getInt(c.getColumnIndexOrThrow("color"));
        a.imapHost = str(c, "imap_host");
        a.imapPort = c.getInt(c.getColumnIndexOrThrow("imap_port"));
        a.imapSsl = c.getInt(c.getColumnIndexOrThrow("imap_ssl")) == 1;
        a.imapStartTls = c.getInt(c.getColumnIndexOrThrow("imap_starttls")) == 1;
        a.smtpHost = str(c, "smtp_host");
        a.smtpPort = c.getInt(c.getColumnIndexOrThrow("smtp_port"));
        a.smtpSsl = c.getInt(c.getColumnIndexOrThrow("smtp_ssl")) == 1;
        a.smtpStartTls = c.getInt(c.getColumnIndexOrThrow("smtp_starttls")) == 1;
        a.username = str(c, "username");
        a.password = str(c, "password");
        a.syncMinutes = c.getInt(c.getColumnIndexOrThrow("sync_minutes"));
        a.notify = c.getInt(c.getColumnIndexOrThrow("notify")) == 1;
        a.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return a;
    }

    private static String str(Cursor c, String col) {
        String s = c.getString(c.getColumnIndexOrThrow(col));
        return s == null ? "" : s;
    }

    // ---------------- messages ----------------

    /** Inserts or updates by (account, folder, uid). Returns local id, or -1 when it already existed. */
    public synchronized long upsertMessage(MessageRow m) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id FROM messages WHERE account_id=? AND folder=? AND uid=?",
                new String[]{String.valueOf(m.accountId), m.folder, String.valueOf(m.uid)});
        long existing = -1;
        try {
            if (c.moveToFirst()) existing = c.getLong(0);
        } finally {
            c.close();
        }
        ContentValues v = new ContentValues();
        v.put("account_id", m.accountId);
        v.put("folder", m.folder);
        v.put("uid", m.uid);
        v.put("message_id", m.messageId);
        v.put("thread_key", m.threadKey);
        v.put("subject", m.subject);
        v.put("from_name", m.fromName);
        v.put("from_addr", m.fromAddr);
        v.put("to_addrs", m.toAddrs);
        v.put("cc_addrs", m.ccAddrs);
        v.put("sent_at", m.sentAt);
        v.put("snippet", m.snippet);
        v.put("seen", m.seen ? 1 : 0);
        v.put("flagged", m.flagged ? 1 : 0);
        v.put("has_attachments", m.hasAttachments ? 1 : 0);
        v.put("deleted", m.deleted ? 1 : 0);
        if (existing > 0) {
            getWritableDatabase().update("messages", v, "_id=?", new String[]{String.valueOf(existing)});
            return -1;
        }
        v.put("body_loaded", 0);
        return getWritableDatabase().insert("messages", null, v);
    }

    public synchronized MessageRow message(long id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT * FROM messages WHERE _id=?",
                new String[]{String.valueOf(id)});
        try {
            return c.moveToFirst() ? messageFrom(c) : null;
        } finally {
            c.close();
        }
    }

    public synchronized List<MessageRow> folder(long accountId, String folder, int limit) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM messages WHERE account_id=? AND folder=? AND deleted=0 " +
                        "ORDER BY sent_at DESC LIMIT " + limit,
                new String[]{String.valueOf(accountId), folder});
        return list(c);
    }

    public synchronized List<MessageRow> allInbox(int limit) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM messages WHERE folder='INBOX' AND deleted=0 ORDER BY sent_at DESC LIMIT " + limit,
                null);
        return list(c);
    }

    public synchronized List<MessageRow> search(String q, int limit) {
        String like = "%" + q + "%";
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM messages WHERE deleted=0 AND (subject LIKE ? OR from_addr LIKE ? OR from_name LIKE ? " +
                        "OR snippet LIKE ?) ORDER BY sent_at DESC LIMIT " + limit,
                new String[]{like, like, like, like});
        return list(c);
    }

    public synchronized void setSeen(long id, boolean seen) {
        ContentValues v = new ContentValues();
        v.put("seen", seen ? 1 : 0);
        getWritableDatabase().update("messages", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void setFlagged(long id, boolean flagged) {
        ContentValues v = new ContentValues();
        v.put("flagged", flagged ? 1 : 0);
        getWritableDatabase().update("messages", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void setSnippet(long id, String snippet) {
        ContentValues v = new ContentValues();
        v.put("snippet", snippet == null ? "" : snippet);
        getWritableDatabase().update("messages", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void setBody(long id, String text, String html) {
        ContentValues v = new ContentValues();
        v.put("body_text", text);
        v.put("body_html", html);
        v.put("body_loaded", 1);
        getWritableDatabase().update("messages", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void setFolder(long id, String folder, long uid) {
        ContentValues v = new ContentValues();
        v.put("folder", folder);
        v.put("uid", uid);
        getWritableDatabase().update("messages", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void deleteMessage(long id) {
        getWritableDatabase().delete("messages", "_id=?", new String[]{String.valueOf(id)});
    }

    public synchronized int unreadCount(long accountId, String folder) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM messages WHERE account_id=? AND folder=? AND seen=0 AND deleted=0",
                new String[]{String.valueOf(accountId), folder});
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    public synchronized int unreadAll() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM messages WHERE seen=0 AND deleted=0", null);
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    public synchronized List<MessageRow> thread(String threadKey, long accountId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM messages WHERE thread_key=? AND account_id=? AND deleted=0 ORDER BY sent_at ASC",
                new String[]{threadKey, String.valueOf(accountId)});
        return list(c);
    }

    private List<MessageRow> list(Cursor c) {
        List<MessageRow> out = new ArrayList<>();
        try {
            while (c.moveToNext()) out.add(messageFrom(c));
        } finally {
            c.close();
        }
        return out;
    }

    private MessageRow messageFrom(Cursor c) {
        MessageRow m = new MessageRow();
        m.id = c.getLong(c.getColumnIndexOrThrow("_id"));
        m.accountId = c.getLong(c.getColumnIndexOrThrow("account_id"));
        m.folder = str(c, "folder");
        m.uid = c.getLong(c.getColumnIndexOrThrow("uid"));
        m.messageId = str(c, "message_id");
        m.threadKey = str(c, "thread_key");
        m.subject = str(c, "subject");
        m.fromName = str(c, "from_name");
        m.fromAddr = str(c, "from_addr");
        m.toAddrs = str(c, "to_addrs");
        m.ccAddrs = str(c, "cc_addrs");
        m.sentAt = c.getLong(c.getColumnIndexOrThrow("sent_at"));
        m.snippet = str(c, "snippet");
        m.seen = c.getInt(c.getColumnIndexOrThrow("seen")) == 1;
        m.flagged = c.getInt(c.getColumnIndexOrThrow("flagged")) == 1;
        m.hasAttachments = c.getInt(c.getColumnIndexOrThrow("has_attachments")) == 1;
        m.bodyText = c.getString(c.getColumnIndexOrThrow("body_text"));
        m.bodyHtml = c.getString(c.getColumnIndexOrThrow("body_html"));
        m.bodyLoaded = c.getInt(c.getColumnIndexOrThrow("body_loaded")) == 1;
        m.deleted = c.getInt(c.getColumnIndexOrThrow("deleted")) == 1;
        return m;
    }

    // ---------------- attachments ----------------

    public static class AttachRow {
        public long id;
        public long msgId;
        public String partPath = "";
        public String filename = "";
        public String mime = "";
        public long size;
        public String savedUri;
    }

    public synchronized void saveAttachments(long msgId, List<AttachRow> rows) {
        getWritableDatabase().delete("attachments", "msg_id=?", new String[]{String.valueOf(msgId)});
        for (AttachRow r : rows) {
            ContentValues v = new ContentValues();
            v.put("msg_id", msgId);
            v.put("part_path", r.partPath);
            v.put("filename", r.filename);
            v.put("mime", r.mime);
            v.put("size", r.size);
            getWritableDatabase().insert("attachments", null, v);
        }
    }

    public synchronized List<AttachRow> attachments(long msgId) {
        List<AttachRow> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT * FROM attachments WHERE msg_id=?",
                new String[]{String.valueOf(msgId)});
        try {
            while (c.moveToNext()) {
                AttachRow r = new AttachRow();
                r.id = c.getLong(c.getColumnIndexOrThrow("_id"));
                r.msgId = msgId;
                r.partPath = str(c, "part_path");
                r.filename = str(c, "filename");
                r.mime = str(c, "mime");
                r.size = c.getLong(c.getColumnIndexOrThrow("size"));
                r.savedUri = c.getString(c.getColumnIndexOrThrow("saved_uri"));
                out.add(r);
            }
        } finally {
            c.close();
        }
        return out;
    }

    public synchronized void setAttachmentUri(long id, String uri) {
        ContentValues v = new ContentValues();
        v.put("saved_uri", uri);
        getWritableDatabase().update("attachments", v, "_id=?", new String[]{String.valueOf(id)});
    }

    // ---------------- drafts ----------------

    public synchronized long saveDraft(Draft d) {
        ContentValues v = new ContentValues();
        v.put("account_id", d.accountId);
        v.put("to_addrs", d.to);
        v.put("cc_addrs", d.cc);
        v.put("bcc_addrs", d.bcc);
        v.put("subject", d.subject);
        v.put("body", d.body);
        v.put("in_reply_to", d.inReplyTo);
        v.put("refs", d.references);
        v.put("updated_at", System.currentTimeMillis());
        if (d.id > 0) {
            getWritableDatabase().update("drafts", v, "_id=?", new String[]{String.valueOf(d.id)});
            return d.id;
        }
        return getWritableDatabase().insert("drafts", null, v);
    }

    public synchronized Draft draft(long id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT * FROM drafts WHERE _id=?",
                new String[]{String.valueOf(id)});
        try {
            if (!c.moveToFirst()) return null;
            Draft d = new Draft();
            d.id = c.getLong(c.getColumnIndexOrThrow("_id"));
            d.accountId = c.getLong(c.getColumnIndexOrThrow("account_id"));
            d.to = str(c, "to_addrs");
            d.cc = str(c, "cc_addrs");
            d.bcc = str(c, "bcc_addrs");
            d.subject = str(c, "subject");
            d.body = str(c, "body");
            d.inReplyTo = str(c, "in_reply_to");
            d.references = str(c, "refs");
            return d;
        } finally {
            c.close();
        }
    }

    public synchronized List<Draft> drafts() {
        List<Draft> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT * FROM drafts ORDER BY updated_at DESC", null);
        try {
            while (c.moveToNext()) {
                Draft d = new Draft();
                d.id = c.getLong(c.getColumnIndexOrThrow("_id"));
                d.accountId = c.getLong(c.getColumnIndexOrThrow("account_id"));
                d.to = str(c, "to_addrs");
                d.cc = str(c, "cc_addrs");
                d.bcc = str(c, "bcc_addrs");
                d.subject = str(c, "subject");
                d.body = str(c, "body");
                d.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
                out.add(d);
            }
        } finally {
            c.close();
        }
        return out;
    }

    public synchronized void deleteDraft(long id) {
        getWritableDatabase().delete("drafts", "_id=?", new String[]{String.valueOf(id)});
    }
}
