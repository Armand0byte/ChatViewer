package com.example.chatviewer.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.chatviewer.R;
import com.example.chatviewer.data.Message;
import com.example.chatviewer.data.MessageType;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class MediaGalleryAdapter extends RecyclerView.Adapter<MediaGalleryAdapter.VH> {

    public interface Listener {
        void onItemClicked(Message message);

        void onItemLongClicked(Message message);
    }

    private final Context context;
    private final File mediaFolder;
    private final Listener listener;
    private final List<Message> items = new ArrayList<>();

    public MediaGalleryAdapter(Context context, File mediaFolder, Listener listener) {
        this.context = context;
        this.mediaFolder = mediaFolder;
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
                .inflate(R.layout.item_media_grid, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Message m = items.get(position);

        if (m.mediaFileName != null) {
            File file = new File(mediaFolder, m.mediaFileName);
            Glide.with(context).load(file).centerCrop().into(holder.image);
        }

        holder.playOverlay.setVisibility(m.type == MessageType.VIDEO ? View.VISIBLE : View.GONE);
        holder.starOverlay.setVisibility(m.isStarred ? View.VISIBLE : View.GONE);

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
        ImageView image, playOverlay, starOverlay;

        VH(View v) {
            super(v);
            image = v.findViewById(R.id.gridImage);
            playOverlay = v.findViewById(R.id.playOverlay);
            starOverlay = v.findViewById(R.id.starOverlay);
        }
    }
}
