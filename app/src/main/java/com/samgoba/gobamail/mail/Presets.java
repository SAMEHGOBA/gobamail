package com.samgoba.gobamail.mail;

import com.samgoba.gobamail.data.Account;

import java.util.ArrayList;
import java.util.List;

public class Presets {
    public static class Preset {
        public final String name;
        public final String hint;
        public final String imapHost;
        public final int imapPort;
        public final String smtpHost;
        public final int smtpPort;
        public final boolean ssl;
        public final String note;

        Preset(String name, String hint, String imapHost, int imapPort, String smtpHost, int smtpPort,
               boolean ssl, String note) {
            this.name = name;
            this.hint = hint;
            this.imapHost = imapHost;
            this.imapPort = imapPort;
            this.smtpHost = smtpHost;
            this.smtpPort = smtpPort;
            this.ssl = ssl;
            this.note = note;
        }

        public void applyTo(Account a) {
            a.imapHost = imapHost;
            a.imapPort = imapPort;
            a.imapSsl = ssl;
            a.imapStartTls = !ssl;
            a.smtpHost = smtpHost;
            a.smtpPort = smtpPort;
            a.smtpSsl = ssl;
            a.smtpStartTls = !ssl;
        }
    }

    public static List<Preset> all() {
        List<Preset> out = new ArrayList<>();
        out.add(new Preset("ياهو", "@yahoo.com", "imap.mail.yahoo.com", 993,
                "smtp.mail.yahoo.com", 465, true,
                "ياهو بتحتاج «كلمة مرور التطبيق» من إعدادات الأمان في حسابك، مش كلمة السر العادية."));
        out.add(new Preset("أوتلوك / هوتميل", "@outlook.com", "outlook.office365.com", 993,
                "smtp-mail.outlook.com", 587, false,
                "مايكروسوفت بترفض كلمة السر العادية. لازم «كلمة مرور التطبيق» من إعدادات الأمان، " +
                        "ولو الحساب مؤسسي ومفعّل عليه الأمان الافتراضي مش هتقدر تدخل من غير تسجيل رسمي."));
        out.add(new Preset("آي كلاود", "@icloud.com", "imap.mail.me.com", 993,
                "smtp.mail.me.com", 587, false,
                "آي كلاود بتحتاج «كلمة مرور خاصة بالتطبيق» من appleid.apple.com."));
        out.add(new Preset("GMX", "@gmx.com", "imap.gmx.com", 993,
                "mail.gmx.com", 587, false, "GMX بتشتغل بكلمة السر العادية غالبًا."));
        out.add(new Preset("جيميل", "@gmail.com", "imap.gmail.com", 993,
                "smtp.gmail.com", 587, false,
                "جوجل بترفض كلمة السر العادية. لازم تفعّل التحقق بخطوتين وتطلع «كلمة مرور التطبيق» (16 حرف)."));
        out.add(new Preset("بريد موقعك الخاص", "you@example.com", "", 993,
                "", 465, true,
                "اكتب بيانات السيرفر من مزود الاستضافة: غالبًا mail.yourdomain.com لنفس الاتنين."));
        return out;
    }
}
