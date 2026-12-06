package com.focusly.android.util;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Manages local authentication session persistence using {@link SharedPreferences}.
 * Stores only user ID, user role, and login state (never plaintext passwords).
 */
public class SessionManager {

    public static final String PREF_NAME = "focusly_session";
    public static final String KEY_IS_LOGGED_IN = "is_logged_in";
    public static final String KEY_USER_ID = "user_id";
    public static final String KEY_USER_ROLE = "user_role";

    private final SharedPreferences sharedPreferences;

    public SessionManager(Context context) {
        this(context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE));
    }

    public SessionManager(SharedPreferences sharedPreferences) {
        this.sharedPreferences = sharedPreferences;
    }

    /**
     * Persists an authenticated user's session.
     *
     * @param userId authenticated user's database ID
     * @param role   authenticated user's role ({@code ADMIN} or {@code USER})
     */
    public void saveSession(int userId, String role) {
        if (userId <= 0 || role == null || role.trim().isEmpty()) {
            throw new IllegalArgumentException("Valid userId and role are required for a session.");
        }
        sharedPreferences.edit()
                .putBoolean(KEY_IS_LOGGED_IN, true)
                .putInt(KEY_USER_ID, userId)
                .putString(KEY_USER_ROLE, role.trim())
                .apply();
    }

    /**
     * Returns whether a valid authenticated session currently exists.
     */
    public boolean isLoggedIn() {
        return sharedPreferences.getBoolean(KEY_IS_LOGGED_IN, false)
                && getUserId() > 0
                && getUserRole() != null;
    }

    /**
     * Returns the logged-in user's ID, or {@code -1} if no user is logged in.
     */
    public int getUserId() {
        return sharedPreferences.getInt(KEY_USER_ID, -1);
    }

    /**
     * Returns the logged-in user's role, or {@code null} if no user is logged in.
     */
    public String getUserRole() {
        return sharedPreferences.getString(KEY_USER_ROLE, null);
    }

    /**
     * Clears the persisted session state on logout.
     */
    public void clearSession() {
        sharedPreferences.edit()
                .clear()
                .apply();
    }
}
