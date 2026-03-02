package com.tangyan.helloandroid.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GameActivity extends AppCompatActivity {
    private SessionManager sessionManager;
    private AuthApiClient authApiClient;
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();

    private TextView welcomeText;
    private TextView scoreText;
    private TextView statusText;
    private Button logoutButton;
    private TetrisView tetrisView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);

        sessionManager = new SessionManager(this);
        authApiClient = new AuthApiClient(BuildConfig.AUTH_BASE_URL);

        String token = sessionManager.getToken();
        if (TextUtils.isEmpty(token)) {
            navigateToLogin();
            return;
        }

        welcomeText = findViewById(R.id.welcomeText);
        scoreText = findViewById(R.id.scoreText);
        statusText = findViewById(R.id.gameStatusText);
        logoutButton = findViewById(R.id.logoutButton);
        tetrisView = findViewById(R.id.tetrisView);

        welcomeText.setText(getString(R.string.welcome_user, sessionManager.getUsername()));
        scoreText.setText(getString(R.string.score_value, 0));
        statusText.setText(getString(R.string.game_running));

        tetrisView.setGameEventListener(new TetrisView.GameEventListener() {
            @Override
            public void onScoreChanged(int score) {
                scoreText.setText(getString(R.string.score_value, score));
            }

            @Override
            public void onGameOver(int finalScore) {
                statusText.setText(getString(R.string.game_over_score, finalScore));
            }

            @Override
            public void onStatusChanged(String status) {
                statusText.setText(status);
            }
        });

        setupControls();
        tetrisView.startGame();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (tetrisView != null) {
            tetrisView.pauseGame();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tetrisView != null) {
            tetrisView.resumeGame();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executorService.shutdownNow();
    }

    private void setupControls() {
        Button leftButton = findViewById(R.id.leftButton);
        Button rightButton = findViewById(R.id.rightButton);
        Button rotateButton = findViewById(R.id.rotateButton);
        Button downButton = findViewById(R.id.downButton);
        Button dropButton = findViewById(R.id.dropButton);
        Button restartButton = findViewById(R.id.restartButton);

        leftButton.setOnClickListener(v -> tetrisView.moveLeft());
        rightButton.setOnClickListener(v -> tetrisView.moveRight());
        rotateButton.setOnClickListener(v -> tetrisView.rotate());
        downButton.setOnClickListener(v -> tetrisView.softDrop());
        dropButton.setOnClickListener(v -> tetrisView.hardDrop());
        restartButton.setOnClickListener(v -> tetrisView.restartGame());

        logoutButton.setOnClickListener(v -> logout());
    }

    private void logout() {
        logoutButton.setEnabled(false);
        String token = sessionManager.getToken();
        executorService.execute(() -> {
            if (!TextUtils.isEmpty(token)) {
                try {
                    authApiClient.logout(token);
                } catch (IOException ignored) {
                    // Clear local state even if backend is unreachable.
                }
            }
            runOnUiThread(() -> {
                sessionManager.clearSession();
                Toast.makeText(this, getString(R.string.logout_success), Toast.LENGTH_SHORT).show();
                navigateToLogin();
            });
        });
    }

    private void navigateToLogin() {
        Intent intent = new Intent(this, MainActivity.class);
        startActivity(intent);
        finish();
    }
}
