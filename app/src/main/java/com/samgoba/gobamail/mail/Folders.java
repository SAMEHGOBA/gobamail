package com.samgoba.gobamail.mail;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * IMAP servers name their special folders differently ("Sent" vs "Sent Items" vs "[Gmail]/Sent Mail").
 * We remember what each account actually reported the first time we sync, and fall back to the
 * usual names when we have not seen the list yet.
 */
public class Folders {

    public static final String INBOX = "INBOX";

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("folders", Context.MODE_PRIVATE);
    }

    public static void remember(Context c, long accountId, List<String> all) {
        if (all == null || all.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        for (String s : all) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(s);
        }
        sp(c).edit().putString("list_" + accountId, sb.toString()).apply();
    }

    public static List<String> stored(Context c, long accountId) {
        List<String> out = new ArrayList<>();
        String raw = sp(c).getString("list_" + accountId, "");
        if (raw == null || raw.isEmpty()) return out;
        for (String s : raw.split("\n")) {
            if (!s.trim().isEmpty()) out.add(s.trim());
        }
        return out;
    }

    public static String get(Context c, long accountId, String kind) {
        List<String> all = stored(c, accountId);
        for (String want : candidates(kind)) {
            for (String have : all) {
                if (have.equalsIgnoreCase(want)) return have;
            }
        }
        for (String want : candidates(kind)) {
            for (String have : all) {
                if (have.toLowerCase(Locale.US).endsWith(want.toLowerCase(Locale.US))) return have;
            }
        }
        return candidates(kind)[0];
    }

    private static String[] candidates(String kind) {
        if ("sent".equals(kind)) {
            return new String[]{"Sent", "Sent Items", "Sent Messages", "[Gmail]/Sent Mail", "Sent Mail", "INBOX.Sent"};
        }
        if ("drafts".equals(kind)) {
            return new String[]{"Drafts", "Draft", "[Gmail]/Drafts", "INBOX.Drafts"};
        }
        if ("trash".equals(kind)) {
            return new String[]{"Trash", "Deleted Items", "Deleted Messages", "[Gmail]/Trash", "INBOX.Trash", "Bin"};
        }
        return new String[]{"INBOX"};
    }
}
