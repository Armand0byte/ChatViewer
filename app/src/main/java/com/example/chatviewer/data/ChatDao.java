package com.example.chatviewer.data;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface ChatDao {

    @Insert
    long insert(Chat chat);

    @Update
    void update(Chat chat);

    @Delete
    void delete(Chat chat);

    @Query("SELECT * FROM chats ORDER BY importedAt DESC")
    List<Chat> getAll();

    @Query("SELECT * FROM chats WHERE id = :chatId LIMIT 1")
    Chat getById(long chatId);
}
