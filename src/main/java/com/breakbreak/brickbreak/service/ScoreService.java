package main.java.com.breakbreak.brickbreak.service;

import main.java.com.breakbreak.brickbreak.dao.ScoreDAO;
import main.java.com.breakbreak.brickbreak.entity.Score;

import java.util.List;

public class ScoreService {

    private final ScoreDAO scoreDAO;

    public ScoreService(ScoreDAO scoreDAO) {
        this.scoreDAO = scoreDAO;
    }

    public List<Score> getAllScores() {
        return scoreDAO.getAllScores();
    }

    public void truncateScores() {
        scoreDAO.truncateScores();
    }
}