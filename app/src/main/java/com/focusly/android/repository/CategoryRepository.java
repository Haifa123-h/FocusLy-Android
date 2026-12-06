package com.focusly.android.repository;

import android.content.Context;

import com.focusly.android.dao.CategoryDao;
import com.focusly.android.database.FocusLyDatabase;
import com.focusly.android.model.Category;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Repository mediating access to {@link CategoryDao} on a background executor.
 */
public class CategoryRepository {

    private final CategoryDao categoryDao;
    private final ExecutorService executorService;

    public CategoryRepository(Context context) {
        this(FocusLyDatabase.getInstance(context).categoryDao());
    }

    public CategoryRepository(CategoryDao categoryDao) {
        this(categoryDao, Executors.newSingleThreadExecutor());
    }

    public CategoryRepository(CategoryDao categoryDao, ExecutorService executorService) {
        this.categoryDao = categoryDao;
        this.executorService = executorService;
    }

    public void insert(Category category) {
        insert(category, null);
    }

    public void insert(Category category, RepositoryCallback<Long> callback) {
        executorService.execute(() -> {
            long id = categoryDao.insert(category);
            if (callback != null) {
                callback.onResult(id);
            }
        });
    }

    public void update(Category category) {
        executorService.execute(() -> categoryDao.update(category));
    }

    public void delete(Category category) {
        executorService.execute(() -> categoryDao.delete(category));
    }

    public void getAllCategories(RepositoryCallback<List<Category>> callback) {
        executorService.execute(() -> {
            List<Category> categories = categoryDao.getAllCategories();
            if (callback != null) {
                callback.onResult(categories);
            }
        });
    }

    public void getCategoryById(int id, RepositoryCallback<Category> callback) {
        executorService.execute(() -> {
            Category category = categoryDao.getCategoryById(id);
            if (callback != null) {
                callback.onResult(category);
            }
        });
    }
}
