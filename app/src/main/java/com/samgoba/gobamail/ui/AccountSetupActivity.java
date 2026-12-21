package com.samgoba.gobamail.ui;

import android.Manifest;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.google.android.material.textfield.TextInputEditText;
import com.samgoba.gobamail.R;
import com.samgoba.gobamail.data.Account;
import com.samgoba.gobamail.data.Db;
import com.samgoba.gobamail.mail.MailEngine;
import com.samgoba.gobamail.mail.Presets;
import com.samgoba.gobamail.sync.SyncScheduler;
import com.samgoba.gobamail.util.Fmt;

import java.util.ArrayList;
import java.util.List;

public class AccountSetupActivity extends BaseActivity {

    private Db db;
    private Account editing;
    private List<Presets.Preset> presets;

    private Spinner presetSpinner;
    private Spinner syncSpinner;
    private TextView presetNote;
    private TextView testResult;
    private TextInputEditText eEmail;
    private TextInputEditText ePassword;
    private TextInputEditText eName;
    private TextInputEditText eSignature;
    private TextInputEditText eImapHost;
    private TextInputEditText eImapPort;
    private TextInputEditText eSmtpHost;
    private TextInputEditText eSmtpPort;
    private CheckBox cImapSsl;
    private CheckBox cImapStartTls;
    private CheckBox cSmtpSsl;
    private CheckBox cSmtpStartTls;
    private CheckBox cNotify;
    private Button deleteBtn;

    private final int[] syncValues = {0, 15, 30, 60, 120};

