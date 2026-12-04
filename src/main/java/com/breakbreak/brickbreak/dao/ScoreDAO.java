package main.java.com.breakbreak.brickbreak.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.TypedQuery;
import main.java.com.breakbreak.brickbreak.entity.Score;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

public class ScoreDAO {

    private final EntityManagerFactory factory;

    public ScoreDAO(EntityManagerFactory factory) {
        this.factory = factory;
    }

    public void registrarPuntuacion(String playerName, int score) {
        registrarPuntuacion(playerName, score, null);
    }

    public void registrarPuntuacion(String playerName, int score, Long levelId) {
        String cleanName = (playerName == null || playerName.trim().isEmpty())
                ? "Jugador"
                : playerName.trim();
        Score nuevo = new Score(cleanName, score, LocalDate.now().toString(), levelId);
        executeTransaction(em -> em.persist(nuevo));
    }

    public List<Score> getTop5Scores() {
        try (EntityManager em = factory.createEntityManager()) {
            TypedQuery<Score> query = em.createQuery(
                    "SELECT s FROM Score s ORDER BY s.score DESC, s.id ASC",
                    Score.class
            );
            query.setMaxResults(5);
            return query.getResultList();
        }
    }

    public List<Score> getAllScores() {
        try (EntityManager em = factory.createEntityManager()) {
            return em.createQuery("SELECT s FROM Score s ORDER BY s.score DESC, s.id ASC", Score.class)
                    .getResultList();
        }
    }

    public List<Score> getScoresByLevelId(long levelId) {
        try (EntityManager em = factory.createEntityManager()) {
            TypedQuery<Score> query = em.createQuery(
                    "SELECT s FROM Score s WHERE s.levelId = :levelId ORDER BY s.score DESC, s.id ASC",
                    Score.class
            );
            query.setParameter("levelId", levelId);
            return query.getResultList();
        }
    }

    public void truncateScores() {
        executeTransaction(em -> {
            em.createQuery("DELETE FROM Score s").executeUpdate();
            try {
                int updated = em.createNativeQuery("UPDATE sqlite_sequence SET seq = 0 WHERE name = 'scores'")
                        .executeUpdate();
                if (updated == 0) {
                    em.createNativeQuery("INSERT INTO sqlite_sequence (name, seq) VALUES ('scores', 0)")
                            .executeUpdate();
                }
            } catch (Exception ignored) {
            }
        });
    }

    protected void executeTransaction(Consumer<EntityManager> operation) {
        try (EntityManager em = factory.createEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                operation.accept(em);
                tx.commit();
            } catch (Exception e) {
                if (tx.isActive()) {
                    tx.rollback();
                }
                throw new RuntimeException("Error en la operación de persistencia", e);
            }
        }
    }
}