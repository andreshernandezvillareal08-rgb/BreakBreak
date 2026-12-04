package main.java.com.breakbreak.brickbreak.components;

import jakarta.persistence.EntityManagerFactory;
import main.java.com.breakbreak.brickbreak.config.HibernateUtil;
import main.java.com.breakbreak.brickbreak.dao.LevelDAO;
import main.java.com.breakbreak.brickbreak.dao.ScoreDAO;
import main.java.com.breakbreak.brickbreak.entity.Level;
import main.java.com.breakbreak.brickbreak.entity.Score;
import main.java.com.breakbreak.brickbreak.service.ScoreService;
import main.java.com.breakbreak.util.ScoreManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class LevelAdminPanel extends JFrame {

    private final LevelDAO levelDAO;
    private final ScoreDAO scoreDAO;
    private final ScoreService scoreService;

    private final DefaultTableModel levelsTableModel = new DefaultTableModel(
            new Object[]{"Nivel", "Fondo", "Audio"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private JTabbedPane tabbedPane;
    private JTabbedPane levelScoresTabbedPane;
    private JTable levelTable;

    private final ScoreTableModel top20ScoreModel = new ScoreTableModel();
    private final Map<Long, ScoreTableModel> levelScoreModels = new LinkedHashMap<>();
    private final List<Long> levelTabIds = new ArrayList<>();

    public LevelAdminPanel() {
        EntityManagerFactory factory = HibernateUtil.getEntityManagerFactory();
        this.levelDAO = new LevelDAO(factory);
        this.scoreDAO = new ScoreDAO(factory);
        this.scoreService = new ScoreService(this.scoreDAO);

        setTitle("BrickBreak — Administración");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(900, 560);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

        tabbedPane = new JTabbedPane(JTabbedPane.TOP);
        JPanel levelsTab = createLevelsTab();
        JPanel scoresTab = createScoresTab();
        JPanel top20Tab = createTop20Tab();

        tabbedPane.addTab("Niveles", levelsTab);
        tabbedPane.addTab("Puntuaciones", scoresTab);
        tabbedPane.addTab("Top 20", top20Tab);

        tabbedPane.addChangeListener(e -> {
            int selected = tabbedPane.getSelectedIndex();
            SwingUtilities.invokeLater(() -> {
                if (selected == 0) {
                    refreshLevelTable();
                } else if (selected == 1) {
                    refreshScoreTabsAndData();
                } else if (selected == 2) {
                    refreshTop20Scores();
                }
                tabbedPane.revalidate();
                tabbedPane.repaint();
            });
        });

        root.add(tabbedPane, BorderLayout.CENTER);
        setContentPane(root);

        refreshLevelTable();
        refreshTop20Scores();
    }

    private JPanel createLevelsTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 6));

        levelTable = new JTable(levelsTableModel);
        levelTable.setRowHeight(36);
        levelTable.setFillsViewportHeight(true);

        DefaultTableCellRenderer centerCellRenderer = new DefaultTableCellRenderer();
        centerCellRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        levelTable.setDefaultRenderer(Object.class, centerCellRenderer);
        levelTable.setDefaultRenderer(Number.class, centerCellRenderer);
        levelTable.setDefaultRenderer(Long.class, centerCellRenderer);
        levelTable.setDefaultRenderer(Integer.class, centerCellRenderer);

        TableCellRenderer defaultHeaderRenderer = levelTable.getTableHeader().getDefaultRenderer();
        levelTable.getTableHeader().setDefaultRenderer((table, value, isSelected, hasFocus, row, column) -> {
            Component comp = defaultHeaderRenderer.getTableCellRendererComponent(
                    table, value, isSelected, hasFocus, row, column
            );
            if (comp instanceof JLabel) {
                ((JLabel) comp).setHorizontalAlignment(SwingConstants.CENTER);
            }
            return comp;
        });

        if (levelTable.getColumnModel().getColumnCount() >= 3) {
            levelTable.getColumnModel().getColumn(0).setPreferredWidth(80);
            levelTable.getColumnModel().getColumn(1).setPreferredWidth(380);
            levelTable.getColumnModel().getColumn(2).setPreferredWidth(340);
        }

        levelTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && levelTable.getSelectedRow() >= 0) {
                    editSelectedLevel();
                }
            }
        });

        JButton btnAdd = new JButton("Agregar Nivel");
        JButton btnEdit = new JButton("Editar Nivel");
        JButton btnDelete = new JButton("Eliminar Nivel");

        btnAdd.addActionListener(e -> createLevel());
        btnEdit.addActionListener(e -> editSelectedLevel());
        btnDelete.addActionListener(e -> deleteSelectedLevel());

        JPanel southPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 8));
        southPanel.add(btnAdd);
        southPanel.add(btnEdit);
        southPanel.add(btnDelete);

        panel.add(new JScrollPane(levelTable), BorderLayout.CENTER);
        panel.add(southPanel, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel createScoresTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 6));

        levelScoresTabbedPane = new JTabbedPane(JTabbedPane.TOP);
        levelScoresTabbedPane.addChangeListener(e -> loadSelectedLevelScores());

        JButton btnRefresh = new JButton("Actualizar");
        JButton btnTruncate = new JButton("Vaciar Puntuaciones");

        btnRefresh.addActionListener(e -> refreshScoreTabsAndData());
        btnTruncate.addActionListener(e -> truncateScores());

        JPanel southPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 8));
        southPanel.add(btnRefresh);
        southPanel.add(btnTruncate);

        panel.add(levelScoresTabbedPane, BorderLayout.CENTER);
        panel.add(southPanel, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel createTop20Tab() {
        JPanel panel = new JPanel(new BorderLayout(0, 6));

        JTable top20Table = createStyledScoreTable(top20ScoreModel);

        JButton btnRefreshTop20 = new JButton("Actualizar Top 20");
        JButton btnTruncate = new JButton("Vaciar Puntuaciones");

        btnRefreshTop20.addActionListener(e -> refreshTop20Scores());
        btnTruncate.addActionListener(e -> truncateScores());

        JPanel southPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 8));
        southPanel.add(btnRefreshTop20);
        southPanel.add(btnTruncate);

        panel.add(new JScrollPane(top20Table), BorderLayout.CENTER);
        panel.add(southPanel, BorderLayout.SOUTH);

        return panel;
    }

    private JTable createStyledScoreTable(ScoreTableModel model) {
        JTable table = new JTable(model);
        table.setRowHeight(28);
        table.setFillsViewportHeight(true);

        DefaultTableCellRenderer centerScoresRenderer = new DefaultTableCellRenderer();
        centerScoresRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        table.setDefaultRenderer(Object.class, centerScoresRenderer);
        table.setDefaultRenderer(Number.class, centerScoresRenderer);
        table.setDefaultRenderer(Long.class, centerScoresRenderer);
        table.setDefaultRenderer(Integer.class, centerScoresRenderer);

        TableCellRenderer defaultHeaderRenderer = table.getTableHeader().getDefaultRenderer();
        table.getTableHeader().setDefaultRenderer((tbl, value, isSelected, hasFocus, row, column) -> {
            Component comp = defaultHeaderRenderer.getTableCellRendererComponent(
                    tbl, value, isSelected, hasFocus, row, column
            );
            if (comp instanceof JLabel) {
                ((JLabel) comp).setHorizontalAlignment(SwingConstants.CENTER);
            }
            return comp;
        });

        if (table.getColumnModel().getColumnCount() >= 4) {
            table.getColumnModel().getColumn(0).setPreferredWidth(60);
            table.getColumnModel().getColumn(1).setPreferredWidth(220);
            table.getColumnModel().getColumn(2).setPreferredWidth(120);
            table.getColumnModel().getColumn(3).setPreferredWidth(140);
        }
        return table;
    }

    private void createLevel() {
        LevelEditorDialog dialog = new LevelEditorDialog(this, levelDAO, null);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            refreshLevelTable();
            refreshScoreTabsAndData();
        }
    }

    private void editSelectedLevel() {
        int selectedRow = levelTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(
                    this,
                    "Selecciona un nivel en la tabla para editarlo.",
                    "Sin selección",
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        Level selectedLevel = findLevelAtRow(selectedRow);
        if (selectedLevel == null) {
            JOptionPane.showMessageDialog(
                    this,
                    "No se pudo localizar el nivel seleccionado.",
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
            return;
        }

        LevelEditorDialog dialog = new LevelEditorDialog(this, levelDAO, selectedLevel);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            refreshLevelTable();
            refreshScoreTabsAndData();
        }
    }

    private void deleteSelectedLevel() {
        int selectedRow = levelTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(
                    this,
                    "Selecciona un nivel en la tabla para eliminarlo.",
                    "Sin selección",
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        Level selectedLevel = findLevelAtRow(selectedRow);
        if (selectedLevel == null) {
            return;
        }

        Object[] options = {"Si", "No"};
        int confirm = JOptionPane.showOptionDialog(
                this,
                "¿Deseas eliminar el nivel #" + selectedLevel.getId() + "?",
                "Confirmar eliminación",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                options[1]
        );

        if (confirm != 0) {
            return;
        }

        try {
            levelDAO.delete(selectedLevel.getId());
            refreshLevelTable();
            refreshScoreTabsAndData();
            JOptionPane.showMessageDialog(
                    this,
                    "Nivel eliminado correctamente.",
                    "Éxito",
                    JOptionPane.INFORMATION_MESSAGE
            );
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Error al eliminar el nivel:\n" + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private Level findLevelAtRow(int row) {
        Object idValue = levelsTableModel.getValueAt(row, 0);
        if (idValue == null) {
            return null;
        }
        long targetId = (idValue instanceof Number) ? ((Number) idValue).longValue() : Long.parseLong(idValue.toString());
        List<Level> levels = levelDAO.getAllLevels();
        if (levels == null) {
            return null;
        }
        for (Level lvl : levels) {
            if (lvl != null && lvl.getId() == targetId) {
                return lvl;
            }
        }
        return null;
    }

    private void refreshLevelTable() {
        levelsTableModel.setRowCount(0);
        try {
            List<Level> levels = levelDAO.getAllLevels();
            if (levels != null) {
                for (Level lvl : levels) {
                    if (lvl == null) {
                        continue;
                    }
                    levelsTableModel.addRow(new Object[]{
                            lvl.getId(),
                            lvl.getBackgroundImage(),
                            lvl.getBackgroundAudio()
                    });
                }
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Error al cargar niveles:\n" + e.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
        levelsTableModel.fireTableDataChanged();
        if (levelTable != null) {
            levelTable.revalidate();
            levelTable.repaint();
        }
    }

    private void refreshScoreTabsAndData() {
        try {
            List<Level> levels = levelDAO.getAllLevels();
            List<Long> newLevelIds = new ArrayList<>();
            Map<Long, Level> levelById = new LinkedHashMap<>();

            if (levels != null) {
                for (Level lvl : levels) {
                    if (lvl != null) {
                        newLevelIds.add(lvl.getId());
                        levelById.put(lvl.getId(), lvl);
                    }
                }
            }

            if (!newLevelIds.equals(levelTabIds)) {
                Long previousSelectedId = getSelectedLevelId();
                levelScoresTabbedPane.removeAll();
                levelScoreModels.clear();
                levelTabIds.clear();
                levelTabIds.addAll(newLevelIds);

                if (levelTabIds.isEmpty()) {
                    JLabel emptyLabel = new JLabel("No hay niveles registrados actualmente.", SwingConstants.CENTER);
                    levelScoresTabbedPane.addTab("Sin niveles", emptyLabel);
                } else {
                    for (Long lvlId : levelTabIds) {
                        ScoreTableModel model = new ScoreTableModel();
                        levelScoreModels.put(lvlId, model);
                        JTable table = createStyledScoreTable(model);
                        levelScoresTabbedPane.addTab("Nivel #" + lvlId, new JScrollPane(table));
                    }
                    if (previousSelectedId != null && levelTabIds.contains(previousSelectedId)) {
                        levelScoresTabbedPane.setSelectedIndex(levelTabIds.indexOf(previousSelectedId));
                    } else {
                        levelScoresTabbedPane.setSelectedIndex(0);
                    }
                }
            }

            loadSelectedLevelScores();

            if (levelScoresTabbedPane != null) {
                levelScoresTabbedPane.revalidate();
                levelScoresTabbedPane.repaint();
            }
            if (tabbedPane != null) {
                tabbedPane.revalidate();
                tabbedPane.repaint();
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Error al actualizar niveles y puntuaciones:\n" + e.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void refreshTop20Scores() {
        List<Score> combined = new ArrayList<>();

        try {
            List<Score> dbScores = scoreService.getAllScores();
            if (dbScores != null) {
                for (Score s : dbScores) {
                    if (s != null) {
                        combined.add(s);
                    }
                }
            }
        } catch (Exception ignored) {
        }

        try {
            ScoreManager manager = ScoreManager.getInstance();
            manager.load();
            List<main.java.com.breakbreak.util.Score> utilScores = manager.getTopScores();
            if (utilScores != null) {
                for (main.java.com.breakbreak.util.Score us : utilScores) {
                    if (us == null) {
                        continue;
                    }
                    String name = (us.getPlayerName() == null || us.getPlayerName().isBlank())
                            ? "Jugador"
                            : us.getPlayerName().trim();
                    int pts = us.getScore();
                    boolean alreadyInDb = combined.stream().anyMatch(existing ->
                            existing.getScore() == pts
                                    && name.equalsIgnoreCase(existing.getPlayerName() == null ? "" : existing.getPlayerName().trim())
                    );
                    if (!alreadyInDb) {
                        Score entityScore = new Score();
                        entityScore.setPlayerName(name);
                        entityScore.setScore(pts);
                        entityScore.setLevelId(1L);
                        combined.add(entityScore);
                    }
                }
            }
        } catch (Exception ignored) {
        }

        List<Score> top20 = combined.stream()
                .sorted(Comparator.comparingInt(Score::getScore).reversed())
                .limit(20)
                .collect(Collectors.toList());

        top20ScoreModel.setScores(top20);
    }

    private Long getSelectedLevelId() {
        if (levelScoresTabbedPane == null || levelTabIds.isEmpty()) {
            return null;
        }
        int idx = levelScoresTabbedPane.getSelectedIndex();
        if (idx < 0 || idx >= levelTabIds.size()) {
            return null;
        }
        return levelTabIds.get(idx);
    }

    private void loadSelectedLevelScores() {
        Long selectedLevelId = getSelectedLevelId();
        if (selectedLevelId == null) {
            return;
        }
        ScoreTableModel model = levelScoreModels.get(selectedLevelId);
        if (model == null) {
            return;
        }

        try {
            List<Score> rawScores = scoreDAO.getScoresByLevelId(selectedLevelId);
            List<Score> cleanScores = new ArrayList<>();
            if (rawScores != null) {
                for (Score s : rawScores) {
                    if (s != null) {
                        cleanScores.add(s);
                    }
                }
            }
            model.setScores(cleanScores);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Error al cargar puntuaciones del nivel #" + selectedLevelId + ":\n" + e.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void truncateScores() {
        Object[] options = {"Si", "No"};
        int confirm = JOptionPane.showOptionDialog(
                this,
                "¿Está seguro de que desea vaciar la tabla de puntuaciones?\nEsta acción no se puede deshacer.",
                "Vaciar Puntuaciones",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                options[1]
        );

        if (confirm != 0) {
            return;
        }

        try {
            scoreService.truncateScores();
            ScoreManager.getInstance().clearScores();
            refreshScoreTabsAndData();
            refreshTop20Scores();
            JOptionPane.showMessageDialog(
                    this,
                    "La tabla de puntuaciones ha sido vaciada.",
                    "Éxito",
                    JOptionPane.INFORMATION_MESSAGE
            );
        } catch (Exception e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Error al vaciar la tabla de puntuaciones:\n" + e.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LevelAdminPanel().setVisible(true));
    }
}