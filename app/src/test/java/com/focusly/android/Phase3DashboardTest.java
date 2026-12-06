package com.focusly.android;

import android.content.SharedPreferences;

import com.focusly.android.adapter.AdminUserAdapter;
import com.focusly.android.dao.UserDao;
import com.focusly.android.model.User;
import com.focusly.android.repository.UserRepository;
import com.focusly.android.util.AuthNavigator;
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
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests verifying Phase 3 dashboard requirements:
 * role-based navigation targets, administrator user list exclusion and sorting,
 * session user lookup, logout session clearing, and adapter helper behavior.
 */
public class Phase3DashboardTest {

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
    public void authNavigator_routesAdminAndUserRolesCorrectly() {
        assertEquals(AdminLandingActivity.class, AuthNavigator.getTargetActivityForRole(User.ROLE_ADMIN));
        assertEquals(AdminLandingActivity.class, AuthNavigator.getTargetActivityForRole(" admin "));
        assertEquals(UserLandingActivity.class, AuthNavigator.getTargetActivityForRole(User.ROLE_USER));
        assertEquals(UserLandingActivity.class, AuthNavigator.getTargetActivityForRole("user"));
        assertEquals(UserLandingActivity.class, AuthNavigator.getTargetActivityForRole(null));
    }

    @Test
    public void getRegisteredUsersExcluding_returnsEmptyWhenOnlyAdminExists() throws Exception {
        userRepository.seedDefaultAdminSync();
        User admin = userDao.getUserByEmail(UserRepository.DEFAULT_ADMIN_EMAIL);
        assertNotNull(admin);

        List<User> registeredUsers = fetchRegisteredUsersExcluding(admin.getId());
        assertNotNull(registeredUsers);
        assertTrue(registeredUsers.isEmpty());
    }

    @Test
    public void getRegisteredUsersExcluding_excludesCurrentAdminAndSortsByName() throws Exception {
        userRepository.seedDefaultAdminSync();
        User admin = userDao.getUserByEmail(UserRepository.DEFAULT_ADMIN_EMAIL);
        assertNotNull(admin);

        registerSync("Zara Reed", "zara@focusly.app", "Focus2026!");
        registerSync("Alice Chen", "alice@focusly.app", "Focus2026!");
        registerSync("bob smith", "bob@focusly.app", "Focus2026!");

        List<User> registeredUsers = fetchRegisteredUsersExcluding(admin.getId());
        assertEquals(3, registeredUsers.size());

        assertEquals("Alice Chen", registeredUsers.get(0).getFullName());
        assertEquals("alice@focusly.app", registeredUsers.get(0).getEmail());

        assertEquals("bob smith", registeredUsers.get(1).getFullName());
        assertEquals("bob@focusly.app", registeredUsers.get(1).getEmail());

        assertEquals("Zara Reed", registeredUsers.get(2).getFullName());
        assertEquals("zara@focusly.app", registeredUsers.get(2).getEmail());

        for (User user : registeredUsers) {
            assertFalse("Current administrator must be excluded", user.getId() == admin.getId());
        }
    }

    @Test
    public void sessionAndRepository_loadCurrentUserAndClearOnLogout() throws Exception {
        userRepository.seedDefaultAdminSync();
        User admin = userDao.getUserByEmail(UserRepository.DEFAULT_ADMIN_EMAIL);
        assertNotNull(admin);

        User regularUser = registerSync("Maya Lin", "maya@focusly.app", "Focus2026!");
        assertNotNull(regularUser);

        InMemorySharedPreferences prefs = new InMemorySharedPreferences();
        SessionManager sessionManager = new SessionManager(prefs);

        // 1. Admin session loads admin full name and role
        sessionManager.saveSession(admin.getId(), admin.getRole());
        assertTrue(sessionManager.isLoggedIn());
        assertEquals(User.ROLE_ADMIN, sessionManager.getUserRole());

        User loadedAdmin = fetchUserById(sessionManager.getUserId());
        assertNotNull(loadedAdmin);
        assertEquals(UserRepository.DEFAULT_ADMIN_NAME, loadedAdmin.getFullName());
        assertEquals(User.ROLE_ADMIN, loadedAdmin.getRole());

        // 2. Logout clears session completely
        sessionManager.clearSession();
        assertFalse(sessionManager.isLoggedIn());
        assertEquals(-1, sessionManager.getUserId());
        assertNull(sessionManager.getUserRole());

        // 3. Regular user session loads regular user full name and role
        sessionManager.saveSession(regularUser.getId(), regularUser.getRole());
        assertTrue(sessionManager.isLoggedIn());
        assertEquals(User.ROLE_USER, sessionManager.getUserRole());

        User loadedUser = fetchUserById(sessionManager.getUserId());
        assertNotNull(loadedUser);
        assertEquals("Maya Lin", loadedUser.getFullName());
        assertEquals(User.ROLE_USER, loadedUser.getRole());

        // 4. Logout clears regular user session
        sessionManager.clearSession();
        assertFalse(sessionManager.isLoggedIn());
        assertEquals(-1, sessionManager.getUserId());
        assertNull(sessionManager.getUserRole());
    }

    @Test
    public void adminUserAdapter_extractInitialHandlesNamesEmailsAndEmptyValues() {
        assertEquals("A", AdminUserAdapter.extractInitial("Alice Chen", "alice@focusly.app"));
        assertEquals("M", AdminUserAdapter.extractInitial("  maya lin ", "maya@focusly.app"));
        assertEquals("B", AdminUserAdapter.extractInitial("", "bob@focusly.app"));
        assertEquals("?", AdminUserAdapter.extractInitial(null, null));
    }

    private User registerSync(String fullName, String email, String password) throws Exception {
        AtomicReference<UserRepository.AuthResult> resultRef = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        userRepository.registerUser(fullName, email, password, result -> {
            resultRef.set(result);
            latch.countDown();
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertTrue(resultRef.get().isSuccess());
        return resultRef.get().getUser();
    }

    private List<User> fetchRegisteredUsersExcluding(int excludedUserId) throws Exception {
        AtomicReference<List<User>> usersRef = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        userRepository.getRegisteredUsersExcluding(excludedUserId, users -> {
            usersRef.set(users);
            latch.countDown();
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        return usersRef.get();
    }

    private User fetchUserById(int userId) throws Exception {
        AtomicReference<User> userRef = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        userRepository.getUserById(userId, user -> {
            userRef.set(user);
            latch.countDown();
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        return userRef.get();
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
