package com.focusly.android.database;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.focusly.android.dao.CategoryDao;
import com.focusly.android.dao.TaskDao;
import com.focusly.android.dao.UserDao;
import com.focusly.android.model.Category;
import com.focusly.android.model.Task;
import com.focusly.android.model.User;

/**
 * Room database for FocusLy storing users, categories, and tasks.
 */
@Database(
        entities = {User.class, Category.class, Task.class},
        version = 1,
        exportSchema = false
)
public abstract class FocusLyDatabase extends RoomDatabase {

    private static final String DATABASE_NAME = "focusly_db";
    private static volatile FocusLyDatabase instance;

    public abstract UserDao userDao();

    public abstract CategoryDao categoryDao();

    public abstract TaskDao taskDao();

    /**
     * Returns the singleton instance of {@link FocusLyDatabase}.
     *
     * @param context application or activity context
     * @return the shared database instance
     */
    public static FocusLyDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (FocusLyDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                            context.getApplicationContext(),
                            FocusLyDatabase.class,
                            DATABASE_NAME
                    ).build();
                }
            }
        }
        return instance;
    }
}
