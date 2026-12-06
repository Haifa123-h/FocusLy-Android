package com.focusly.android;

import android.content.SharedPreferences;

import com.focusly.android.dao.UserDao;
import com.focusly.android.model.User;
import com.focusly.android.repository.UserRepository;
import com.focusly.android.util.AuthNavigator;
import com.focusly.android.util.PasswordUtils;
import com.focusly.android.util.SessionManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests verifying Phase 2 authentication requirements:
 * PBKDF2 password hashing, default admin seeding, registration, login,
 * duplicate email rejection, role routing, and session lifecycle.
 */
public class Phase2AuthenticationTest {

    private InMemoryUserDao userDao;
    private ExecutorService executorService;
    private UserRepository userRepository;

    @Before
    public void setUp() {
        userDao = new InMemoryUserDao();
        executorService = Executors.newSingleThreadExecutor();
        userRepository = new UserRepository(userDao, executorService);
    }

    @After
    public void tearDown() {
        executorService.shutdownNow();
    }

    @Test
    public void passwordUtils_usesSaltedPbkdf2AndVerifiesCorrectly() {
        String hash1 = PasswordUtils.hashPassword("Secret123!");
        String hash2 = PasswordUtils.hashPassword("Secret123!");

        assertNotNull(hash1);
        assertNotEquals("Secret123!", hash1);
        assertNotEquals("Unique random salt must produce distinct hashes", hash1, hash2);
        assertEquals(3, hash1.split(":").length);

        assertTrue(PasswordUtils.verifyPassword("Secret123!", hash1));
        assertTrue(PasswordUtils.verifyPassword("Secret123!", hash2));
        assertFalse(PasswordUtils.verifyPassword("WrongPass!", hash1));
        assertFalse(PasswordUtils.verifyPassword("", hash1));
        assertFalse(PasswordUtils.verifyPassword("Secret123!", "malformed-hash"));
    }

    @Test
    public void defaultAdmin_isCreatedOnceAndCanAuthenticate() throws Exception {
        AtomicBoolean firstSeed = new AtomicBoolean(false);
        CountDownLatch firstLatch = new CountDownLatch(1);
        userRepository.seedDefaultAdmin(created -> {
            firstSeed.set(created);
            firstLatch.countDown();
        });
        assertTrue(firstLatch.await(5, TimeUnit.SECONDS));
        assertTrue(firstSeed.get());

        // Seeding again must not create a duplicate admin account
        AtomicBoolean secondSeed = new AtomicBoolean(true);
        CountDownLatch secondLatch = new CountDownLatch(1);
        userRepository.seedDefaultAdmin(created -> {
            secondSeed.set(created);
            secondLatch.countDown();
        });
        assertTrue(secondLatch.await(5, TimeUnit.SECONDS));
        assertFalse(secondSeed.get());
        assertEquals(1, userDao.getAllUsers().size());

        User seededAdmin = userDao.getUserByEmail(UserRepository.DEFAULT_ADMIN_EMAIL);
        assertNotNull(seededAdmin);
        assertEquals(User.ROLE_ADMIN, seededAdmin.getRole());
        assertNotEquals(UserRepository.DEFAULT_ADMIN_PASSWORD, seededAdmin.getPassword());

        // Admin can log in with predefined credentials
        AtomicReference<UserRepository.AuthResult> loginResult = new AtomicReference<>();
        CountDownLatch loginLatch = new CountDownLatch(1);
        userRepository.loginUser(
                UserRepository.DEFAULT_ADMIN_EMAIL,
                UserRepository.DEFAULT_ADMIN_PASSWORD,
                result -> {
                    loginResult.set(result);
                    loginLatch.countDown();
                }
        );
        assertTrue(loginLatch.await(5, TimeUnit.SECONDS));
        assertTrue(loginResult.get().isSuccess());
        assertEquals(User.ROLE_ADMIN, loginResult.get().getUser().getRole());
    }

    @Test
    public void registration_assignsUserRoleRejectsDuplicatesAndAllowsLogin() throws Exception {
        // 1. Register new user
        AtomicReference<UserRepository.AuthResult> regResult = new AtomicReference<>();
        CountDownLatch regLatch = new CountDownLatch(1);
        userRepository.registerUser("Alex Rivera", "Alex@FocusLy.app", "Focus2026!", result -> {
            regResult.set(result);
            regLatch.countDown();
        });
        assertTrue(regLatch.await(5, TimeUnit.SECONDS));
        assertTrue(regResult.get().isSuccess());

        User registeredUser = regResult.get().getUser();
        assertNotNull(registeredUser);
        assertEquals(User.ROLE_USER, registeredUser.getRole());
        assertEquals("alex@focusly.app", registeredUser.getEmail());
        assertNotEquals("Focus2026!", registeredUser.getPassword());

        // 2. Duplicate email (including different case) must be rejected
        AtomicReference<UserRepository.AuthResult> dupResult = new AtomicReference<>();
        CountDownLatch dupLatch = new CountDownLatch(1);
        userRepository.registerUser("Another User", "alex@focusly.app", "OtherPass1!", result -> {
            dupResult.set(result);
            dupLatch.countDown();
        });
        assertTrue(dupLatch.await(5, TimeUnit.SECONDS));
        assertFalse(dupResult.get().isSuccess());
        assertEquals(UserRepository.AuthResult.ErrorType.EMAIL_EXISTS, dupResult.get().getErrorType());

        // 3. Valid user can log in
        AtomicReference<UserRepository.AuthResult> validLogin = new AtomicReference<>();
        CountDownLatch validLatch = new CountDownLatch(1);
        userRepository.loginUser("alex@focusly.app", "Focus2026!", result -> {
            validLogin.set(result);
            validLatch.countDown();
        });
        assertTrue(validLatch.await(5, TimeUnit.SECONDS));
        assertTrue(validLogin.get().isSuccess());
        assertEquals(User.ROLE_USER, validLogin.get().getUser().getRole());

        // 4. Invalid password must be rejected
        AtomicReference<UserRepository.AuthResult> badLogin = new AtomicReference<>();
        CountDownLatch badLatch = new CountDownLatch(1);
        userRepository.loginUser("alex@focusly.app", "WrongPassword", result -> {
            badLogin.set(result);
            badLatch.countDown();
        });
        assertTrue(badLatch.await(5, TimeUnit.SECONDS));
        assertFalse(badLogin.get().isSuccess());
        assertEquals(UserRepository.AuthResult.ErrorType.INVALID_CREDENTIALS, badLogin.get().getErrorType());
    }