    private final ActivityResultLauncher<String> notifPerm =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            });

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_setup);
        db = Db.get(this);

        Toolbar tb = findViewById(R.id.toolbar);
        setSupportActionBar(tb);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayShowTitleEnabled(false);
        tb.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        presetSpinner = findViewById(R.id.preset_spinner);
        syncSpinner = findViewById(R.id.sync_spinner);
        presetNote = findViewById(R.id.preset_note);
        testResult = findViewById(R.id.test_result);
        eEmail = findViewById(R.id.e_email);
        ePassword = findViewById(R.id.e_password);
        eName = findViewById(R.id.e_name);
        eSignature = findViewById(R.id.e_signature);
        eImapHost = findViewById(R.id.e_imap_host);
        eImapPort = findViewById(R.id.e_imap_port);
        eSmtpHost = findViewById(R.id.e_smtp_host);
        eSmtpPort = findViewById(R.id.e_smtp_port);
        cImapSsl = findViewById(R.id.c_imap_ssl);
        cImapStartTls = findViewById(R.id.c_imap_starttls);
        cSmtpSsl = findViewById(R.id.c_smtp_ssl);
        cSmtpStartTls = findViewById(R.id.c_smtp_starttls);
        cNotify = findViewById(R.id.c_notify);
        deleteBtn = findViewById(R.id.delete_btn);

        long editId = getIntent().getLongExtra("account_id", 0);
        if (editId > 0) editing = db.account(editId);
        if (editing != null) {
            tb.setTitle(R.string.setup_edit);
            deleteBtn.setVisibility(View.VISIBLE);
        } else {
            tb.setTitle(R.string.setup_title);
        }

        presets = Presets.all();
        List<String> names = new ArrayList<>();
        for (Presets.Preset p : presets) names.add(p.name);
        ArrayAdapter<String> pa = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        pa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        presetSpinner.setAdapter(pa);

        presetSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Presets.Preset p = presets.get(position);
                presetNote.setText(p.note);
                if (editing != null) return;
                Account tmp = new Account();
                p.applyTo(tmp);
                eImapHost.setText(tmp.imapHost);
                eImapPort.setText(String.valueOf(tmp.imapPort));
                eSmtpHost.setText(tmp.smtpHost);
                eSmtpPort.setText(String.valueOf(tmp.smtpPort));
                cImapSsl.setChecked(tmp.imapSsl);
                cImapStartTls.setChecked(tmp.imapStartTls);
                cSmtpSsl.setChecked(tmp.smtpSsl);
                cSmtpStartTls.setChecked(tmp.smtpStartTls);
                if (TextUtils.isEmpty(text(eEmail)) && p.hint.startsWith("@")) {
                    eEmail.setHint(p.hint);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        List<String> syncLabels = new ArrayList<>();
        syncLabels.add(getString(R.string.sync_off));
        syncLabels.add("كل 15 دقيقة");
        syncLabels.add("كل 30 دقيقة");
        syncLabels.add("كل ساعة");
        syncLabels.add("كل ساعتين");
        ArrayAdapter<String> sa = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, syncLabels);
        sa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        syncSpinner.setAdapter(sa);

        cImapSsl.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                if (checked) {
                    cImapStartTls.setChecked(false);
                    eImapPort.setText("993");
                }
            }
        });
        cImapStartTls.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                if (checked) {
                    cImapSsl.setChecked(false);
                    eImapPort.setText("143");
                }
            }
        });
        cSmtpSsl.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                if (checked) {
                    cSmtpStartTls.setChecked(false);
                    eSmtpPort.setText("465");
                }
            }
        });
        cSmtpStartTls.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                if (checked) {
                    cSmtpSsl.setChecked(false);
                    eSmtpPort.setText("587");
                }
            }
        });

        if (editing != null) fillFrom(editing);

        findViewById(R.id.test_btn).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                testConnection();
            }
        });
        findViewById(R.id.save_btn).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        deleteBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete();
            }
        });
    }

    private void fillFrom(Account a) {
        eEmail.setText(a.email);
        ePassword.setText(a.password);
        eName.setText(a.displayName);
        eSignature.setText(a.signature);
        eImapHost.setText(a.imapHost);
        eImapPort.setText(String.valueOf(a.imapPort));
        eSmtpHost.setText(a.smtpHost);
        eSmtpPort.setText(String.valueOf(a.smtpPort));
        cImapSsl.setChecked(a.imapSsl);
        cImapStartTls.setChecked(a.imapStartTls);
        cSmtpSsl.setChecked(a.smtpSsl);
        cSmtpStartTls.setChecked(a.smtpStartTls);
        cNotify.setChecked(a.notify);
        for (int i = 0; i < syncValues.length; i++) {
            if (syncValues[i] == a.syncMinutes) syncPicker(i);
        }
    }

    private void syncPicker(int i) {
        syncSpinner.setSelection(i);
    }

    private String text(TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    private int num(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Throwable t) {
            return fallback;
        }
    }

    private Account collect() {
        Account a = editing == null ? new Account() : editing;
        a.email = text(eEmail);
        a.password = ePassword.getText() == null ? "" : ePassword.getText().toString();
        a.displayName = text(eName);
        a.signature = eSignature.getText() == null ? "" : eSignature.getText().toString();
        a.username = a.email;
        a.imapHost = text(eImapHost);
        a.imapPort = num(text(eImapPort), 993);
        a.imapSsl = cImapSsl.isChecked();
        a.imapStartTls = cImapStartTls.isChecked();
        a.smtpHost = text(eSmtpHost);
        a.smtpPort = num(text(eSmtpPort), 465);
        a.smtpSsl = cSmtpSsl.isChecked();
        a.smtpStartTls = cSmtpStartTls.isChecked();
        a.syncMinutes = syncValues[syncSpinner.getSelectedItemPosition()];
        a.notify = cNotify.isChecked();
        a.color = Fmt.colorFor(a.email);
        if (a.createdAt == 0) a.createdAt = System.currentTimeMillis();
        return a;
    }

    private void testConnection() {
        final Account a = collect();
        if (TextUtils.isEmpty(a.email) || a.password.isEmpty()) {
            Toast.makeText(this, "اكتب الإيميل وكلمة السر الأول", Toast.LENGTH_LONG).show();
            return;
        }
        if (TextUtils.isEmpty(a.imapHost) || TextUtils.isEmpty(a.smtpHost)) {
            Toast.makeText(this, "اكتب اسم سيرفر IMAP و SMTP", Toast.LENGTH_LONG).show();
            return;
        }
        testResult.setVisibility(View.VISIBLE);
        testResult.setText(R.string.testing);
        bg(new Runnable() {
            @Override
            public void run() {
                String imapErr = null;
                String smtpErr = null;
                try {
                    MailEngine.testImap(a);
                } catch (Throwable t) {
                    imapErr = MailEngine.explain(t);
                }
                if (imapErr == null) {
                    try {
                        MailEngine.testSmtp(a);
                    } catch (Throwable t) {
                        smtpErr = MailEngine.explain(t);
                    }
                }
                final String ie = imapErr;
                final String se = smtpErr;
                post(new Runnable() {
                    @Override
                    public void run() {
                        if (ie == null && se == null) {
                            testResult.setTextColor(0xFF66BB6A);
                            testResult.setText(R.string.test_ok);
                        } else {
                            testResult.setTextColor(0xFFEF5350);
                            StringBuilder sb = new StringBuilder();
                            if (ie != null) sb.append("IMAP: ").append(ie);
                            if (se != null) {
                                if (sb.length() > 0) sb.append("\n\n");
                                sb.append("SMTP: ").append(se);
                            }
                            testResult.setText(sb.toString());
                        }
                    }
                });
            }
        });
    }

    private void save() {
        final Account a = collect();
        if (TextUtils.isEmpty(a.email) || !a.email.contains("@")) {
            Toast.makeText(this, getString(R.string.required, getString(R.string.email)), Toast.LENGTH_LONG).show();
            return;
        }
        if (a.password.isEmpty()) {
            Toast.makeText(this, getString(R.string.required, getString(R.string.password)), Toast.LENGTH_LONG).show();
            return;
        }
        if (TextUtils.isEmpty(a.imapHost) || TextUtils.isEmpty(a.smtpHost)) {
            Toast.makeText(this, "اكتب اسم سيرفر IMAP و SMTP (اختار مزوّد أو اكتبهم بإيدك)",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (TextUtils.isEmpty(a.displayName)) a.displayName = a.email;
        final long id = db.saveAccount(a);
        a.id = id;
        SyncScheduler.apply(this, a);
        SyncScheduler.syncNow(this);
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
        Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK, new Intent());
        finish();
    }

    private void confirmDelete() {
        if (editing == null) return;
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_account_q)
                .setMessage(R.string.delete_account_msg)
                .setPositiveButton(R.string.yes, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        SyncScheduler.cancel(AccountSetupActivity.this, editing.id);
                        db.deleteAccount(editing.id);
                        setResult(RESULT_OK, new Intent());
                        finish();
                    }
                })
                .setNegativeButton(R.string.no, null)
                .show();
    }
}
