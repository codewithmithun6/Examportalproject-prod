package com.exam.service.impl;

import com.exam.exam.Category;
import com.exam.exam.Question;
import com.exam.exam.Quiz;
import com.exam.exam.QuizAttempt;
import com.exam.model.User;
import com.exam.repository.QuizAttemptRepository;
import com.exam.repository.UserRepository;
import com.exam.service.QuestionService;
import com.exam.service.QuizResultNotificationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuizAttemptServiceImplTest {
    @Mock
    private QuestionService questionService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private QuizAttemptRepository attemptRepository;
    @Mock
    private QuizResultNotificationService notificationService;

    private QuizAttemptServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new QuizAttemptServiceImpl(
                questionService, userRepository, attemptRepository, notificationService);
    }

    @AfterEach
    void clearTransactionSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void evaluatesCorrectWrongAndUnansweredQuestionsAndStoresAttemptSummary() {
        User user = learner();
        Quiz quiz = quiz(3L, "10", "Java fundamentals");
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(questionService.get(11L)).thenReturn(question(11L, quiz, "A"));
        when(questionService.get(12L)).thenReturn(question(12L, quiz, "B"));
        when(questionService.get(13L)).thenReturn(question(13L, quiz, "C"));
        when(attemptRepository.save(any(QuizAttempt.class))).thenAnswer(invocation -> {
            QuizAttempt attempt = invocation.getArgument(0);
            attempt.setAttemptId(99L);
            return attempt;
        });

        Map<String, Object> result = service.evaluateAndSave(Arrays.asList(
                submitted(11L, "A"),
                submitted(12L, "wrong"),
                submitted(13L, "  ")), "learner");

        assertEquals(99L, result.get("attemptId"));
        assertEquals(3.33, result.get("marksGot"));
        assertEquals(10.0, result.get("totalMarks"));
        assertEquals(1, result.get("correctAnswers"));
        assertEquals(2, result.get("attemptedQuestions"));
        assertEquals(1, result.get("unattemptedQuestions"));
        assertEquals(1, result.get("wrongAnswers"));
        assertEquals(33.33, result.get("percentage"));

        ArgumentCaptor<QuizAttempt> captor = ArgumentCaptor.forClass(QuizAttempt.class);
        verify(attemptRepository).save(captor.capture());
        QuizAttempt saved = captor.getValue();
        assertEquals(42L, saved.getUserId());
        assertEquals(3L, saved.getQuizId());
        assertEquals("Java fundamentals", saved.getQuizTitle());
        assertEquals("Programming", saved.getSubjectName());
        assertNotNull(saved.getCompletedAt());
        verify(notificationService).sendResult(saved);
    }

    @Test
    void defaultsMissingCategoryToUncategorizedAndRoundsMarks() {
        User user = learner();
        Quiz quiz = quiz(3L, "7", null);
        quiz.setCategory(null);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(questionService.get(11L)).thenReturn(question(11L, quiz, "A"));
        when(questionService.get(12L)).thenReturn(question(12L, quiz, "B"));
        when(questionService.get(13L)).thenReturn(question(13L, quiz, "C"));
        when(attemptRepository.save(any(QuizAttempt.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.evaluateAndSave(Arrays.asList(
                submitted(11L, "A"), submitted(12L, "A"), submitted(13L, "")), "learner");

        ArgumentCaptor<QuizAttempt> captor = ArgumentCaptor.forClass(QuizAttempt.class);
        verify(attemptRepository).save(captor.capture());
        assertEquals("Uncategorized", captor.getValue().getSubjectName());
        assertEquals(2.33, captor.getValue().getMarksGot());
    }

    @Test
    void notifiesOnlyAfterTheTransactionCommits() {
        User user = learner();
        Quiz quiz = quiz(3L, "10", "Java fundamentals");
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(questionService.get(11L)).thenReturn(question(11L, quiz, "A"));
        when(attemptRepository.save(any(QuizAttempt.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TransactionSynchronizationManager.initSynchronization();
        service.evaluateAndSave(Collections.singletonList(submitted(11L, "A")), "learner");

        verifyNoInteractions(notificationService);
        for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
            synchronization.afterCommit();
        }
        verify(notificationService).sendResult(any(QuizAttempt.class));
    }

    @Test
    void rejectsEmptySubmissionAndMissingUserBeforeSaving() {
        assertThrows(IllegalArgumentException.class, () -> service.evaluateAndSave(Collections.emptyList(), "learner"));
        when(userRepository.findByUserName("missing")).thenReturn(null);

        assertThrows(IllegalArgumentException.class,
                () -> service.evaluateAndSave(Collections.singletonList(submitted(11L, "A")), "missing"));

        verifyNoInteractions(attemptRepository, notificationService);
    }

    @Test
    void rejectsDuplicateUnknownAndCrossQuizQuestions() {
        User user = learner();
        Quiz quiz = quiz(3L, "10", "Java fundamentals");
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(questionService.get(11L)).thenReturn(question(11L, quiz, "A"));

        assertThrows(IllegalArgumentException.class, () -> service.evaluateAndSave(Arrays.asList(
                submitted(11L, "A"), submitted(11L, "A")), "learner"));
        assertThrows(IllegalArgumentException.class,
                () -> service.evaluateAndSave(Collections.singletonList(submitted(null, "A")), "learner"));

        when(questionService.get(12L)).thenReturn(null);
        assertThrows(IllegalArgumentException.class,
                () -> service.evaluateAndSave(Collections.singletonList(submitted(12L, "A")), "learner"));

        when(questionService.get(13L)).thenReturn(question(13L, quiz(4L, "10", "Other"), "A"));
        assertThrows(IllegalArgumentException.class, () -> service.evaluateAndSave(Arrays.asList(
                submitted(11L, "A"), submitted(13L, "A")), "learner"));

        verify(attemptRepository, never()).save(any(QuizAttempt.class));
    }

    @Test
    void rejectsInvalidMaximumMarks() {
        User user = learner();
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(questionService.get(11L)).thenReturn(question(11L, quiz(3L, "NaN", "Invalid"), "A"));

        assertThrows(IllegalArgumentException.class,
                () -> service.evaluateAndSave(Collections.singletonList(submitted(11L, "A")), "learner"));

        verify(attemptRepository, never()).save(any(QuizAttempt.class));
    }

    @Test
    void queriesLearnerAndAdminAttemptsByScope() {
        User user = learner();
        when(userRepository.findByUserName("learner")).thenReturn(user);

        service.getUserAttempts("learner");
        service.getAllAttempts(null);
        service.getAllAttempts(3L);

        verify(attemptRepository).findByUserIdOrderByCompletedAtDesc(42L);
        verify(attemptRepository).findAllByOrderByCompletedAtDesc();
        verify(attemptRepository).findByQuizIdOrderByCompletedAtDesc(3L);
    }

    @Test
    void rejectsLearnerAttemptLookupWhenTheAccountIsMissing() {
        when(userRepository.findByUserName("missing")).thenReturn(null);

        assertThrows(IllegalArgumentException.class, () -> service.getUserAttempts("missing"));

        verifyNoInteractions(attemptRepository);
    }

    private User learner() {
        User user = new User();
        user.setId(42L);
        user.setUserName("learner");
        user.setFirstName("Alex");
        user.setLastName("Morgan");
        user.setEmail("alex@example.com");
        return user;
    }

    private Quiz quiz(Long id, String maxMarks, String categoryTitle) {
        Quiz quiz = new Quiz();
        quiz.setqId(id);
        quiz.setMaxMarks(maxMarks);
        quiz.setTitle(categoryTitle);
        if (categoryTitle != null) {
            Category category = new Category();
            category.setTitle("Programming");
            quiz.setCategory(category);
        }
        return quiz;
    }

    private Question question(Long id, Quiz quiz, String correctAnswer) {
        Question question = new Question();
        question.setQuesId(id);
        question.setQuiz(quiz);
        question.setAnswer(correctAnswer);
        return question;
    }

    private Question submitted(Long id, String answer) {
        Question question = new Question();
        question.setQuesId(id);
        question.setGivenAnswer(answer);
        return question;
    }
}
