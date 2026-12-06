package com.focusly.android;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.LayoutRes;
import androidx.appcompat.app.AppCompatActivity;

import com.focusly.android.model.User;
import com.focusly.android.repository.UserRepository;
import com.focusly.android.util.AuthNavigator;
import com.focusly.android.util.SessionManager;

/**
 * Shared base dashboard Activity enforcing authenticated session and role validation,
 * loading the current user via {@link UserRepository}, and handling logout.
 */
public abstract class RoleLandingActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private UserRepository userRepository;
    private TextView tvWelcomeMessage;
    private TextView tvUserRole;
    private boolean redirecting;

    /**
     * Returns the role expected by this dashboard ({@link User#ROLE_ADMIN} or {@link User#ROLE_USER}).
     */
    protected abstract String getExpectedRole();

    /**
     * Returns the XML layout resource for this role's dashboard.
     */
    @LayoutRes
    protected abstract int getLayoutResId();

    /**
     * Returns the fallback welcome message shown while loading the current user.
     */
    protected abstract String getDefaultWelcomeMessage();

    /**
     * Returns the human-readable role label displayed on this dashboard.
     */
    protected abstract String getRoleDisplayLabel();

    /**
     * Called after the dashboard layout and common views are bound.
     */
    protected void onDashboardViewsReady() {
    }

    /**
     * Called when the authenticated user record has been loaded from {@link UserRepository}.
     */
    protected void onAuthenticatedUserLoaded(User user) {
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        if (!ensureValidSessionAndRole()) {
            return;
        }

        setContentView(getLayoutResId());

        tvWelcomeMessage = findViewById(R.id.tvWelcomeMessage);
        tvUserRole = findViewById(R.id.tvUserRole);
        Button btnLogout = findViewById(R.id.btnLogout);

        tvWelcomeMessage.setText(getDefaultWelcomeMessage());
        tvUserRole.setText(getRoleDisplayLabel());
        btnLogout.setOnClickListener(v -> logout());

        userRepository = new UserRepository(this);
        onDashboardViewsReady();
        loadAuthenticatedUser(sessionManager.getUserId());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!redirecting && (sessionManager == null || !sessionManager.isLoggedIn())) {
            redirectToLogin();
        }
    }

    protected UserRepository getUserRepository() {
        return userRepository;
    }

    protected SessionManager getSessionManager() {
        return sessionManager;
    }

    private boolean ensureValidSessionAndRole() {
        if (!sessionManager.isLoggedIn()) {
            redirectToLogin();
            return false;
        }

        String sessionRole = sessionManager.getUserRole();
        if (!getExpectedRole().equalsIgnoreCase(sessionRole)) {
            redirecting = true;
            startActivity(AuthNavigator.createRoleLandingIntent(this, sessionRole));
            finish();
            return false;
        }
        return true;
    }

    private void loadAuthenticatedUser(int userId) {
        userRepository.getUserById(userId, user -> runOnUiThread(() -> {
            if (isFinishing() || isDestroyed() || redirecting) {
                return;
            }
            if (user == null) {
                sessionManager.clearSession();
                redirectToLogin();
                return;
            }
            if (!getExpectedRole().equalsIgnoreCase(user.getRole())) {
                sessionManager.saveSession(user.getId(), user.getRole());
                redirecting = true;
                startActivity(AuthNavigator.createRoleLandingIntent(this, user.getRole()));
                finish();
                return;
            }

            String fullName = user.getFullName() != null ? user.getFullName().trim() : "";
            if (!fullName.isEmpty()) {
                tvWelcomeMessage.setText(getString(R.string.welcome_user_name, fullName));
            }
            tvUserRole.setText(getRoleDisplayLabel());
            onAuthenticatedUserLoaded(user);
        }));
    }

    private void logout() {
        sessionManager.clearSession();
        Toast.makeText(this, R.string.msg_logged_out, Toast.LENGTH_SHORT).show();
        redirectToLogin();
    }

    private void redirectToLogin() {
        redirecting = true;
        startActivity(AuthNavigator.createLoginIntent(this));
        finish();
    }
}
