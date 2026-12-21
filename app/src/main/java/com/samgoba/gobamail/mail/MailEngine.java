package com.samgoba.gobamail.mail;

import android.content.Context;
import android.net.Uri;

import com.samgoba.gobamail.data.Account;
import com.samgoba.gobamail.data.Db;
import com.samgoba.gobamail.data.Draft;
import com.samgoba.gobamail.data.MessageRow;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.activation.DataHandler;
import javax.activation.DataSource;
import javax.mail.FetchProfile;
import javax.mail.Flags;
import javax.mail.Folder;
import javax.mail.Message;
import javax.mail.Multipart;
import javax.mail.Part;
import javax.mail.Session;
import javax.mail.Store;
import javax.mail.Transport;
import javax.mail.UIDFolder;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import javax.mail.internet.MimeUtility;

public class MailEngine {

    public static class MailError extends Exception {
        public MailError(String m) {
            super(m);
        }
    }

    public static class Att {
        public String path = "";
        public String filename = "";
        public String mime = "";
        public long size;
    }

    public static class Body {
        public String text = "";
        public String html = "";
        public final List<Att> atts = new ArrayList<>();
    }

    private static Properties props(Account a) {
        Properties p = new Properties();
        String ip = a.imapProto();
        p.setProperty("mail." + ip + ".connectiontimeout", "20000");
        p.setProperty("mail." + ip + ".timeout", "30000");
        p.setProperty("mail." + ip + ".writetimeout", "30000");
        p.setProperty("mail." + ip + ".ssl.enable", String.valueOf(a.imapSsl));
        p.setProperty("mail." + ip + ".starttls.enable", String.valueOf(a.imapStartTls));
        p.setProperty("mail." + ip + ".peek", "true");
        String sp = a.smtpProto();
        p.setProperty("mail." + sp + ".connectiontimeout", "20000");
        p.setProperty("mail." + sp + ".timeout", "30000");
        p.setProperty("mail." + sp + ".writetimeout", "30000");
        p.setProperty("mail." + sp + ".ssl.enable", String.valueOf(a.smtpSsl));
        p.setProperty("mail." + sp + ".starttls.enable", String.valueOf(a.smtpStartTls));
        p.setProperty("mail." + sp + ".auth", "true");
        return p;
    }

    public static Session session(Account a) {
        return Session.getInstance(props(a));
    }

    public static Store connectStore(Account a) throws Exception {
        if (a.imapHost == null || a.imapHost.trim().isEmpty()) throw new MailError("اسم سيرفر IMAP فاضي");
        Session s = session(a);
        Store store = s.getStore(a.imapProto());
        store.connect(a.imapHost.trim(), a.imapPort, a.username, a.password);
        return store;
    }

    /** Turns a JavaMail exception into something a person can act on, keeping the server's own words. */
    public static String explain(Throwable t) {
        String raw = t.getMessage() == null ? t.toString() : t.getMessage();
        String low = raw.toLowerCase(Locale.US);
        if (low.contains("authentication") || low.contains("invalid credentials") || low.contains("login failed")
                || low.contains("auth") || low.contains("username and password not accepted")) {
            return "السيرفر رفض تسجيل الدخول.\n" + raw +
                    "\nغالبًا الحساب محتاج «كلمة مرور تطبيق» بدل كلمة السر العادية، أو المزود بيفرض تسجيل رسمي.";
        }
        if (low.contains("unknownhost") || low.contains("unable to resolve") || low.contains("no address associated")) {
            return "مش لاقي السيرفر.\n" + raw + "\nاتأكد من اسم السيرفر والإنترنت.";
        }
        if (low.contains("certificate") || low.contains("handshake") || low.contains("ssl")) {
            return "مشكلة في شهادة الأمان أو التشفير.\n" + raw +
                    "\nجرّب تغيّر نوع التشفير: SSL على 993/465 أو STARTTLS على 143/587.";
        }
        if (low.contains("connect") || low.contains("timed out") || low.contains("timeout")
                || low.contains("refused")) {
            return "مش قادر أوصل للسيرفر.\n" + raw + "\nاتأكد من البورت ونوع التشفير.";
        }
        return raw;
    }

