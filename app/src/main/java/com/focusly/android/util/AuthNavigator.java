package com.focusly.android.util;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import com.focusly.android.AdminLandingActivity;
import com.focusly.android.LoginActivity;
import com.focusly.android.UserLandingActivity;
import com.focusly.android.model.User;

/**
 * Resolves navigation targets for authenticated user roles.
 */
public final class AuthNavigator {

    private AuthNavigator() {
    }

    /**
     * Returns the landing Activity class corresponding to the given user role.
     *
     * @param role user role ({@link User#ROLE_ADMIN} or {@link User#ROLE_USER})
     * @return the target landing Activity class
     */
    public static Class<? extends Activity> getTargetActivityForRole(String role) {
        if (role != null && User.ROLE_ADMIN.equalsIgnoreCase(role.trim())) {
            return AdminLandingActivity.class;
        }
        return UserLandingActivity.class;
    }

    /**
     * Builds an explicit {@link Intent} targeting the role's landing screen and clearing the task stack.
     */
    public static Intent createRoleLandingIntent(Context context, String role) {
        Intent intent = new Intent(context, getTargetActivityForRole(role));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return intent;
    }

    /**
     * Builds an explicit {@link Intent} targeting {@link LoginActivity} and clearing the task stack.
     */
    public static Intent createLoginIntent(Context context) {
        Intent intent = new Intent(context, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return intent;
    }
}
