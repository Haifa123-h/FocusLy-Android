package com.focusly.android.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.focusly.android.dao.CategoryDao;
import com.focusly.android.dao.TaskDao;
import com.focusly.android.dao.UserDao;
import com.focusly.android.model.Category;
import com.focusly.android.model.Task;
import com.focusly.android.model.User;
import com.focusly.android.repository.UserRepository;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
    private static final ExecutorService DATABASE_WRITE_EXECUTOR = Executors.newSingleThreadExecutor();
    private static volatile FocusLyDatabase instance;

    public abstract UserDao userDao();

    public abstract CategoryDao categoryDao();

    public abstract TaskDao taskDao();

    /**
     * Returns the shared single-thread executor used for Room initialization and user operations.
     */
    public static ExecutorService getDatabaseWriteExecutor() {
        return DATABASE_WRITE_EXECUTOR;
    }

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
                    final Context appContext = context.getApplicationContext();
                    instance = Room.databaseBuilder(
                                    appContext,
                                    FocusLyDatabase.class,
                                    DATABASE_NAME
                            )
                            .addCallback(createDatabaseCallback(appContext))
                            .build();
                    // Trigger database creation off the main thread so onCreate seeding runs before first login.
                    DATABASE_WRITE_EXECUTOR.execute(() -> instance.getOpenHelper().getWritableDatabase());
                }
            }
        }
        return instance;
    }

    private static RoomDatabase.Callback createDatabaseCallback(Context appContext) {
        return new RoomDatabase.Callback() {
            @Override
            public void onCreate(@NonNull SupportSQLiteDatabase db) {
                super.onCreate(db);
                DATABASE_WRITE_EXECUTOR.execute(() -> {
                    UserRepository userRepository = new UserRepository(
                            getInstance(appContext).userDao(),
                            DATABASE_WRITE_EXECUTOR
                    );
                    userRepository.seedDefaultAdminSync();
                });
            }
        };
    }
}
