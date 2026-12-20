package com.exam.repository;

import com.exam.exam.ActiveQuizSession;
import com.exam.exam.Category;
import com.exam.exam.Feedback;
import com.exam.exam.FeedbackCategory;
import com.exam.exam.FeedbackStatus;
import com.exam.exam.Question;
import com.exam.exam.Quiz;
import com.exam.exam.QuizAttempt;
import com.exam.model.User;
import com.exam.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import javax.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:repository-tests;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
@AutoConfigureTestDatabase(replace = Replace.NONE)
@Import(RepositoryQueryTest.RepositoryTestConfiguration.class)
class RepositoryQueryTest {
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private QuizRepository quizRepository;
    @Autowired
    private QuestionRepository questionRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private FeedbackRepository feedbackRepository;
    @Autowired
    private QuizAttemptRepository attemptRepository;
    @Autowired
    private ActiveQuizSessionRepository activeSessionRepository;

    @TestConfiguration
    static class RepositoryTestConfiguration {
        @Bean
        @Primary
        UserService repositoryTestUserService() throws Exception {
            UserService userService = org.mockito.Mockito.mock(UserService.class);
            org.mockito.Mockito.when(userService.createUser(
                    org.mockito.ArgumentMatchers.any(User.class),
                    org.mockito.ArgumentMatchers.anySet()))
                    .thenAnswer(invocation -> invocation.getArgument(0));
            return userService;
        }

        @Bean
        @Primary
        BCryptPasswordEncoder repositoryTestPasswordEncoder() {
            return org.mockito.Mockito.mock(BCryptPasswordEncoder.class);
        }
    }

    @Test
    void quizRepositoryFiltersByCategoryActivityAndSearchFields() {
        Category framework = persistCategory("Framework");
        Category database = persistCategory("Database");
        Quiz active = persistQuiz("Spring Boot", "Java framework", framework, true);
        persistQuiz("MySQL", "Relational storage", database, true);
        persistQuiz("Spring Security", "Authentication", framework, false);
        entityManager.flush();
        entityManager.clear();

        assertEquals(2, quizRepository.findByCategory(framework).size());
        assertEquals(2, quizRepository.findByActive(true).size());
        List<Quiz> activeByCategory = quizRepository.findByCategoryAndActive(framework, true);
        assertEquals(1, activeByCategory.size());
        assertEquals(active.getqId(), activeByCategory.get(0).getqId());
        assertEquals(2, quizRepository.searchByText("SPRING").size());
        List<Quiz> byDescription = quizRepository.searchByText("Java");
        assertEquals(1, byDescription.size());
        assertEquals(active.getqId(), byDescription.get(0).getqId());
        assertTrue(quizRepository.searchByText("not-present").isEmpty());
    }

    @Test
    void questionRepositoryFiltersQuestionsByQuiz() {
        Quiz firstQuiz = persistQuiz("First", "", null, true);
        Quiz secondQuiz = persistQuiz("Second", "", null, true);
        Question first = persistQuestion(firstQuiz, "first question");
        persistQuestion(firstQuiz, "another question");
        persistQuestion(secondQuiz, "other quiz question");
        entityManager.flush();
        entityManager.clear();

        assertEquals(2, questionRepository.findByQuiz(firstQuiz).size());
        assertTrue(questionRepository.findByQuiz(firstQuiz).stream()
                .anyMatch(question -> question.getQuesId().equals(first.getQuesId())));
    }

    @Test
    void userRepositorySupportsUsernameEmailAndUniquenessQueries() {
        User user = new User();
        user.setUserName("learner");
        user.setEmail("Learner@Example.com");
        user.setPassword("hash");
        entityManager.persist(user);
        entityManager.flush();
        entityManager.clear();

        assertEquals("learner", userRepository.findByUserName("learner").getUserName());
        assertEquals("learner", userRepository.findByEmailIgnoreCase("learner@example.com").getUserName());
        assertEquals(1, userRepository.findAllByEmailIgnoreCase("LEARNER@example.com").size());
        assertTrue(userRepository.existsByUserName("learner"));
        assertTrue(userRepository.existsByEmailIgnoreCase("learner@example.com"));
        assertFalse(userRepository.existsByUserName("missing"));
    }

    @Test
    void feedbackRepositoryScopesAndOrdersFeedbackAndFindsAttemptLink() {
        persistFeedback(10L, 70L, LocalDateTime.of(2026, 1, 1, 10, 0));
        Feedback latest = persistFeedback(10L, 71L, LocalDateTime.of(2026, 1, 2, 10, 0));
        persistFeedback(11L, 72L, LocalDateTime.of(2026, 1, 3, 10, 0));
        entityManager.flush();
        entityManager.clear();

        List<Feedback> learnerFeedback = feedbackRepository.findByUserIdOrderBySubmittedAtDesc(10L);
        assertEquals(2, learnerFeedback.size());
        assertEquals(71L, learnerFeedback.get(0).getAttemptId());
        assertEquals(3, feedbackRepository.findAllByOrderBySubmittedAtDesc().size());
        Optional<Feedback> byAttempt = feedbackRepository.findByAttemptId(71L);
        assertTrue(byAttempt.isPresent());
        assertEquals(latest.getFeedbackId(), byAttempt.get().getFeedbackId());
    }

