package main.java.com.breakbreak.brickbreak.components;

import main.java.com.breakbreak.brickbreak.entity.Score;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

public class ScoreTableModel extends AbstractTableModel {

    private static final String[] COLUMNS = {"ID", "Jugador", "Puntuación", "Fecha"};
    private List<Score> scores = new ArrayList<>();

    public void setScores(List<Score> scores) {
        this.scores = new ArrayList<>();
        if (scores != null) {
            for (Score s : scores) {
                if (s != null) {
                    this.scores.add(s);
                }
            }
        }
        fireTableDataChanged();
    }

    public List<Score> getScores() {
        return scores;
    }

    @Override
    public int getRowCount() {
        return scores == null ? 0 : scores.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        if (column < 0 || column >= COLUMNS.length) {
            return "";
        }
        return COLUMNS[column];
    }

    @Override
    public Class<?> getColumnClass(int columnIndex) {
        return switch (columnIndex) {
            case 0 -> Long.class;
            case 1, 3 -> String.class;
            case 2 -> Integer.class;
            default -> Object.class;
        };
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        if (scores == null || rowIndex < 0 || rowIndex >= scores.size()) {
            return null;
        }
        Score score = scores.get(rowIndex);
        if (score == null) {
            return switch (columnIndex) {
                case 0 -> 0L;
                case 1 -> "";
                case 2 -> 0;
                case 3 -> "";
                default -> null;
            };
        }
        return switch (columnIndex) {
            case 0 -> score.getId();
            case 1 -> score.getPlayerName() == null ? "" : score.getPlayerName();
            case 2 -> score.getScore();
            case 3 -> score.getFecha() == null ? "" : score.getFecha();
            default -> null;
        };
    }
}