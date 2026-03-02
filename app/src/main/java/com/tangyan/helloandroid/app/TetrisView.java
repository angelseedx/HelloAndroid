package com.tangyan.helloandroid.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;

import java.util.Random;

public class TetrisView extends View {
    private static final int ROWS = 20;
    private static final int COLS = 10;
    private static final int[][][][] SHAPES = new int[][][][]{
            { // I
                    {{0, 1}, {1, 1}, {2, 1}, {3, 1}},
                    {{2, 0}, {2, 1}, {2, 2}, {2, 3}},
                    {{0, 2}, {1, 2}, {2, 2}, {3, 2}},
                    {{1, 0}, {1, 1}, {1, 2}, {1, 3}}
            },
            { // J
                    {{0, 0}, {0, 1}, {1, 1}, {2, 1}},
                    {{1, 0}, {2, 0}, {1, 1}, {1, 2}},
                    {{0, 1}, {1, 1}, {2, 1}, {2, 2}},
                    {{1, 0}, {1, 1}, {0, 2}, {1, 2}}
            },
            { // L
                    {{2, 0}, {0, 1}, {1, 1}, {2, 1}},
                    {{1, 0}, {1, 1}, {1, 2}, {2, 2}},
                    {{0, 1}, {1, 1}, {2, 1}, {0, 2}},
                    {{0, 0}, {1, 0}, {1, 1}, {1, 2}}
            },
            { // O
                    {{1, 0}, {2, 0}, {1, 1}, {2, 1}},
                    {{1, 0}, {2, 0}, {1, 1}, {2, 1}},
                    {{1, 0}, {2, 0}, {1, 1}, {2, 1}},
                    {{1, 0}, {2, 0}, {1, 1}, {2, 1}}
            },
            { // S
                    {{1, 0}, {2, 0}, {0, 1}, {1, 1}},
                    {{1, 0}, {1, 1}, {2, 1}, {2, 2}},
                    {{1, 1}, {2, 1}, {0, 2}, {1, 2}},
                    {{0, 0}, {0, 1}, {1, 1}, {1, 2}}
            },
            { // T
                    {{1, 0}, {0, 1}, {1, 1}, {2, 1}},
                    {{1, 0}, {1, 1}, {2, 1}, {1, 2}},
                    {{0, 1}, {1, 1}, {2, 1}, {1, 2}},
                    {{1, 0}, {0, 1}, {1, 1}, {1, 2}}
            },
            { // Z
                    {{0, 0}, {1, 0}, {1, 1}, {2, 1}},
                    {{2, 0}, {1, 1}, {2, 1}, {1, 2}},
                    {{0, 1}, {1, 1}, {1, 2}, {2, 2}},
                    {{1, 0}, {0, 1}, {1, 1}, {0, 2}}
            }
    };

    private static final int[] PIECE_COLORS = new int[]{
            Color.TRANSPARENT,
            Color.CYAN,
            Color.BLUE,
            Color.rgb(255, 140, 0),
            Color.YELLOW,
            Color.GREEN,
            Color.MAGENTA,
            Color.RED
    };

    private final int[][] board = new int[ROWS][COLS];
    private final Paint boardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler tickHandler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private final Runnable tickRunnable = this::tick;

    private int activeType = 0;
    private int activeRotation = 0;
    private int activeRow = 0;
    private int activeCol = 3;
    private int score = 0;
    private int clearedLines = 0;

    private boolean running = false;
    private boolean gameOver = false;

    private GameEventListener gameEventListener;

    public interface GameEventListener {
        void onScoreChanged(int score);

        void onGameOver(int finalScore);

        void onStatusChanged(String status);
    }

    public TetrisView(Context context) {
        super(context);
        init();
    }

    public TetrisView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public TetrisView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        boardPaint.setColor(Color.rgb(24, 24, 24));

        gridPaint.setColor(Color.rgb(70, 70, 70));
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(1f);

