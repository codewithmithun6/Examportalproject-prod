package com.exam.repository;

import com.exam.exam.ActiveQuizSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ActiveQuizSessionRepository extends JpaRepository<ActiveQuizSession, Long> {
    Optional<ActiveQuizSession> findByUserIdAndQuizId(Long userId, Long quizId);
    List<ActiveQuizSession> findByUserId(Long userId);
}
