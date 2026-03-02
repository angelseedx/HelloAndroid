package com.tangyan.helloandroid.app;

import android.content.Context;
import android.content.SharedPreferences;

class SessionManager {
    private static final String PREFS_NAME = "tetris_auth";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_EXPIRES_AT = "expires_at";

    private final SharedPreferences preferences;

    SessionManager(Context context) {
        preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    void saveSession(String token, String username, long expiresAt) {
        preferences.edit()
                .putString(KEY_TOKEN, token)
                .putString(KEY_USERNAME, username)
                .putLong(KEY_EXPIRES_AT, expiresAt)
                .apply();
    }

    String getToken() {
        return preferences.getString(KEY_TOKEN, "");
    }

    String getUsername() {
        return preferences.getString(KEY_USERNAME, "");
    }

    long getExpiresAt() {
        return preferences.getLong(KEY_EXPIRES_AT, 0L);
    }

    void clearSession() {
        preferences.edit().clear().apply();
    }
}
