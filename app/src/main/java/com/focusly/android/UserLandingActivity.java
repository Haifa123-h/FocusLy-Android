package com.focusly.android;

import com.focusly.android.model.User;

/**
 * Regular user dashboard displaying the user's welcome banner, role badge,
 * personal task area placeholder, and logout control.
 */
public class UserLandingActivity extends RoleLandingActivity {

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
}
