package com.focusly.android;

import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.focusly.android.adapter.AdminUserAdapter;
import com.focusly.android.model.User;

import java.util.List;

/**
 * Administrator dashboard displaying the admin's welcome banner, role badge,
 * registered users (excluding the current administrator), and logout control.
 */
public class AdminLandingActivity extends RoleLandingActivity {

    private RecyclerView rvRegisteredUsers;
    private TextView tvUsersCount;
    private TextView tvEmptyUsers;
    private AdminUserAdapter userAdapter;

    @Override
    protected String getExpectedRole() {
        return User.ROLE_ADMIN;
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_admin_dashboard;
    }

    @Override
    protected String getDefaultWelcomeMessage() {
        return getString(R.string.welcome_admin_title);
    }

    @Override
    protected String getRoleDisplayLabel() {
        return getString(R.string.role_admin_label);
    }

    @Override
    protected void onDashboardViewsReady() {
        rvRegisteredUsers = findViewById(R.id.rvRegisteredUsers);
        tvUsersCount = findViewById(R.id.tvUsersCount);
        tvEmptyUsers = findViewById(R.id.tvEmptyUsers);

        userAdapter = new AdminUserAdapter();
        rvRegisteredUsers.setLayoutManager(new LinearLayoutManager(this));
        rvRegisteredUsers.setAdapter(userAdapter);
        updateUsersCount(0);
    }

    @Override
    protected void onAuthenticatedUserLoaded(User user) {
        loadRegisteredUsers(user.getId());
    }

    private void loadRegisteredUsers(int currentAdminId) {
        getUserRepository().getRegisteredUsersExcluding(currentAdminId, users -> runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            renderRegisteredUsers(users);
        }));
    }

    private void renderRegisteredUsers(List<User> users) {
        int count = users != null ? users.size() : 0;
        userAdapter.submitList(users);
        updateUsersCount(count);

        if (count == 0) {
            rvRegisteredUsers.setVisibility(View.GONE);
            tvEmptyUsers.setVisibility(View.VISIBLE);
        } else {
            tvEmptyUsers.setVisibility(View.GONE);
            rvRegisteredUsers.setVisibility(View.VISIBLE);
        }
    }

    private void updateUsersCount(int count) {
        tvUsersCount.setText(getResources().getQuantityString(R.plurals.admin_users_count, count, count));
    }
}
