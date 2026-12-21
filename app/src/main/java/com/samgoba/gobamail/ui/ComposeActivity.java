package com.samgoba.gobamail.ui;

import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.Toolbar;

import com.google.android.material.textfield.TextInputEditText;
import com.samgoba.gobamail.R;
import com.samgoba.gobamail.data.Account;
import com.samgoba.gobamail.data.Db;
import com.samgoba.gobamail.data.Draft;
import com.samgoba.gobamail.data.MessageRow;
import com.samgoba.gobamail.mail.MailEngine;
import com.samgoba.gobamail.util.Fmt;

import java.util.ArrayList;
import java.util.List;

public class ComposeActivity extends BaseActivity {

    private Db db;
    private List<Account> accounts = new ArrayList<>();
    private Account account;
    private MessageRow original;
    private String mode = "new";
    private long draftId = 0;

    private TextInputEditText eTo;
    private TextInputEditText eCc;
    private TextInputEditText eSubject;
    private TextInputEditText eBody;
    private LinearLayout attBox;
    private Button sendBtn;
    private ProgressBar sendProgress;
    private Spinner accountSpinner;
    private View accountRow;

    private final List<Uri> attachUris = new ArrayList<>();
    private boolean finished = false;

    private final ActivityResultLauncher<String[]> picker =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris == null) return;
                for (Uri u : uris) {
                    if (attachUris.size() >= 10) break;
                    attachUris.add(u);
                }
                renderAtts();
            });

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_compose);
        db = Db.get(this);

        Toolbar tb = findViewById(R.id.toolbar);
        setSupportActionBar(tb);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayShowTitleEnabled(false);
        tb.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onBackPressed();
            }
        });

        eTo = findViewById(R.id.e_to);
        eCc = findViewById(R.id.e_cc);
        eSubject = findViewById(R.id.e_subject);
        eBody = findViewById(R.id.e_body);
        attBox = findViewById(R.id.att_box);
        sendBtn = findViewById(R.id.send_btn);
        sendProgress = findViewById(R.id.send_progress);
        accountSpinner = findViewById(R.id.account_spinner);
        accountRow = findViewById(R.id.account_row);

        Intent in = getIntent();
        mode = in.getStringExtra("mode");
        if (mode == null) mode = "new";
        long accId = in.getLongExtra("account_id", 0);
        long msgId = in.getLongExtra("msg_id", 0);
        draftId = in.getLongExtra("draft_id", 0);

        accounts = db.accounts();
        if (accounts.isEmpty()) {
            Toast.makeText(this, R.string.no_account, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        List<String> labels = new ArrayList<>();
        int sel = 0;
        for (int i = 0; i < accounts.size(); i++) {
            Account a = accounts.get(i);
            labels.add(a.label() + " <" + a.email + ">");
            if (a.id == accId) sel = i;
        }
        account = accounts.get(sel);
        ArrayAdapter<String> sa = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        sa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        accountSpinner.setAdapter(sa);
        accountSpinner.setSelection(sel);
        accountRow.setVisibility(accounts.size() > 1 ? View.VISIBLE : View.GONE);
        accountSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                account = accounts.get(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        if (msgId > 0) original = db.message(msgId);
        if (draftId > 0) {
            Draft d = db.draft(draftId);
            if (d != null) {
                eTo.setText(d.to);
                eCc.setText(d.cc);
                eSubject.setText(d.subject);
                eBody.setText(d.body);
            }
        } else {
            prefill();
        }

        findViewById(R.id.attach_btn).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                picker.launch(new String[]{"*/*"});
            }
        });
        sendBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doSend();
            }
        });
    }

    private void prefill() {
        if (original == null) return;
        String quote = quoteOf(original);
        if ("reply".equals(mode)) {
            eTo.setText(original.fromAddr);
            eSubject.setText(prefix(original.subject, "رد: "));
            eBody.setText("\n\n" + quote);
            eBody.setSelection(0);
        } else if ("reply_all".equals(mode)) {
            eTo.setText(original.fromAddr);
            eCc.setText(others(original));
            eSubject.setText(prefix(original.subject, "رد: "));
            eBody.setText("\n\n" + quote);
            eBody.setSelection(0);
        } else if ("forward".equals(mode)) {
            eSubject.setText(prefix(original.subject, "تحويل: "));
            eBody.setText("\n\n" + quote);
            eBody.setSelection(0);
        }
    }

    private String others(MessageRow m) {
        List<String> keep = new ArrayList<>();
        String mine = account == null ? "" : account.email.toLowerCase();
        for (String part : (m.toAddrs == null ? "" : m.toAddrs).split(",")) {
            String s = part.trim();
            if (s.isEmpty()) continue;
            String low = s.toLowerCase();
            if (low.contains(mine)) continue;
            if (low.contains(m.fromAddr.toLowerCase())) continue;
            keep.add(s);
        }
        if (!TextUtils.isEmpty(m.ccAddrs)) {
            for (String part : m.ccAddrs.split(",")) {
                String s = part.trim();
                if (s.isEmpty()) continue;
                if (s.toLowerCase().contains(mine)) continue;
                keep.add(s);
            }
        }
        StringBuilder sb = new StringBuilder();
        for (String s : keep) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(s);
        }
        return sb.toString();
    }

    private String prefix(String subject, String p) {
        String s = subject == null ? "" : subject;
        if (s.startsWith(p) || s.startsWith(p.trim())) return s;
        return p + s;
    }

    private String quoteOf(MessageRow m) {
        String head = "----- الرسالة الأصلية -----\n"
                + "من: " + m.displayFrom() + " <" + m.fromAddr + ">\n"
                + "التاريخ: " + Fmt.fullDate(m.sentAt) + "\n"
                + "الموضوع: " + m.displaySubject() + "\n\n";
        String text = m.bodyText;
        if (TextUtils.isEmpty(text)) {
            text = "(النص الأصلي مش محمّل على الموبايل. هيتحمّل لما تفتح الرسالة.)";
        }
        return head + text;
    }

    private void renderAtts() {
        attBox.removeAllViews();
        for (int i = 0; i < attachUris.size(); i++) {
            final Uri u = attachUris.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView name = new TextView(this);
            name.setText(nameOf(u));
            name.setTextColor(0xFFE8EDF4);
            name.setTextSize(13);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(name);
            Button x = new Button(this);
            x.setText("×");
            x.setTextColor(0xFFEF5350);
            x.setBackgroundResource(R.drawable.bg_pill);
            x.setPadding(20, 2, 20, 2);
            x.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    attachUris.remove(u);
                    renderAtts();
                }
            });
            row.addView(x);
            attBox.addView(row);
        }
    }

    private String nameOf(Uri u) {
        String last = u.getLastPathSegment();
        return last == null ? "مرفق" : last;
    }

    private void doSend() {
        final String to = text(eTo);
        if (TextUtils.isEmpty(to) || !to.contains("@")) {
            Toast.makeText(this, getString(R.string.required, getString(R.string.to)), Toast.LENGTH_LONG).show();
            return;
        }
        if (account == null) return;
        sendBtn.setEnabled(false);
        sendProgress.setVisibility(View.VISIBLE);
        final Draft d = new Draft();
        d.id = draftId;
        d.accountId = account.id;
        d.to = to;
        d.cc = text(eCc);
        d.subject = text(eSubject);
        d.body = text(eBody);
        if (original != null) {
            d.inReplyTo = original.messageId == null ? "" : original.messageId;
            d.references = d.inReplyTo;
        }
        final Account a = account;
        bg(new Runnable() {
            @Override
            public void run() {
                try {
                    MailEngine.send(ComposeActivity.this, a, d, new ArrayList<>(attachUris));
                    if (draftId > 0) db.deleteDraft(draftId);
                    post(new Runnable() {
                        @Override
                        public void run() {
                            finished = true;
                            sendProgress.setVisibility(View.GONE);
                            Toast.makeText(ComposeActivity.this, R.string.sent_ok, Toast.LENGTH_SHORT).show();
                            setResult(RESULT_OK);
                            finish();
                        }
                    });
                } catch (final Throwable t) {
                    post(new Runnable() {
                        @Override
                        public void run() {
                            sendProgress.setVisibility(View.GONE);
                            sendBtn.setEnabled(true);
                            showError(MailEngine.explain(t));
                        }
                    });
                }
            }
        });
    }

    private void showError(String text) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.send_failed)
                .setMessage(text)
                .setPositiveButton(R.string.save, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        saveDraft(true);
                    }
                })
                .setNegativeButton(R.string.close, null)
                .show();
    }

    private String text(TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString();
    }

    private void saveDraft(boolean tell) {
        String to = text(eTo);
        String sub = text(eSubject);
        String body = text(eBody);
        if (TextUtils.isEmpty(to) && TextUtils.isEmpty(sub) && TextUtils.isEmpty(body)) return;
        if (account == null) return;
        Draft d = new Draft();
        d.id = draftId;
        d.accountId = account.id;
        d.to = to;
        d.cc = text(eCc);
        d.subject = sub;
        d.body = body;
        draftId = db.saveDraft(d);
        if (tell) Toast.makeText(this, R.string.draft_saved, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        if (finished) {
            super.onBackPressed();
            return;
        }
        saveDraft(true);
        finished = true;
        super.onBackPressed();
    }
}
