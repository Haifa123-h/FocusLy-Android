package com.focusly.android.repository;

import android.content.Context;

import com.focusly.android.dao.TaskDao;
import com.focusly.android.database.FocusLyDatabase;
import com.focusly.android.model.Task;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Repository mediating access to {@link TaskDao} on a background executor.
 */
public class TaskRepository {

    private final TaskDao taskDao;
    private final ExecutorService executorService;

    public TaskRepository(Context context) {
        this(FocusLyDatabase.getInstance(context).taskDao());
    }

    public TaskRepository(TaskDao taskDao) {
        this(taskDao, Executors.newSingleThreadExecutor());
    }

    public TaskRepository(TaskDao taskDao, ExecutorService executorService) {
        this.taskDao = taskDao;
        this.executorService = executorService;
    }

    public void insert(Task task) {
        insert(task, null);
    }

    public void insert(Task task, RepositoryCallback<Long> callback) {
        executorService.execute(() -> {
            long id = taskDao.insert(task);
            if (callback != null) {
                callback.onResult(id);
            }
        });
    }

    public void update(Task task) {
        executorService.execute(() -> taskDao.update(task));
    }

    public void delete(Task task) {
        executorService.execute(() -> taskDao.delete(task));
    }

    public void getAllTasks(RepositoryCallback<List<Task>> callback) {
        executorService.execute(() -> {
            List<Task> tasks = taskDao.getAllTasks();
            if (callback != null) {
                callback.onResult(tasks);
            }
        });
    }

    public void getTaskById(int id, RepositoryCallback<Task> callback) {
        executorService.execute(() -> {
            Task task = taskDao.getTaskById(id);
            if (callback != null) {
                callback.onResult(task);
            }
        });
    }

    public void getTasksByUserId(int userId, RepositoryCallback<List<Task>> callback) {
        executorService.execute(() -> {
            List<Task> tasks = taskDao.getTasksByUserId(userId);
            if (callback != null) {
                callback.onResult(tasks);
            }
        });
    }

    public void getTasksByCategoryId(int categoryId, RepositoryCallback<List<Task>> callback) {
        executorService.execute(() -> {
            List<Task> tasks = taskDao.getTasksByCategoryId(categoryId);
            if (callback != null) {
                callback.onResult(tasks);
            }
        });
    }
}
