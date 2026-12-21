package com.samgoba.gobamail.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.samgoba.gobamail.R;

import java.util.ArrayList;
import java.util.List;

public class DrawerAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public static final int T_HEADER = 0;
    public static final int T_ROW = 1;

    public static class Item {
        public int type = T_ROW;
        public String title = "";
        public String sub = "";
        public int icon = R.drawable.ic_folder;
        public long accountId = 0;
        public String folder = "";
        public int count = 0;
        public boolean selected = false;
        public boolean accent = false;
    }

    public interface OnPick {
        void onPick(Item it);

        void onLongPick(Item it);
    }

    private final List<Item> items = new ArrayList<>();
    private final OnPick pick;

    public DrawerAdapter(OnPick p) {
        this.pick = p;
    }

    public void setItems(List<Item> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == T_HEADER) {
            return new Head(inf.inflate(R.layout.item_drawer_header, parent, false));
        }
        return new Row(inf.inflate(R.layout.item_drawer_row, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        final Item it = items.get(position);
        if (holder instanceof Head) {
            ((Head) holder).t.setText(it.title);
            return;
        }
        Row r = (Row) holder;
        r.name.setText(it.title);
        r.icon.setImageResource(it.icon);
        if (it.selected) {
            r.name.setTextColor(0xFFFFFFFF);
            r.itemView.setBackgroundColor(0xFF23303F);
        } else {
            r.name.setTextColor(it.accent ? 0xFF3B82F6 : 0xFFE8EDF4);
            r.itemView.setBackgroundColor(0x00000000);
        }
        if (it.count > 0) {
            r.count.setVisibility(View.VISIBLE);
            r.count.setText(String.valueOf(it.count));
        } else {
            r.count.setVisibility(View.GONE);
        }
        r.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pick.onPick(it);
            }
        });
        r.itemView.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                pick.onLongPick(it);
                return true;
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Head extends RecyclerView.ViewHolder {
        TextView t;

        Head(View v) {
            super(v);
            t = v.findViewById(R.id.header_text);
        }
    }

    static class Row extends RecyclerView.ViewHolder {
        TextView name, count;
        ImageView icon;

        Row(View v) {
            super(v);
            name = v.findViewById(R.id.name);
            count = v.findViewById(R.id.count);
            icon = v.findViewById(R.id.icon);
        }
    }
}
