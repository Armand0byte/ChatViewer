package com.example.chatviewer.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.chatviewer.R;
import com.example.chatviewer.data.AppDatabase;
import com.example.chatviewer.data.Chat;
import com.example.chatviewer.data.Message;
import com.example.chatviewer.data.MessageType;
import com.example.chatviewer.util.FileUtils;
import com.google.android.material.tabs.TabLayout;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MediaGalleryActivity extends AppCompatActivity
        implements MediaGalleryAdapter.Listener, DocumentAdapter.Listener, LinkAdapter.Listener {

    public static final String EXTRA_CHAT_ID = "extra_chat_id";

    private static final int TAB_MEDIA = 0;
    private static final int TAB_DOCUMENTS = 1;
    private static final int TAB_LINKS = 2;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private AppDatabase db;
    private Chat chat;

    private MediaGalleryAdapter mediaAdapter;
    private DocumentAdapter documentAdapter;
    private LinkAdapter linkAdapter;

    private RecyclerView recyclerGallery, recyclerDocuments, recyclerLinks;
    private TextView emptyText;
    private int currentTab = TAB_MEDIA;

    private List<Message> mediaList, documentList, linkList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_media_gallery);
        setTitle(R.string.menu_gallery);

        db = AppDatabase.getInstance(this);
        long chatId = getIntent().getLongExtra(EXTRA_CHAT_ID, -1);

        recyclerGallery = findViewById(R.id.recyclerGallery);
        recyclerDocuments = findViewById(R.id.recyclerDocuments);
        recyclerLinks = findViewById(R.id.recyclerLinks);
        emptyText = findViewById(R.id.emptyText);

        recyclerGallery.setLayoutManager(new GridLayoutManager(this, 3));
        recyclerDocuments.setLayoutManager(new LinearLayoutManager(this));
        recyclerLinks.setLayoutManager(new LinearLayoutManager(this));

        TabLayout tabLayout = findViewById(R.id.tabLayout);
        tabLayout.addTab(tabLayout.newTab().setText("Multimedia"));
        tabLayout.addTab(tabLayout.newTab().setText("Documentos"));
        tabLayout.addTab(tabLayout.newTab().setText("Enlaces"));
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                showTab(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });

        executor.execute(() -> {
            chat = db.chatDao().getById(chatId);
            File mediaFolder = new File(chat.mediaFolderPath);

            mediaAdapter = new MediaGalleryAdapter(this, mediaFolder, this);
            documentAdapter = new DocumentAdapter(this, mediaFolder, this);
            linkAdapter = new LinkAdapter(chat.myName, this);

            mainHandler.post(() -> {
                recyclerGallery.setAdapter(mediaAdapter);
                recyclerDocuments.setAdapter(documentAdapter);
                recyclerLinks.setAdapter(linkAdapter);
                loadAll();
            });
        });
    }

    private void loadAll() {
        executor.execute(() -> {
            mediaList = db.messageDao().getMediaForChat(chat.id);
            documentList = db.messageDao().getDocumentsForChat(chat.id);
            linkList = db.messageDao().getLinksForChat(chat.id);

            mainHandler.post(() -> {
                mediaAdapter.submitList(mediaList);
                documentAdapter.submitList(documentList);
                linkAdapter.submitList(linkList);
                showTab(currentTab);
            });
        });
    }

    private void showTab(int position) {
        currentTab = position;
        recyclerGallery.setVisibility(position == TAB_MEDIA ? View.VISIBLE : View.GONE);
        recyclerDocuments.setVisibility(position == TAB_DOCUMENTS ? View.VISIBLE : View.GONE);
        recyclerLinks.setVisibility(position == TAB_LINKS ? View.VISIBLE : View.GONE);

        boolean isEmpty;
        String emptyMessage;
        switch (position) {
            case TAB_DOCUMENTS:
                isEmpty = documentList == null || documentList.isEmpty();
                emptyMessage = "Este chat no tiene documentos.";
                break;
            case TAB_LINKS:
                isEmpty = linkList == null || linkList.isEmpty();
                emptyMessage = "Este chat no tiene enlaces.";
                break;
            default:
                isEmpty = mediaList == null || mediaList.isEmpty();
                emptyMessage = getString(R.string.no_media);
        }
        emptyText.setText(emptyMessage);
        emptyText.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
    }

    // NOTA: MediaGalleryAdapter.Listener, DocumentAdapter.Listener y
    // LinkAdapter.Listener declaran los mismos nombres de método
    // (onItemClicked/onItemLongClicked), así que una sola implementación
    // sirve para las tres pestañas. Por eso decidimos qué hacer según el
    // tipo real del mensaje en vez de tener un método por pestaña.

    @Override
    public void onItemClicked(Message message) {
        if (message.type == MessageType.IMAGE || message.type == MessageType.VIDEO) {
            Intent intent = new Intent(this, FullScreenMediaActivity.class);
            intent.putExtra(FullScreenMediaActivity.EXTRA_MEDIA_PATH,
                    new File(chat.mediaFolderPath, message.mediaFileName).getAbsolutePath());
            intent.putExtra(FullScreenMediaActivity.EXTRA_IS_VIDEO,
                    message.type == MessageType.VIDEO);
            startActivity(intent);
        } else if (message.type == MessageType.DOCUMENT && message.mediaFileName != null) {
            FileUtils.openDocument(this, new File(chat.mediaFolderPath, message.mediaFileName));
        } else if (message.hasLink) {
            FileUtils.openLink(this, FileUtils.firstUrl(message.text));
        }
    }

    @Override
    public void onItemLongClicked(Message message) {
        toggleStar(message);
    }

    private void toggleStar(Message message) {
        boolean newValue = !message.isStarred;
        executor.execute(() -> {
            db.messageDao().setStarred(message.id, newValue);
            mainHandler.post(this::loadAll);
        });
    }
}
