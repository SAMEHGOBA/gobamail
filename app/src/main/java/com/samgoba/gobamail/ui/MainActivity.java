package com.samgoba.gobamail.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.samgoba.gobamail.R;
import com.samgoba.gobamail.data.Account;
import com.samgoba.gobamail.data.Db;
import com.samgoba.gobamail.data.MessageRow;
import com.samgoba.gobamail.mail.Folders;
import com.samgoba.gobamail.mail.MailEngine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends BaseActivity implements DrawerAdapter.OnPick {

    private static final int REQ_SETUP = 12;

    private DrawerLayout drawer;
    private RecyclerView listView;
    private RecyclerView drawerList;
    private SwipeRefreshLayout swipe;
    private MsgAdapter adapter;
    private DrawerAdapter dAdapter;
    private View emptyBox;
    private View progress;
    private TextView emptyText;
    private TextView emptyHint;
    private Button emptyBtn;
    private Toolbar toolbar;

    private long accountId = 0;
    private String folder = Folders.INBOX;
    private String query = "";
    private List<Account> accounts = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setHomeAsUpIndicator(R.drawable.ic_menu);
        }

        drawer = findViewById(R.id.drawer);
        listView = findViewById(R.id.list);
        drawerList = findViewById(R.id.drawer_list);
        swipe = findViewById(R.id.swipe);
        emptyBox = findViewById(R.id.empty_box);
        emptyText = findViewById(R.id.empty_text);
        emptyHint = findViewById(R.id.empty_hint);
        emptyBtn = findViewById(R.id.empty_btn);
        progress = findViewById(R.id.progress);

        listView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MsgAdapter(new MsgAdapter.OnClick() {
            @Override
            public void onMessage(MessageRow row) {
                openMessage(row);
            }
        });
        listView.setAdapter(adapter);

        drawerList.setLayoutManager(new LinearLayoutManager(this));
        dAdapter = new DrawerAdapter(this);
        drawerList.setAdapter(dAdapter);

        swipe.setOnRefreshListener(new SwipeRefreshLayout.OnRefreshListener() {
            @Override
            public void onRefresh() {
                refresh();
            }
        });

        findViewById(R.id.fab).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                composeNew();
            }
        });

        View.OnClickListener add = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivityForResult(new Intent(MainActivity.this, AccountSetupActivity.class), REQ_SETUP);
            }
        };
        findViewById(R.id.add_account_btn).setOnClickListener(add);
        emptyBtn.setOnClickListener(add);

        Intent in = getIntent();
        if (in != null) {
            accountId = in.getLongExtra("account_id", 0);
            String f = in.getStringExtra("folder");
            if (f != null && !f.isEmpty()) folder = f;
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent == null) return;
        long acc = intent.getLongExtra("account_id", 0);
        String f = intent.getStringExtra("folder");
        if (acc > 0) accountId = acc;
        if (f != null && !f.isEmpty()) folder = f;
        query = "";
        applyTitle();
        loadAccounts();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadAccounts();
    }

    private void loadAccounts() {
        bg(new Runnable() {
            @Override
            public void run() {
                final Db db = Db.get(MainActivity.this);
                final List<Account> all = db.accounts();
                final List<DrawerAdapter.Item> items = new ArrayList<>();
                DrawerAdapter.Item head = new DrawerAdapter.Item();
                head.type = DrawerAdapter.T_HEADER;
                head.title = getString(R.string.accounts);
                items.add(head);
                if (all.size() > 1) {
                    DrawerAdapter.Item ci = new DrawerAdapter.Item();
                    ci.title = getString(R.string.all_inbox);
                    ci.icon = R.drawable.ic_mail;
                    ci.accountId = 0;
                    ci.folder = Folders.INBOX;
                    ci.count = db.unreadAll();
                    ci.selected = accountId == 0 && Folders.INBOX.equals(folder) && query.isEmpty();
                    ci.accent = true;
                    items.add(ci);
                }
                for (Account a : all) {
                    DrawerAdapter.Item h = new DrawerAdapter.Item();
                    h.type = DrawerAdapter.T_HEADER;
                    h.title = a.label() + " · " + a.email;
                    items.add(h);
                    items.add(row(db, a, Folders.INBOX, getString(R.string.inbox), R.drawable.ic_inbox, "inbox"));
                    items.add(row(db, a, Folders.get(MainActivity.this, a.id, "sent"), getString(R.string.sent),
                            R.drawable.ic_send, "sent"));
                    items.add(row(db, a, Folders.get(MainActivity.this, a.id, "drafts"), getString(R.string.drafts),
                            R.drawable.ic_folder, "drafts"));
                    items.add(row(db, a, Folders.get(MainActivity.this, a.id, "trash"), getString(R.string.trash),
                            R.drawable.ic_delete, "trash"));
                }
                post(new Runnable() {
                    @Override
                    public void run() {
                        accounts = all;
                        dAdapter.setItems(items);
                        applyTitle();
                        load();
                    }
                });
            }
        });
    }

    private DrawerAdapter.Item row(Db db, Account a, String folderName, String title, int icon, String kind) {
        DrawerAdapter.Item it = new DrawerAdapter.Item();
        it.title = title;
        it.icon = icon;
        it.accountId = a.id;
        it.folder = folderName;
        it.count = "inbox".equals(kind) ? db.unreadCount(a.id, folderName) : 0;
        it.selected = accountId == a.id && folderName.equals(folder) && query.isEmpty();
        return it;
    }

    private void applyTitle() {
        if (!query.isEmpty()) {
            toolbar.setTitle(getString(R.string.search) + ": " + query);
            return;
        }
        if (accountId == 0) {
            toolbar.setTitle(getString(R.string.all_inbox));
            return;
        }
        String label = "";
        for (Account a : accounts) {
            if (a.id == accountId) label = a.label();
        }
        String fname = folder;
        if (Folders.INBOX.equals(folder)) fname = getString(R.string.inbox);
        else if (folder.toLowerCase().contains("sent")) fname = getString(R.string.sent);
        else if (folder.toLowerCase().contains("draft")) fname = getString(R.string.drafts);
        else if (folder.toLowerCase().contains("trash") || folder.toLowerCase().contains("deleted"))
            fname = getString(R.string.trash);
        toolbar.setTitle(label + " · " + fname);
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        final long acc = accountId;
        final String fol = folder;
        final String q = query;
        bg(new Runnable() {
            @Override
            public void run() {
                final Db db = Db.get(MainActivity.this);
                List<MessageRow> rows;
                boolean combined;
                if (!q.isEmpty()) {
                    rows = db.search(q, 200);
                    combined = true;
                } else if (acc == 0) {
                    rows = db.allInbox(200);
                    combined = true;
                } else {
                    rows = db.folder(acc, fol, 200);
                    combined = false;
                }
                Map<Long, String> names = new HashMap<>();
                for (Account a : db.accounts()) names.put(a.id, a.label());
                for (MessageRow r : rows) {
                    String n = names.get(r.accountId);
                    r.accountName = n == null ? "" : n;
                }
                final List<MessageRow> fr = rows;
                final boolean fc = combined && names.size() > 1;
                post(new Runnable() {
                    @Override
                    public void run() {
                        progress.setVisibility(View.GONE);
                        adapter.setRows(fr, fc);
                        boolean none = fr.isEmpty();
                        emptyBox.setVisibility(none ? View.VISIBLE : View.GONE);
                        if (none) {
                            boolean noAccounts = accounts.isEmpty();
                            emptyText.setText(noAccounts ? R.string.no_account : R.string.empty);
                            emptyHint.setText(noAccounts ? "" : getString(R.string.empty_hint));
                            emptyHint.setVisibility(noAccounts ? View.GONE : View.VISIBLE);
                            emptyBtn.setVisibility(noAccounts ? View.VISIBLE : View.GONE);
                        }
                    }
                });
            }
        });
    }

    private void refresh() {
        swipe.setRefreshing(true);
        bg(new Runnable() {
            @Override
            public void run() {
                final Db db = Db.get(MainActivity.this);
                List<Account> all = db.accounts();
                String err = null;
                for (Account a : all) {
                    try {
                        MailEngine.syncFolder(a, Folders.INBOX, 40, db);
                        try {
                            Folders.remember(MainActivity.this, a.id, MailEngine.listFolders(a));
                        } catch (Throwable ignored) {
                        }
                    } catch (Throwable t) {
                        if (err == null) err = a.label() + "\n" + MailEngine.explain(t);
                    }
                }
                final String fe = err;
                post(new Runnable() {
                    @Override
                    public void run() {
                        swipe.setRefreshing(false);
                        if (fe != null) {
                            Toast.makeText(MainActivity.this, fe, Toast.LENGTH_LONG).show();
                        }
                        loadAccounts();
                    }
                });
            }
        });
    }

    private void openMessage(MessageRow row) {
        if (!row.seen) {
            Db.get(this).setSeen(row.id, true);
            final long id = row.accountId;
            final String fol = row.folder;
            final long uid = row.uid;
            bg(new Runnable() {
                @Override
                public void run() {
                    try {
                        Account a = Db.get(MainActivity.this).account(id);
                        if (a != null) MailEngine.setFlag(a, fol, uid, "seen", true);
                    } catch (Throwable ignored) {
                    }
                }
            });
        }
        Intent i = new Intent(this, MessageActivity.class);
        i.putExtra("msg_id", row.id);
        startActivity(i);
    }

    private void composeNew() {
        long acc = accountId;
        if (acc == 0 && !accounts.isEmpty()) acc = accounts.get(0).id;
        if (acc == 0) {
            startActivityForResult(new Intent(this, AccountSetupActivity.class), REQ_SETUP);
            return;
        }
        Intent i = new Intent(this, ComposeActivity.class);
        i.putExtra("account_id", acc);
        i.putExtra("mode", "new");
        startActivity(i);
    }

    @Override
    public void onPick(DrawerAdapter.Item it) {
        if (it.type == DrawerAdapter.T_HEADER) return;
        accountId = it.accountId;
        folder = it.folder;
        query = "";
        drawer.closeDrawer(GravityCompat.START);
        applyTitle();
        loadAccounts();
    }

    @Override
    public void onLongPick(DrawerAdapter.Item it) {
        if (it.type == DrawerAdapter.T_HEADER || it.accountId == 0) return;
        Intent i = new Intent(this, AccountSetupActivity.class);
        i.putExtra("account_id", it.accountId);
        startActivityForResult(i, REQ_SETUP);
        drawer.closeDrawer(GravityCompat.START);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        MenuItem si = menu.findItem(R.id.action_search);
        SearchView sv = new SearchView(this);
        sv.setQueryHint(getString(R.string.search_hint));
        sv.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String s) {
                query = s == null ? "" : s.trim();
                applyTitle();
                load();
                return true;
            }

            @Override
            public boolean onQueryTextChange(String s) {
                if (TextUtils.isEmpty(s) && !query.isEmpty()) {
                    query = "";
                    applyTitle();
                    load();
                }
                return false;
            }
        });
        si.setActionView(sv);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) {
            drawer.openDrawer(GravityCompat.START);
            return true;
        }
        if (id == R.id.action_refresh) {
            refresh();
            return true;
        }
        if (id == R.id.action_accounts) {
            drawer.openDrawer(GravityCompat.START);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onBackPressed() {
        if (drawer.isDrawerOpen(GravityCompat.START)) {
            drawer.closeDrawer(GravityCompat.START);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SETUP) loadAccounts();
    }
}