    public static void testImap(Account a) throws Exception {
        Store st = connectStore(a);
        try {
            Folder f = st.getFolder("INBOX");
            if (!f.exists()) throw new MailError("دخلت الحساب بس مفيش صندوق وارد (INBOX)");
        } finally {
            try {
                st.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void testSmtp(Account a) throws Exception {
        Session s = session(a);
        Transport t = s.getTransport(a.smtpProto());
        try {
            t.connect(a.smtpHost.trim(), a.smtpPort, a.username, a.password);
        } finally {
            try {
                t.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public static List<String> listFolders(Account a) throws Exception {
        Store st = connectStore(a);
        try {
            Folder root = st.getDefaultFolder();
            Folder[] all = root.list("*");
            List<String> out = new ArrayList<>();
            for (Folder f : all) {
                if (out.size() >= 200) break;
                String n = f.getFullName();
                if (n != null && !n.isEmpty()) out.add(n);
            }
            return out;
        } finally {
            try {
                st.close();
            } catch (Throwable ignored) {
            }
        }
    }

    /** Pulls the newest messages of a folder into the local database. Returns how many were new. */
    public static List<MessageRow> syncFolder(Account a, String folderName, int limit, Db db) throws Exception {
        Store st = connectStore(a);
        List<MessageRow> fresh = new ArrayList<>();
        try {
            Folder f = st.getFolder(folderName);
            if (f == null || !f.exists()) throw new MailError("المجلد مش موجود: " + folderName);
            f.open(Folder.READ_ONLY);
            try {
                int total = f.getMessageCount();
                if (total <= 0) return fresh;
                int start = Math.max(1, total - limit + 1);
                Message[] msgs = f.getMessages(start, total);
                FetchProfile fp = new FetchProfile();
                fp.add(FetchProfile.Item.ENVELOPE);
                fp.add(FetchProfile.Item.FLAGS);
                fp.add(UIDFolder.FetchProfileItem.UID);
                f.fetch(msgs, fp);
                UIDFolder uf = (UIDFolder) f;
                for (Message m : msgs) {
                    MessageRow row = toRow(m, uf, folderName, a.id);
                    if (row == null) continue;
                    long id = db.upsertMessage(row);
                    if (id > 0) {
                        row.id = id;
                        fresh.add(row);
                    }
                }
            } finally {
                f.close(false);
            }
        } finally {
            try {
                st.close();
            } catch (Throwable ignored) {
            }
        }
        return fresh;
    }

    private static MessageRow toRow(Message m, UIDFolder uf, String folder, long accountId) {
        try {
            MessageRow r = new MessageRow();
            r.accountId = accountId;
            r.folder = folder;
            r.uid = uf.getUID(m);
            r.subject = m.getSubject() == null ? "" : m.getSubject();
            r.messageId = header(m, "Message-ID");
            String refs = header(m, "References");
            if (refs.isEmpty()) refs = header(m, "In-Reply-To");
            r.threadKey = threadKey(r.subject, refs);
            javax.mail.Address[] from = m.getFrom();
            if (from != null && from.length > 0) {
                InternetAddress ia = from[0] instanceof InternetAddress ? (InternetAddress) from[0] : null;
                if (ia != null) {
                    r.fromAddr = ia.getAddress() == null ? "" : ia.getAddress();
                    r.fromName = ia.getPersonal() == null ? "" : ia.getPersonal();
                } else {
                    r.fromAddr = from[0].toString();
                }
            }
            r.toAddrs = addresses(m.getRecipients(Message.RecipientType.TO));
            r.ccAddrs = addresses(m.getRecipients(Message.RecipientType.CC));
            Date d = m.getSentDate();
            r.sentAt = d == null ? System.currentTimeMillis() : d.getTime();
            r.seen = m.isSet(Flags.Flag.SEEN);
            r.flagged = m.isSet(Flags.Flag.FLAGGED);
            try {
                r.hasAttachments = m.isMimeType("multipart/*") && hasAttachment((Multipart) m.getContent());
            } catch (Throwable ignored) {
            }
            return r;
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean hasAttachment(Multipart mp) {
        try {
            for (int i = 0; i < mp.getCount(); i++) {
                Part p = mp.getBodyPart(i);
                if (p.getFileName() != null || Part.ATTACHMENT.equalsIgnoreCase(p.getDisposition())) return true;
                if (p.isMimeType("multipart/*")) {
                    Object c = p.getContent();
                    if (c instanceof Multipart && hasAttachment((Multipart) c)) return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static String header(Message m, String name) {
        try {
            String[] v = m.getHeader(name);
            return v == null || v.length == 0 || v[0] == null ? "" : v[0].trim();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String addresses(javax.mail.Address[] arr) {
        if (arr == null) return "";
        StringBuilder sb = new StringBuilder();
        for (javax.mail.Address a : arr) {
            if (sb.length() > 0) sb.append(", ");
            if (a instanceof InternetAddress) {
                InternetAddress ia = (InternetAddress) a;
                if (ia.getPersonal() != null && !ia.getPersonal().isEmpty()) {
                    sb.append(ia.getPersonal()).append(" <").append(ia.getAddress()).append(">");
                } else {
                    sb.append(ia.getAddress());
                }
            } else {
                sb.append(a.toString());
            }
        }
        return sb.toString();
    }

    public static String threadKey(String subject, String refs) {
        String s = subject == null ? "" : subject;
        String t = s.replaceAll("(?i)^((re|fwd|fw|رد|إعادة|تحويل)\\s*:\\s*)+", "").trim().toLowerCase(Locale.US);
        if (!refs.isEmpty()) {
            String first = refs.split("[\\s,]+")[0];
            if (!first.isEmpty()) return first + "|" + t;
        }
        return t;
    }

    public static Body fetchBody(Account a, String folderName, long uid) throws Exception {
        Store st = connectStore(a);
        try {
            Folder f = st.getFolder(folderName);
            f.open(Folder.READ_ONLY);
            try {
                Message m = ((UIDFolder) f).getMessageByUID(uid);
                if (m == null) throw new MailError("الرسالة مش موجودة على السيرفر");
                Body b = new Body();
                extract(m, "", b);
                if (b.text.trim().isEmpty() && !b.html.isEmpty()) b.text = stripHtml(b.html);
                return b;
            } finally {
                f.close(false);
            }
        } finally {
            try {
                st.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void extract(Part p, String path, Body b) throws Exception {
        if (p.isMimeType("multipart/*")) {
            Multipart mp = (Multipart) p.getContent();
            for (int i = 0; i < mp.getCount(); i++) {
                extract(mp.getBodyPart(i), path.isEmpty() ? String.valueOf(i) : path + "." + i, b);
            }
            return;
        }
        if (p.isMimeType("message/rfc822")) {
            Object c = p.getContent();
            if (c instanceof Part) extract((Part) c, path, b);
            return;
        }
        String fileName = p.getFileName();
        boolean attachment = Part.ATTACHMENT.equalsIgnoreCase(p.getDisposition()) || fileName != null;
        if (attachment) {
            Att at = new Att();
            at.path = path;
            at.filename = fileName == null ? ("مرفق " + (b.atts.size() + 1)) : decode(fileName);
            at.mime = p.getContentType() == null ? "application/octet-stream" : p.getContentType();
            at.size = p.getSize();
            b.atts.add(at);
            return;
        }
        if (p.isMimeType("text/plain")) {
            Object c = p.getContent();
            if (c instanceof String) b.text += (String) c;
        } else if (p.isMimeType("text/html")) {
            Object c = p.getContent();
            if (c instanceof String) b.html += (String) c;
        }
    }

    private static String decode(String s) {
        try {
            return MimeUtility.decodeText(s);
        } catch (Throwable t) {
            return s;
        }
    }

    public static String stripHtml(String html) {
        String s = html.replaceAll("(?is)<(script|style).*?</\\1>", " ");
        s = s.replaceAll("(?i)<br\\s*/?>", "\n");
        s = s.replaceAll("(?i)</p>", "\n");
        s = s.replaceAll("<[^>]+>", " ");
        s = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"");
        return s.replaceAll("[ \\t]+", " ").replaceAll("\\n{3,}", "\n\n").trim();
    }

    public static void downloadAttachment(Account a, String folderName, long uid, String partPath,
                                          OutputStream out) throws Exception {
        Store st = connectStore(a);
        try {
            Folder f = st.getFolder(folderName);
            f.open(Folder.READ_ONLY);
            try {
                Message m = ((UIDFolder) f).getMessageByUID(uid);
                if (m == null) throw new MailError("الرسالة مش موجودة على السيرفر");
                Part part = m;
                if (!partPath.isEmpty()) {
                    for (String seg : partPath.split("\\.")) {
                        int idx = Integer.parseInt(seg);
                        Multipart mp = (Multipart) part.getContent();
                        part = mp.getBodyPart(idx);
                    }
                }
                InputStream in = part.getInputStream();
                byte[] buf = new byte[65536];
                int r;
                while ((r = in.read(buf)) != -1) out.write(buf, 0, r);
                in.close();
            } finally {
                f.close(false);
            }
        } finally {
            try {
                st.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void setFlag(Account a, String folderName, long uid, String flag, boolean on) throws Exception {
        Store st = connectStore(a);
        try {
            Folder f = st.getFolder(folderName);
            f.open(Folder.READ_WRITE);
            try {
                Message m = ((UIDFolder) f).getMessageByUID(uid);
                if (m == null) return;
                Flags.Flag fl = "flagged".equals(flag) ? Flags.Flag.FLAGGED : Flags.Flag.SEEN;
                m.setFlag(fl, on);
            } finally {
                f.close(true);
            }
        } finally {
            try {
                st.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void deleteMessage(Account a, String folderName, long uid) throws Exception {
        Store st = connectStore(a);
        try {
            Folder f = st.getFolder(folderName);
            f.open(Folder.READ_WRITE);
            try {
                Message m = ((UIDFolder) f).getMessageByUID(uid);
                if (m == null) return;
                Folder trash = st.getFolder("Trash");
                if (trash != null && trash.exists() && !"Trash".equals(folderName)) {
                    try {
                        f.copyMessages(new Message[]{m}, trash);
                    } catch (Throwable ignored) {
                    }
                }
                m.setFlag(Flags.Flag.DELETED, true);
            } finally {
                f.close(true);
            }
        } finally {
            try {
                st.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void moveMessage(Account a, String fromFolder, long uid, String toFolder) throws Exception {
        Store st = connectStore(a);
        try {
            Folder src = st.getFolder(fromFolder);
            Folder dst = st.getFolder(toFolder);
            if (!dst.exists()) throw new MailError("المجلد الهدف مش موجود: " + toFolder);
            src.open(Folder.READ_WRITE);
            try {
                Message m = ((UIDFolder) src).getMessageByUID(uid);
                if (m == null) throw new MailError("الرسالة مش موجودة");
                src.copyMessages(new Message[]{m}, dst);
                m.setFlag(Flags.Flag.DELETED, true);
            } finally {
                src.close(true);
            }
        } finally {
            try {
                st.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void send(Context ctx, Account a, Draft d, List<Uri> files) throws Exception {
        if (a.smtpHost == null || a.smtpHost.trim().isEmpty()) throw new MailError("اسم سيرفر SMTP فاضي");
        if (d.to == null || d.to.trim().isEmpty()) throw new MailError("مفيش مستلم");
        Session s = session(a);
        MimeMessage msg = new MimeMessage(s);
        msg.setFrom(new InternetAddress(a.email, a.label(), "UTF-8"));
        msg.setRecipients(Message.RecipientType.TO, InternetAddress.parse(d.to));
        if (d.cc != null && !d.cc.trim().isEmpty())
            msg.setRecipients(Message.RecipientType.CC, InternetAddress.parse(d.cc));
        if (d.bcc != null && !d.bcc.trim().isEmpty())
            msg.setRecipients(Message.RecipientType.BCC, InternetAddress.parse(d.bcc));
        msg.setSubject(d.subject == null ? "" : d.subject, "UTF-8");
        msg.setSentDate(new Date());
        if (d.inReplyTo != null && !d.inReplyTo.isEmpty()) {
            msg.setHeader("In-Reply-To", d.inReplyTo);
            msg.setHeader("References", d.references == null || d.references.isEmpty() ? d.inReplyTo : d.references);
        }
        MimeMultipart mp = new MimeMultipart();
        MimeBodyPart text = new MimeBodyPart();
        String body = d.body == null ? "" : d.body;
        if (a.signature != null && !a.signature.trim().isEmpty()) body = body + "\n\n--\n" + a.signature;
        text.setText(body, "UTF-8");
        mp.addBodyPart(text);
        if (files != null) {
            for (Uri u : files) {
                MimeBodyPart bp = new MimeBodyPart();
                String name = nameOf(ctx, u);
                String mime = ctx.getContentResolver().getType(u);
                bp.setDataHandler(new DataHandler(new UriDataSource(ctx, u, name,
                        mime == null ? "application/octet-stream" : mime)));
                bp.setFileName(name);
                mp.addBodyPart(bp);
            }
        }
        msg.setContent(mp);
        msg.saveChanges();
        Transport t = s.getTransport(a.smtpProto());
        try {
            t.connect(a.smtpHost.trim(), a.smtpPort, a.username, a.password);
            t.sendMessage(msg, msg.getAllRecipients());
        } finally {
            try {
                t.close();
            } catch (Throwable ignored) {
            }
        }
        try {
            Store st = connectStore(a);
            try {
                Folder sent = st.getFolder("Sent");
                if (sent != null && sent.exists()) {
                    sent.open(Folder.READ_WRITE);
                    try {
                        sent.appendMessages(new Message[]{msg});
                    } finally {
                        sent.close(false);
                    }
                }
            } finally {
                st.close();
            }
        } catch (Throwable ignored) {
        }
    }

    private static String nameOf(Context c, Uri u) {
        String last = u.getLastPathSegment();
        if (last == null) return "attachment";
        int slash = last.lastIndexOf('/');
        return slash >= 0 ? last.substring(slash + 1) : last;
    }

    static class UriDataSource implements DataSource {
        private final Context ctx;
        private final Uri uri;
        private final String name;
        private final String mime;

        UriDataSource(Context c, Uri u, String name, String mime) {
            this.ctx = c;
            this.uri = u;
            this.name = name;
            this.mime = mime;
        }

        @Override
        public InputStream getInputStream() throws IOException {
            InputStream in = ctx.getContentResolver().openInputStream(uri);
            if (in == null) throw new IOException("مش قادر أقرا المرفق");
            return in;
        }

        @Override
        public OutputStream getOutputStream() throws IOException {
            throw new IOException("read only");
        }

        @Override
        public String getContentType() {
            return mime;
        }

        @Override
        public String getName() {
            return name;
        }
    }

    private static final Pattern TAG = Pattern.compile("<[^>]+>");
}
