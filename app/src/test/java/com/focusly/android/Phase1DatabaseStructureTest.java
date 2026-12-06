package com.focusly.android;

import android.content.Context;

import com.focusly.android.dao.CategoryDao;
import com.focusly.android.dao.TaskDao;
import com.focusly.android.dao.UserDao;
import com.focusly.android.database.FocusLyDatabase;
import com.focusly.android.model.Category;
import com.focusly.android.model.Task;
import com.focusly.android.model.User;
import com.focusly.android.repository.CategoryRepository;
import com.focusly.android.repository.TaskRepository;
import com.focusly.android.repository.UserRepository;

import org.junit.Test;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests verifying Phase 1 entities, Room database registration,
 * and repository delegation without requiring an Android runtime.
 */
public class Phase1DatabaseStructureTest {

    private static ExecutorService createDirectExecutor() {
        return new AbstractExecutorService() {
            private boolean shutdown = false;

            @Override
            public void shutdown() {
                shutdown = true;
            }

            @Override
            public List<Runnable> shutdownNow() {
                shutdown = true;
                return Collections.emptyList();
            }

            @Override
            public boolean isShutdown() {
                return shutdown;
            }

            @Override
            public boolean isTerminated() {
                return shutdown;
            }

            @Override
            public boolean awaitTermination(long timeout, TimeUnit unit) {
                return true;
            }

            @Override
            public void execute(Runnable command) {
                command.run();
            }
        };
    }

    @Test
    public void database_exposesDaosSingletonAndGeneratedImpl() throws Exception {
        Class<?> generatedImpl = Class.forName("com.focusly.android.database.FocusLyDatabase_Impl");
        assertTrue(FocusLyDatabase.class.isAssignableFrom(generatedImpl));

        assertEquals(UserDao.class, FocusLyDatabase.class.getMethod("userDao").getReturnType());
        assertEquals(CategoryDao.class, FocusLyDatabase.class.getMethod("categoryDao").getReturnType());
        assertEquals(TaskDao.class, FocusLyDatabase.class.getMethod("taskDao").getReturnType());

        int getInstanceModifiers = FocusLyDatabase.class.getMethod("getInstance", Context.class).getModifiers();
        assertTrue(Modifier.isStatic(getInstanceModifiers));
        assertTrue(Modifier.isPublic(getInstanceModifiers));
    }

    @Test
    public void userModel_defaultsAndGettersSettersWork() {
        User defaultUser = new User();
        assertEquals(User.ROLE_USER, defaultUser.getRole());

        User admin = new User("Admin Name", "admin@focusly.app", "secret123", User.ROLE_ADMIN);
        admin.setId(7);
        assertEquals(7, admin.getId());
        assertEquals("Admin Name", admin.getFullName());
        assertEquals("admin@focusly.app", admin.getEmail());
        assertEquals("secret123", admin.getPassword());
        assertEquals(User.ROLE_ADMIN, admin.getRole());
    }

    @Test
    public void taskModel_defaultsAndGettersSettersWork() {
        Task defaultTask = new Task();
        assertEquals(Task.PRIORITY_MEDIUM, defaultTask.getPriority());
        assertFalse(defaultTask.isCompleted());

        long dueDate = 1796572800000L;
        Task task = new Task("Finish Phase 1", "Add Room layer", dueDate, Task.PRIORITY_HIGH, true, 2, 3);
        task.setId(10);
        assertEquals(10, task.getId());
        assertEquals("Finish Phase 1", task.getTitle());
        assertEquals("Add Room layer", task.getDescription());
        assertEquals(dueDate, task.getDueDate());
        assertEquals(Task.PRIORITY_HIGH, task.getPriority());
        assertTrue(task.isCompleted());
        assertEquals(2, task.getUserId());
        assertEquals(3, task.getCategoryId());
    }

    @Test
    public void userRepository_delegatesCrudToDao() {
        InMemoryUserDao dao = new InMemoryUserDao();
        UserRepository repository = new UserRepository(dao, createDirectExecutor());

        User user = new User("Haifa", "haifa@focusly.app", "pass123", User.ROLE_USER);
        AtomicReference<Long> insertedId = new AtomicReference<>();
        repository.insert(user, insertedId::set);
        assertEquals(Long.valueOf(1L), insertedId.get());

        AtomicReference<User> fetchedByEmail = new AtomicReference<>();
        repository.getUserByEmail("haifa@focusly.app", fetchedByEmail::set);
        assertNotNull(fetchedByEmail.get());
        assertEquals("Haifa", fetchedByEmail.get().getFullName());

        fetchedByEmail.get().setFullName("Haifa Updated");
        repository.update(fetchedByEmail.get());

        AtomicReference<User> fetchedById = new AtomicReference<>();
        repository.getUserById(1, fetchedById::set);
        assertEquals("Haifa Updated", fetchedById.get().getFullName());

        repository.delete(fetchedById.get());

        AtomicReference<List<User>> allUsers = new AtomicReference<>();
        repository.getAllUsers(allUsers::set);
        assertTrue(allUsers.get().isEmpty());
    }