    @Test
    public void roleRouting_routesAdminAndRegularUsersCorrectly() {
        assertEquals(AdminLandingActivity.class, AuthNavigator.getTargetActivityForRole(User.ROLE_ADMIN));
        assertEquals(UserLandingActivity.class, AuthNavigator.getTargetActivityForRole(User.ROLE_USER));
        assertEquals(UserLandingActivity.class, AuthNavigator.getTargetActivityForRole(null));
    }

    @Test
    public void sessionManager_persistsAndClearsSessionWithoutPassword() {
        InMemorySharedPreferences prefs = new InMemorySharedPreferences();
        SessionManager sessionManager = new SessionManager(prefs);

        assertFalse(sessionManager.isLoggedIn());
        assertEquals(-1, sessionManager.getUserId());
        assertNull(sessionManager.getUserRole());

        sessionManager.saveSession(42, User.ROLE_ADMIN);
        assertTrue(sessionManager.isLoggedIn());
        assertEquals(42, sessionManager.getUserId());
        assertEquals(User.ROLE_ADMIN, sessionManager.getUserRole());
        assertFalse(prefs.contains("password"));

        sessionManager.clearSession();
        assertFalse(sessionManager.isLoggedIn());
        assertEquals(-1, sessionManager.getUserId());
        assertNull(sessionManager.getUserRole());
    }

    private static class InMemoryUserDao implements UserDao {
        private final List<User> store = new ArrayList<>();
        private int nextId = 1;

        @Override
        public long insert(User user) {
            if (getUserByEmail(user.getEmail()) != null) {
                throw new RuntimeException("UNIQUE constraint failed: users.email");
            }
            user.setId(nextId++);
            store.add(user);
            return user.getId();
        }

        @Override
        public void update(User user) {
            for (int i = 0; i < store.size(); i++) {
                if (store.get(i).getId() == user.getId()) {
                    store.set(i, user);
                    return;
                }
            }
        }

        @Override
        public void delete(User user) {
            store.removeIf(item -> item.getId() == user.getId());
        }

        @Override
        public List<User> getAllUsers() {
            return new ArrayList<>(store);
        }

        @Override
        public User getUserById(int id) {
            for (User user : store) {
                if (user.getId() == id) {
                    return user;
                }
            }
            return null;
        }

        @Override
        public User getUserByEmail(String email) {
            for (User user : store) {
                if (email != null && email.equals(user.getEmail())) {
                    return user;
                }
            }
            return null;
        }
    }

    private static class InMemorySharedPreferences implements SharedPreferences {
        private final Map<String, Object> data = new HashMap<>();

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<>(data);
        }

        @Override
        public String getString(String key, String defValue) {
            Object value = data.get(key);
            return value instanceof String ? (String) value : defValue;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Set<String> getStringSet(String key, Set<String> defValues) {
            Object value = data.get(key);
            return value instanceof Set ? new HashSet<>((Set<String>) value) : defValues;
        }

        @Override
        public int getInt(String key, int defValue) {
            Object value = data.get(key);
            return value instanceof Integer ? (Integer) value : defValue;
        }

        @Override
        public long getLong(String key, long defValue) {
            Object value = data.get(key);
            return value instanceof Long ? (Long) value : defValue;
        }

        @Override
        public float getFloat(String key, float defValue) {
            Object value = data.get(key);
            return value instanceof Float ? (Float) value : defValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            Object value = data.get(key);
            return value instanceof Boolean ? (Boolean) value : defValue;
        }

        @Override
        public boolean contains(String key) {
            return data.containsKey(key);
        }

        @Override
        public Editor edit() {
            return new Editor() {
                private final Map<String, Object> pending = new HashMap<>();
                private boolean clearRequested = false;

                @Override
                public Editor putString(String key, String value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putStringSet(String key, Set<String> values) {
                    pending.put(key, values);
                    return this;
                }

                @Override
                public Editor putInt(String key, int value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putLong(String key, long value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putFloat(String key, float value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putBoolean(String key, boolean value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor remove(String key) {
                    pending.put(key, this);
                    return this;
                }

                @Override
                public Editor clear() {
                    clearRequested = true;
                    return this;
                }

                @Override
                public boolean commit() {
                    apply();
                    return true;
                }

                @Override
                public void apply() {
                    if (clearRequested) {
                        data.clear();
                    }
                    for (Map.Entry<String, Object> entry : pending.entrySet()) {
                        if (entry.getValue() == this) {
                            data.remove(entry.getKey());
                        } else {
                            data.put(entry.getKey(), entry.getValue());
                        }
                    }
                }
            };
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        }

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        }
    }
}
