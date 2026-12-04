package main.java.com.breakbreak.brickbreak.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import main.java.com.breakbreak.brickbreak.entity.Level;

import java.util.List;
import java.util.function.Consumer;

public class LevelDAO {

    private final EntityManagerFactory factory;

    public LevelDAO(EntityManagerFactory factory) {
        this.factory = factory;
    }

    public void insert(Level level) {
        executeTransaction(em -> em.persist(level));
    }

    public List<Level> getAllLevels() {
        try (EntityManager em = factory.createEntityManager()) {
            return em.createQuery("SELECT l FROM Level l ORDER BY l.id ASC", Level.class)
                    .getResultList();
        }
    }

    public Level getLevelById(long id) {
        try (EntityManager em = factory.createEntityManager()) {
            return em.find(Level.class, id);
        }
    }

    public void update(Level level) {
        executeTransaction(em -> em.merge(level));
    }

    public void delete(Long id) {
        executeTransaction(em -> {
            Level managedLevel = em.find(Level.class, id);
            if (managedLevel != null) {
                em.remove(managedLevel);
            }
        });
    }

    private void executeTransaction(Consumer<EntityManager> operation) {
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
                throw new RuntimeException("Error en la transacción de Level", e);
            }
        }
    }
}