package com.samgoba.gobamail.data;

public class MessageRow {
    public long id;
    public long accountId;
    public String folder = "";
    public long uid;
    public String messageId = "";
    public String threadKey = "";
    public String subject = "";
    public String fromName = "";
    public String fromAddr = "";
    public String toAddrs = "";
    public String ccAddrs = "";
    public long sentAt;
    public String snippet = "";
    public boolean seen;
    public boolean flagged;
    public boolean hasAttachments;
    public String bodyText;
    public String bodyHtml;
    public boolean bodyLoaded;
    public boolean deleted;
    /** Only filled in by the list screen so a combined inbox can show which account a mail came from. */
    public String accountName = "";

    public String displayFrom() {
        return fromName == null || fromName.trim().isEmpty() ? fromAddr : fromName;
    }

    public String displaySubject() {
        return subject == null || subject.trim().isEmpty() ? "(بدون موضوع)" : subject;
    }
}
