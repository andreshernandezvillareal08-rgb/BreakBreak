package main.java.com.breakbreak.events;

import main.java.com.breakbreak.components.*;
import main.java.com.breakbreak.enums.State;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.swing.*;
import java.awt.*;
import java.net.URL;

public class GameLoop implements Runnable {
    private static final long BLOCK_HIT_COOLDOWN_MS = 120L;

    private final JPanel gameArea;
    private final BallComponent ball;
    private final PaddleComponent paddle;
    private final BorderComponent border;
    private BlockComponent[][] blocks;
    private PowerUpManager powerUpManager;

    private State state = State.READY;
    private Thread thread;
    private int score = 0;
    private int lives = 3;
    private long ultimoSonidoReboteMs = 0;
    private BlockComponent ultimoBloqueGolpeado = null;
    private long ultimoGolpeBloqueMs = 0;

    public GameLoop(JPanel gameArea, BallComponent ball, PaddleComponent paddle, BorderComponent border, BlockComponent[][] blocks) {
        this.gameArea = gameArea;
        this.ball = ball;
        this.paddle = paddle;
        this.border = border;
        this.blocks = blocks;
    }

    public void setPowerUpManager(PowerUpManager powerUpManager) {
        this.powerUpManager = powerUpManager;
    }

    public State getState() { return state; }
    public int getScore() { return score; }
    public void addScore(int points) { this.score += points; }
    public int getLives() { return lives; }
    public void setBlocks(BlockComponent[][] blocks) { this.blocks = blocks; }

    public void start() {
        if (state == State.RUNNING) return;
        state = State.RUNNING;
        thread = new Thread(this);
        thread.start();
    }

    public void pause() {
        state = State.PAUSED;
    }

    public void reset() {
        state = State.READY;
        score = 0;
        lives = 3;
        ultimoBloqueGolpeado = null;
        ultimoGolpeBloqueMs = 0;
    }

