package com.example.chatviewer.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "chats")
public class Chat {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String name = "";

    // Carpeta (dentro del almacenamiento privado de la app) donde quedaron
    // copiadas las fotos/videos/audios de este chat.
    @NonNull
    public String mediaFolderPath = "";

    public long importedAt;

    // Nombre del remitente que corresponde al propio usuario (para alinear
    // los mensajes "míos" a la derecha, como en WhatsApp). Puede ser null
    // si el usuario no lo definió todavía.
    public String myName;

    // Ruta absoluta (almacenamiento privado de la app) a la foto de perfil
    // que el usuario le asignó a este chat. Null si no le puso ninguna.
    public String profilePhotoPath;
}
