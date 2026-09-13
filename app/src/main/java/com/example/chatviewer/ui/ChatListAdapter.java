package com.example.chatviewer.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CircleCrop;
import com.example.chatviewer.R;
import com.example.chatviewer.data.Chat;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ChatListAdapter extends RecyclerView.Adapter<ChatListAdapter.VH> {

    public interface Listener {
        void onChatClicked(Chat chat);

        void onAvatarClicked(Chat chat);
    }

    private final List<Chat> chats = new ArrayList<>();
    private final Listener listener;
    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault());

    public ChatListAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<Chat> newChats) {
        chats.clear();
        chats.addAll(newChats);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_chat, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Chat chat = chats.get(position);
        holder.name.setText(chat.name);
        holder.meta.setText(dateFormat.format(chat.importedAt));
        holder.itemView.setOnClickListener(v -> listener.onChatClicked(chat));
        holder.avatar.setOnClickListener(v -> listener.onAvatarClicked(chat));

        if (chat.profilePhotoPath != null) {
            Glide.with(holder.avatar.getContext())
                    .load(new File(chat.profilePhotoPath))
                    .transform(new CircleCrop())
                    .into(holder.avatar);
        } else {
            holder.avatar.setImageResource(android.R.drawable.ic_menu_myplaces);
        }
    }

    @Override
    public int getItemCount() {
        return chats.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView name, meta;
        android.widget.ImageView avatar;

        VH(View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.chatName);
            meta = itemView.findViewById(R.id.chatMeta);
            avatar = itemView.findViewById(R.id.chatAvatar);
        }
    }
}
