package com.focusly.android.repository;

import android.content.Context;

import com.focusly.android.dao.UserDao;
import com.focusly.android.database.FocusLyDatabase;
import com.focusly.android.model.User;
import com.focusly.android.util.PasswordUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Repository mediating access to {@link UserDao} on a background executor.
 */
public class UserRepository {

    public static final String DEFAULT_ADMIN_NAME = "FocusLy Admin";
    public static final String DEFAULT_ADMIN_EMAIL = "admin@focusly.local";
    public static final String DEFAULT_ADMIN_PASSWORD = "Admin123!";

    private final UserDao userDao;
    private final ExecutorService executorService;

    public UserRepository(Context context) {
        this(FocusLyDatabase.getInstance(context).userDao(), FocusLyDatabase.getDatabaseWriteExecutor());
    }

    public UserRepository(UserDao userDao) {
        this(userDao, Executors.newSingleThreadExecutor());
    }

    public UserRepository(UserDao userDao, ExecutorService executorService) {
        this.userDao = userDao;
        this.executorService = executorService;
    }

    /**
     * Result wrapper for registration and login operations.
     */
    public static final class AuthResult {

        public enum ErrorType {
            NONE,
            VALIDATION_ERROR,
            EMAIL_EXISTS,
            INVALID_CREDENTIALS,
            DATABASE_ERROR
        }

        private final boolean success;
        private final User user;
        private final ErrorType errorType;

        private AuthResult(boolean success, User user, ErrorType errorType) {
            this.success = success;
            this.user = user;
            this.errorType = errorType;
        }

        public static AuthResult success(User user) {
            return new AuthResult(true, user, ErrorType.NONE);
        }

        public static AuthResult error(ErrorType errorType) {
            return new AuthResult(false, null, errorType);
        }

        public boolean isSuccess() {
            return success;
        }

        public User getUser() {
            return user;
        }

        public ErrorType getErrorType() {
            return errorType;
        }
    }

    /**
     * Inserts the predefined administrator account if it does not already exist.
     */
    public void seedDefaultAdmin(RepositoryCallback<Boolean> callback) {
        executorService.execute(() -> {
            boolean created = seedDefaultAdminSync();
            if (callback != null) {
                callback.onResult(created);
            }
        });
    }

    /**
     * Synchronously inserts the predefined administrator account when absent.
     * Intended to be invoked only from a background database thread.
     *
     * @return {@code true} if the default admin was inserted, {@code false} if it already existed
     */
    public boolean seedDefaultAdminSync() {
        String normalizedEmail = normalizeEmail(DEFAULT_ADMIN_EMAIL);
        User existing = userDao.getUserByEmail(normalizedEmail);
        if (existing != null) {
            return false;
        }
        String hashedPassword = PasswordUtils.hashPassword(DEFAULT_ADMIN_PASSWORD);
        User admin = new User(DEFAULT_ADMIN_NAME, normalizedEmail, hashedPassword, User.ROLE_ADMIN);
        try {
            return userDao.insert(admin) > 0;
        } catch (RuntimeException e) {
            return userDao.getUserByEmail(normalizedEmail) != null;
        }
    }

    /**
     * Registers a new regular user ({@link User#ROLE_USER}) with a salted PBKDF2 password hash.
     */
    public void registerUser(String fullName, String email, String rawPassword, RepositoryCallback<AuthResult> callback) {
        executorService.execute(() -> {
            AuthResult result;
            if (fullName == null || fullName.trim().isEmpty()
                    || email == null || email.trim().isEmpty()
                    || rawPassword == null || rawPassword.isEmpty()) {
                result = AuthResult.error(AuthResult.ErrorType.VALIDATION_ERROR);
            } else {
                String normalizedEmail = normalizeEmail(email);
                User existing = userDao.getUserByEmail(normalizedEmail);
                if (existing != null) {
                    result = AuthResult.error(AuthResult.ErrorType.EMAIL_EXISTS);
                } else {
                    String hashedPassword = PasswordUtils.hashPassword(rawPassword);
                    User newUser = new User(fullName.trim(), normalizedEmail, hashedPassword, User.ROLE_USER);
                    try {
                        long insertedId = userDao.insert(newUser);
                        if (insertedId > 0) {
                            newUser.setId((int) insertedId);
                            result = AuthResult.success(newUser);
                        } else {
                            result = AuthResult.error(AuthResult.ErrorType.DATABASE_ERROR);
                        }
                    } catch (RuntimeException e) {
                        if (userDao.getUserByEmail(normalizedEmail) != null) {
                            result = AuthResult.error(AuthResult.ErrorType.EMAIL_EXISTS);
                        } else {
                            result = AuthResult.error(AuthResult.ErrorType.DATABASE_ERROR);
                        }
                    }
                }
            }
            if (callback != null) {
                callback.onResult(result);
            }
        });
    }

    /**
     * Authenticates an existing user (admin or regular user) against Room using PBKDF2 verification.
     */
    public void loginUser(String email, String rawPassword, RepositoryCallback<AuthResult> callback) {
        executorService.execute(() -> {
            AuthResult result;
            if (email == null || email.trim().isEmpty() || rawPassword == null || rawPassword.isEmpty()) {
                result = AuthResult.error(AuthResult.ErrorType.INVALID_CREDENTIALS);
            } else {
                String normalizedEmail = normalizeEmail(email);
                User user = userDao.getUserByEmail(normalizedEmail);
                if (user != null && PasswordUtils.verifyPassword(rawPassword, user.getPassword())) {
                    result = AuthResult.success(user);
                } else {
                    result = AuthResult.error(AuthResult.ErrorType.INVALID_CREDENTIALS);
                }
            }
            if (callback != null) {
                callback.onResult(result);
            }
        });
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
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

    /**
     * Fetches all registered users except the user matching {@code excludedUserId},
     * sorted alphabetically by full name.
     */
    public void getRegisteredUsersExcluding(int excludedUserId, RepositoryCallback<List<User>> callback) {
        executorService.execute(() -> {
            List<User> allUsers = userDao.getAllUsers();
            List<User> filteredUsers = new ArrayList<>();
            if (allUsers != null) {
                for (User user : allUsers) {
                    if (user != null && user.getId() != excludedUserId) {
                        filteredUsers.add(user);
                    }
                }
            }
            filteredUsers.sort(Comparator.comparing(
                    user -> user.getFullName() != null ? user.getFullName().trim().toLowerCase(Locale.ROOT) : ""
            ));
            if (callback != null) {
                callback.onResult(filteredUsers);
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
