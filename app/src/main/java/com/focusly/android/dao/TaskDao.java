package com.focusly.android.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.focusly.android.model.Task;

import java.util.List;

/**
 * Data Access Object for Task database operations.
 */
@Dao
public interface TaskDao {

    @Insert
    long insert(Task task);

    @Update
    void update(Task task);

    @Delete
    void delete(Task task);

    @Query("SELECT * FROM tasks ORDER BY due_date ASC")
    List<Task> getAllTasks();

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    Task getTaskById(int id);

    @Query("SELECT * FROM tasks WHERE user_id = :userId ORDER BY due_date ASC")
    List<Task> getTasksByUserId(int userId);

    @Query("SELECT * FROM tasks WHERE category_id = :categoryId ORDER BY due_date ASC")
    List<Task> getTasksByCategoryId(int categoryId);
}
