package com.example.chatviewer.data;

import androidx.room.TypeConverter;

public class Converters {

    @TypeConverter
    public static MessageType toMessageType(String value) {
        if (value == null) return MessageType.TEXT;
        return MessageType.valueOf(value);
    }

    @TypeConverter
    public static String fromMessageType(MessageType type) {
        return type == null ? MessageType.TEXT.name() : type.name();
    }
}
