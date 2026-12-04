package main.java.com.breakbreak.components;

import main.java.com.breakbreak.util.FontCache;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;

public class NameEntryPanel extends PanelComponent {

    private static final String NAME = "name-entry";
    private static final String PATH = "/image/end-panel.png";

    public static final int PANEL_WIDTH = 520;
    public static final int PANEL_HEIGHT = 340;

    private final JLabel scoreLabel;
    private final JLabel nameLabel;
    private final JTextField nameField;
    private final JButton confirmButton;
    private int finalScore;

    public NameEntryPanel() {
        super(NAME, PATH);
        setBounds(0, 0, PANEL_WIDTH, PANEL_HEIGHT);
        setLayout(null);
        setOpaque(false);

        Font titleFont = obtenerFuenteOrbitron(Font.BOLD, 20f);
        Font bodyFont = obtenerFuenteOrbitron(Font.BOLD, 14f);
        Font inputFont = obtenerFuenteOrbitron(Font.PLAIN, 14f);

        scoreLabel = new JLabel("Puntaje obtenido: 0", SwingConstants.CENTER);
        scoreLabel.setFont(titleFont);
        scoreLabel.setForeground(Color.WHITE);
        scoreLabel.setBounds(30, 48, PANEL_WIDTH - 60, 34);

        nameLabel = new JLabel("Ingresa tu nombre:", SwingConstants.CENTER);
        nameLabel.setFont(bodyFont);
        nameLabel.setForeground(Color.WHITE);
        nameLabel.setBounds(30, 98, PANEL_WIDTH - 60, 26);

        nameField = new JTextField();
        nameField.setFont(inputFont);
        nameField.setHorizontalAlignment(SwingConstants.CENTER);
        nameField.setBackground(new Color(12, 26, 48));
        nameField.setForeground(Color.WHITE);
        nameField.setCaretColor(Color.CYAN);
        nameField.setBorder(BorderFactory.createLineBorder(new Color(0, 195, 255), 2));
        nameField.setBounds((PANEL_WIDTH - 260) / 2, 134, 260, 36);

        confirmButton = new JButton("Guardar");
        confirmButton.setFont(bodyFont);
        confirmButton.setForeground(Color.WHITE);
        confirmButton.setBackground(new Color(0, 110, 165));
        confirmButton.setFocusPainted(false);
        confirmButton.setBorder(BorderFactory.createLineBorder(new Color(0, 210, 255), 2));
        confirmButton.setBounds((PANEL_WIDTH - 190) / 2, 196, 190, 42);

        add(scoreLabel);
        add(nameLabel);
        add(nameField);
        add(confirmButton);

        setVisible(false);
    }

    private Font obtenerFuenteOrbitron(int estilo, float tamano) {
        try {
            Font base = FontCache.getFont("/fonts/Orbitron.ttf");
            if (base != null) {
                return base.deriveFont(estilo, tamano);
            }
        } catch (Exception ignored) {
        }
        return new Font("SansSerif", estilo, Math.round(tamano));
    }

    public void showWithScore(int score) {
        this.finalScore = score;
        scoreLabel.setText("Puntaje obtenido: " + score);
        nameField.setText("");
        setVisible(true);
        revalidate();
        repaint();
        SwingUtilities.invokeLater(() -> {
            nameField.requestFocusInWindow();
            nameField.selectAll();
        });
    }

    public void addConfirmActionListener(ActionListener listener) {
        confirmButton.addActionListener(listener);
        nameField.addActionListener(listener);
    }

    public String getPlayerName() {
        return nameField.getText() == null ? "" : nameField.getText().trim();
    }

    public JButton getConfirmButton() {
        return confirmButton;
    }

    public int getFinalScore() {
        return finalScore;
    }

    @Override
    public void setVisible(boolean visible) {
        super.setVisible(visible);
        if (!visible && nameField != null) {
            nameField.setText("");
        }
    }
}