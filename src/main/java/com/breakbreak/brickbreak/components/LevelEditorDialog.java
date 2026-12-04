package main.java.com.breakbreak.brickbreak.components;

import main.java.com.breakbreak.brickbreak.dao.LevelDAO;
import main.java.com.breakbreak.brickbreak.entity.Level;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class LevelEditorDialog extends JDialog {

    private static final int ROWS = 8;
    private static final int COLS = 8;

    private static final int BLOCK_BASE_WIDTH = 42;
    private static final int BLOCK_BASE_HEIGHT = 20;
    private static final double VIEW_SCALE = 1.6;
    private static final int CELL_WIDTH = (int) Math.round(BLOCK_BASE_WIDTH * VIEW_SCALE);
    private static final int CELL_HEIGHT = (int) Math.round(BLOCK_BASE_HEIGHT * VIEW_SCALE);

    private static class BlockOption {
        final String code;
        final String label;
        final String resourcePath;

        BlockOption(String code, String label, String resourcePath) {
            this.code = code;
            this.label = label;
            this.resourcePath = resourcePath;
        }
    }

    private static final BlockOption[] BLOCK_OPTIONS = {
            new BlockOption("0", "Vacío", null),
            new BlockOption("1", "Aqua", "/images/block-aqua.png"),
            new BlockOption("2", "Blue", "/images/block-blue.png"),
            new BlockOption("3", "Cyan", "/images/block-cyan.png"),
            new BlockOption("4", "Green", "/images/block-green.png"),
            new BlockOption("5", "Orange", "/images/block-orange.png"),
            new BlockOption("6", "Yellow", "/images/block-yellow.png")
    };

    private final LevelDAO levelDAO;
    private final Level levelToEdit;
    private boolean saved = false;

    private String selectedBlockCode = "1";
    private boolean leftMouseDragging = false;
    private final JButton[][] gridButtons = new JButton[ROWS][COLS];
    private final String[][] gridCodes = new String[ROWS][COLS];

    private final JComboBox<String> imageCombo;
    private final JComboBox<String> audioCombo;

    private final AWTEventListener globalMouseReleaseListener = event -> {
        if (event instanceof MouseEvent) {
            MouseEvent me = (MouseEvent) event;
            if (me.getID() == MouseEvent.MOUSE_RELEASED
                    && (SwingUtilities.isLeftMouseButton(me) || me.getButton() == MouseEvent.BUTTON1)) {
                leftMouseDragging = false;
            }
        }
    };

    public LevelEditorDialog(JFrame owner, LevelDAO levelDAO, Level existingLevel) {
        super(owner, existingLevel == null ? "Agregar Nivel" : "Editar Nivel #" + existingLevel.getId(), true);
        this.levelDAO = levelDAO;
        this.levelToEdit = existingLevel;

        setSize(980, 660);
        setLocationRelativeTo(owner);
        setLayout(new BorderLayout(10, 10));

        Toolkit.getDefaultToolkit().addAWTEventListener(globalMouseReleaseListener, AWTEvent.MOUSE_EVENT_MASK);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                leftMouseDragging = false;
                Toolkit.getDefaultToolkit().removeAWTEventListener(globalMouseReleaseListener);
            }

            @Override
            public void windowClosing(WindowEvent e) {
                leftMouseDragging = false;
            }
        });

        // --- Centro: cuadrícula 8x8 junta ---
        JPanel gridOuterPanel = new JPanel(new GridBagLayout());
        gridOuterPanel.setBackground(new Color(238, 238, 238));
        gridOuterPanel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel gridPanel = new JPanel(new GridLayout(ROWS, COLS, 0, 0));
        gridPanel.setBackground(new Color(238, 238, 238));
        gridPanel.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY, 1));
        initGrid(existingLevel != null ? existingLevel.getBlockSchema() : null);
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                gridPanel.add(gridButtons[r][c]);
            }
        }
        gridOuterPanel.add(gridPanel);
        add(new JScrollPane(gridOuterPanel), BorderLayout.CENTER);

        // --- Derecha: paleta con imágenes de bloques ---
        JPanel palettePanel = createPalettePanel();
        add(new JScrollPane(palettePanel), BorderLayout.EAST);

        // --- Inferior: fondo, audio y guardar ---
        JPanel bottomPanel = new JPanel(new BorderLayout(8, 8));
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));

        JPanel mediaPanel = new JPanel(new GridLayout(2, 1, 6, 6));

        String initialImage = (existingLevel != null && existingLevel.getBackgroundImage() != null
                && !existingLevel.getBackgroundImage().isBlank())
                ? existingLevel.getBackgroundImage()
                : "/images/background.png";

        JPanel imageRow = new JPanel(new BorderLayout(6, 0));
        imageCombo = new JComboBox<>(getResourceFiles("images", "/images/background.png", "/images/bg1.png", "/images/bg2.png"));
        imageCombo.setEditable(true);
        ensureItemPresent(imageCombo, initialImage);
        imageCombo.setSelectedItem(initialImage);

        JButton btnBrowseImage = new JButton("Imagen...");
        btnBrowseImage.addActionListener(e -> chooseFile(
                imageCombo,
                "Banco de recursos — Imágenes",
                "images",
                new FileNameExtensionFilter("Imágenes (png, jpg, jpeg, gif)", "png", "jpg", "jpeg", "gif")
        ));

        imageRow.add(new JLabel("Fondo: "), BorderLayout.WEST);
        imageRow.add(imageCombo, BorderLayout.CENTER);
        imageRow.add(btnBrowseImage, BorderLayout.EAST);

        String initialAudio = (existingLevel != null && existingLevel.getBackgroundAudio() != null
                && !existingLevel.getBackgroundAudio().isBlank())
                ? existingLevel.getBackgroundAudio()
                : "/audio/music.wav";

        JPanel audioRow = new JPanel(new BorderLayout(6, 0));
        audioCombo = new JComboBox<>(getResourceFiles("audio", "/audio/music.wav", "/audio/musica.wav"));
        audioCombo.setEditable(true);
        ensureItemPresent(audioCombo, initialAudio);
        audioCombo.setSelectedItem(initialAudio);

        JButton btnBrowseAudio = new JButton("Canción...");
        btnBrowseAudio.addActionListener(e -> chooseFile(
                audioCombo,
                "Banco de recursos — Audio / Música",
                "audio",
                new FileNameExtensionFilter("Audio (wav, mp3, ogg)", "wav", "mp3", "ogg")
        ));

        audioRow.add(new JLabel("Audio: "), BorderLayout.WEST);
        audioRow.add(audioCombo, BorderLayout.CENTER);
        audioRow.add(btnBrowseAudio, BorderLayout.EAST);

        mediaPanel.add(imageRow);
        mediaPanel.add(audioRow);
        bottomPanel.add(mediaPanel, BorderLayout.CENTER);

        JPanel actionsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        JButton btnCancel = new JButton("Cancelar");
        JButton btnSave = new JButton("Guardar Nivel");
        btnCancel.addActionListener(e -> dispose());
        btnSave.addActionListener(e -> onSave());
        actionsPanel.add(btnCancel);
        actionsPanel.add(btnSave);
        bottomPanel.add(actionsPanel, BorderLayout.SOUTH);

        add(bottomPanel, BorderLayout.SOUTH);
    }

    private String[] getResourceFiles(String subFolder, String... defaults) {
        List<String> found = new ArrayList<>();
        File dir = resolveResourceSubFolder(subFolder);
        if (dir != null && dir.exists() && dir.isDirectory()) {
            collectFilesRecursively(dir, "/" + subFolder, found);
        }
        if (found.isEmpty()) {
            for (String def : defaults) {
                found.add(def);
            }
        }
        return found.toArray(new String[0]);
    }

    private void collectFilesRecursively(File current, String baseResourcePrefix, List<String> target) {
        File[] children = current.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            String resPath = baseResourcePrefix + "/" + child.getName();
            if (child.isDirectory()) {
                collectFilesRecursively(child, resPath, target);
            } else if (child.isFile() && !target.contains(resPath)) {
                target.add(resPath);
            }
        }
    }

    private File resolveResourceSubFolder(String subFolder) {
        String[] roots = {
                "src/main/resources",
                "resources",
                "src"
        };
        for (String root : roots) {
            File candidate = new File(root, subFolder);
            if (candidate.exists() && candidate.isDirectory()) {
                return candidate;
            }
        }
        return null;
    }

    private File resolveResourcesRoot() {
        String[] roots = {
                "src/main/resources",
                "resources"
        };
        for (String root : roots) {
            File dir = new File(root);
            if (dir.exists() && dir.isDirectory()) {
                return dir;
            }
        }
        return null;
    }

    private String toResourcePathIfInsideBank(File selected) {
        File resRoot = resolveResourcesRoot();
        if (resRoot != null) {
            Path rootPath = resRoot.toPath().toAbsolutePath().normalize();
            Path filePath = selected.toPath().toAbsolutePath().normalize();
            if (filePath.startsWith(rootPath)) {
                Path rel = rootPath.relativize(filePath);
                String normalized = rel.toString().replace('\\', '/');
                return normalized.startsWith("/") ? normalized : "/" + normalized;
            }
        }
        return selected.getAbsolutePath();
    }

    private void ensureItemPresent(JComboBox<String> combo, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (value.equals(combo.getItemAt(i))) {
                return;
            }
        }
        combo.addItem(value);
    }

    private JPanel createPalettePanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createTitledBorder("Bloques"));
        panel.setPreferredSize(new Dimension(140, 0));

        List<JToggleButton> paletteButtons = new ArrayList<>();

        for (int i = 0; i < BLOCK_OPTIONS.length; i++) {
            BlockOption option = BLOCK_OPTIONS[i];
            ImageIcon icon = loadBlockIcon(option.resourcePath, CELL_WIDTH, CELL_HEIGHT);

            JToggleButton toggle = new JToggleButton();
            toggle.setSelected(i == 1);
            toggle.setPreferredSize(new Dimension(CELL_WIDTH + 18, CELL_HEIGHT + 12));
            toggle.setMaximumSize(new Dimension(CELL_WIDTH + 26, CELL_HEIGHT + 16));
            toggle.setAlignmentX(Component.CENTER_ALIGNMENT);
            toggle.setMargin(new Insets(0, 0, 0, 0));
            toggle.setFocusPainted(false);

            if ("0".equals(option.code)) {
                toggle.setText("Vacío");
            } else if (icon != null) {
                toggle.setIcon(icon);
            } else {
                toggle.setText(option.code);
                toggle.setFont(toggle.getFont().deriveFont(Font.BOLD, 13f));
            }

            if (i == 1) {
                selectedBlockCode = option.code;
            }

            toggle.addActionListener(e -> {
                selectedBlockCode = option.code;
                for (JToggleButton other : paletteButtons) {
                    other.setSelected(other == toggle);
                }
            });

            paletteButtons.add(toggle);
            panel.add(toggle);
            panel.add(Box.createVerticalStrut(8));
        }

        return panel;
    }

    private void initGrid(String existingSchema) {
        String[] rowsSplit = (existingSchema != null && !existingSchema.isBlank())
                ? existingSchema.split("[,;\\n]+")
                : new String[0];

        Dimension cellSize = new Dimension(CELL_WIDTH, CELL_HEIGHT);

        for (int r = 0; r < ROWS; r++) {
            String rowStr = r < rowsSplit.length ? rowsSplit[r].trim() : "";
            for (int c = 0; c < COLS; c++) {
                String code = "0";
                if (c < rowStr.length()) {
                    String candidate = String.valueOf(rowStr.charAt(c));
                    if (findOptionByCode(candidate) != null) {
                        code = candidate;
                    }
                }
                gridCodes[r][c] = code;

                JButton btn = new JButton();
                btn.setPreferredSize(cellSize);
                btn.setMinimumSize(cellSize);
                btn.setMaximumSize(cellSize);
                btn.setMargin(new Insets(0, 0, 0, 0));
                btn.setFont(btn.getFont().deriveFont(Font.BOLD, 13f));
                btn.setFocusPainted(false);

                final int rowIdx = r;
                final int colIdx = c;
                btn.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mousePressed(MouseEvent e) {
                        if (SwingUtilities.isLeftMouseButton(e)) {
                            leftMouseDragging = true;
                            paintCell(rowIdx, colIdx);
                        }
                    }

                    @Override
                    public void mouseEntered(MouseEvent e) {
                        if (leftMouseDragging && SwingUtilities.isLeftMouseButton(e)) {
                            paintCell(rowIdx, colIdx);
                        }
                    }

                    @Override
                    public void mouseReleased(MouseEvent e) {
                        if (SwingUtilities.isLeftMouseButton(e) || e.getButton() == MouseEvent.BUTTON1) {
                            leftMouseDragging = false;
                        }
                    }
                });
                gridButtons[r][c] = btn;
                updateGridButtonVisual(r, c);
            }
        }
    }

    private void paintCell(int r, int c) {
        if (selectedBlockCode.equals(gridCodes[r][c])) {
            return;
        }
        gridCodes[r][c] = selectedBlockCode;
        updateGridButtonVisual(r, c);
    }

    private void updateGridButtonVisual(int r, int c) {
        String code = gridCodes[r][c];
        BlockOption option = findOptionByCode(code);
        JButton btn = gridButtons[r][c];

        if (option == null || "0".equals(option.code)) {
            btn.setIcon(null);
            btn.setText("");
            btn.setBackground(new Color(242, 242, 242));
            btn.setBorder(BorderFactory.createDashedBorder(new Color(205, 205, 205)));
            return;
        }

        ImageIcon icon = loadBlockIcon(option.resourcePath, CELL_WIDTH, CELL_HEIGHT);
        if (icon != null) {
            btn.setIcon(icon);
            btn.setText("");
            btn.setBorder(BorderFactory.createEmptyBorder());
        } else {
            btn.setIcon(null);
            btn.setText(option.code);
            btn.setBackground(new Color(216, 232, 248));
            btn.setBorder(BorderFactory.createLineBorder(new Color(140, 140, 140), 1));
        }
    }

    private BlockOption findOptionByCode(String code) {
        for (BlockOption opt : BLOCK_OPTIONS) {
            if (opt.code.equals(code)) {
                return opt;
            }
        }
        return null;
    }

    private ImageIcon loadBlockIcon(String resourcePath, int width, int height) {
        if (resourcePath == null || resourcePath.isBlank()) {
            return null;
        }

        String normalized = resourcePath.startsWith("/") ? resourcePath : "/" + resourcePath;
        String relative = normalized.substring(1);

        ImageIcon raw = null;
        URL url = getClass().getResource(normalized);
        if (url != null) {
            raw = new ImageIcon(url);
        } else {
            String[] fallbackPaths = {
                    "src/main/resources/" + relative,
                    "resources/" + relative,
                    "src/" + relative
            };
            for (String candidate : fallbackPaths) {
                File f = new File(candidate);
                if (f.exists() && f.isFile()) {
                    raw = new ImageIcon(f.getAbsolutePath());
                    break;
                }
            }
        }

        if (raw == null || raw.getIconWidth() <= 0) {
            return null;
        }

        Image scaled = raw.getImage().getScaledInstance(width, height, Image.SCALE_SMOOTH);
        return new ImageIcon(scaled);
    }

    private String buildBlockSchema() {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < ROWS; r++) {
            if (r > 0) {
                sb.append(",");
            }
            for (int c = 0; c < COLS; c++) {
                sb.append(gridCodes[r][c]);
            }
        }
        return sb.toString();
    }

    private void chooseFile(JComboBox<String> targetCombo, String dialogTitle, String resourceSubFolder, FileNameExtensionFilter filter) {
        File startDir = resolveResourceSubFolder(resourceSubFolder);
        if (startDir == null) {
            startDir = resolveResourcesRoot();
        }
        JFileChooser chooser = (startDir != null) ? new JFileChooser(startDir) : new JFileChooser();
        chooser.setDialogTitle(dialogTitle);
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        if (filter != null) {
            chooser.setFileFilter(filter);
        }

        int res = chooser.showOpenDialog(this);
        if (res == JFileChooser.APPROVE_OPTION) {
            File selected = chooser.getSelectedFile();
            String path = toResourcePathIfInsideBank(selected);
            ensureItemPresent(targetCombo, path);
            targetCombo.setSelectedItem(path);
        }
    }

    private void onSave() {
        String schema = buildBlockSchema();
        Object rawImage = imageCombo.getSelectedItem();
        Object rawAudio = audioCombo.getSelectedItem();
        String bgImage = rawImage != null ? rawImage.toString().trim() : "";
        String bgAudio = rawAudio != null ? rawAudio.toString().trim() : "";

        if (bgImage.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Indica una imagen de fondo.", "Dato faltante", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (bgAudio.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Indica una canción o ruta de audio.", "Dato faltante", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            if (levelToEdit == null) {
                Level nuevo = new Level();
                nuevo.setBlockSchema(schema);
                nuevo.setBackgroundImage(bgImage);
                nuevo.setBackgroundAudio(bgAudio);
                levelDAO.insert(nuevo);
            } else {
                levelToEdit.setBlockSchema(schema);
                levelToEdit.setBackgroundImage(bgImage);
                levelToEdit.setBackgroundAudio(bgAudio);
                levelDAO.update(levelToEdit);
            }
            saved = true;
            dispose();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "No se pudo guardar el nivel:\n" + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public boolean isSaved() {
        return saved;
    }
}