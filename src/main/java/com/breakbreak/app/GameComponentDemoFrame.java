package main.java.com.breakbreak.app;

import jakarta.persistence.EntityManagerFactory;
import main.java.com.breakbreak.brickbreak.config.HibernateUtil;
import main.java.com.breakbreak.brickbreak.dao.LevelDAO;
import main.java.com.breakbreak.brickbreak.dao.ScoreDAO;
import main.java.com.breakbreak.brickbreak.entity.Level;
import main.java.com.breakbreak.brickbreak.service.ScoreService;
import main.java.com.breakbreak.components.*;
import main.java.com.breakbreak.enums.State;
import main.java.com.breakbreak.events.GameLoop;
import main.java.com.breakbreak.events.PowerUpManager;
import main.java.com.breakbreak.util.Score;
import main.java.com.breakbreak.util.ScoreManager;

import javax.imageio.ImageIO;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GameComponentDemoFrame extends JFrame {

    private JPanel mainPanel;
    private JLabel titleLabel;
    private JPanel gameArea;
    private JPanel bottomPanel;
    private JButton playButton;
    private JButton exitButton;

    // Componentes del Panel de Game Over definidos en el .form
    private JPanel gameOverPanel;
    private JLabel labelGameOver;
    private JButton btnSalirGO;
    private JButton btnVolverJugar;

    // Panel de Victoria sobre gameArea
    private JPanel winPanel;
    private boolean winFlowActive = false;
    private boolean wonAllLevels = false;

    // Top 20 y panel de captura de nombre
    private final ScoreManager scoreManager = ScoreManager.getInstance();
    private NameEntryPanel nameEntryPanel;
    private boolean gameOverFlowStarted = false;

    // Persistencia de niveles y puntajes en BD
    private final LevelDAO levelDAO;
    private final ScoreDAO scoreDAO;
    private final ScoreService scoreService;
    private List<Level> editorLevels = new ArrayList<>();
    private int currentLevelIndex = 0;
    private String currentAudioPath = "/audio/musica.wav";
    private JLabel backgroundLabel;

    JPanel RecordPanel;
    JPanel ScorePanel;
    JPanel LivePanel;
    JPanel LevelPanel;

    private NumberComponent scoreDisplay;
    private NumberComponent recordDisplay;
    private NumberComponent levelDisplay;
    private LivesComponent livesDisplay;

    private Clip clipMusica;
    private long posicionMusicaActual = 0;
    private boolean musicaPausadaManualmente = false;

    private BallComponent ball;
    private PaddleComponent paddle;
    private BorderComponent border;
    private GameLoop gameLoop;
    private Timer collisionChecker;
    private int initialBallX;
    private int initialBallY;
    private List<BlockComponent> blockList = new ArrayList<>();
    private BlockComponent[][] blockArray;
    private PowerUpManager powerUpManager;

    private int score = 0;
    private int record = 0;
    private int lives = 3;
    private int level = 1;

    private static final int GAME_AREA_WIDTH = 584;
    private static final int GAME_AREA_HEIGHT = 580;

    public GameComponentDemoFrame() {
        UIManager.put("Button.disabledText", Color.WHITE);
        EntityManagerFactory factory = HibernateUtil.getEntityManagerFactory();
        this.levelDAO = new LevelDAO(factory);
        this.scoreDAO = new ScoreDAO(factory);
        this.scoreService = new ScoreService(this.scoreDAO);

        cargarNivelesDesdeBD();

        scoreManager.load();
        List<Score> topScores = scoreManager.getTopScores();
        if (!topScores.isEmpty()) {
            record = topScores.get(0).getScore();
        }
        sincronizarRecordConBD();

        setContentPane(mainPanel);
        setTitle("BreakBreak - Laboratorio de Componentes Visuales");
        setSize(865, 650);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setResizable(false);

        Color azulCyan = new Color(0, 130, 160);
        if (mainPanel != null) {
            mainPanel.setBackground(azulCyan);
        }
        if (bottomPanel != null) {
            bottomPanel.setOpaque(true);
            bottomPanel.setBackground(azulCyan);
        }
        if (titleLabel != null) {
            titleLabel.setFont(new Font("SansSerif", Font.BOLD, 26));
            titleLabel.setForeground(Color.WHITE);
            titleLabel.setHorizontalAlignment(SwingConstants.CENTER);
        }

        configurarPanelesHUDForm();
        cargarBordesBotonesPrincipales();
        cargarElementosJuego();
        configurarPanelNombre();

        if (gameOverPanel != null) {
            gameOverPanel.setVisible(false);
        }
        if (btnVolverJugar != null) {
            btnVolverJugar.addActionListener(e -> reiniciarJuegoCompleto());
        }
        if (btnSalirGO != null) {
            btnSalirGO.addActionListener(e -> System.exit(0));
        }

        iniciarMonitorDeColision();

        if (exitButton != null) {
            exitButton.addActionListener(ev -> System.exit(0));
        }

        if (playButton != null) {
            playButton.addActionListener(ev -> {
                if (winFlowActive) {
                    return;
                }
                if (gameLoop != null) {
                    State currentState = gameLoop.getState();
                    if (currentState == State.READY || currentState == State.PAUSED || currentState == State.GAME_OVER) {
                        if (currentState == State.GAME_OVER) {
                            reiniciarJuegoCompleto();
                        } else {
                            gameLoop.start();
                            reanudarIniciarMusica();
                            if (powerUpManager != null) {
                                powerUpManager.resume();
                            }
                            aplicarBordes3PiezasABoton(playButton, "Pausa", 180, 42);
                        }
                    } else if (currentState == State.RUNNING) {
                        gameLoop.pause();
                        pausarMusica();
                        if (powerUpManager != null) {
                            powerUpManager.pause();
                        }
                        aplicarBordes3PiezasABoton(playButton, "Jugar", 180, 42);
                    }
                }
            });
        }
    }

    private void establecerControlesPrincipalesHabilitados(boolean habilitado) {
        if (playButton != null) {
            playButton.setEnabled(habilitado);
            playButton.setForeground(Color.WHITE);
        }
        if (exitButton != null) {
            exitButton.setEnabled(habilitado);
            exitButton.setForeground(Color.WHITE);
        }
    }

    private void destruirPanelVictoria() {
        winFlowActive = false;
        if (winPanel != null) {
            winPanel.setVisible(false);
            winPanel.setEnabled(false);
            for (Component c : winPanel.getComponents()) {
                c.setVisible(false);
                c.setEnabled(false);
            }
            winPanel.removeAll();
            if (gameArea != null) {
                gameArea.remove(winPanel);
            }
            winPanel = null;
        }
        if (gameArea != null) {
            gameArea.revalidate();
            gameArea.repaint();
        }
    }

    private void cargarNivelesDesdeBD() {
        editorLevels = new ArrayList<>();
        try {
            List<Level> dbLevels = levelDAO.getAllLevels();
            if (dbLevels != null) {
                for (Level lvl : dbLevels) {
                    if (lvl != null) {
                        editorLevels.add(lvl);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("No se pudieron cargar niveles desde BD: " + e.getMessage());
        }
        currentLevelIndex = 0;
        if (!editorLevels.isEmpty()
                && editorLevels.get(0).getBackgroundAudio() != null
                && !editorLevels.get(0).getBackgroundAudio().isBlank()) {
            currentAudioPath = editorLevels.get(0).getBackgroundAudio().trim();
        }
    }

    private void sincronizarRecordConBD() {
        try {
            List<main.java.com.breakbreak.brickbreak.entity.Score> dbScores = scoreService.getAllScores();
            if (dbScores != null) {
                for (main.java.com.breakbreak.brickbreak.entity.Score s : dbScores) {
                    if (s != null && s.getScore() > record) {
                        record = s.getScore();
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private Level getNivelActual() {
        if (editorLevels == null || editorLevels.isEmpty()) {
            return null;
        }
        if (currentLevelIndex < 0 || currentLevelIndex >= editorLevels.size()) {
            return null;
        }
        return editorLevels.get(currentLevelIndex);
    }

    private int[][] parsearEsquemaNivel(String schema, int rows, int cols) {
        int[][] grid = new int[rows][cols];
        if (schema == null || schema.isBlank()) {
            return null;
        }
        String[] splitRows = schema.split("[,;\\n]+");
        boolean tieneAlgunaCelda = false;
        for (int r = 0; r < rows && r < splitRows.length; r++) {
            String rowText = splitRows[r].trim();
            for (int c = 0; c < cols && c < rowText.length(); c++) {
                char ch = rowText.charAt(c);
                if (ch >= '0' && ch <= '6') {
                    grid[r][c] = ch - '0';
                    if (grid[r][c] > 0) {
                        tieneAlgunaCelda = true;
                    }
                }
            }
        }
        return tieneAlgunaCelda ? grid : null;
    }

    private String imagenBloquePorCodigo(int code) {
        return switch (code) {
            case 1 -> "/images/block-aqua.png";
            case 2 -> "/images/block-blue.png";
            case 3 -> "/images/block-cyan.png";
            case 4 -> "/images/block-green.png";
            case 5 -> "/images/block-orange.png";
            case 6 -> "/images/block-yellow.png";
            default -> "/images/block-blue.png";
        };
    }

    private void aplicarFondoDeNivel(Level lvl) {
        String bgPath = (lvl != null && lvl.getBackgroundImage() != null && !lvl.getBackgroundImage().isBlank())
                ? lvl.getBackgroundImage().trim()
                : "/images/background.png";
        ImageIcon iconoFondo = cargarImagenComoIcono(bgPath, GAME_AREA_WIDTH, GAME_AREA_HEIGHT);
        if (backgroundLabel != null && iconoFondo != null) {
            backgroundLabel.setIcon(iconoFondo);
            backgroundLabel.repaint();
        }
    }

    private void aplicarAudioDeNivel(Level lvl, boolean reproducirSiEstabaSonando) {
        String audioPath = (lvl != null && lvl.getBackgroundAudio() != null && !lvl.getBackgroundAudio().isBlank())
                ? lvl.getBackgroundAudio().trim()
                : "/audio/musica.wav";
        if (!audioPath.equals(currentAudioPath)) {
            currentAudioPath = audioPath;
            boolean estabaReproduciendo = (clipMusica != null && clipMusica.isRunning())
                    || reproducirSiEstabaSonando;
            liberarClipMusica();
            asegurarClipMusicaCargado();
            if (estabaReproduciendo && !musicaPausadaManualmente) {
                reiniciarMusicaDesdeCero();
            }
        }
    }

    private ImageIcon cargarImagenComoIcono(String ruta, int ancho, int alto) {
        if (ruta == null || ruta.isBlank()) {
            return null;
        }
        URL url = resolverRecursoImagen(ruta);
        if (url != null) {
            ImageIcon raw = new ImageIcon(url);
            if (raw.getIconWidth() > 0) {
                Image scaled = raw.getImage().getScaledInstance(ancho, alto, Image.SCALE_SMOOTH);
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
                Image scaled = raw.getImage().getScaledInstance(ancho, alto, Image.SCALE_SMOOTH);
                return new ImageIcon(scaled);
            }
        }
        return null;
    }

    private void configurarPanelNombre() {
        nameEntryPanel = new NameEntryPanel();
        int x = (GAME_AREA_WIDTH - NameEntryPanel.PANEL_WIDTH) / 2;
        int y = (GAME_AREA_HEIGHT - NameEntryPanel.PANEL_HEIGHT) / 2;
        nameEntryPanel.setBounds(x, y, NameEntryPanel.PANEL_WIDTH, NameEntryPanel.PANEL_HEIGHT);
        nameEntryPanel.setVisible(false);
        gameArea.add(nameEntryPanel);

        aplicarBordes3PiezasABoton(nameEntryPanel.getConfirmButton(), "Guardar", 190, 42);
        nameEntryPanel.getConfirmButton().setBounds((NameEntryPanel.PANEL_WIDTH - 190) / 2, 196, 190, 42);
        nameEntryPanel.addConfirmActionListener(e -> saveScoreAndShowGameOver());
    }

    private void showNameEntry(int finalScore) {
        gameOverFlowStarted = true;
        if (collisionChecker != null) {
            collisionChecker.stop();
        }
        if (gameLoop != null) {
            gameLoop.pause();
        }
        destruirPanelVictoria();
        pausarMusica();
        if (powerUpManager != null) {
            powerUpManager.clearAll();
            powerUpManager.pause();
        }
        if (playButton != null) {
            aplicarBordes3PiezasABoton(playButton, "Jugar", 180, 42);
        }
        establecerControlesPrincipalesHabilitados(false);
        if (gameOverPanel != null) {
            gameOverPanel.setVisible(false);
        }
        nameEntryPanel.showWithScore(finalScore);
        nameEntryPanel.setVisible(true);
        gameArea.setComponentZOrder(nameEntryPanel, 0);
        gameArea.revalidate();
        gameArea.repaint();
    }

    private void saveScoreAndShowGameOver() {
        String playerName = nameEntryPanel.getPlayerName();
        if (playerName.isEmpty()) {
            playerName = "Jugador";
        }
        int finalScore = nameEntryPanel.getFinalScore();

        scoreManager.addScore(playerName, finalScore);
        guardarPuntajeEnBD(playerName, finalScore);

        List<Score> topScores = scoreManager.getTopScores();
        if (!topScores.isEmpty()) {
            record = topScores.get(0).getScore();
        }
        sincronizarRecordConBD();

        System.out.println("=== PUNTAJE GUARDADO: " + playerName + " - " + finalScore + " ===");
        System.out.println("=== TOP 20 PUNTAJES ===");
        for (int i = 0; i < topScores.size(); i++) {
            Score s = topScores.get(i);
            System.out.println((i + 1) + ". " + s.getPlayerName() + " - " + s.getScore());
        }

        score = finalScore;
        actualizarHUDDirecto();
        destruirPanelVictoria();

        if (nameEntryPanel != null) {
            nameEntryPanel.setVisible(false);
        }

        if (wonAllLevels) {
            wonAllLevels = false;
            if (gameOverPanel != null) {
                gameOverPanel.setVisible(false);
            }
            establecerControlesPrincipalesHabilitados(true);
            if (playButton != null) {
                aplicarBordes3PiezasABoton(playButton, "Jugar", 180, 42);
            }
            gameArea.revalidate();
            gameArea.repaint();
            return;
        }

        if (gameOverPanel != null) {
            int panelAncho = 395;
            int panelAlto = 330;
            int posX = (GAME_AREA_WIDTH - panelAncho) / 2;
            int posY = (GAME_AREA_HEIGHT - panelAlto) / 2;

            prepararPanelGameOver(panelAncho, panelAlto);
            gameOverPanel.setBounds(posX, posY, panelAncho, panelAlto);
            gameOverPanel.setVisible(true);
            gameArea.setComponentZOrder(gameOverPanel, 0);
            gameOverPanel.revalidate();
            gameOverPanel.repaint();
        }
        gameArea.revalidate();
        gameArea.repaint();
    }

    private void guardarPuntajeEnBD(String playerName, int finalScore) {
        try {
            Level nivelActual = getNivelActual();
            Long levelId = (nivelActual != null && nivelActual.getId() > 0)
                    ? nivelActual.getId()
                    : 1L;
            scoreDAO.registrarPuntuacion(playerName, finalScore, levelId);
            System.out.println("Puntaje guardado con levelId = " + levelId);
        } catch (Exception e) {
            System.err.println("No se pudo guardar el puntaje en BD: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private URL resolverRecursoImagen(String ruta) {
        URL url = getClass().getResource(ruta);
        if (url == null && ruta.startsWith("/images/")) {
            url = getClass().getResource(ruta.replace("/images/", "/image/"));
        } else if (url == null && ruta.startsWith("/image/")) {
            url = getClass().getResource(ruta.replace("/image/", "/images/"));
        }
        return url;
    }

    private ImageIcon crearIcono3Piezas(String rutaIzq, String rutaCentro, String rutaDer, int anchoTotal, int altoTotal) {
        try {
            URL urlIzq = resolverRecursoImagen(rutaIzq);
            URL urlCentro = resolverRecursoImagen(rutaCentro);
            URL urlDer = resolverRecursoImagen(rutaDer);
            if (urlIzq == null || urlCentro == null || urlDer == null) return null;

            BufferedImage imgIzq = ImageIO.read(urlIzq);
            BufferedImage imgCentro = ImageIO.read(urlCentro);
            BufferedImage imgDer = ImageIO.read(urlDer);

            int anchoIzq = imgIzq.getWidth();
            int anchoDer = imgDer.getWidth();
            int anchoCentroDestino = anchoTotal - anchoIzq - anchoDer;
            if (anchoCentroDestino < 1) anchoCentroDestino = 1;

            BufferedImage resultado = new BufferedImage(anchoTotal, altoTotal, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2d = resultado.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            g2d.drawImage(imgIzq, 0, 0, anchoIzq, altoTotal, null);
            g2d.drawImage(imgCentro, anchoIzq, 0, anchoCentroDestino, altoTotal, null);
            g2d.drawImage(imgDer, anchoTotal - anchoDer, 0, anchoDer, altoTotal, null);
            g2d.dispose();

            return new ImageIcon(resultado);
        } catch (Exception e) {
            return null;
        }
    }

    private void aplicarBordes3PiezasABoton(JButton boton, String texto, int ancho, int alto) {
        if (boton == null) return;
        ImageIcon icono = crearIcono3Piezas("/images/lb_hover.png", "/images/cb_hover.png", "/images/rb_hover.png", ancho, alto);
        if (icono != null) {
            boton.setIcon(icono);
            boton.setDisabledIcon(icono);
            boton.setText(texto);
            boton.setHorizontalTextPosition(SwingConstants.CENTER);
            boton.setVerticalTextPosition(SwingConstants.CENTER);
            boton.setForeground(Color.WHITE);
            boton.setFont(new Font("SansSerif", Font.BOLD, 13));
            boton.setFocusPainted(false);
            boton.setBorderPainted(false);
            boton.setContentAreaFilled(false);
            boton.setOpaque(false);
            boton.setPreferredSize(new Dimension(ancho, alto));
            boton.setMinimumSize(new Dimension(ancho, alto));
            boton.setMaximumSize(new Dimension(ancho, alto));
        }
    }

    private void cargarBordesBotonesPrincipales() {
        aplicarBordes3PiezasABoton(playButton, "Jugar", 180, 42);
        aplicarBordes3PiezasABoton(exitButton, "Salir", 180, 42);
    }

    private BufferedImage quitarFondoNegro(BufferedImage src) {
        if (src == null) return null;
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                int argb = src.getRGB(x, y);
                int a = (argb >>> 24) & 0xff;
                int r = (argb >>> 16) & 0xff;
                int g = (argb >>> 8) & 0xff;
                int b = argb & 0xff;
                int maxCanal = Math.max(r, Math.max(g, b));
                if (maxCanal <= 18) {
                    out.setRGB(x, y, 0x00000000);
                } else if (maxCanal < 45) {
                    int alphaFactor = (maxCanal - 18) * 255 / (45 - 18);
                    int newAlpha = Math.min(a, Math.max(0, alphaFactor));
                    out.setRGB(x, y, (newAlpha << 24) | (r << 16) | (g << 8) | b);
                } else {
                    out.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
                }
            }
        }
        return out;
    }

    private void prepararPanelVictoria(int panelAncho, int panelAlto) {
        destruirPanelVictoria();

        URL urlPanel = resolverRecursoImagen("/images/win-panel.png");
        URL urlWin = resolverRecursoImagen("/images/win.png");

        BufferedImage imgPanel = null;
        BufferedImage imgWinRaw = null;
        try {
            if (urlPanel != null) imgPanel = ImageIO.read(urlPanel);
            if (urlWin != null) imgWinRaw = ImageIO.read(urlWin);
        } catch (Exception ignored) {
        }

        final BufferedImage fondoWinPanel = imgPanel;
        final BufferedImage logoWin = quitarFondoNegro(imgWinRaw);

        winPanel = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g) {
                if (!isVisible()) {
                    return;
                }
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setComposite(AlphaComposite.SrcOver);

                if (fondoWinPanel != null) {
                    g2.drawImage(fondoWinPanel, 0, 0, getWidth(), getHeight(), this);
                }
                if (logoWin != null && logoWin.getWidth() > 0 && logoWin.getHeight() > 0) {
                    int maxW = (int) (getWidth() * 0.72);
                    int maxH = (int) (getHeight() * 0.34);
                    double scale = Math.min(
                            (double) maxW / logoWin.getWidth(),
                            (double) maxH / logoWin.getHeight()
                    );
                    int w = Math.max(1, (int) (logoWin.getWidth() * scale));
                    int h = Math.max(1, (int) (logoWin.getHeight() * scale));
                    int x = (getWidth() - w) / 2;
                    int y = 26;
                    g2.drawImage(logoWin, x, y, w, h, this);
                }
                g2.dispose();
            }
        };
        winPanel.setOpaque(false);
        winPanel.setBackground(new Color(0, 0, 0, 0));

        int posX = (GAME_AREA_WIDTH - panelAncho) / 2;
        int posY = (GAME_AREA_HEIGHT - panelAlto) / 2;
        winPanel.setBounds(posX, posY, panelAncho, panelAlto);

        int btnAncho = 195;
        int btnAlto = 42;
        int btnX = (panelAncho - btnAncho) / 2;
        int btnY = panelAlto - 92;

        boolean haySiguienteNivel = (currentLevelIndex + 1 < editorLevels.size());
        JButton btnAccion = new JButton(haySiguienteNivel ? "Siguiente Nivel" : "Guardar Puntaje");
        aplicarBordes3PiezasABoton(btnAccion, btnAccion.getText(), btnAncho, btnAlto);
        btnAccion.setBounds(btnX, btnY, btnAncho, btnAlto);
        btnAccion.setEnabled(true);
        btnAccion.setFocusable(true);
        btnAccion.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnAccion.addActionListener(e -> {
            btnAccion.setEnabled(false);
            if (winPanel != null) {
                winPanel.setVisible(false);
            }
            SwingUtilities.invokeLater(this::continuarTrasVictoria);
        });

        winPanel.add(btnAccion);
        winPanel.setComponentZOrder(btnAccion, 0);

        gameArea.add(winPanel);
        gameArea.setComponentZOrder(winPanel, 0);
    }

    private void mostrarPanelVictoria() {
        if (winFlowActive) {
            return;
        }
        winFlowActive = true;

        if (nameEntryPanel != null) {
            nameEntryPanel.setVisible(false);
        }
        if (gameOverPanel != null) {
            gameOverPanel.setVisible(false);
        }
        if (gameLoop != null) {
            gameLoop.pause();
        }
        pausarMusica();
        if (powerUpManager != null) {
            powerUpManager.clearAll();
            powerUpManager.pause();
        }
        if (playButton != null) {
            aplicarBordes3PiezasABoton(playButton, "Jugar", 180, 42);
        }
        establecerControlesPrincipalesHabilitados(false);

        int panelAncho = 395;
        int panelAlto = 330;
        prepararPanelVictoria(panelAncho, panelAlto);

        winFlowActive = true;
        winPanel.setVisible(true);
        gameArea.setComponentZOrder(winPanel, 0);
        winPanel.revalidate();
        winPanel.repaint();
        gameArea.revalidate();
        gameArea.repaint();
    }

    private void continuarTrasVictoria() {
        boolean haySiguienteNivel = (currentLevelIndex + 1 < editorLevels.size());
        destruirPanelVictoria();

        if (haySiguienteNivel) {
            wonAllLevels = false;
            establecerControlesPrincipalesHabilitados(true);

            currentLevelIndex++;
            level = currentLevelIndex + 1;
            Level siguiente = getNivelActual();
            aplicarFondoDeNivel(siguiente);
            aplicarAudioDeNivel(siguiente, true);

            reiniciarBloques();

            ball.setLocation(initialBallX, initialBallY);
            ball.setVx(3);
            ball.setVy(-3);

            Rectangle area = border.getInnerBounds();
            int paddleX = area.x + (area.width / 2) - (paddle.getWidth() / 2);
            int paddleY = area.y + area.height - 40;
            paddle.setLocation(paddleX, paddleY);

            if (powerUpManager != null) {
                powerUpManager.resume();
            }

            actualizarHUDDirecto();
            gameLoop.start();
            reanudarIniciarMusica();
            if (playButton != null) {
                aplicarBordes3PiezasABoton(playButton, "Pausa", 180, 42);
            }
        } else {
            wonAllLevels = true;
            showNameEntry(score);
        }

        gameArea.revalidate();
        gameArea.repaint();
    }

    private void prepararPanelGameOver(int panelAncho, int panelAlto) {
        if (gameOverPanel == null) return;

        gameOverPanel.setLayout(null);
        gameOverPanel.setOpaque(false);
        gameOverPanel.setSize(panelAncho, panelAlto);
        gameOverPanel.setPreferredSize(new Dimension(panelAncho, panelAlto));
        gameOverPanel.removeAll();

        URL urlFondo = resolverRecursoImagen("/images/end-panel.png");
        if (urlFondo != null) {
            Image imgFondo = new ImageIcon(urlFondo).getImage().getScaledInstance(panelAncho, panelAlto, Image.SCALE_SMOOTH);
            JLabel bgEndLabel = new JLabel(new ImageIcon(imgFondo));
            bgEndLabel.setBounds(0, 0, panelAncho, panelAlto);
            gameOverPanel.add(bgEndLabel);
        }

        if (labelGameOver != null) {
            int headerAncho = 310;
            int headerAlto = 105;
            int headerX = (panelAncho - headerAncho) / 2;
            int headerY = 24;

            URL urlHeader = resolverRecursoImagen("/images/game-over.png");
            if (urlHeader != null) {
                Image imgHeader = new ImageIcon(urlHeader).getImage().getScaledInstance(headerAncho, headerAlto, Image.SCALE_SMOOTH);
                labelGameOver.setIcon(new ImageIcon(imgHeader));
                labelGameOver.setText("");
            } else {
                labelGameOver.setText("GAME OVER");
                labelGameOver.setForeground(Color.WHITE);
                labelGameOver.setFont(new Font("SansSerif", Font.BOLD, 32));
            }
            labelGameOver.setHorizontalAlignment(SwingConstants.CENTER);
            labelGameOver.setBounds(headerX, headerY, headerAncho, headerAlto);
            labelGameOver.setOpaque(false);
            gameOverPanel.add(labelGameOver);
            gameOverPanel.setComponentZOrder(labelGameOver, 0);
        }

        int btnAncho = 185;
        int btnAlto = 38;
        int btnX = (panelAncho - btnAncho) / 2;

        if (btnVolverJugar != null) {
            aplicarBordes3PiezasABoton(btnVolverJugar, "Volver a Jugar", btnAncho, btnAlto);
            btnVolverJugar.setBounds(btnX, 152, btnAncho, btnAlto);
            btnVolverJugar.setVisible(true);
            btnVolverJugar.setEnabled(true);
            gameOverPanel.add(btnVolverJugar);
            gameOverPanel.setComponentZOrder(btnVolverJugar, 0);
        }

        if (btnSalirGO != null) {
            aplicarBordes3PiezasABoton(btnSalirGO, "Salir", btnAncho, btnAlto);
            btnSalirGO.setBounds(btnX, 212, btnAncho, btnAlto);
            btnSalirGO.setVisible(true);
            btnSalirGO.setEnabled(true);
            gameOverPanel.add(btnSalirGO);
            gameOverPanel.setComponentZOrder(btnSalirGO, 0);
        }
    }

    private void reiniciarJuegoCompleto() {
        gameOverFlowStarted = false;
        wonAllLevels = false;
        destruirPanelVictoria();
        if (gameOverPanel != null) {
            gameOverPanel.setVisible(false);
        }
        if (nameEntryPanel != null) {
            nameEntryPanel.setVisible(false);
        }
        establecerControlesPrincipalesHabilitados(true);

        cargarNivelesDesdeBD();
        currentLevelIndex = 0;
        Level primerNivel = getNivelActual();
        aplicarFondoDeNivel(primerNivel);
        aplicarAudioDeNivel(primerNivel, false);

        gameLoop.reset();
        reiniciarBloques();

        ball.setLocation(initialBallX, initialBallY);
        ball.setVx(3);
        ball.setVy(-3);

        paddle.setSize(50, paddle.getHeight());
        Rectangle area = border.getInnerBounds();
        int paddleX = area.x + (area.width / 2) - (paddle.getWidth() / 2);
        int paddleY = area.y + area.height - 40;
        paddle.setLocation(paddleX, paddleY);

        if (powerUpManager != null) {
            powerUpManager.clearAll();
            powerUpManager.resume();
        }

        score = 0;
        lives = 3;
        level = 1;
        actualizarHUDDirecto();

        gameLoop.start();
        if (collisionChecker != null && !collisionChecker.isRunning()) {
            collisionChecker.start();
        }
        reiniciarMusicaDesdeCero();
        if (playButton != null) {
            aplicarBordes3PiezasABoton(playButton, "Pausa", 180, 42);
        }
        gameArea.repaint();
    }

    private void avanzarAlSiguienteNivelSiCorresponde() {
        if (winFlowActive || blockList == null || blockList.isEmpty()) {
            return;
        }
        for (BlockComponent b : blockList) {
            if (b != null && b.isVisible() && !b.isDestroyed()) {
                return;
            }
        }
        mostrarPanelVictoria();
    }

    private void configurarPanelesHUDForm() {
        if (RecordPanel != null) {
            configurarPanelConFondo(RecordPanel, "/image/record.png", 268, 47);
            recordDisplay = new NumberComponent(6, 134, 11, 117, 25);
            recordDisplay.setValue(record);
            RecordPanel.add(recordDisplay);
            RecordPanel.setComponentZOrder(recordDisplay, 0);
        }

        if (ScorePanel != null) {
            configurarPanelConFondo(ScorePanel, "/image/score.png", 268, 135);
            scoreDisplay = new NumberComponent(6, 18, 62, 232, 60);
            scoreDisplay.setValue(score);
            ScorePanel.add(scoreDisplay);
            ScorePanel.setComponentZOrder(scoreDisplay, 0);
        }

        if (LivePanel != null) {
            configurarPanelConFondo(LivePanel, "/image/live.png", 201, 133);
            livesDisplay = new LivesComponent(lives, 16, 62, 168, 58);
            LivePanel.add(livesDisplay);
            LivePanel.setComponentZOrder(livesDisplay, 0);
        }

        if (LevelPanel != null) {
            configurarPanelConFondo(LevelPanel, "/image/level.png", 145, 132);
            levelDisplay = new NumberComponent(2, 16, 62, 113, 55);
            levelDisplay.setValue(level);
            LevelPanel.add(levelDisplay);
            LevelPanel.setComponentZOrder(levelDisplay, 0);
        }
    }

    private void configurarPanelConFondo(JPanel panel, String rutaImagen, int anchoDefecto, int altoDefecto) {
        panel.setLayout(null);
        panel.setOpaque(false);
        panel.removeAll();
        panel.setPreferredSize(new Dimension(anchoDefecto, altoDefecto));

        URL url = resolverRecursoImagen(rutaImagen);
        if (url != null) {
            ImageIcon icon = new ImageIcon(url);
            Image img = icon.getImage().getScaledInstance(anchoDefecto, altoDefecto, Image.SCALE_SMOOTH);
            ImageIcon scaledIcon = new ImageIcon(img);
            JLabel bgLabel = new JLabel(scaledIcon);
            bgLabel.setBounds(0, 0, anchoDefecto, altoDefecto);
            panel.add(bgLabel);
            panel.setComponentZOrder(bgLabel, panel.getComponentCount() - 1);
        } else {
            System.err.println("¡ADVERTENCIA! No se pudo encontrar la imagen de fondo: " + rutaImagen);
        }
    }

    private void actualizarHUDDirecto() {
        if (scoreDisplay != null) scoreDisplay.setValue(score);
        if (livesDisplay != null) livesDisplay.setLives(lives);
        if (levelDisplay != null) levelDisplay.setValue(level);
        if (recordDisplay != null) {
            if (score > record) {
                record = score;
            }
            recordDisplay.setValue(record);
        }
    }

    private void cargarElementosJuego() {
        gameArea.setLayout(null);
        gameArea.setOpaque(true);
        gameArea.setSize(GAME_AREA_WIDTH, GAME_AREA_HEIGHT);
        gameArea.setPreferredSize(new Dimension(GAME_AREA_WIDTH, GAME_AREA_HEIGHT));

        if (gameArea instanceof JComponent) {
            ((JComponent) gameArea).setDoubleBuffered(true);
        }

        Level lvl = getNivelActual();
        String bgRuta = (lvl != null && lvl.getBackgroundImage() != null && !lvl.getBackgroundImage().isBlank())
                ? lvl.getBackgroundImage().trim()
                : "/images/background.png";

        ImageIcon scaledBg = cargarImagenComoIcono(bgRuta, GAME_AREA_WIDTH, GAME_AREA_HEIGHT);
        if (scaledBg == null) {
            URL imgUrl = resolverRecursoImagen("/images/background.png");
            if (imgUrl != null) {
                Image img = new ImageIcon(imgUrl).getImage().getScaledInstance(GAME_AREA_WIDTH, GAME_AREA_HEIGHT, Image.SCALE_SMOOTH);
                scaledBg = new ImageIcon(img);
            }
        }

        backgroundLabel = null;
        if (scaledBg != null) {
            backgroundLabel = new JLabel(scaledBg);
            backgroundLabel.setBounds(0, 0, GAME_AREA_WIDTH, GAME_AREA_HEIGHT);
            gameArea.add(backgroundLabel);
        }

        border = new BorderComponent(new Rectangle(0, 0, GAME_AREA_WIDTH, GAME_AREA_HEIGHT));
        border.setBounds(0, 0, GAME_AREA_WIDTH, GAME_AREA_HEIGHT);
        border.setSize(GAME_AREA_WIDTH, GAME_AREA_HEIGHT);
        gameArea.add(border);

        Rectangle area = border.getInnerBounds();

        int paddleWidth = 50;
        int paddleHeight = 10;
        int paddleX = area.x + (area.width / 2) - (paddleWidth / 2);
        int paddleY = area.y + area.height - 40;
        paddle = new PaddleComponent(paddleX, paddleY, paddleWidth, paddleHeight, "paddle", "/images/paddle.png");
        gameArea.add(paddle);

        int ballSize = 25;
        initialBallX = area.x + (area.width / 2) - (ballSize / 2);
        initialBallY = area.y + area.height - 140;
        ball = new BallComponent(initialBallX, initialBallY, ballSize, ballSize);
        ball.setVx(3);
        ball.setVy(-3);
        gameArea.add(ball);

        int rows = 8;
        int cols = 8;
        int blockHeight = 20;
        int startX = area.x;
        int startY = area.y;

        blockArray = new BlockComponent[rows][cols];
        blockList.clear();

        int[][] parsedGrid = (lvl != null) ? parsearEsquemaNivel(lvl.getBlockSchema(), rows, cols) : null;
        Random random = new Random();
        String[] blockImages = {
                "/images/block-blue.png", "/images/block-green.png",
                "/images/block-orange.png", "/images/block-yellow.png",
                "/images/block-cyan.png", "/images/block-aqua.png"
        };

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int x1 = startX + (c * area.width) / cols;
                int x2 = startX + ((c + 1) * area.width) / cols;
                int blockWidth = x2 - x1;
                int bx = x1;
                int by = startY + (r * blockHeight);

                if (parsedGrid != null) {
                    int code = parsedGrid[r][c];
                    if (code > 0) {
                        int dureza = random.nextInt(3) + 1;
                        BlockComponent block = new BlockComponent(
                                bx, by, blockWidth, blockHeight, "block",
                                imagenBloquePorCodigo(code), dureza
                        );
                        blockArray[r][c] = block;
                        blockList.add(block);
                        gameArea.add(block);
                    }
                } else {
                    String blockImage = blockImages[random.nextInt(blockImages.length)];
                    int durezaAleatoria = random.nextInt(3) + 1;
                    BlockComponent block = new BlockComponent(
                            bx, by, blockWidth, blockHeight, "block", blockImage,
                            durezaAleatoria
                    );
                    blockArray[r][c] = block;
                    blockList.add(block);
                    gameArea.add(block);
                }
            }
        }

        powerUpManager = new PowerUpManager(gameArea, paddle, border);
        gameLoop = new GameLoop(gameArea, ball, paddle, border, blockArray);
        gameLoop.setPowerUpManager(powerUpManager);

        powerUpManager.setBlocks(blockArray);
        powerUpManager.setBlockList(blockList);
        powerUpManager.setGameLoop(gameLoop);

        gameArea.setComponentZOrder(ball, 0);
        for (BlockComponent block : blockList) {
            gameArea.setComponentZOrder(block, 1);
        }
        gameArea.setComponentZOrder(paddle, blockList.size() + 1);
        gameArea.setComponentZOrder(border, blockList.size() + 2);
        if (backgroundLabel != null) {
            gameArea.setComponentZOrder(backgroundLabel, blockList.size() + 3);
        }

        gameArea.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(java.awt.event.MouseEvent ev) {
                if (!winFlowActive && gameLoop != null && gameLoop.getState() == State.RUNNING) {
                    int newX = ev.getX() - (paddle.getWidth() / 2);
                    if (newX < area.x) newX = area.x;
                    if (newX + paddle.getWidth() > area.x + area.width) {
                        newX = area.x + area.width - paddle.getWidth();
                    }
                    paddle.setLocation(newX, paddle.getY());
                    paddle.repaint();
                }
            }
        });

        gameArea.revalidate();
        gameArea.repaint();
    }

    private void reiniciarBloques() {
        for (BlockComponent block : blockList) {
            gameArea.remove(block);
        }
        blockList.clear();

        Rectangle area = border.getInnerBounds();
        int rows = blockArray.length;
        int cols = blockArray[0].length;
        blockArray = new BlockComponent[rows][cols];

        int blockHeight = 20;
        int startX = area.x;
        int startY = area.y;

        Level lvl = getNivelActual();
        int[][] parsedGrid = (lvl != null) ? parsearEsquemaNivel(lvl.getBlockSchema(), rows, cols) : null;
        Random random = new Random();
        String[] blockImages = {
                "/images/block-blue.png", "/images/block-green.png",
                "/images/block-orange.png", "/images/block-yellow.png",
                "/images/block-cyan.png", "/images/block-aqua.png"
        };

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int x1 = startX + (c * area.width) / cols;
                int x2 = startX + ((c + 1) * area.width) / cols;
                int blockWidth = x2 - x1;
                int bx = x1;
                int by = startY + (r * blockHeight);

                if (parsedGrid != null) {
                    int code = parsedGrid[r][c];
                    if (code > 0) {
                        int dureza = random.nextInt(3) + 1;
                        BlockComponent block = new BlockComponent(
                                bx, by, blockWidth, blockHeight, "block",
                                imagenBloquePorCodigo(code), dureza
                        );
                        blockArray[r][c] = block;
                        blockList.add(block);
                        gameArea.add(block);
                        gameArea.setComponentZOrder(block, 1);
                    }
                } else {
                    String blockImage = blockImages[random.nextInt(blockImages.length)];
                    int durezaAleatoria = random.nextInt(3) + 1;
                    BlockComponent block = new BlockComponent(
                            bx, by, blockWidth, blockHeight, "block", blockImage,
                            durezaAleatoria
                    );
                    blockArray[r][c] = block;
                    blockList.add(block);
                    gameArea.add(block);
                    gameArea.setComponentZOrder(block, 1);
                }
            }
        }

        if (gameLoop != null) {
            gameLoop.setBlocks(blockArray);
        }
        if (powerUpManager != null) {
            powerUpManager.setBlocks(blockArray);
            powerUpManager.setBlockList(blockList);
        }

        gameArea.revalidate();
        gameArea.repaint();
    }

    private void iniciarMonitorDeColision() {
        collisionChecker = new Timer(16, e -> {
            if (gameLoop != null) {
                score = gameLoop.getScore();
                int vidasActuales = gameLoop.getLives();
                if (vidasActuales < lives) {
                    lives = vidasActuales;
                    pausarMusica();
                    if (powerUpManager != null) {
                        powerUpManager.clearAll();
                        powerUpManager.pause();
                    }
                    if (border != null && paddle != null) {
                        Rectangle area = border.getInnerBounds();
                        int paddleX = area.x + (area.width / 2) - (paddle.getWidth() / 2);
                        int paddleY = area.y + area.height - 40;
                        paddle.setLocation(paddleX, paddleY);
                    }
                    if (playButton != null) {
                        aplicarBordes3PiezasABoton(playButton, "Jugar", 180, 42);
                    }
                }

                avanzarAlSiguienteNivelSiCorresponde();
                actualizarHUDDirecto();

                if (gameLoop.getState() == State.GAME_OVER && !gameOverFlowStarted) {
                    showNameEntry(score);
                }
            }
        });
        collisionChecker.start();
    }

    private void ajustarVolumenClip(Clip clip, float decibelios) {
        try {
            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gainControl = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                float min = gainControl.getMinimum();
                float max = gainControl.getMaximum();
                float nuevoValor = Math.max(min, Math.min(max, decibelios));
                gainControl.setValue(nuevoValor);
            }
        } catch (Exception e) {
            System.err.println("No se pudo ajustar el volumen del clip: " + e.getMessage());
        }
    }

    private void liberarClipMusica() {
        if (clipMusica != null) {
            musicaPausadaManualmente = true;
            try {
                clipMusica.stop();
                clipMusica.close();
            } catch (Exception ignored) {
            }
            clipMusica = null;
        }
        posicionMusicaActual = 0;
    }

    private AudioInputStream abrirAudioStream(String ruta) throws Exception {
        String normalized = ruta.startsWith("/") ? ruta : "/" + ruta;
        URL archivoAudio = getClass().getResource(normalized);
        if (archivoAudio != null) {
            return AudioSystem.getAudioInputStream(archivoAudio);
        }
        File file = new File(ruta);
        if (!file.exists()) {
            file = new File("src/main/resources" + normalized);
        }
        if (file.exists() && file.isFile()) {
            InputStream is = new BufferedInputStream(file.toURI().toURL().openStream());
            return AudioSystem.getAudioInputStream(is);
        }
        return null;
    }

    private void asegurarClipMusicaCargado() {
        try {
            if (clipMusica == null) {
                AudioInputStream audioStream = abrirAudioStream(currentAudioPath);
                if (audioStream != null) {
                    clipMusica = AudioSystem.getClip();
                    clipMusica.open(audioStream);

                    clipMusica.addLineListener(event -> {
                        if (event.getType() == LineEvent.Type.STOP
                                && !musicaPausadaManualmente && clipMusica != null) {
                            SwingUtilities.invokeLater(() -> {
                                if (!musicaPausadaManualmente && clipMusica != null) {
                                    posicionMusicaActual = 0;
                                    clipMusica.setMicrosecondPosition(0);
                                    clipMusica.start();
                                }
                            });
                        }
                    });
                }
            }
        } catch (Exception e) {
            System.err.println("Error al cargar audio: " + e.getMessage());
        }
    }

    private void reanudarIniciarMusica() {
        try {
            asegurarClipMusicaCargado();
            if (clipMusica != null) {
                musicaPausadaManualmente = false;
                ajustarVolumenClip(clipMusica, -10.0f);
                clipMusica.setMicrosecondPosition(posicionMusicaActual);
                clipMusica.start();
            }
        } catch (Exception e) {
            System.err.println("Error al reproducir audio: " + e.getMessage());
        }
    }

    private void reiniciarMusicaDesdeCero() {
        try {
            asegurarClipMusicaCargado();
            if (clipMusica != null) {
                musicaPausadaManualmente = true;
                clipMusica.stop();
                posicionMusicaActual = 0;
                clipMusica.setMicrosecondPosition(0);
                musicaPausadaManualmente = false;
                ajustarVolumenClip(clipMusica, -10.0f);
                clipMusica.start();
            }
        } catch (Exception e) {
            System.err.println("Error al reiniciar audio: " + e.getMessage());
        }
    }

    private void pausarMusica() {
        if (clipMusica != null) {
            musicaPausadaManualmente = true;
            if (clipMusica.isRunning()) {
                posicionMusicaActual = clipMusica.getMicrosecondPosition();
                clipMusica.stop();
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new GameComponentDemoFrame().setVisible(true));
    }
}