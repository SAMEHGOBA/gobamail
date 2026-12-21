package com.samgoba.gobamail.ui;

import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.samgoba.gobamail.R;
import com.samgoba.gobamail.data.MessageRow;
import com.samgoba.gobamail.util.Fmt;

import java.util.ArrayList;
import java.util.List;

public class MsgAdapter extends RecyclerView.Adapter<MsgAdapter.VH> {

    public interface OnClick {
        void onMessage(MessageRow row);
    }

    private final List<MessageRow> rows = new ArrayList<>();
    private final OnClick click;
    private boolean showAccount = false;

    public MsgAdapter(OnClick c) {
        this.click = c;
    }

    public void setRows(List<MessageRow> list, boolean showAccount) {
        rows.clear();
        if (list != null) rows.addAll(list);
        this.showAccount = showAccount;
        notifyDataSetChanged();
    }

    public int count() {
        return rows.size();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_message, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        final MessageRow r = rows.get(position);
        h.from.setText(r.displayFrom());
        h.from.setTypeface(null, r.seen ? Typeface.NORMAL : Typeface.BOLD);
        h.subject.setText(r.displaySubject());
        h.subject.setTypeface(null, r.seen ? Typeface.NORMAL : Typeface.BOLD);
        String snip = r.snippet == null ? "" : r.snippet.replace('\n', ' ').trim();
        h.snippet.setText(snip);
        h.snippet.setVisibility(TextUtils.isEmpty(snip) ? View.GONE : View.VISIBLE);
        h.date.setText(Fmt.listDate(r.sentAt));
        h.dot.setVisibility(r.seen ? View.INVISIBLE : View.VISIBLE);
        h.star.setVisibility(r.flagged ? View.VISIBLE : View.GONE);
        h.clip.setVisibility(r.hasAttachments ? View.VISIBLE : View.GONE);
        if (showAccount) {
            h.tag.setVisibility(View.VISIBLE);
            h.tag.setText(r.accountName == null ? "" : r.accountName);
        } else {
            h.tag.setVisibility(View.GONE);
        }
        h.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                click.onMessage(r);
            }
        });
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView from, subject, snippet, date, tag;
        View dot;
        ImageView star, clip;

        VH(View v) {
            super(v);
            from = v.findViewById(R.id.from);
            subject = v.findViewById(R.id.subject);
            snippet = v.findViewById(R.id.snippet);
            date = v.findViewById(R.id.date);
            tag = v.findViewById(R.id.account_tag);
            dot = v.findViewById(R.id.dot);
            star = v.findViewById(R.id.star);
            clip = v.findViewById(R.id.clip);
        }
    }
}
