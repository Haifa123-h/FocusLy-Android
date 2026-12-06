package com.focusly.android;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.focusly.android.model.User;
import com.focusly.android.repository.UserRepository;
import com.focusly.android.util.AuthNavigator;
import com.focusly.android.util.SessionManager;

/**
 * Temporary Phase 2 landing screen displaying welcome message, user name, role, and logout.
 */
public abstract class RoleLandingActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private UserRepository userRepository;
    private TextView tvWelcomeMessage;
    private TextView tvUserName;
    private TextView tvUserRole;

    /**
     * Returns the role expected by this landing screen ({@link User#ROLE_ADMIN} or {@link User#ROLE_USER}).
     */
    protected abstract String getExpectedRole();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        if (!sessionManager.isLoggedIn()) {
            redirectToLogin();
            return;
        }

        String sessionRole = sessionManager.getUserRole();
        if (!getExpectedRole().equalsIgnoreCase(sessionRole)) {
            startActivity(AuthNavigator.createRoleLandingIntent(this, sessionRole));
            finish();
            return;
        }

        setContentView(R.layout.activity_role_landing);

        tvWelcomeMessage = findViewById(R.id.tvWelcomeMessage);
        tvUserName = findViewById(R.id.tvUserName);
        tvUserRole = findViewById(R.id.tvUserRole);
        Button btnLogout = findViewById(R.id.btnLogout);

        tvWelcomeMessage.setText(User.ROLE_ADMIN.equals(getExpectedRole())
                ? R.string.welcome_admin_title
                : R.string.welcome_user_title);
        tvUserRole.setText(getString(R.string.label_role_prefix, getExpectedRole()));

        userRepository = new UserRepository(this);
        loadAuthenticatedUser(sessionManager.getUserId());

        btnLogout.setOnClickListener(v -> logout());
    }

    private void loadAuthenticatedUser(int userId) {
        userRepository.getUserById(userId, user -> runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (user == null) {
                sessionManager.clearSession();
                redirectToLogin();
                return;
            }
            tvUserName.setText(user.getFullName());
            tvUserRole.setText(getString(R.string.label_role_prefix, user.getRole()));
        }));
    }

    private void logout() {
        sessionManager.clearSession();
        Toast.makeText(this, R.string.msg_logged_out, Toast.LENGTH_SHORT).show();
        redirectToLogin();
    }

    private void redirectToLogin() {
        Intent loginIntent = new Intent(this, LoginActivity.class);
        loginIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(loginIntent);
        finish();
    }
}