    @Test
    void attemptsRepositoryOrdersWithinLearnerAndQuizScopes() {
        persistAttempt(10L, 20L, LocalDateTime.of(2026, 1, 1, 10, 0));
        QuizAttempt latestLearnerAttempt = persistAttempt(10L, 21L, LocalDateTime.of(2026, 1, 3, 10, 0));
        persistAttempt(11L, 20L, LocalDateTime.of(2026, 1, 2, 10, 0));
        entityManager.flush();
        entityManager.clear();

        assertEquals(latestLearnerAttempt.getAttemptId(),
                attemptRepository.findByUserIdOrderByCompletedAtDesc(10L).get(0).getAttemptId());
        assertEquals(2, attemptRepository.findByQuizIdOrderByCompletedAtDesc(20L).size());
        assertEquals(3, attemptRepository.findAllByOrderByCompletedAtDesc().size());
    }

    @Test
    void activeSessionRepositoryFindsSessionsByLearnerAndQuiz() {
        ActiveQuizSession session = new ActiveQuizSession();
        session.setUserId(10L);
        session.setQuizId(20L);
        session.setQuestionIds("[1,2]");
        session.setAnswers("{}");
        session.setExpiresAtEpochMs(System.currentTimeMillis() + 60_000L);
        activeSessionRepository.save(session);
        entityManager.flush();
        entityManager.clear();

        assertTrue(activeSessionRepository.findByUserIdAndQuizId(10L, 20L).isPresent());
        assertEquals(1, activeSessionRepository.findByUserId(10L).size());
        assertFalse(activeSessionRepository.findByUserIdAndQuizId(11L, 20L).isPresent());
    }

    private Category persistCategory(String title) {
        Category category = new Category(title, title + " category");
        entityManager.persist(category);
        return category;
    }

    private Quiz persistQuiz(String title, String description, Category category, boolean active) {
        Quiz quiz = new Quiz();
        quiz.setTitle(title);
        quiz.setDescription(description);
        quiz.setMaxMarks("10");
        quiz.setNumberOfQuestions("10");
        quiz.setCategory(category);
        quiz.setActive(active);
        entityManager.persist(quiz);
        return quiz;
    }

    private Question persistQuestion(Quiz quiz, String content) {
        Question question = new Question();
        question.setQuiz(quiz);
        question.setContent(content);
        question.setOption1("A");
        question.setOption2("B");
        question.setOption3("C");
        question.setOption4("D");
        question.setAnswer("A");
        entityManager.persist(question);
        return question;
    }

    private Feedback persistFeedback(Long userId, Long attemptId, LocalDateTime submittedAt) {
        Feedback feedback = new Feedback();
        feedback.setUserId(userId);
        feedback.setUserName("learner" + userId);
        feedback.setFullName("Learner Example");
        feedback.setUserEmail("learner@example.com");
        feedback.setAttemptId(attemptId);
        feedback.setQuizId(20L);
        feedback.setQuizTitle("Quiz");
        feedback.setCategory(FeedbackCategory.EXAM_EXPERIENCE);
        feedback.setRating(5);
        feedback.setMessage("The test was clear.");
        feedback.setStatus(FeedbackStatus.NEW);
        feedback.setSubmittedAt(submittedAt);
        entityManager.persist(feedback);
        return feedback;
    }

    private QuizAttempt persistAttempt(Long userId, Long quizId, LocalDateTime completedAt) {
        QuizAttempt attempt = new QuizAttempt();
        attempt.setUserId(userId);
        attempt.setUserName("learner" + userId);
        attempt.setLearnerName("Learner Example");
        attempt.setEmail("learner@example.com");
        attempt.setQuizId(quizId);
        attempt.setQuizTitle("Quiz " + quizId);
        attempt.setSubjectName("Subject");
        attempt.setTotalQuestions(1);
        attempt.setTotalMarks(10);
        attempt.setMarksGot(10);
        attempt.setCorrectAnswers(1);
        attempt.setAttemptedQuestions(1);
        attempt.setUnattemptedQuestions(0);
        attempt.setWrongAnswers(0);
        attempt.setPercentage(100);
        attempt.setCompletedAt(completedAt);
        entityManager.persist(attempt);
        return attempt;
    }
}
