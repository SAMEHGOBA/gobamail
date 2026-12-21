package com.samgoba.gobamail.data;

public class Draft {
    public long id;
    public long accountId;
    public String to = "";
    public String cc = "";
    public String bcc = "";
    public String subject = "";
    public String body = "";
    public String inReplyTo = "";
    public String references = "";
    public long updatedAt;
}
