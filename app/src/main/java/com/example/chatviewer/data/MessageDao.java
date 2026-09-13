package com.example.chatviewer.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface MessageDao {

    @Insert
    void insertAll(List<Message> messages);

    @Update
    void update(Message message);

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY sequence ASC")
    List<Message> getMessagesForChat(long chatId);

    @Query("SELECT * FROM messages WHERE chatId = :chatId AND isStarred = 1 ORDER BY sequence ASC")
    List<Message> getStarredForChat(long chatId);

    @Query("SELECT * FROM messages WHERE chatId = :chatId AND type IN ('IMAGE','VIDEO') ORDER BY sequence ASC")
    List<Message> getMediaForChat(long chatId);

    @Query("SELECT * FROM messages WHERE chatId = :chatId AND type = 'DOCUMENT' ORDER BY sequence ASC")
    List<Message> getDocumentsForChat(long chatId);

    @Query("SELECT * FROM messages WHERE chatId = :chatId AND hasLink = 1 ORDER BY sequence ASC")
    List<Message> getLinksForChat(long chatId);

    @Query("SELECT * FROM messages WHERE chatId = :chatId AND type = 'AUDIO' ORDER BY sequence ASC")
    List<Message> getAudioForChat(long chatId);

    @Query("SELECT * FROM messages WHERE chatId = :chatId AND text LIKE '%' || :query || '%' ORDER BY sequence ASC")
    List<Message> search(long chatId, String query);

    @Query("UPDATE messages SET isStarred = :starred WHERE id = :messageId")
    void setStarred(long messageId, boolean starred);
}
