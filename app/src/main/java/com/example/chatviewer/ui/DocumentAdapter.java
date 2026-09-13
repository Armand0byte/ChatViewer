package com.example.chatviewer.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.chatviewer.R;
import com.example.chatviewer.data.Message;
import com.example.chatviewer.util.FileUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class DocumentAdapter extends RecyclerView.Adapter<DocumentAdapter.VH> {

    public interface Listener {
        void onItemClicked(Message message);

        void onItemLongClicked(Message message);
    }

    private final Context context;
    private final File mediaFolder;
    private final Listener listener;
    private final List<Message> items = new ArrayList<>();

    public DocumentAdapter(Context context, File mediaFolder, Listener listener) {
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
                .inflate(R.layout.item_document_row, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Message m = items.get(position);

        if (m.mediaFileName != null) {
            File file = new File(mediaFolder, m.mediaFileName);
            holder.fileName.setText(FileUtils.displayName(m.mediaFileName));
            holder.fileMeta.setText(FileUtils.extensionLabel(m.mediaFileName) + " · "
                    + FileUtils.humanFileSize(file.length()));
        }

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
        TextView fileName, fileMeta;
        ImageView starIcon;

        VH(View v) {
            super(v);
            fileName = v.findViewById(R.id.fileName);
            fileMeta = v.findViewById(R.id.fileMeta);
            starIcon = v.findViewById(R.id.starIcon);
        }
    }
}
