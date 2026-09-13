package com.example.chatviewer.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.chatviewer.R;
import com.example.chatviewer.data.AppDatabase;
import com.example.chatviewer.data.Chat;
import com.example.chatviewer.data.Message;
import com.example.chatviewer.data.MessageType;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class StarredActivity extends AppCompatActivity implements ChatAdapter.Listener {

    public static final String EXTRA_CHAT_ID = "extra_chat_id";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private AppDatabase db;
    private Chat chat;
    private ChatAdapter adapter;
    private TextView emptyText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat); // reutilizamos el mismo layout

        setTitle(R.string.menu_starred);

        db = AppDatabase.getInstance(this);
        long chatId = getIntent().getLongExtra(EXTRA_CHAT_ID, -1);

        RecyclerView recycler = findViewById(R.id.recyclerMessages);
        emptyText = findViewById(R.id.emptyText);
        emptyText.setText(R.string.no_starred);
        recycler.setLayoutManager(new LinearLayoutManager(this));

        executor.execute(() -> {
            chat = db.chatDao().getById(chatId);
            adapter = new ChatAdapter(this, new File(chat.mediaFolderPath), chat.myName, this, true);

            mainHandler.post(() -> {
                recycler.setAdapter(adapter);
                load();
            });
        });
    }

    private void load() {
        executor.execute(() -> {
            List<Message> messages = db.messageDao().getStarredForChat(chat.id);
            mainHandler.post(() -> {
                adapter.submitList(messages);
                emptyText.setVisibility(messages.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    @Override
    public void onToggleStar(Message message) {
        boolean newValue = !message.isStarred;
        executor.execute(() -> {
            db.messageDao().setStarred(message.id, newValue);
            mainHandler.post(this::load);
        });
    }

    @Override
    public void onMediaClicked(Message message) {
        Intent intent = new Intent(this, FullScreenMediaActivity.class);
        intent.putExtra(FullScreenMediaActivity.EXTRA_MEDIA_PATH,
                new File(chat.mediaFolderPath, message.mediaFileName).getAbsolutePath());
        intent.putExtra(FullScreenMediaActivity.EXTRA_IS_VIDEO,
                message.type == MessageType.VIDEO);
        startActivity(intent);
    }

    @Override
    public void onMessageClicked(Message message) {
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra(ChatActivity.EXTRA_CHAT_ID, chat.id);
        intent.putExtra(ChatActivity.EXTRA_JUMP_TO_MESSAGE_ID, message.id);
        startActivity(intent);
    }
}
