package com.focusly.android.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.focusly.android.R;
import com.focusly.android.model.User;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter displaying registered users (full name and email) on the admin dashboard.
 */
public class AdminUserAdapter extends RecyclerView.Adapter<AdminUserAdapter.UserViewHolder> {

    private final List<User> users = new ArrayList<>();

    /**
     * Replaces the displayed list of users.
     */
    public void submitList(List<User> newUsers) {
        users.clear();
        if (newUsers != null) {
            for (User user : newUsers) {
                if (user != null) {
                    users.add(user);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public UserViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_admin_user, parent, false);
        return new UserViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull UserViewHolder holder, int position) {
        holder.bind(users.get(position));
    }

    @Override
    public int getItemCount() {
        return users.size();
    }

    public static String extractInitial(String fullName, String email) {
        if (fullName != null && !fullName.trim().isEmpty()) {
            return fullName.trim().substring(0, 1).toUpperCase(Locale.ROOT);
        }
        if (email != null && !email.trim().isEmpty()) {
            return email.trim().substring(0, 1).toUpperCase(Locale.ROOT);
        }
        return "?";
    }

    static final class UserViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvUserInitial;
        private final TextView tvItemUserName;
        private final TextView tvItemUserEmail;

        UserViewHolder(@NonNull View itemView) {
            super(itemView);
            tvUserInitial = itemView.findViewById(R.id.tvUserInitial);
            tvItemUserName = itemView.findViewById(R.id.tvItemUserName);
            tvItemUserEmail = itemView.findViewById(R.id.tvItemUserEmail);
        }

        void bind(User user) {
            String fullName = user.getFullName() != null ? user.getFullName().trim() : "";
            String email = user.getEmail() != null ? user.getEmail().trim() : "";
            tvUserInitial.setText(extractInitial(fullName, email));
            tvItemUserName.setText(fullName);
            tvItemUserEmail.setText(email);
        }
    }
}
