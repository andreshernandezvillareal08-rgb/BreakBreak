package main.java.com.breakbreak.events;

import main.java.com.breakbreak.components.BlockComponent;
import main.java.com.breakbreak.components.BorderComponent;
import main.java.com.breakbreak.components.PaddleComponent;
import main.java.com.breakbreak.components.PowerUpComponent;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class PowerUpManager {

    private enum SizeEffect {
        NONE,
        PINK_WIDE,
        RED_NARROW
    }

    private static final double DROP_CHANCE = 0.35;
    private static final int LASER_DURATION_MS = 5000;
    private static final int LASER_FIRE_INTERVAL_MS = 320;
    private static final int LASER_SPEED_PX = 10;
    private static final int LASER_WIDTH = 8;
    private static final int LASER_HEIGHT = 20;

    private static final int PINK_DURATION_MS = 7000;
    private static final int PINK_EXPAND_DELTA_PX = 30;
    private static final int MAX_PADDLE_WIDTH = 180;

    private static final int RED_DURATION_MS = 10000;
    private static final int RED_SHRINK_DELTA_PX = 15;
    private static final int MIN_PADDLE_WIDTH = 28;

    private final JPanel gameArea;
    private final PaddleComponent paddle;
    private final BorderComponent border;
    private final List<PowerUpComponent> activePowerUps;
    private final List<LaserProjectile> activeLasers;
    private final Random random;

    private BlockComponent[][] blocks;
    private List<BlockComponent> blockList;
    private GameLoop gameLoop;
    private Timer updateTimer;
    private boolean enPausa = false;

    private int laserRemainingMs = 0;
    private int laserFireCooldownMs = 0;
    private ImageIcon laserIcon;

    private SizeEffect activeSizeEffect = SizeEffect.NONE;
    private int sizeEffectRemainingMs = 0;
    private Integer basePaddleWidth = null;

    public PowerUpManager(JPanel gameArea, PaddleComponent paddle, BorderComponent border) {
        this.gameArea = gameArea;
        this.paddle = paddle;
        this.border = border;
        this.activePowerUps = new ArrayList<>();
        this.activeLasers = new ArrayList<>();
        this.random = new Random();
        this.laserIcon = cargarIconoLaser();

        iniciarBucleActualizacion();
    }

    public void setBlocks(BlockComponent[][] blocks) {
        this.blocks = blocks;
    }

    public void setBlockList(List<BlockComponent> blockList) {
        this.blockList = blockList;
    }

    public void setGameLoop(GameLoop gameLoop) {
        this.gameLoop = gameLoop;
    }

    public void onBlockDestroyed(BlockComponent block) {
        if (random.nextDouble() <= DROP_CHANCE) {
            PowerUpComponent.Type[] types = PowerUpComponent.Type.values();
            PowerUpComponent.Type randomType = types[random.nextInt(types.length)];

            int x = block.getX() + (block.getWidth() / 2) - 20;
            int y = block.getY() + block.getHeight();

            PowerUpComponent powerUp = new PowerUpComponent(x, y, randomType);

            activePowerUps.add(powerUp);
            gameArea.add(powerUp);
            gameArea.setComponentZOrder(powerUp, 0);

            gameArea.revalidate();
            gameArea.repaint();
        }
    }

    public void clearAll() {
        clear();
    }

    public void clear() {
        for (PowerUpComponent powerUp : activePowerUps) {
            gameArea.remove(powerUp);
        }
        activePowerUps.clear();

        for (LaserProjectile laser : activeLasers) {
            gameArea.remove(laser.label);
        }
        activeLasers.clear();

        laserRemainingMs = 0;
        laserFireCooldownMs = 0;

        restaurarEfectoTamanoPaddle();

        gameArea.revalidate();
        gameArea.repaint();
    }

    public void pause() {
        enPausa = true;
    }

    public void resume() {
        enPausa = false;
    }

    private void iniciarBucleActualizacion() {
        updateTimer = new Timer(20, e -> actualizarTodo());
        updateTimer.start();
    }

    private void actualizarTodo() {
        if (enPausa) {
            return;
        }

        actualizarPowerUps();
        actualizarEfectoLaser(20);
        actualizarEfectoTamanoPaddle(20);
        gameArea.repaint();
    }

    private void activarEfectoTamanoExclusivo(SizeEffect nuevoEfecto, int duracionMs) {
        if (paddle == null) {
            return;
        }
        if (basePaddleWidth == null) {
            basePaddleWidth = paddle.getWidth();
        }

        activeSizeEffect = nuevoEfecto;
        sizeEffectRemainingMs = duracionMs;

        int anchoObjetivo;
        if (nuevoEfecto == SizeEffect.PINK_WIDE) {
            anchoObjetivo = Math.min(MAX_PADDLE_WIDTH, basePaddleWidth + PINK_EXPAND_DELTA_PX);
        } else if (nuevoEfecto == SizeEffect.RED_NARROW) {
            anchoObjetivo = Math.max(MIN_PADDLE_WIDTH, basePaddleWidth - RED_SHRINK_DELTA_PX);
        } else {
            anchoObjetivo = basePaddleWidth;
        }

        paddle.setSize(anchoObjetivo, paddle.getHeight());
        gameArea.revalidate();
        gameArea.repaint();
    }

    private void actualizarEfectoTamanoPaddle(int deltaMs) {
        if (activeSizeEffect == SizeEffect.NONE) {
            return;
        }

        sizeEffectRemainingMs = Math.max(0, sizeEffectRemainingMs - deltaMs);
        if (sizeEffectRemainingMs == 0) {
            restaurarEfectoTamanoPaddle();
            gameArea.revalidate();
            gameArea.repaint();
        }
    }

    private void restaurarEfectoTamanoPaddle() {
        activeSizeEffect = SizeEffect.NONE;
        sizeEffectRemainingMs = 0;
        if (basePaddleWidth != null && paddle != null) {
            paddle.setSize(basePaddleWidth, paddle.getHeight());
            basePaddleWidth = null;
        }
    }

    private void actualizarPowerUps() {
        if (activePowerUps.isEmpty()) {
            return;
        }

        Rectangle innerBounds = border.getInnerBounds();
        Iterator<PowerUpComponent> iterator = activePowerUps.iterator();

        while (iterator.hasNext()) {
            PowerUpComponent powerUp = iterator.next();

            powerUp.fall();

            // Colisión con la paleta
            if (powerUp.getBounds().intersects(paddle.getBounds())) {
                aplicarEfecto(powerUp.getType());
                gameArea.remove(powerUp);
                iterator.remove();
                continue;
            }

            // Si sale del área de juego por abajo
            if (powerUp.getY() > innerBounds.y + innerBounds.height) {
                gameArea.remove(powerUp);
                iterator.remove();
            }
        }
    }

    private void actualizarEfectoLaser(int deltaMs) {
        if (laserRemainingMs > 0) {
            laserRemainingMs = Math.max(0, laserRemainingMs - deltaMs);
            laserFireCooldownMs -= deltaMs;

            if (laserFireCooldownMs <= 0) {
                dispararLaserDesdePaddle();
                laserFireCooldownMs = LASER_FIRE_INTERVAL_MS;
            }
        }

        if (activeLasers.isEmpty()) {
            return;
        }

        Rectangle innerBounds = border.getInnerBounds();
        Iterator<LaserProjectile> iterator = activeLasers.iterator();

        while (iterator.hasNext()) {
            LaserProjectile laser = iterator.next();
            int nextY = laser.label.getY() - LASER_SPEED_PX;
            laser.label.setLocation(laser.label.getX(), nextY);

            if (nextY + laser.label.getHeight() < innerBounds.y) {
                gameArea.remove(laser.label);
                iterator.remove();
                continue;
            }

            if (impactoConBloque(laser.label.getBounds())) {
                gameArea.remove(laser.label);
                iterator.remove();
            }
        }
    }

    private void dispararLaserDesdePaddle() {
        if (paddle == null || gameArea == null) {
            return;
        }

        int spawnY = paddle.getY() - LASER_HEIGHT;
        int leftX = paddle.getX() + 4;
        int rightX = paddle.getX() + paddle.getWidth() - LASER_WIDTH - 4;

        crearProyectilLaser(leftX, spawnY);
        if (rightX > leftX + LASER_WIDTH) {
            crearProyectilLaser(rightX, spawnY);
        }

        reproducirSonidoRecurso("laser");

        gameArea.revalidate();
        gameArea.repaint();
    }

    private void crearProyectilLaser(int x, int y) {
        JLabel laserLabel;
        if (laserIcon != null) {
            laserLabel = new JLabel(laserIcon);
        } else {
            laserLabel = new JLabel() {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    g.setColor(Color.CYAN);
                    g.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                }
            };
            laserLabel.setOpaque(false);
        }

        laserLabel.setBounds(x, y, LASER_WIDTH, LASER_HEIGHT);
        activeLasers.add(new LaserProjectile(laserLabel));
        gameArea.add(laserLabel);
        gameArea.setComponentZOrder(laserLabel, 0);
    }

    private boolean impactoConBloque(Rectangle laserBounds) {
        if (blocks != null) {
            for (int r = 0; r < blocks.length; r++) {
                if (blocks[r] == null) {
                    continue;
                }
                for (int c = 0; c < blocks[r].length; c++) {
                    BlockComponent block = blocks[r][c];
                    if (block != null && block.isVisible() && !block.isDestroyed()) {
                        Rectangle blockRect = getBoundsInGameArea(block);
                        if (blockRect != null && laserBounds.intersects(blockRect)) {
                            procesarGolpeBloquePorLaser(block, r, c);
                            return true;
                        }
                    }
                }
            }
        }

        if (blockList != null) {
            for (BlockComponent block : blockList) {
                if (block != null && block.isVisible() && !block.isDestroyed()) {
                    Rectangle blockRect = getBoundsInGameArea(block);
                    if (blockRect != null && laserBounds.intersects(blockRect)) {
                        procesarGolpeBloquePorLaser(block, -1, -1);
                        return true;
                    }
                }
            }
        }

        for (Component comp : gameArea.getComponents()) {
            if (comp instanceof BlockComponent) {
                BlockComponent block = (BlockComponent) comp;
                if (block.isVisible() && !block.isDestroyed()) {
                    Rectangle blockRect = getBoundsInGameArea(block);
                    if (blockRect != null && laserBounds.intersects(blockRect)) {
                        procesarGolpeBloquePorLaser(block, -1, -1);
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private void procesarGolpeBloquePorLaser(BlockComponent block, int row, int col) {
        block.hit();
        reproducirSonidoPowerUp("block.wav");

        if (block.isDestroyed()) {
            reproducirSonidoPowerUp("blockbreakr.wav");
            block.setVisible(false);
            gameArea.remove(block);

            if (blocks != null) {
                if (row >= 0 && col >= 0 && row < blocks.length && col < blocks[row].length) {
                    blocks[row][col] = null;
                } else {
                    for (int r = 0; r < blocks.length; r++) {
                        if (blocks[r] == null) continue;
                        for (int c = 0; c < blocks[r].length; c++) {
                            if (blocks[r][c] == block) {
                                blocks[r][c] = null;
                            }
                        }
                    }
                }
            }

            if (gameLoop != null) {
                gameLoop.addScore(100);
            }

            gameArea.revalidate();
            gameArea.repaint();
        }
    }

    private Rectangle getBoundsInGameArea(Component comp) {
        if (comp == null) {
            return null;
        }
        if (comp.getParent() == null || comp.getParent() == gameArea || gameArea == null) {
            return comp.getBounds();
        }
        return SwingUtilities.convertRectangle(comp.getParent(), comp.getBounds(), gameArea);
    }

    private ImageIcon cargarIconoLaser() {
        String[] rutas = {"/images/laser.png", "/image/laser.png", "laser.png"};
        for (String ruta : rutas) {
            try {
                URL url = getClass().getResource(ruta);
                if (url != null) {
                    ImageIcon raw = new ImageIcon(url);
                    if (raw.getIconWidth() > 0) {
                        Image scaled = raw.getImage().getScaledInstance(LASER_WIDTH, LASER_HEIGHT, Image.SCALE_SMOOTH);
                        return new ImageIcon(scaled);
                    }
                }
                File file = new File(ruta);
                if (!file.exists()) {
                    String normalized = ruta.startsWith("/") ? ruta : "/" + ruta;
                    file = new File("src/main/resources" + normalized);
                }
                if (file.exists() && file.isFile()) {
                    ImageIcon raw = new ImageIcon(file.getAbsolutePath());
                    if (raw.getIconWidth() > 0) {
                        Image scaled = raw.getImage().getScaledInstance(LASER_WIDTH, LASER_HEIGHT, Image.SCALE_SMOOTH);
                        return new ImageIcon(scaled);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private void reproducirSonidoRecurso(String nombreBase) {
        if (nombreBase == null || nombreBase.isBlank()) {
            return;
        }
        String[] candidatos = nombreBase.contains(".")
                ? new String[]{"/audio/" + nombreBase}
                : new String[]{"/audio/" + nombreBase + ".wav", "/audio/" + nombreBase + ".au", "/audio/" + nombreBase + ".aiff"};

        for (String ruta : candidatos) {
            try {
                URL url = getClass().getResource(ruta);
                if (url != null) {
                    AudioInputStream audioStream = AudioSystem.getAudioInputStream(url);
                    Clip clip = AudioSystem.getClip();
                    clip.open(audioStream);
                    clip.start();
                    return;
                }
            } catch (Exception ignored) {
            }
        }
        System.err.println("No se pudo reproducir el sonido de recurso: " + nombreBase);
    }

    private void reproducirSonidoPowerUp(String nombreArchivo) {
        reproducirSonidoRecurso(nombreArchivo);
    }

    private void aplicarEfecto(PowerUpComponent.Type type) {
        System.out.println("✨ ¡Power-up atrapado: " + type.name() + "!");

        switch (type) {
            case W_PINK:
                reproducirSonidoPowerUp("powerupwpink.wav");
                activarEfectoTamanoExclusivo(SizeEffect.PINK_WIDE, PINK_DURATION_MS);
                break;

            case L_RED:
                reproducirSonidoRecurso("debuff");
                activarEfectoTamanoExclusivo(SizeEffect.RED_NARROW, RED_DURATION_MS);
                break;

            case E_BLUE:
                laserRemainingMs = LASER_DURATION_MS;
                laserFireCooldownMs = 0;
                dispararLaserDesdePaddle();
                break;

            default:
                break;
        }

        gameArea.revalidate();
        gameArea.repaint();
    }

    private static final class LaserProjectile {
        final JLabel label;

        LaserProjectile(JLabel label) {
            this.label = label;
        }
    }
}