    @Test
    public void categoryRepository_delegatesCrudToDao() {
        InMemoryCategoryDao dao = new InMemoryCategoryDao();
        CategoryRepository repository = new CategoryRepository(dao, createDirectExecutor());

        Category category = new Category("Study");
        AtomicReference<Long> insertedId = new AtomicReference<>();
        repository.insert(category, insertedId::set);
        assertEquals(Long.valueOf(1L), insertedId.get());

        AtomicReference<Category> fetched = new AtomicReference<>();
        repository.getCategoryById(1, fetched::set);
        assertNotNull(fetched.get());
        assertEquals("Study", fetched.get().getName());

        fetched.get().setName("Work");
        repository.update(fetched.get());

        AtomicReference<List<Category>> allCategories = new AtomicReference<>();
        repository.getAllCategories(allCategories::set);
        assertEquals(1, allCategories.get().size());
        assertEquals("Work", allCategories.get().get(0).getName());

        repository.delete(fetched.get());
        repository.getCategoryById(1, fetched::set);
        assertNull(fetched.get());
    }

    @Test
    public void taskRepository_delegatesCrudAndFiltersToDao() {
        InMemoryTaskDao dao = new InMemoryTaskDao();
        TaskRepository repository = new TaskRepository(dao, createDirectExecutor());

        Task task1 = new Task("Read Ch 4", "Activities", 1000L, Task.PRIORITY_LOW, false, 1, 2);
        Task task2 = new Task("Read Ch 5", "SQLite", 2000L, Task.PRIORITY_HIGH, true, 2, 2);
        repository.insert(task1);
        repository.insert(task2);

        AtomicReference<List<Task>> allTasks = new AtomicReference<>();
        repository.getAllTasks(allTasks::set);
        assertEquals(2, allTasks.get().size());

        AtomicReference<List<Task>> userTasks = new AtomicReference<>();
        repository.getTasksByUserId(1, userTasks::set);
        assertEquals(1, userTasks.get().size());
        assertEquals("Read Ch 4", userTasks.get().get(0).getTitle());

        AtomicReference<List<Task>> categoryTasks = new AtomicReference<>();
        repository.getTasksByCategoryId(2, categoryTasks::set);
        assertEquals(2, categoryTasks.get().size());

        task1.setCompleted(true);
        repository.update(task1);

        AtomicReference<Task> fetchedTask = new AtomicReference<>();
        repository.getTaskById(1, fetchedTask::set);
        assertTrue(fetchedTask.get().isCompleted());

        repository.delete(task1);
        repository.getAllTasks(allTasks::set);
        assertEquals(1, allTasks.get().size());
    }

    private static class InMemoryUserDao implements UserDao {
        private final List<User> store = new ArrayList<>();
        private int nextId = 1;

        @Override
        public long insert(User user) {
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

    private static class InMemoryCategoryDao implements CategoryDao {
        private final List<Category> store = new ArrayList<>();
        private int nextId = 1;

        @Override
        public long insert(Category category) {
            category.setId(nextId++);
            store.add(category);
            return category.getId();
        }

        @Override
        public void update(Category category) {
            for (int i = 0; i < store.size(); i++) {
                if (store.get(i).getId() == category.getId()) {
                    store.set(i, category);
                    return;
                }
            }
        }

        @Override
        public void delete(Category category) {
            store.removeIf(item -> item.getId() == category.getId());
        }

        @Override
        public List<Category> getAllCategories() {
            return new ArrayList<>(store);
        }

        @Override
        public Category getCategoryById(int id) {
            for (Category category : store) {
                if (category.getId() == id) {
                    return category;
                }
            }
            return null;
        }
    }

    private static class InMemoryTaskDao implements TaskDao {
        private final List<Task> store = new ArrayList<>();
        private int nextId = 1;

        @Override
        public long insert(Task task) {
            task.setId(nextId++);
            store.add(task);
            return task.getId();
        }

        @Override
        public void update(Task task) {
            for (int i = 0; i < store.size(); i++) {
                if (store.get(i).getId() == task.getId()) {
                    store.set(i, task);
                    return;
                }
            }
        }

        @Override
        public void delete(Task task) {
            store.removeIf(item -> item.getId() == task.getId());
        }

        @Override
        public List<Task> getAllTasks() {
            return new ArrayList<>(store);
        }

        @Override
        public Task getTaskById(int id) {
            for (Task task : store) {
                if (task.getId() == id) {
                    return task;
                }
            }
            return null;
        }

        @Override
        public List<Task> getTasksByUserId(int userId) {
            List<Task> result = new ArrayList<>();
            for (Task task : store) {
                if (task.getUserId() == userId) {
                    result.add(task);
                }
            }
            return result;
        }

        @Override
        public List<Task> getTasksByCategoryId(int categoryId) {
            List<Task> result = new ArrayList<>();
            for (Task task : store) {
                if (task.getCategoryId() == categoryId) {
                    result.add(task);
                }
            }
            return result;
        }
    }
}
