package com.focusly.android;

import com.focusly.android.model.User;

/**
 * Temporary Phase 2 landing screen for users with the {@link User#ROLE_ADMIN} role.
 */
public class AdminLandingActivity extends RoleLandingActivity {

    @Override
    protected String getExpectedRole() {
        return User.ROLE_ADMIN;
    }
}
