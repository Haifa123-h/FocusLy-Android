package com.focusly.android;

import android.graphics.Typeface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.focusly.android.model.Task;
import com.focusly.android.model.User;
import com.focusly.android.repository.TaskRepository;

import java.util.List;

/**
 * Regular user dashboard displaying the user's welcome banner, role badge,
 * personal task area placeholder, and logout control.
 */
public class UserLandingActivity extends RoleLandingActivity {

    private TaskRepository taskRepository;
    private ScrollView homeSection;
    private LinearLayout placeholderSection;
    private TextView placeholderTitle;
    private TextView totalTasks;
    private TextView completedTasks;
    private TextView pendingTasks;
    private TextView emptyTasks;
    private LinearLayout recentTasks;
    private TextView[] navigationItems;

    @Override
    protected String getExpectedRole() {
        return User.ROLE_USER;
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.activity_user_dashboard;
    }

    @Override
    protected String getDefaultWelcomeMessage() {
        return getString(R.string.welcome_user_title);
    }

    @Override
    protected String getRoleDisplayLabel() {
        return getString(R.string.role_user_label);
    }

    @Override
    protected void onDashboardViewsReady() {
        homeSection = findViewById(R.id.svHomeSection);
        placeholderSection = findViewById(R.id.llUserPlaceholder);
        placeholderTitle = findViewById(R.id.tvPlaceholderTitle);
        totalTasks = findViewById(R.id.tvTotalTasks);
        completedTasks = findViewById(R.id.tvCompletedTasks);
        pendingTasks = findViewById(R.id.tvPendingTasks);
        emptyTasks = findViewById(R.id.tvEmptyTasks);
        recentTasks = findViewById(R.id.llRecentTasks);

        navigationItems = new TextView[]{
                findViewById(R.id.navHome),
                findViewById(R.id.navTasks),
                findViewById(R.id.navProjects),
                findViewById(R.id.navProfile)
        };
        navigationItems[0].setOnClickListener(v -> showHome());
        navigationItems[1].setOnClickListener(v -> showPlaceholder(
                getString(R.string.section_tasks_title), 1));
        navigationItems[2].setOnClickListener(v -> showPlaceholder(
                getString(R.string.section_projects_title), 2));
        navigationItems[3].setOnClickListener(v -> showPlaceholder(
                getString(R.string.section_profile_title), 3));

        taskRepository = new TaskRepository(this);
        showHome();
    }

    @Override
    protected void onAuthenticatedUserLoaded(User user) {
        loadUserTasks(user.getId());
    }

    private void showHome() {
        homeSection.setVisibility(View.VISIBLE);
        placeholderSection.setVisibility(View.GONE);
        selectNavigationItem(0);
    }

    private void showPlaceholder(String title, int selectedItem) {
        homeSection.setVisibility(View.GONE);
        placeholderTitle.setText(title);
        placeholderSection.setVisibility(View.VISIBLE);
        selectNavigationItem(selectedItem);
    }

    private void selectNavigationItem(int selectedItem) {
        int selectedColor = ContextCompat.getColor(this, R.color.focusly_primary);
        int defaultColor = ContextCompat.getColor(this, R.color.focusly_text_secondary);
        for (int i = 0; i < navigationItems.length; i++) {
            navigationItems[i].setTextColor(i == selectedItem ? selectedColor : defaultColor);
            navigationItems[i].setTypeface(null, i == selectedItem ? Typeface.BOLD : Typeface.NORMAL);
            navigationItems[i].setSelected(i == selectedItem);
        }
    }

    private void loadUserTasks(int userId) {
        taskRepository.getTasksByUserId(userId, tasks -> runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            renderTasks(tasks);
        }));
    }

    private void renderTasks(List<Task> tasks) {
        int total = tasks != null ? tasks.size() : 0;
        int completed = 0;
        if (tasks != null) {
            for (Task task : tasks) {
                if (task.isCompleted()) {
                    completed++;
                }
            }
        }

        totalTasks.setText(String.valueOf(total));
        completedTasks.setText(String.valueOf(completed));
        pendingTasks.setText(String.valueOf(total - completed));
        recentTasks.removeAllViews();

        if (total == 0) {
            recentTasks.setVisibility(View.GONE);
            emptyTasks.setVisibility(View.VISIBLE);
            return;
        }

        emptyTasks.setVisibility(View.GONE);
        recentTasks.setVisibility(View.VISIBLE);
        int displayCount = Math.min(tasks.size(), 3);
        for (int i = 0; i < displayCount; i++) {
            Task task = tasks.get(i);
            TextView taskRow = new TextView(this);
            String title = task.getTitle() != null && !task.getTitle().trim().isEmpty()
                    ? task.getTitle().trim() : getString(R.string.user_untitled_task);
            String status = getString(task.isCompleted()
                    ? R.string.user_task_status_completed : R.string.user_task_status_pending);
            taskRow.setText(getString(R.string.user_recent_task_row, title, status));
            taskRow.setTextColor(ContextCompat.getColor(this, R.color.focusly_text_primary));
            taskRow.setTextSize(14);
            int rowPadding = (int) (14 * getResources().getDisplayMetrics().density + 0.5f);
            taskRow.setPadding(0, rowPadding, 0, rowPadding);
            recentTasks.addView(taskRow, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
        }
    }
}
