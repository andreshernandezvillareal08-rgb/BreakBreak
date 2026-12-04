package main.java.com.breakbreak.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;

public class ScoreManager {

    public static final int MAX_SCORES = 20;
    private static final String FILE_NAME = "scores.score";

    private static ScoreManager instance;
    private final List<Score> scores;

    private ScoreManager() {
        scores = new ArrayList<>();
        load();
    }

    public static synchronized ScoreManager getInstance() {
        if (instance == null) {
            instance = new ScoreManager();
        }
        return instance;
    }

    @SuppressWarnings("unchecked")
    public void load() {
        scores.clear();
        File file = new File(FILE_NAME);
        if (!file.exists()) {
            return;
        }

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            Object loaded = ois.readObject();
            if (loaded instanceof List<?>) {
                for (Object item : (List<?>) loaded) {
                    if (item instanceof Score) {
                        scores.add((Score) item);
                    }
                }
                ordenarYRecortar();
            }
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Error al cargar " + FILE_NAME + ": " + e.getMessage());
            scores.clear();
        }
    }

    public void save() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(FILE_NAME))) {
            oos.writeObject(new ArrayList<>(scores));
        } catch (IOException e) {
            System.err.println("Error al guardar " + FILE_NAME + ": " + e.getMessage());
        }
    }

    public void addScore(String playerName, int score) {
        String cleanName = (playerName == null || playerName.trim().isEmpty())
                ? "Jugador"
                : playerName.trim();
        scores.add(new Score(cleanName, score));
        ordenarYRecortar();
        save();
    }

    public void clearScores() {
        scores.clear();
        File file = new File(FILE_NAME);
        if (file.exists() && !file.delete()) {
            save();
        }
    }

    public List<Score> getTopScores() {
        return new ArrayList<>(scores);
    }

    public boolean isHighScore(int score) {
        if (scores.size() < MAX_SCORES) {
            return true;
        }
        Score lowest = scores.get(scores.size() - 1);
        return score > lowest.getScore();
    }

    private void ordenarYRecortar() {
        scores.sort((a, b) -> Integer.compare(b.getScore(), a.getScore()));
        if (scores.size() > MAX_SCORES) {
            scores.subList(MAX_SCORES, scores.size()).clear();
        }
    }
}