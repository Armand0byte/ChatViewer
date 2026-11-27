package com.example.chatviewer.ui;

import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.chatviewer.ChatViewerApplication;
import com.example.chatviewer.R;
import com.example.chatviewer.data.AppDatabase;
import com.example.chatviewer.data.Chat;
import com.example.chatviewer.data.Message;
import com.example.chatviewer.parser.ChatParser;
import com.example.chatviewer.parser.ZipExtractor;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private RecyclerView recyclerChats;
    private TextView emptyText;
    private ProgressBar progressImport;
    private ChatListAdapter adapter;
    private AppDatabase db;

    private final ActivityResultLauncher<String> pickZipLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) startImport(uri);
            });

    private long chatIdPendingPhoto = -1;

    private final ActivityResultLauncher<String> pickProfilePhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && chatIdPendingPhoto != -1) {
                    saveProfilePhoto(chatIdPendingPhoto, uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        db = AppDatabase.getInstance(this);

        recyclerChats = findViewById(R.id.recyclerChats);
        emptyText = findViewById(R.id.emptyText);
        progressImport = findViewById(R.id.progressImport);
        View fabImport = findViewById(R.id.fabImport);

        adapter = new ChatListAdapter(new ChatListAdapter.Listener() {
            @Override
            public void onChatClicked(Chat chat) {
                Intent intent = new Intent(MainActivity.this, ChatActivity.class);
                intent.putExtra(ChatActivity.EXTRA_CHAT_ID, chat.id);
                startActivity(intent);
            }

            @Override
            public void onAvatarClicked(Chat chat) {
                chatIdPendingPhoto = chat.id;
                pickProfilePhotoLauncher.launch("image/*");
            }
        });

        recyclerChats.setLayoutManager(new LinearLayoutManager(this));
        recyclerChats.setAdapter(adapter);

        fabImport.setOnClickListener(v -> pickZipLauncher.launch("*/*"));
    }

    @Override
    protected void onResume() {
        super.onResume();
        reloadChats();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        menu.findItem(R.id.action_toggle_theme).setTitle(
                isDarkMode() ? R.string.switch_to_light_mode : R.string.switch_to_dark_mode);
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_toggle_theme) {
            ((ChatViewerApplication) getApplication()).setDarkMode(!isDarkMode());
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private boolean isDarkMode() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    private void reloadChats() {
        executor.execute(() -> {
            List<Chat> chats = db.chatDao().getAll();
            mainHandler.post(() -> {
                adapter.submitList(chats);
                emptyText.setVisibility(chats.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    private void startImport(Uri zipUri) {
        progressImport.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            try {
                File destFolder = new File(getFilesDir(), "chat_" + System.currentTimeMillis());
                ZipExtractor.extract(this, zipUri, destFolder);

                File[] files = destFolder.listFiles();
                if (files == null) throw new IllegalStateException("Carpeta vacía tras descomprimir");

                File chatTxt = findChatTextFile(files);
                if (chatTxt == null) {
                    throw new IllegalStateException("No se encontró el archivo de texto del chat (_chat.txt) dentro del .zip");
                }

                Set<String> mediaFileNames = new HashSet<>();
                for (File f : files) {
                    if (!f.equals(chatTxt)) mediaFileNames.add(f.getName());
                }

                ChatParser.Result result = ChatParser.parse(chatTxt, mediaFileNames);

                if (result.messages.isEmpty()) {
                    throw new IllegalStateException("No se pudo interpretar ningún mensaje del archivo");
                }

                mainHandler.post(() -> {
                    progressImport.setVisibility(View.GONE);
                    askChatNameThenSenderThenSave(destFolder, result);
                });

            } catch (Exception e) {
                mainHandler.post(() -> {
                    progressImport.setVisibility(View.GONE);
                    Toast.makeText(MainActivity.this,
                            "Error al importar: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private File findChatTextFile(File[] files) {
        // Preferimos un archivo que se llame exactamente _chat.txt (formato estándar).
        for (File f : files) {
            if (f.getName().equalsIgnoreCase("_chat.txt")) return f;
        }
        // Si no, cualquier .txt (algunas exportaciones de iOS usan otro nombre).
        for (File f : files) {
            if (f.getName().toLowerCase().endsWith(".txt")) return f;
        }
        return null;
    }

    private void askChatNameThenSenderThenSave(File destFolder, ChatParser.Result result) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("Ej: Familia, Juan Pérez...");

        new AlertDialog.Builder(this)
                .setTitle("Nombre para este chat")
                .setView(input)
                .setCancelable(false)
                .setPositiveButton("Siguiente", (dialog, which) -> {
                    String chatName = input.getText().toString().trim();
                    if (chatName.isEmpty()) chatName = "Chat importado";
                    askWhichSenderIsMe(destFolder, result, chatName);
                })
                .show();
    }

    private void askWhichSenderIsMe(File destFolder, ChatParser.Result result, String chatName) {
        List<String> senders = result.distinctSenders;

        if (senders.isEmpty()) {
            saveChatToDatabase(destFolder, result, chatName, null);
            return;
        }

        String[] options = senders.toArray(new String[0]);

        new AlertDialog.Builder(this)
                .setTitle(R.string.pick_my_name_title)
                .setCancelable(false)
                .setItems(options, (dialog, which) ->
                        saveChatToDatabase(destFolder, result, chatName, options[which]))
                .setNegativeButton("Ninguno", (dialog, which) ->
                        saveChatToDatabase(destFolder, result, chatName, null))
                .show();
    }

    private void saveChatToDatabase(File destFolder, ChatParser.Result result,
                                     String chatName, String myName) {
        progressImport.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            Chat chat = new Chat();
            chat.name = chatName;
            chat.mediaFolderPath = destFolder.getAbsolutePath();
            chat.importedAt = System.currentTimeMillis();
            chat.myName = myName;

            long chatId = db.chatDao().insert(chat);

            for (Message m : result.messages) {
                m.chatId = chatId;
            }
            db.messageDao().insertAll(result.messages);

            mainHandler.post(() -> {
                progressImport.setVisibility(View.GONE);
                Toast.makeText(MainActivity.this,
                        "Chat importado: " + result.messages.size() + " mensajes",
                        Toast.LENGTH_SHORT).show();
                reloadChats();
            });
        });
    }

    private void saveProfilePhoto(long chatId, Uri photoUri) {
        executor.execute(() -> {
            try {
                File photosDir = new File(getFilesDir(), "chat_photos");
                if (!photosDir.exists()) //noinspection ResultOfMethodCallIgnored
                    photosDir.mkdirs();
                File destFile = new File(photosDir, "chat_" + chatId + ".jpg");

                try (InputStream in = getContentResolver().openInputStream(photoUri);
                     OutputStream out = new FileOutputStream(destFile)) {
                    if (in == null) throw new IOException("No se pudo abrir la imagen seleccionada");
                    byte[] buffer = new byte[8192];
                    int len;
                    while ((len = in.read(buffer)) > 0) {
                        out.write(buffer, 0, len);
                    }
                }

                Chat chat = db.chatDao().getById(chatId);
                if (chat != null) {
                    chat.profilePhotoPath = destFile.getAbsolutePath();
                    db.chatDao().update(chat);
                }

                mainHandler.post(this::reloadChats);
            } catch (IOException e) {
                mainHandler.post(() -> Toast.makeText(MainActivity.this,
                        "No se pudo guardar la foto: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }
}
