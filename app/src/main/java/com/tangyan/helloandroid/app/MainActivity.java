package com.tangyan.helloandroid.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private EditText usernameInput;
    private EditText passwordInput;
    private TextView statusText;
    private ProgressBar loadingBar;
    private Button loginButton;
    private Button registerButton;

    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private SessionManager sessionManager;
    private AuthApiClient authApiClient;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        sessionManager = new SessionManager(this);
        authApiClient = new AuthApiClient(BuildConfig.AUTH_BASE_URL);

        usernameInput = findViewById(R.id.usernameInput);
        passwordInput = findViewById(R.id.passwordInput);
        statusText = findViewById(R.id.statusText);
        loadingBar = findViewById(R.id.loadingBar);
        loginButton = findViewById(R.id.loginButton);
        registerButton = findViewById(R.id.registerButton);

        loginButton.setOnClickListener(v -> submitAuth(false));
        registerButton.setOnClickListener(v -> submitAuth(true));

        String savedToken = sessionManager.getToken();
        if (!TextUtils.isEmpty(savedToken)) {
            verifySavedSession(savedToken);
        } else {
            setLoading(false, getString(R.string.login_required));
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executorService.shutdownNow();
    }

    private void verifySavedSession(String token) {
        setLoading(true, getString(R.string.checking_login_status));
        executorService.execute(() -> {
            try {
                AuthApiClient.AuthResult result = authApiClient.me(token);
                runOnUiThread(() -> {
                    if (result.isSuccessful()) {
                        sessionManager.saveSession(token, result.getUsername(), result.getExpiresAt());
                        launchGame();
                    } else {
                        sessionManager.clearSession();
                        setLoading(false, getString(R.string.login_required));
                    }
                });
            } catch (IOException e) {
                runOnUiThread(() -> setLoading(false, getString(R.string.server_unreachable)));
            }
        });
    }

    private void submitAuth(boolean registerMode) {
        String username = usernameInput.getText().toString().trim();
        String password = passwordInput.getText().toString().trim();

        if (username.length() < 3) {
            usernameInput.setError(getString(R.string.username_too_short));
            return;
        }
        if (password.length() < 6) {
            passwordInput.setError(getString(R.string.password_too_short));
            return;
        }

        String loadingText = registerMode ? getString(R.string.registering) : getString(R.string.logging_in);
        setLoading(true, loadingText);

        executorService.execute(() -> {
            try {
                AuthApiClient.AuthResult result = registerMode
                        ? authApiClient.register(username, password)
                        : authApiClient.login(username, password);

                runOnUiThread(() -> {
                    if (result.isSuccessful()) {
                        sessionManager.saveSession(result.getToken(), result.getUsername(), result.getExpiresAt());
                        launchGame();
                    } else {
                        setLoading(false, result.getErrorMessage());
                    }
                });
            } catch (IOException e) {
                runOnUiThread(() -> setLoading(false, getString(R.string.server_unreachable)));
            }
        });
    }

    private void setLoading(boolean loading, String message) {
        loadingBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        loginButton.setEnabled(!loading);
        registerButton.setEnabled(!loading);
        statusText.setText(message);
    }

    private void launchGame() {
        Toast.makeText(this, getString(R.string.login_success), Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(this, GameActivity.class);
        startActivity(intent);
        finish();
    }



}
