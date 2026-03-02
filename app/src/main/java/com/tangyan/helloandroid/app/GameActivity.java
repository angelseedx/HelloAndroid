package com.tangyan.helloandroid.app;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class GameActivity extends AppCompatActivity {
    private TextView welcomeText;
    private TextView scoreText;
    private TextView statusText;
    private TetrisView tetrisView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);

        welcomeText = findViewById(R.id.welcomeText);
        scoreText = findViewById(R.id.scoreText);
        statusText = findViewById(R.id.gameStatusText);
        tetrisView = findViewById(R.id.tetrisView);

        welcomeText.setText(getString(R.string.welcome_player));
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
    }
}
