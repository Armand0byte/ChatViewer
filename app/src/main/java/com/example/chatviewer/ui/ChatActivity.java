package com.example.chatviewer.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.chatviewer.R;
import com.example.chatviewer.data.AppDatabase;
import com.example.chatviewer.data.Chat;
import com.example.chatviewer.data.Message;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ChatActivity extends AppCompatActivity implements ChatAdapter.Listener {

    public static final String EXTRA_CHAT_ID = "extra_chat_id";
    public static final String EXTRA_JUMP_TO_MESSAGE_ID = "extra_jump_to_message_id";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private AppDatabase db;
    private Chat chat;
    private ChatAdapter adapter;
    private RecyclerView recycler;
    private TextView emptyText;
    private String currentQuery = null;
    private long jumpToMessageId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        db = AppDatabase.getInstance(this);
        long chatId = getIntent().getLongExtra(EXTRA_CHAT_ID, -1);
        jumpToMessageId = getIntent().getLongExtra(EXTRA_JUMP_TO_MESSAGE_ID, -1);

        recycler = findViewById(R.id.recyclerMessages);
        emptyText = findViewById(R.id.emptyText);
        recycler.setLayoutManager(new LinearLayoutManager(this));

        executor.execute(() -> {
            chat = db.chatDao().getById(chatId);
            if (chat == null) {
                finish();
                return;
            }

            adapter = new ChatAdapter(this, new File(chat.mediaFolderPath), chat.myName, this);

            mainHandler.post(() -> {
                setTitle(chat.name);
                recycler.setAdapter(adapter);
                loadMessages();
            });
        });
    }

    private void loadMessages() {
        executor.execute(() -> {
            List<Message> messages = (currentQuery == null || currentQuery.isEmpty())
                    ? db.messageDao().getMessagesForChat(chat.id)
                    : db.messageDao().search(chat.id, currentQuery);

            mainHandler.post(() -> {
                adapter.submitList(messages);
                emptyText.setVisibility(messages.isEmpty() ? android.view.View.VISIBLE : android.view.View.GONE);

                if (jumpToMessageId != -1) {
                    int index = indexOfMessageId(messages, jumpToMessageId);
                    if (index >= 0) {
                        recycler.scrollToPosition(index);
                        adapter.setHighlightedMessage(jumpToMessageId);
                        recycler.postDelayed(adapter::clearHighlight, 1800);
                    }
                    jumpToMessageId = -1; // solo saltamos la primera vez que carga
                } else if (!messages.isEmpty()) {
                    recycler.scrollToPosition(messages.size() - 1);
                }
            });
        });
    }

    private int indexOfMessageId(List<Message> messages, long id) {
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i).id == id) return i;
        }
        return -1;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.chat_menu, menu);

        MenuItem searchItem = menu.findItem(R.id.action_search);
        SearchView searchView = (SearchView) searchItem.getActionView();
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                currentQuery = query;
                loadMessages();
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                currentQuery = newText;
                loadMessages();
                return true;
            }
        });

        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_starred) {
            Intent intent = new Intent(this, StarredActivity.class);
            intent.putExtra(StarredActivity.EXTRA_CHAT_ID, chat.id);
            startActivity(intent);
            return true;
        } else if (id == R.id.action_gallery) {
            Intent intent = new Intent(this, MediaGalleryActivity.class);
            intent.putExtra(MediaGalleryActivity.EXTRA_CHAT_ID, chat.id);
            startActivity(intent);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onToggleStar(Message message) {
        boolean newValue = !message.isStarred;
        executor.execute(() -> {
            db.messageDao().setStarred(message.id, newValue);
            mainHandler.post(this::loadMessages);
        });
    }

    @Override
    public void onMediaClicked(Message message) {
        Intent intent = new Intent(this, FullScreenMediaActivity.class);
        intent.putExtra(FullScreenMediaActivity.EXTRA_MEDIA_PATH,
                new File(chat.mediaFolderPath, message.mediaFileName).getAbsolutePath());
        intent.putExtra(FullScreenMediaActivity.EXTRA_IS_VIDEO,
                message.type == com.example.chatviewer.data.MessageType.VIDEO);
        startActivity(intent);
    }

    @Override
    public void onMessageClicked(Message message) {
        // No se usa en esta pantalla (solo aplica en modo navegación, ej. Destacados).
    }
}