        textPaint.setColor(Color.WHITE);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(56f);
        setFocusable(true);
    }

    public void setGameEventListener(GameEventListener listener) {
        this.gameEventListener = listener;
    }

    public void startGame() {
        clearBoard();
        score = 0;
        clearedLines = 0;
        running = true;
        gameOver = false;
        notifyScoreChanged();
        notifyStatusChanged(getResources().getString(R.string.game_running));
        spawnNewPiece();
        scheduleNextTick();
        invalidate();
    }

    public void restartGame() {
        stopTicker();
        startGame();
    }

    public void pauseGame() {
        if (!running || gameOver) {
            return;
        }
        running = false;
        stopTicker();
        notifyStatusChanged(getResources().getString(R.string.game_paused));
    }

    public void resumeGame() {
        if (gameOver || running) {
            return;
        }
        running = true;
        notifyStatusChanged(getResources().getString(R.string.game_running));
        scheduleNextTick();
    }

    public void moveLeft() {
        if (!running || gameOver) {
            return;
        }
        if (canMoveTo(activeCol - 1, activeRow, activeRotation)) {
            activeCol--;
            invalidate();
        }
    }

    public void moveRight() {
        if (!running || gameOver) {
            return;
        }
        if (canMoveTo(activeCol + 1, activeRow, activeRotation)) {
            activeCol++;
            invalidate();
        }
    }

    public void rotate() {
        if (!running || gameOver) {
            return;
        }
        int nextRotation = (activeRotation + 1) % 4;
        if (canMoveTo(activeCol, activeRow, nextRotation)) {
            activeRotation = nextRotation;
        } else if (canMoveTo(activeCol - 1, activeRow, nextRotation)) {
            activeCol--;
            activeRotation = nextRotation;
        } else if (canMoveTo(activeCol + 1, activeRow, nextRotation)) {
            activeCol++;
            activeRotation = nextRotation;
        }
        invalidate();
    }

    public void softDrop() {
        if (!running || gameOver) {
            return;
        }
        if (!moveDown()) {
            lockCurrentPiece();
        }
        scheduleNextTick();
    }

    public void hardDrop() {
        if (!running || gameOver) {
            return;
        }
        while (moveDown()) {
            score += 1;
        }
        lockCurrentPiece();
        notifyScoreChanged();
        scheduleNextTick();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopTicker();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cellSize = Math.min(getWidth() / (float) COLS, getHeight() / (float) ROWS);
        if (cellSize <= 0f) {
            return;
        }

        float boardWidth = cellSize * COLS;
        float boardHeight = cellSize * ROWS;
        float startX = (getWidth() - boardWidth) / 2f;
        float startY = (getHeight() - boardHeight) / 2f;
        RectF boardRect = new RectF(startX, startY, startX + boardWidth, startY + boardHeight);
        canvas.drawRect(boardRect, boardPaint);

        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                int value = board[row][col];
                if (value != 0) {
                    drawBlock(canvas, startX, startY, cellSize, col, row, PIECE_COLORS[value]);
                }
            }
        }

        if (!gameOver) {
            int[][] activeShape = SHAPES[activeType][activeRotation];
            for (int[] block : activeShape) {
                int col = activeCol + block[0];
                int row = activeRow + block[1];
                drawBlock(canvas, startX, startY, cellSize, col, row, PIECE_COLORS[activeType + 1]);
            }
        }

        for (int row = 0; row <= ROWS; row++) {
            float y = startY + row * cellSize;
            canvas.drawLine(startX, y, startX + boardWidth, y, gridPaint);
        }
        for (int col = 0; col <= COLS; col++) {
            float x = startX + col * cellSize;
            canvas.drawLine(x, startY, x, startY + boardHeight, gridPaint);
        }

        if (gameOver) {
            canvas.drawText(getResources().getString(R.string.game_over), getWidth() / 2f, getHeight() / 2f, textPaint);
        }
    }

    private void drawBlock(Canvas canvas, float startX, float startY, float cellSize, int col, int row, int color) {
        float left = startX + col * cellSize + 2f;
        float top = startY + row * cellSize + 2f;
        float right = startX + (col + 1) * cellSize - 2f;
        float bottom = startY + (row + 1) * cellSize - 2f;
        blockPaint.setColor(color);
        blockPaint.setStyle(Paint.Style.FILL);
        canvas.drawRect(left, top, right, bottom, blockPaint);

        blockPaint.setColor(Color.argb(120, 255, 255, 255));
        blockPaint.setStyle(Paint.Style.STROKE);
        blockPaint.setStrokeWidth(2f);
        canvas.drawRect(left, top, right, bottom, blockPaint);
    }

    private void tick() {
        if (!running || gameOver) {
            return;
        }
        if (!moveDown()) {
            lockCurrentPiece();
        }
        if (running && !gameOver) {
            scheduleNextTick();
        }
    }

    private boolean moveDown() {
        if (canMoveTo(activeCol, activeRow + 1, activeRotation)) {
            activeRow++;
            invalidate();
            return true;
        }
        return false;
    }

    private void lockCurrentPiece() {
        int[][] activeShape = SHAPES[activeType][activeRotation];
        for (int[] block : activeShape) {
            int col = activeCol + block[0];
            int row = activeRow + block[1];
            if (row >= 0 && row < ROWS && col >= 0 && col < COLS) {
                board[row][col] = activeType + 1;
            }
        }

        int lines = clearLines();
        if (lines > 0) {
            score += lines * lines * 100;
            clearedLines += lines;
            notifyScoreChanged();
        }

        spawnNewPiece();
        invalidate();
    }

    private int clearLines() {
        int linesCleared = 0;
        for (int row = ROWS - 1; row >= 0; row--) {
            boolean full = true;
            for (int col = 0; col < COLS; col++) {
                if (board[row][col] == 0) {
                    full = false;
                    break;
                }
            }
            if (full) {
                linesCleared++;
                for (int moveRow = row; moveRow > 0; moveRow--) {
                    System.arraycopy(board[moveRow - 1], 0, board[moveRow], 0, COLS);
                }
                for (int col = 0; col < COLS; col++) {
                    board[0][col] = 0;
                }
                row++;
            }
        }
        return linesCleared;
    }

    private void spawnNewPiece() {
        activeType = random.nextInt(SHAPES.length);
        activeRotation = 0;
        activeRow = 0;
        activeCol = 3;
        if (!canMoveTo(activeCol, activeRow, activeRotation)) {
            running = false;
            gameOver = true;
            stopTicker();
            notifyStatusChanged(getResources().getString(R.string.game_over));
            if (gameEventListener != null) {
                gameEventListener.onGameOver(score);
            }
        }
    }

    private boolean canMoveTo(int targetCol, int targetRow, int rotation) {
        int[][] shape = SHAPES[activeType][rotation];
        for (int[] block : shape) {
            int col = targetCol + block[0];
            int row = targetRow + block[1];
            if (col < 0 || col >= COLS || row < 0 || row >= ROWS) {
                return false;
            }
            if (board[row][col] != 0) {
                return false;
            }
        }
        return true;
    }

    private void clearBoard() {
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                board[row][col] = 0;
            }
        }
    }

    private void scheduleNextTick() {
        stopTicker();
        tickHandler.postDelayed(tickRunnable, calculateTickDelay());
    }

    private long calculateTickDelay() {
        long delay = 650L - (clearedLines * 15L);
        return Math.max(delay, 120L);
    }

    private void stopTicker() {
        tickHandler.removeCallbacks(tickRunnable);
    }

    private void notifyScoreChanged() {
        if (gameEventListener != null) {
            gameEventListener.onScoreChanged(score);
        }
    }

    private void notifyStatusChanged(String status) {
        if (gameEventListener != null) {
            gameEventListener.onStatusChanged(status);
        }
    }
}
