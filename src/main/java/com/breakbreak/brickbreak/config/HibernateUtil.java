package main.java.com.breakbreak.brickbreak.config;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.io.File;

public final class HibernateUtil {

    private static final EntityManagerFactory FACTORY = buildEntityManagerFactory();

    private HibernateUtil() {
    }

    private static EntityManagerFactory buildEntityManagerFactory() {
        try {
            new File("src/main/java/com/breakbreak/datos").mkdirs();
            return Persistence.createEntityManagerFactory("SQLitePU");
        } catch (Throwable ex) {
            System.err.println("Error al inicializar EntityManagerFactory para SQLitePU: " + ex);
            throw new ExceptionInInitializerError(ex);
        }
    }

    public static EntityManagerFactory getEntityManagerFactory() {
        return FACTORY;
    }

    public static void shutdown() {
        if (FACTORY != null && FACTORY.isOpen()) {
            FACTORY.close();
        }
    }
}