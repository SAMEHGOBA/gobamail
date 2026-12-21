package com.samgoba.gobamail.data;

public class Account {
    public long id;
    public String email = "";
    public String displayName = "";
    public String signature = "";
    public int color = 0xFFE53935;
    public String imapHost = "";
    public int imapPort = 993;
    public boolean imapSsl = true;
    public boolean imapStartTls = false;
    public String smtpHost = "";
    public int smtpPort = 465;
    public boolean smtpSsl = true;
    public boolean smtpStartTls = false;
    public String username = "";
    public String password = "";
    public int syncMinutes = 15;
    public boolean notify = true;
    public long createdAt;

    public String label() {
        return displayName == null || displayName.trim().isEmpty() ? email : displayName;
    }

    public String imapProto() {
        return imapSsl ? "imaps" : "imap";
    }

    public String smtpProto() {
        return smtpSsl ? "smtps" : "smtp";
    }
}
