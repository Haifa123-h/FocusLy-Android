package com.focusly.android;

import com.focusly.android.model.User;

/**
 * Temporary Phase 2 landing screen for users with the {@link User#ROLE_USER} role.
 */
public class UserLandingActivity extends RoleLandingActivity {

    @Override
    protected String getExpectedRole() {
        return User.ROLE_USER;
    }
}