    @Override
    public void run() {
        while (state == State.RUNNING) {
            update();
            gameArea.repaint();
            try {
                Thread.sleep(16);
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    private void reproducirSonidoReboteLimitado(String nombreArchivo, float decibelios) {
        long ahora = System.currentTimeMillis();
        if (ahora - ultimoSonidoReboteMs < 60) {
            return;
        }
        ultimoSonidoReboteMs = ahora;
        reproducirSonido(nombreArchivo, decibelios);
    }

    private void reproducirSonido(String nombreArchivo, float decibelios) {
        try {
            URL url = getClass().getResource("/audio/" + nombreArchivo);
            if (url != null) {
                AudioInputStream audioStream = AudioSystem.getAudioInputStream(url);
                Clip clip = AudioSystem.getClip();
                clip.open(audioStream);

                if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                    FloatControl gainControl = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                    float min = gainControl.getMinimum();
                    float max = gainControl.getMaximum();
                    float valorFinal = Math.max(min, Math.min(max, decibelios));
                    gainControl.setValue(valorFinal);
                }

                clip.start();
            }
        } catch (Exception e) {
            System.err.println("Error al reproducir el sonido " + nombreArchivo + ": " + e.getMessage());
        }
    }

    private int contarBloquesRestantes() {
        if (blocks == null) {
            return 0;
        }
        int count = 0;
        for (int r = 0; r < blocks.length; r++) {
            if (blocks[r] == null) {
                continue;
            }
            for (int c = 0; c < blocks[r].length; c++) {
                BlockComponent b = blocks[r][c];
                if (b != null && b.isVisible() && !b.isDestroyed()) {
                    count++;
                }
            }
        }
        return count;
    }

    private void update() {
        if (state != State.RUNNING) return;

        ball.setLocation(ball.getX() + ball.getVx(), ball.getY() + ball.getVy());

        Rectangle area = border.getInnerBounds();
        Rectangle ballBounds = ball.getBounds();

        // 1. Colisión con paredes izquierda y derecha
        if (ballBounds.x <= area.x) {
            ball.setLocation(area.x + 1, ballBounds.y);
            ball.setVx(Math.max(2, Math.abs(ball.getVx())));
            if (Math.abs(ball.getVy()) < 2) {
                ball.setVy(ball.getVy() < 0 ? -2 : 2);
            }
            reproducirSonidoReboteLimitado("block.wav", 0.0f);
        } else if (ballBounds.x + ballBounds.width >= area.x + area.width) {
            ball.setLocation(area.x + area.width - ballBounds.width - 1, ballBounds.y);
            ball.setVx(-Math.max(2, Math.abs(ball.getVx())));
            if (Math.abs(ball.getVy()) < 2) {
                ball.setVy(ball.getVy() < 0 ? -2 : 2);
            }
            reproducirSonidoReboteLimitado("block.wav", 0.0f);
        }

        // 2. Colisión con el techo
        if (ballBounds.y <= area.y) {
            ball.setLocation(ballBounds.x, area.y + 1);
            ball.setVy(Math.max(2, Math.abs(ball.getVy())));
            reproducirSonidoReboteLimitado("block.wav", 0.0f);
        }

        // 3. Colisión con el suelo (Pierde una vida)
        if (ballBounds.y + ballBounds.height >= area.y + area.height) {
            lives--;
            if (lives <= 0) {
                state = State.GAME_OVER;
            } else {
                ball.setLocation(area.x + (area.width / 2) - (ball.getWidth() / 2), area.y + 380);
                ball.setVx(3);
                ball.setVy(-3);
                state = State.READY;
            }
            return;
        }

        // 4. Colisión con la paleta (Paddle)
        if (ballBounds.intersects(paddle.getBounds())) {
            ball.setLocation(ballBounds.x, paddle.getY() - ballBounds.height - 1);

            int paddleCenter = paddle.getX() + paddle.getWidth() / 2;
            int ballCenter = ballBounds.x + ballBounds.width / 2;
            int offset = ballCenter - paddleCenter;
            double hitFactor = (double) offset / (paddle.getWidth() / 2);

            int newVx = (int) (hitFactor * 5);
            if (newVx == 0) newVx = 1;
            ball.setVx(newVx);
            ball.setVy(-Math.max(2, Math.abs(ball.getVy())));

            reproducirSonido("bounce.wav", 0.0f);
        }

        // 5. Colisión con los bloques (AABB Preciso + cooldown por bloque)
        if (blocks != null) {
            long ahora = System.currentTimeMillis();
            outerLoop:
            for (int r = 0; r < blocks.length; r++) {
                for (int c = 0; c < blocks[r].length; c++) {
                    BlockComponent block = blocks[r][c];
                    if (block != null && block.isVisible() && !block.isDestroyed() && ballBounds.intersects(block.getBounds())) {
                        if (block == ultimoBloqueGolpeado && (ahora - ultimoGolpeBloqueMs) < BLOCK_HIT_COOLDOWN_MS) {
                            continue;
                        }

                        Rectangle blockBounds = block.getBounds();

                        int overlapLeft = (ballBounds.x + ballBounds.width) - blockBounds.x;
                        int overlapTop = (ballBounds.y + ballBounds.height) - blockBounds.y;
                        int actualOverlapRight = (blockBounds.x + blockBounds.width) - ballBounds.x;
                        int actualOverlapBottom = (blockBounds.y + blockBounds.height) - ballBounds.y;

                        int minX = Math.min(overlapLeft, actualOverlapRight);
                        int minY = Math.min(overlapTop, actualOverlapBottom);

                        if (minX < minY) {
                            if (overlapLeft < actualOverlapRight) {
                                ball.setLocation(blockBounds.x - ballBounds.width - 1, ball.getY());
                            } else {
                                ball.setLocation(blockBounds.x + blockBounds.width + 1, ball.getY());
                            }
                            ball.setVx(-ball.getVx());
                            if (Math.abs(ball.getVy()) < 2) {
                                ball.setVy(ball.getVy() < 0 ? -2 : 2);
                            }
                        } else {
                            if (overlapTop < actualOverlapBottom) {
                                ball.setLocation(ball.getX(), blockBounds.y - blockBounds.height - 1);
                            } else {
                                ball.setLocation(ball.getX(), blockBounds.y + blockBounds.height + 1);
                            }
                            ball.setVy(-ball.getVy());
                        }

                        ultimoBloqueGolpeado = block;
                        ultimoGolpeBloqueMs = ahora;

                        reproducirSonidoReboteLimitado("block.wav", 0.0f);

                        block.hit();
                        if (block.isDestroyed()) {
                            score += 100;

                            if (powerUpManager != null && contarBloquesRestantes() > 1) {
                                powerUpManager.onBlockDestroyed(block);
                            }

                            reproducirSonido("blockbreakr.wav", 5.0f);

                            block.setVisible(false);
                            gameArea.remove(block);
                            blocks[r][c] = null;

                            if (verificarVictoria()) {
                                state = State.WIN;
                                break outerLoop;
                            }
                        }

                        gameArea.revalidate();
                        gameArea.repaint();
                        break outerLoop;
                    }
                }
            }
        }
    }

    private boolean verificarVictoria() {
        for (int r = 0; r < blocks.length; r++) {
            for (int c = 0; c < blocks[r].length; c++) {
                if (blocks[r][c] != null && blocks[r][c].isVisible() && !blocks[r][c].isDestroyed()) {
                    return false;
                }
            }
        }
        return true;
    }
}