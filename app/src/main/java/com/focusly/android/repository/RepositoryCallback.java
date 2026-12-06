package com.focusly.android.repository;

/**
 * Callback interface for returning results from asynchronous repository operations.
 *
 * @param <T> the type of result returned
 */
public interface RepositoryCallback<T> {
    void onResult(T result);
}
