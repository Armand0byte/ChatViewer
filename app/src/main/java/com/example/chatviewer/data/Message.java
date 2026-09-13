package com.example.chatviewer.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "messages",
        indices = {@Index("chatId"), @Index("isStarred"), @Index("type")}
)
public class Message {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public long chatId;

    // Orden real dentro del archivo exportado (garantiza el orden cronológico
    // aunque no logremos parsear la fecha exacta).
    public int sequence;

    // Texto de fecha/hora tal cual venía en el archivo, para mostrarlo.
    @NonNull
    public String rawTimestamp = "";

    // Fecha en milisegundos, mejor esfuerzo. 0 si no se pudo parsear.
    public long timestampMillis;

    // Puede ser null en mensajes de sistema ("X creó el grupo", etc).
    public String sender;

    @NonNull
    public String text = "";

    @NonNull
    public MessageType type = MessageType.TEXT;

    // Nombre del archivo (sin ruta) dentro de la carpeta de medios del chat.
    public String mediaFileName;

    public boolean isStarred;

    // true si el texto del mensaje contiene un enlace (http/https/www).
    public boolean hasLink;
}
