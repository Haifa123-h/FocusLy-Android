package com.focusly.android.repository;

import android.content.Context;

import com.focusly.android.dao.UserDao;
import com.focusly.android.database.FocusLyDatabase;
import com.focusly.android.model.User;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Repository mediating access to {@link UserDao} on a background executor.
 */
public class UserRepository {

    private final UserDao userDao;
    private final ExecutorService executorService;

    public UserRepository(Context context) {
        this(FocusLyDatabase.getInstance(context).userDao());
    }

    public UserRepository(UserDao userDao) {
        this(userDao, Executors.newSingleThreadExecutor());
    }

    public UserRepository(UserDao userDao, ExecutorService executorService) {
        this.userDao = userDao;
        this.executorService = executorService;
    }

    public void insert(User user) {
        insert(user, null);
    }

    public void insert(User user, RepositoryCallback<Long> callback) {
        executorService.execute(() -> {
            long id = userDao.insert(user);
            if (callback != null) {
                callback.onResult(id);
            }
        });
    }

    public void update(User user) {
        executorService.execute(() -> userDao.update(user));
    }

    public void delete(User user) {
        executorService.execute(() -> userDao.delete(user));
    }

    public void getAllUsers(RepositoryCallback<List<User>> callback) {
        executorService.execute(() -> {
            List<User> users = userDao.getAllUsers();
            if (callback != null) {
                callback.onResult(users);
            }
        });
    }

    public void getUserById(int id, RepositoryCallback<User> callback) {
        executorService.execute(() -> {
            User user = userDao.getUserById(id);
            if (callback != null) {
                callback.onResult(user);
            }
        });
    }

    public void getUserByEmail(String email, RepositoryCallback<User> callback) {
        executorService.execute(() -> {
            User user = userDao.getUserByEmail(email);
            if (callback != null) {
                callback.onResult(user);
            }
        });
    }
}
