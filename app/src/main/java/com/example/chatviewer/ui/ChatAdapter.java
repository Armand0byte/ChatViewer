package com.example.chatviewer.ui;

import android.content.Context;
import android.media.MediaPlayer;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.chatviewer.R;
import com.example.chatviewer.data.Message;
import com.example.chatviewer.data.MessageType;
import com.example.chatviewer.util.FileUtils;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface Listener {
        void onToggleStar(Message message);

        void onMediaClicked(Message message);

        // Se usa cuando el adapter está en "modo navegación" (ver
        // navigationMode más abajo): tocar cualquier mensaje/foto/video/audio
        // dispara esto en vez de abrir el visor de pantalla completa. Se usa
        // desde la pantalla de Destacados para saltar al mensaje exacto
        // dentro del chat completo.
        void onMessageClicked(Message message);
    }

    private static final int TYPE_TEXT = 1;
    private static final int TYPE_IMAGE = 2;
    private static final int TYPE_VIDEO = 3;
    private static final int TYPE_AUDIO = 4;
    private static final int TYPE_SYSTEM = 5;
    private static final int TYPE_DOCUMENT = 6;

    private final Context context;
    private final File mediaFolder;
    private final String myName;
    private final Listener listener;
    private final boolean navigationMode;
    private final List<Message> messages = new ArrayList<>();
    private long highlightedMessageId = -1;

    public ChatAdapter(Context context, File mediaFolder, String myName, Listener listener) {
        this(context, mediaFolder, myName, listener, false);
    }

    public ChatAdapter(Context context, File mediaFolder, String myName, Listener listener,
                        boolean navigationMode) {
        this.context = context;
        this.mediaFolder = mediaFolder;
        this.myName = myName;
        this.listener = listener;
        this.navigationMode = navigationMode;
    }

    /** Resalta momentáneamente el mensaje indicado (usado al "saltar" desde Destacados). */
    public void setHighlightedMessage(long messageId) {
        this.highlightedMessageId = messageId;
        notifyDataSetChanged();
    }

    public void clearHighlight() {
        this.highlightedMessageId = -1;
        notifyDataSetChanged();
    }

    public void submitList(List<Message> newMessages) {
        messages.clear();
        messages.addAll(newMessages);
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        MessageType type = messages.get(position).type;
        switch (type) {
            case IMAGE:
                return TYPE_IMAGE;
            case VIDEO:
                return TYPE_VIDEO;
            case AUDIO:
                return TYPE_AUDIO;
            case SYSTEM:
                return TYPE_SYSTEM;
            case DOCUMENT:
                return TYPE_DOCUMENT;
            default:
                return TYPE_TEXT;
        }
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        switch (viewType) {
            case TYPE_IMAGE:
                return new ImageVH(inflater.inflate(R.layout.item_message_image, parent, false));
            case TYPE_VIDEO:
                return new VideoVH(inflater.inflate(R.layout.item_message_video, parent, false));
            case TYPE_AUDIO:
                return new AudioVH(inflater.inflate(R.layout.item_message_audio, parent, false));
            case TYPE_SYSTEM:
                return new SystemVH(inflater.inflate(R.layout.item_message_system, parent, false));
            case TYPE_DOCUMENT:
                return new DocumentVH(inflater.inflate(R.layout.item_message_document, parent, false));
            default:
                return new TextVH(inflater.inflate(R.layout.item_message_text, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Message m = messages.get(position);
        boolean sentByMe = myName != null && myName.equals(m.sender);

        if (holder instanceof TextVH) {
            bindText((TextVH) holder, m, sentByMe);
        } else if (holder instanceof ImageVH) {
            bindImage((ImageVH) holder, m, sentByMe);
        } else if (holder instanceof VideoVH) {
            bindVideo((VideoVH) holder, m, sentByMe);
        } else if (holder instanceof AudioVH) {
            bindAudio((AudioVH) holder, m, sentByMe);
        } else if (holder instanceof SystemVH) {
            ((SystemVH) holder).text.setText(m.text);
        } else if (holder instanceof DocumentVH) {
            bindDocument((DocumentVH) holder, m, sentByMe);
        }
    }

    private void alignBubble(View bubbleContainer, boolean sentByMe) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) bubbleContainer.getLayoutParams();
        lp.gravity = sentByMe ? Gravity.END : Gravity.START;
        bubbleContainer.setLayoutParams(lp);
        bubbleContainer.setBackgroundResource(
                sentByMe ? R.drawable.bubble_sent : R.drawable.bubble_received);
    }

    private void applyHighlight(View bubbleContainer, Message m) {
        if (m.id == highlightedMessageId) {
            bubbleContainer.setBackgroundResource(R.drawable.bubble_highlight);
        }
    }

    private void setupSenderAndStar(View senderView, View starView, Message m, boolean sentByMe) {
        TextView sender = (TextView) senderView;
        if (!sentByMe && m.sender != null) {
            sender.setText(m.sender);
            sender.setVisibility(View.VISIBLE);
        } else {
            sender.setVisibility(View.GONE);
        }
        starView.setVisibility(m.isStarred ? View.VISIBLE : View.GONE);
    }

    private void bindText(TextVH h, Message m, boolean sentByMe) {
        alignBubble(h.bubbleContainer, sentByMe);
        applyHighlight(h.bubbleContainer, m);
        setupSenderAndStar(h.senderName, h.starIcon, m, sentByMe);
        h.text.setText(m.text);
        h.timestamp.setText(m.rawTimestamp);
        h.itemView.setOnLongClickListener(v -> {
            listener.onToggleStar(m);
            return true;
        });
        h.itemView.setOnClickListener(navigationMode ? v -> listener.onMessageClicked(m) : null);
    }

    private void bindImage(ImageVH h, Message m, boolean sentByMe) {
        alignBubble(h.bubbleContainer, sentByMe);
        applyHighlight(h.bubbleContainer, m);
        setupSenderAndStar(h.senderName, h.starIcon, m, sentByMe);
        h.timestamp.setText(m.rawTimestamp);
        bindCaption(h.caption, m);

        if (m.mediaFileName != null) {
            File file = new File(mediaFolder, m.mediaFileName);
            Glide.with(context).load(file).centerCrop().into(h.thumb);
        }

        h.itemView.setOnClickListener(v -> {
            if (navigationMode) {
                listener.onMessageClicked(m);
            } else {
                listener.onMediaClicked(m);
            }
        });
        h.itemView.setOnLongClickListener(v -> {
            listener.onToggleStar(m);
            return true;
        });
    }

    private void bindCaption(TextView captionView, Message m) {
        if (m.text != null && !m.text.trim().isEmpty()) {
            captionView.setText(m.text);
            captionView.setVisibility(View.VISIBLE);
        } else {
            captionView.setVisibility(View.GONE);
        }
    }

    private void bindVideo(VideoVH h, Message m, boolean sentByMe) {
        alignBubble(h.bubbleContainer, sentByMe);
        applyHighlight(h.bubbleContainer, m);
        setupSenderAndStar(h.senderName, h.starIcon, m, sentByMe);
        h.timestamp.setText(m.rawTimestamp);
        bindCaption(h.caption, m);

        if (m.mediaFileName != null) {
            File file = new File(mediaFolder, m.mediaFileName);
            Glide.with(context).load(file).centerCrop().into(h.thumb);
        }

        h.itemView.setOnClickListener(v -> {
            if (navigationMode) {
                listener.onMessageClicked(m);
            } else {
                listener.onMediaClicked(m);
            }
        });
        h.itemView.setOnLongClickListener(v -> {
            listener.onToggleStar(m);
            return true;
        });
    }

    private void bindAudio(AudioVH h, Message m, boolean sentByMe) {
        alignBubble(h.bubbleContainer, sentByMe);
        applyHighlight(h.bubbleContainer, m);
        setupSenderAndStar(h.senderName, h.starIcon, m, sentByMe);
        h.timestamp.setText(m.rawTimestamp);

        h.releasePlayer();

        h.playButton.setImageResource(android.R.drawable.ic_media_play);
        h.seekBar.setProgress(0);

        h.playButton.setOnClickListener(v -> {
            if (m.mediaFileName == null) return;
            File file = new File(mediaFolder, m.mediaFileName);

            if (h.mediaPlayer == null) {
                try {
                    h.mediaPlayer = new MediaPlayer();
                    h.mediaPlayer.setDataSource(file.getAbsolutePath());
                    h.mediaPlayer.prepare();
                    h.seekBar.setMax(h.mediaPlayer.getDuration());
                    h.mediaPlayer.setOnCompletionListener(mp -> {
                        h.playButton.setImageResource(android.R.drawable.ic_media_play);
                        h.stopProgressUpdates();
                        h.seekBar.setProgress(0);
                    });
                } catch (IOException e) {
                    return;
                }
            }

            if (h.mediaPlayer.isPlaying()) {
                h.mediaPlayer.pause();
                h.playButton.setImageResource(android.R.drawable.ic_media_play);
                h.stopProgressUpdates();
            } else {
                h.mediaPlayer.start();
                h.playButton.setImageResource(android.R.drawable.ic_media_pause);
                h.startProgressUpdates();
            }
        });

        h.itemView.setOnLongClickListener(v -> {
            listener.onToggleStar(m);
            return true;
        });
        h.itemView.setOnClickListener(navigationMode ? v -> listener.onMessageClicked(m) : null);
    }

    private void bindDocument(DocumentVH h, Message m, boolean sentByMe) {
        alignBubble(h.bubbleContainer, sentByMe);
        applyHighlight(h.bubbleContainer, m);
        setupSenderAndStar(h.senderName, h.starIcon, m, sentByMe);
        h.timestamp.setText(m.rawTimestamp);
        bindCaption(h.caption, m);

        if (m.mediaFileName != null) {
            File file = new File(mediaFolder, m.mediaFileName);
            h.fileName.setText(FileUtils.displayName(m.mediaFileName));
            h.fileMeta.setText(FileUtils.extensionLabel(m.mediaFileName) + " · " + FileUtils.humanFileSize(file.length()));
        }

        h.itemView.setOnClickListener(v -> {
            if (navigationMode) {
                listener.onMessageClicked(m);
            } else if (m.mediaFileName != null) {
                FileUtils.openDocument(context, new File(mediaFolder, m.mediaFileName));
            }
        });
        h.itemView.setOnLongClickListener(v -> {
            listener.onToggleStar(m);
            return true;
        });
    }

    @Override
    public void onViewRecycled(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewRecycled(holder);
        if (holder instanceof AudioVH) {
            ((AudioVH) holder).releasePlayer();
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    // ---- ViewHolders ----

    static class TextVH extends RecyclerView.ViewHolder {
        View bubbleContainer;
        TextView senderName, text, timestamp;
        ImageView starIcon;

        TextVH(View v) {
            super(v);
            bubbleContainer = v.findViewById(R.id.bubbleContainer);
            senderName = v.findViewById(R.id.senderName);
            text = v.findViewById(R.id.messageText);
            timestamp = v.findViewById(R.id.timestamp);
            starIcon = v.findViewById(R.id.starIcon);
        }
    }

    static class ImageVH extends RecyclerView.ViewHolder {
        View bubbleContainer;
        TextView senderName, timestamp, caption;
        ImageView thumb, starIcon;

        ImageVH(View v) {
            super(v);
            bubbleContainer = v.findViewById(R.id.bubbleContainer);
            senderName = v.findViewById(R.id.senderName);
            thumb = v.findViewById(R.id.imageThumb);
            timestamp = v.findViewById(R.id.timestamp);
            starIcon = v.findViewById(R.id.starIcon);
            caption = v.findViewById(R.id.captionText);
        }
    }

    static class VideoVH extends RecyclerView.ViewHolder {
        View bubbleContainer;
        TextView senderName, timestamp, caption;
        ImageView thumb, starIcon;

        VideoVH(View v) {
            super(v);
            bubbleContainer = v.findViewById(R.id.bubbleContainer);
            senderName = v.findViewById(R.id.senderName);
            thumb = v.findViewById(R.id.videoThumb);
            timestamp = v.findViewById(R.id.timestamp);
            starIcon = v.findViewById(R.id.starIcon);
            caption = v.findViewById(R.id.captionText);
        }
    }

    static class AudioVH extends RecyclerView.ViewHolder {
        View bubbleContainer;
        TextView senderName, timestamp;
        ImageButton playButton;
        SeekBar seekBar;
        ImageView starIcon;
        MediaPlayer mediaPlayer;
        android.os.Handler progressHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        Runnable progressRunnable;

        AudioVH(View v) {
            super(v);
            bubbleContainer = v.findViewById(R.id.bubbleContainer);
            senderName = v.findViewById(R.id.senderName);
            playButton = v.findViewById(R.id.playButton);
            seekBar = v.findViewById(R.id.audioSeek);
            timestamp = v.findViewById(R.id.timestamp);
            starIcon = v.findViewById(R.id.starIcon);
        }

        void startProgressUpdates() {
            progressRunnable = new Runnable() {
                @Override
                public void run() {
                    if (mediaPlayer != null) {
                        try {
                            seekBar.setProgress(mediaPlayer.getCurrentPosition());
                        } catch (IllegalStateException ignored) {
                        }
                    }
                    progressHandler.postDelayed(this, 250);
                }
            };
            progressHandler.post(progressRunnable);
        }

        void stopProgressUpdates() {
            if (progressRunnable != null) progressHandler.removeCallbacks(progressRunnable);
        }

        void releasePlayer() {
            stopProgressUpdates();
            if (mediaPlayer != null) {
                try {
                    mediaPlayer.release();
                } catch (Exception ignored) {
                }
                mediaPlayer = null;
            }
        }
    }

    static class SystemVH extends RecyclerView.ViewHolder {
        TextView text;

        SystemVH(View v) {
            super(v);
            text = v.findViewById(R.id.systemText);
        }
    }

    static class DocumentVH extends RecyclerView.ViewHolder {
        View bubbleContainer;
        TextView senderName, timestamp, caption, fileName, fileMeta;
        ImageView starIcon;

        DocumentVH(View v) {
            super(v);
            bubbleContainer = v.findViewById(R.id.bubbleContainer);
            senderName = v.findViewById(R.id.senderName);
            fileName = v.findViewById(R.id.fileName);
            fileMeta = v.findViewById(R.id.fileMeta);
            timestamp = v.findViewById(R.id.timestamp);
            starIcon = v.findViewById(R.id.starIcon);
            caption = v.findViewById(R.id.captionText);
        }
    }
}
