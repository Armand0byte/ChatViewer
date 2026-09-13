package com.example.chatviewer.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.chatviewer.R;
import com.example.chatviewer.data.Message;

import java.util.ArrayList;
import java.util.List;

public class LinkAdapter extends RecyclerView.Adapter<LinkAdapter.VH> {

    public interface Listener {
        void onItemClicked(Message message);

        void onItemLongClicked(Message message);
    }

    private final String myName;
    private final Listener listener;
    private final List<Message> items = new ArrayList<>();

    public LinkAdapter(String myName, Listener listener) {
        this.myName = myName;
        this.listener = listener;
    }

    public void submitList(List<Message> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_link_row, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Message m = items.get(position);
        boolean sentByMe = myName != null && myName.equals(m.sender);

        holder.sender.setText(sentByMe ? "Tú" : (m.sender != null ? m.sender : ""));
        holder.text.setText(m.text);
        holder.meta.setText(m.rawTimestamp);
        holder.starIcon.setVisibility(m.isStarred ? View.VISIBLE : View.GONE);

        holder.itemView.setOnClickListener(v -> listener.onItemClicked(m));
        holder.itemView.setOnLongClickListener(v -> {
            listener.onItemLongClicked(m);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView sender, text, meta;
        ImageView starIcon;

        VH(View v) {
            super(v);
            sender = v.findViewById(R.id.linkSender);
            text = v.findViewById(R.id.linkText);
            meta = v.findViewById(R.id.linkMeta);
            starIcon = v.findViewById(R.id.starIcon);
        }
    }
}
