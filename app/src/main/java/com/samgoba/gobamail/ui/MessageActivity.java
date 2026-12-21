package com.samgoba.gobamail.ui;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.Toolbar;

import com.samgoba.gobamail.R;
import com.samgoba.gobamail.data.Account;
import com.samgoba.gobamail.data.Db;
import com.samgoba.gobamail.data.MessageRow;
import com.samgoba.gobamail.mail.Folders;
import com.samgoba.gobamail.mail.MailEngine;
import com.samgoba.gobamail.util.Fmt;

import java.util.ArrayList;
import java.util.List;

public class MessageActivity extends BaseActivity {

    private long msgId;
    private MessageRow msg;
    private Account account;
    private Db db;

    private TextView subjectView;
    private TextView metaView;
    private TextView toLine;
    private TextView bodyView;
    private LinearLayout attBox;
    private LinearLayout threadBox;
    private TextView threadTitle;
    private ImageButton starBtn;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_message);
        db = Db.get(this);
        msgId = getIntent().getLongExtra("msg_id", 0);
        msg = db.message(msgId);
        if (msg == null) {
            finish();
            return;
        }
        account = db.account(msg.accountId);

        Toolbar tb = findViewById(R.id.toolbar);
        setSupportActionBar(tb);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }
        tb.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        subjectView = findViewById(R.id.subject);
        metaView = findViewById(R.id.meta);
        toLine = findViewById(R.id.to_line);
        bodyView = findViewById(R.id.body);
        attBox = findViewById(R.id.att_box);
        threadBox = findViewById(R.id.thread_box);
        threadTitle = findViewById(R.id.thread_title);
        starBtn = findViewById(R.id.a_star);

        subjectView.setText(msg.displaySubject());
        StringBuilder meta = new StringBuilder();
        meta.append(msg.displayFrom());
        if (!TextUtils.isEmpty(msg.fromAddr) && !msg.fromAddr.equals(msg.fromName)) {
            meta.append(" <").append(msg.fromAddr).append(">");
        }
        meta.append("\n").append(Fmt.fullDate(msg.sentAt));
        metaView.setText(meta.toString());
        toLine.setText(getString(R.string.to) + ": " + (msg.toAddrs == null ? "" : msg.toAddrs)
                + (TextUtils.isEmpty(msg.ccAddrs) ? "" : "\n" + getString(R.string.cc) + ": " + msg.ccAddrs));
        starBtn.setAlpha(msg.flagged ? 1f : 0.45f);

        findViewById(R.id.a_reply).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                compose("reply");
            }
        });
        findViewById(R.id.a_forward).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                compose("forward");
            }
        });
        starBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleStar();
            }
        });
        findViewById(R.id.a_unread).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                markUnread();
            }
        });
        findViewById(R.id.a_move).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickFolder();
            }
        });
        findViewById(R.id.a_delete).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete();
            }
        });

        if (msg.bodyLoaded && msg.bodyText != null) {
            bodyView.setText(msg.bodyText);
        } else {
            bodyView.setText(R.string.loading);
            fetchBody();
        }
        renderAttachments();
        renderThread();
    }

    private void fetchBody() {
        if (account == null) {
            bodyView.setText("الحساب مش موجود");
            return;
        }
        final MessageRow m = msg;
        final Account a = account;
        bg(new Runnable() {
            @Override
            public void run() {
                try {
                    final MailEngine.Body b = MailEngine.fetchBody(a, m.folder, m.uid);
                    String snip = b.text.replace('\n', ' ').trim();
                    if (snip.length() > 200) snip = snip.substring(0, 200);
                    db.setBody(m.id, b.text, b.html);
                    db.setSnippet(m.id, snip);
                    if (db.attachments(m.id).isEmpty() && !b.atts.isEmpty()) {
                        List<Db.AttachRow> rows = new ArrayList<>();
                        for (MailEngine.Att at : b.atts) {
                            Db.AttachRow r = new Db.AttachRow();
                            r.msgId = m.id;
                            r.partPath = at.path;
                            r.filename = at.filename;
                            r.mime = at.mime;
                            r.size = at.size;
                            rows.add(r);
                        }
                        db.saveAttachments(m.id, rows);
                    }
                    post(new Runnable() {
                        @Override
                        public void run() {
                            bodyView.setText(b.text.trim().isEmpty() ? "(الرسالة فاضية)" : b.text);
                            renderAttachments();
                        }
                    });
                } catch (final Throwable t) {
                    post(new Runnable() {
                        @Override
                        public void run() {
                            bodyView.setText("مش قادر أحمّل نص الرسالة من السيرفر:\n" + MailEngine.explain(t));
                        }
                    });
                }
            }
        });
    }

    private void renderAttachments() {
        attBox.removeAllViews();
        List<Db.AttachRow> list = db.attachments(msg.id);
        if (list.isEmpty()) return;
        TextView head = new TextView(this);
        head.setText(getString(R.string.attachments));
        head.setTextColor(0xFF98A5B6);
        head.setTextSize(12);
        attBox.addView(head);
        for (final Db.AttachRow at : list) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, 10, 0, 10);
            TextView name = new TextView(this);
            name.setText(at.filename + (at.size > 0 ? "  (" + Fmt.size(at.size) + ")" : ""));
            name.setTextColor(0xFFE8EDF4);
            name.setTextSize(13);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            name.setLayoutParams(lp);
            row.addView(name);
            final Button b = new Button(this);
            b.setText(TextUtils.isEmpty(at.savedUri) ? R.string.save_attachment : R.string.open_attachment);
            b.setBackgroundResource(R.drawable.bg_pill);
            b.setTextColor(0xFF3B82F6);
            b.setTextSize(12);
            b.setPadding(18, 6, 18, 6);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!TextUtils.isEmpty(at.savedUri)) {
                        Atts.open(MessageActivity.this, android.net.Uri.parse(at.savedUri), at.mime);
                    } else {
                        download(at, b);
                    }
                }
            });
            row.addView(b);
            attBox.addView(row);
        }
    }

    private void download(final Db.AttachRow at, final Button btn) {
        if (account == null) return;
        btn.setEnabled(false);
        btn.setText(R.string.loading);
        final Account a = account;
        final MessageRow m = msg;
        bg(new Runnable() {
            @Override
            public void run() {
                try {
                    final Atts.Saved s = Atts.save(MessageActivity.this, a, m.folder, m.uid, at);
                    db.setAttachmentUri(at.id, s.uri.toString());
                    at.savedUri = s.uri.toString();
                    post(new Runnable() {
                        @Override
                        public void run() {
                            btn.setEnabled(true);
                            btn.setText(R.string.open_attachment);
                            Toast.makeText(MessageActivity.this, getString(R.string.saved_to, s.display),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                } catch (final Throwable t) {
                    post(new Runnable() {
                        @Override
                        public void run() {
                            btn.setEnabled(true);
                            btn.setText(R.string.save_attachment);
                            Toast.makeText(MessageActivity.this,
                                    getString(R.string.download_failed, MailEngine.explain(t)),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        });
    }

    private void renderThread() {
        threadBox.removeAllViews();
        if (TextUtils.isEmpty(msg.threadKey)) return;
        List<MessageRow> all = db.thread(msg.threadKey, msg.accountId);
        int shown = 0;
        for (final MessageRow r : all) {
            if (r.id == msg.id) continue;
            if (shown >= 20) break;
            shown++;
            View v = LayoutInflater.from(this).inflate(R.layout.item_thread, threadBox, false);
            TextView from = v.findViewById(R.id.t_from);
            TextView date = v.findViewById(R.id.t_date);
            TextView body = v.findViewById(R.id.t_body);
            from.setText(r.displayFrom());
            date.setText(Fmt.listDate(r.sentAt));
            String snip = r.snippet == null ? "" : r.snippet;
            body.setText(TextUtils.isEmpty(snip) ? r.displaySubject() : snip);
            v.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    Intent i = new Intent(MessageActivity.this, MessageActivity.class);
                    i.putExtra("msg_id", r.id);
                    startActivity(i);
                }
            });
            threadBox.addView(v);
        }
        threadTitle.setVisibility(shown > 0 ? View.VISIBLE : View.GONE);
    }

    private void compose(String mode) {
        Intent i = new Intent(this, ComposeActivity.class);
        i.putExtra("account_id", msg.accountId);
        i.putExtra("msg_id", msg.id);
        i.putExtra("mode", mode);
        startActivity(i);
    }

    private void toggleStar() {
        final boolean on = !msg.flagged;
        msg.flagged = on;
        db.setFlagged(msg.id, on);
        starBtn.setAlpha(on ? 1f : 0.45f);
        if (account == null) return;
        final Account a = account;
        final MessageRow m = msg;
        bg(new Runnable() {
            @Override
            public void run() {
                try {
                    MailEngine.setFlag(a, m.folder, m.uid, "flagged", on);
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private void markUnread() {
        db.setSeen(msg.id, false);
        if (account != null) {
            final Account a = account;
            final MessageRow m = msg;
            bg(new Runnable() {
                @Override
                public void run() {
                    try {
                        MailEngine.setFlag(a, m.folder, m.uid, "seen", false);
                    } catch (Throwable ignored) {
                    }
                }
            });
        }
        finish();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete)
                .setMessage(msg.displaySubject())
                .setPositiveButton(R.string.delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        doDelete();
                    }
                })
                .setNegativeButton(R.string.no, null)
                .show();
    }

    private void doDelete() {
        if (account != null) {
            final Account a = account;
            final MessageRow m = msg;
            bg(new Runnable() {
                @Override
                public void run() {
                    try {
                        MailEngine.deleteMessage(a, m.folder, m.uid);
                    } catch (final Throwable t) {
                        post(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(MessageActivity.this, MailEngine.explain(t),
                                        Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                }
            });
        }
        db.deleteMessage(msg.id);
        finish();
    }

    private void pickFolder() {
        if (account == null) return;
        final List<String> folders = Folders.stored(this, account.id);
        if (!folders.isEmpty()) {
            showFolderDialog(folders);
            return;
        }
        bg(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<String> all = MailEngine.listFolders(account);
                    Folders.remember(MessageActivity.this, account.id, all);
                    post(new Runnable() {
                        @Override
                        public void run() {
                            showFolderDialog(all);
                        }
                    });
                } catch (final Throwable t) {
                    post(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(MessageActivity.this, MailEngine.explain(t),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        });
    }

    private void showFolderDialog(List<String> folders) {
        final List<String> names = new ArrayList<>();
        for (String f : folders) {
            if (!f.equalsIgnoreCase(msg.folder)) names.add(f);
        }
        if (names.isEmpty()) {
            Toast.makeText(this, "مفيش مجلدات تانية على السيرفر", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.move)
                .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        moveTo(names.get(which));
                    }
                })
                .show();
    }

    private void moveTo(final String target) {
        final Account a = account;
        final MessageRow m = msg;
        bg(new Runnable() {
            @Override
            public void run() {
                try {
                    MailEngine.moveMessage(a, m.folder, m.uid, target);
                    db.setFolder(m.id, target, m.uid);
                    post(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(MessageActivity.this, "اتنقلت إلى " + target, Toast.LENGTH_SHORT).show();
                            finish();
                        }
                    });
                } catch (final Throwable t) {
                    post(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(MessageActivity.this, MailEngine.explain(t), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_message, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_reply_all) {
            compose("reply_all");
            return true;
        }
        if (id == R.id.action_mark_read) {
            db.setSeen(msg.id, true);
            if (account != null) {
                final Account a = account;
                final MessageRow m = msg;
                bg(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            MailEngine.setFlag(a, m.folder, m.uid, "seen", true);
                        } catch (Throwable ignored) {
                        }
                    }
                });
            }
            Toast.makeText(this, R.string.mark_read, Toast.LENGTH_SHORT).show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
