package main.java.com.breakbreak.brickbreak;

import jakarta.persistence.EntityManagerFactory;
import main.java.com.breakbreak.brickbreak.config.HibernateUtil;
import main.java.com.breakbreak.brickbreak.dao.LevelDAO;
import main.java.com.breakbreak.brickbreak.dao.ScoreDAO;
import main.java.com.breakbreak.brickbreak.entity.Level;
import main.java.com.breakbreak.brickbreak.entity.Score;

import java.util.List;

public class MainPersistencia {

    public static void main(String[] args) {
        EntityManagerFactory emf = HibernateUtil.getEntityManagerFactory();
        LevelDAO levelDAO = new LevelDAO(emf);
        ScoreDAO scoreDAO = new ScoreDAO(emf);

        try {
            Level level = new Level("1111,0000,1111", "/images/background.png", "/audio/music.wav");
            levelDAO.insert(level);
            System.out.println("Niveles registrados: " + levelDAO.getAllLevels().size());

            scoreDAO.registrarPuntuacion("Jugador1", 1200);
            scoreDAO.registrarPuntuacion("Jugador2", 2500);
            scoreDAO.registrarPuntuacion("Jugador3", 800);

            List<Score> top5 = scoreDAO.getTop5Scores();
            System.out.println("=== TOP 5 SQLITE ===");
            if (top5 != null) {
                for (Score s : top5) {
                    if (s == null) {
                        continue;
                    }
                    System.out.println(s.getPlayerName() + " - " + s.getScore() + " (" + s.getFecha() + ")");
                }
            }
        } finally {
            HibernateUtil.shutdown();
        }
    }
}