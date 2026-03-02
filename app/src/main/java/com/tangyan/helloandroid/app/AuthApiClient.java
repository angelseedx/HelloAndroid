package com.tangyan.helloandroid.app;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

class AuthApiClient {
    private static final int CONNECT_TIMEOUT_MS = 7000;
    private static final int READ_TIMEOUT_MS = 7000;
    private final String baseUrl;

    AuthApiClient(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    AuthResult register(String username, String password) throws IOException {
        JSONObject payload = new JSONObject();
        try {
            payload.put("username", username);
            payload.put("password", password);
        } catch (JSONException e) {
            throw new IOException("Failed to build register payload", e);
        }
        return post("/api/auth/register", payload, null);
    }

    AuthResult login(String username, String password) throws IOException {
        JSONObject payload = new JSONObject();
        try {
            payload.put("username", username);
            payload.put("password", password);
        } catch (JSONException e) {
            throw new IOException("Failed to build login payload", e);
        }
        return post("/api/auth/login", payload, null);
    }

    AuthResult me(String token) throws IOException {
        return request("GET", "/api/auth/me", null, token);
    }

    AuthResult logout(String token) throws IOException {
        return post("/api/auth/logout", new JSONObject(), token);
    }

    private AuthResult post(String path, JSONObject payload, String token) throws IOException {
        return request("POST", path, payload.toString(), token);
    }

    private AuthResult request(String method, String path, String payload, String token) throws IOException {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(baseUrl + path);
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestMethod(method);
            connection.setRequestProperty("Accept", "application/json");
            if (token != null && !token.isEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer " + token);
            }

            if (payload != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream outputStream = connection.getOutputStream()) {
                    outputStream.write(bytes);
                }
            }

            int statusCode = connection.getResponseCode();
            String body = readBody(statusCode >= 400 ? connection.getErrorStream() : connection.getInputStream());
            return parseResponse(statusCode, body);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private AuthResult parseResponse(int statusCode, String body) {
        JSONObject json = new JSONObject();
        if (body != null && !body.isEmpty()) {
            try {
                json = new JSONObject(body);
            } catch (JSONException ignored) {
                // Leave json as empty object.
            }
        }

        boolean success = statusCode >= 200 && statusCode < 300;
        String token = json.optString("token", "");
        String username = json.optString("username", "");
        long expiresAt = json.optLong("expiresAt", 0L);

        String errorMessage = json.optString("error", "");
        if (!success && errorMessage.isEmpty()) {
            errorMessage = "请求失败(" + statusCode + ")";
        }
        if (success && errorMessage.isEmpty()) {
            errorMessage = "";
        }

        return new AuthResult(success, statusCode, token, username, expiresAt, errorMessage);
    }

    private String readBody(InputStream inputStream) throws IOException {
        if (inputStream == null) {
            return "";
        }
        try (InputStream stream = new BufferedInputStream(inputStream);
             BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder builder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
            return builder.toString();
        }
    }

    static class AuthResult {
        private final boolean successful;
        private final int statusCode;
        private final String token;
        private final String username;
        private final long expiresAt;
        private final String errorMessage;

        AuthResult(boolean successful, int statusCode, String token, String username, long expiresAt, String errorMessage) {
            this.successful = successful;
            this.statusCode = statusCode;
            this.token = token;
            this.username = username;
            this.expiresAt = expiresAt;
            this.errorMessage = errorMessage;
        }

        boolean isSuccessful() {
            return successful;
        }

        int getStatusCode() {
            return statusCode;
        }

        String getToken() {
            return token;
        }

        String getUsername() {
            return username;
        }

        long getExpiresAt() {
            return expiresAt;
        }

        String getErrorMessage() {
            return errorMessage;
        }
    }
}
