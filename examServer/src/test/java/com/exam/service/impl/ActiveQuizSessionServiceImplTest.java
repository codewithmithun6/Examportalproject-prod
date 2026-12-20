package com.exam.service.impl;

import com.exam.dto.ActiveQuizAnswersRequest;
import com.exam.dto.ActiveQuizQuestionResponse;
import com.exam.dto.ActiveQuizSessionRequest;
import com.exam.dto.ActiveQuizSessionResponse;
import com.exam.exam.ActiveQuizSession;
import com.exam.exam.Question;
import com.exam.exam.Quiz;
import com.exam.model.User;
import com.exam.repository.ActiveQuizSessionRepository;
import com.exam.repository.QuestionRepository;
import com.exam.repository.UserRepository;
import com.exam.service.ActiveQuizSessionExpiredException;
import com.exam.service.ActiveQuizSessionNotFoundException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActiveQuizSessionServiceImplTest {
    @Mock
    private ActiveQuizSessionRepository sessionRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private QuestionRepository questionRepository;

    private ActiveQuizSessionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ActiveQuizSessionServiceImpl(
                sessionRepository, userRepository, questionRepository, new ObjectMapper());
    }

    @Test
    void startPersistsQuestionOrderAndServerDeadline() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(sessionRepository.findByUserIdAndQuizId(42L, 3L)).thenReturn(Optional.empty());
        when(questionRepository.findById(7L)).thenReturn(Optional.of(questionForQuiz(3L)));
        when(questionRepository.findById(8L)).thenReturn(Optional.of(questionForQuiz(3L)));
        when(sessionRepository.save(any(ActiveQuizSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        ActiveQuizSessionRequest request = new ActiveQuizSessionRequest();
        request.setQuestionIds(Arrays.asList(7L, 8L));

        long beforeStart = System.currentTimeMillis();
        ActiveQuizSessionResponse session = service.startOrResume("learner", 3L, request);

        assertEquals(Arrays.asList(7L, 8L), session.getQuestionIds());
        assertEquals(Collections.emptyMap(), session.getAnswers());
        assertTrue(session.getExpiresAtEpochMs() >= beforeStart + 239_000L);
        assertTrue(session.getExpiresAtEpochMs() <= System.currentTimeMillis() + 240_000L);
    }

    @Test
    void startReturnsExistingSessionWithoutResettingAnswersOrDeadline() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        ActiveQuizSession existing = activeSession(42L, 3L, "[7]", "{\"7\":\"Option A\"}",
                System.currentTimeMillis() + 60_000L);
        when(sessionRepository.findByUserIdAndQuizId(42L, 3L)).thenReturn(Optional.of(existing));
        ActiveQuizSessionRequest request = new ActiveQuizSessionRequest();
        request.setQuestionIds(Collections.singletonList(7L));

        ActiveQuizSessionResponse session = service.startOrResume("learner", 3L, request);

        assertEquals(Collections.singletonMap(7L, "Option A"), session.getAnswers());
        assertEquals(existing.getExpiresAtEpochMs(), session.getExpiresAtEpochMs());
    }

    @Test
    void startingAfterExpiryReplacesTheOldSessionWithANewDeadline() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        long expiredDeadline = System.currentTimeMillis() - 1;
        ActiveQuizSession expired = activeSession(42L, 3L, "[6]", "{\"6\":\"Old answer\"}",
                expiredDeadline);
        when(sessionRepository.findByUserIdAndQuizId(42L, 3L)).thenReturn(Optional.of(expired));
        when(questionRepository.findById(7L)).thenReturn(Optional.of(questionForQuiz(3L)));
        when(sessionRepository.save(any(ActiveQuizSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        ActiveQuizSessionRequest request = new ActiveQuizSessionRequest();
        request.setQuestionIds(Collections.singletonList(7L));

        ActiveQuizSessionResponse restarted = service.startOrResume("learner", 3L, request);

        assertEquals(Collections.singletonList(7L), restarted.getQuestionIds());
        assertEquals(Collections.emptyMap(), restarted.getAnswers());
        assertTrue(restarted.getExpiresAtEpochMs() > expiredDeadline);
    }

    @Test
    void saveAnswersRejectsQuestionOutsideTheActiveSession() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(sessionRepository.findByUserIdAndQuizId(42L, 3L)).thenReturn(Optional.of(
                activeSession(42L, 3L, "[7]", "{}", System.currentTimeMillis() + 60_000L)));
        ActiveQuizAnswersRequest request = new ActiveQuizAnswersRequest();
        HashMap<Long, String> answers = new HashMap<>();
        answers.put(8L, "Option A");
        request.setAnswers(answers);

        assertThrows(IllegalArgumentException.class,
                () -> service.saveAnswers("learner", 3L, request));
    }

    @Test
    void saveAnswersPersistsValidSelections() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(sessionRepository.findByUserIdAndQuizId(42L, 3L)).thenReturn(Optional.of(
                activeSession(42L, 3L, "[7]", "{}", System.currentTimeMillis() + 60_000L)));
        Question question = questionForQuiz(3L);
        question.setOption1("Option A");
        question.setOption2("Option B");
        when(questionRepository.findById(7L)).thenReturn(Optional.of(question));
        when(sessionRepository.save(any(ActiveQuizSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        ActiveQuizAnswersRequest request = new ActiveQuizAnswersRequest();
        request.setAnswers(Collections.singletonMap(7L, "Option A"));

        ActiveQuizSessionResponse saved = service.saveAnswers("learner", 3L, request);

        assertEquals(Collections.singletonMap(7L, "Option A"), saved.getAnswers());
    }

    @Test
    void expiredSessionCannotSaveAnswers() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(sessionRepository.findByUserIdAndQuizId(42L, 3L)).thenReturn(Optional.of(
                activeSession(42L, 3L, "[7]", "{}", System.currentTimeMillis() - 1)));

        assertThrows(IllegalArgumentException.class,
                () -> service.saveAnswers("learner", 3L, new ActiveQuizAnswersRequest()));
        verify(sessionRepository, never()).delete(any(ActiveQuizSession.class));
    }

    @Test
    void startRejectsDuplicateOrInvalidQuestionIdsBeforeSessionLookup() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        ActiveQuizSessionRequest request = new ActiveQuizSessionRequest();
        request.setQuestionIds(Arrays.asList(7L, 7L));

        assertThrows(IllegalArgumentException.class, () -> service.startOrResume("learner", 3L, request));

        request.setQuestionIds(Collections.singletonList(0L));
        assertThrows(IllegalArgumentException.class, () -> service.startOrResume("learner", 3L, request));
        verifyNoInteractions(sessionRepository, questionRepository);
    }

    @Test
    void startRejectsQuestionThatBelongsToAnotherQuiz() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(sessionRepository.findByUserIdAndQuizId(42L, 3L)).thenReturn(Optional.empty());
        when(questionRepository.findById(7L)).thenReturn(Optional.of(questionForQuiz(4L)));
        ActiveQuizSessionRequest request = new ActiveQuizSessionRequest();
        request.setQuestionIds(Collections.singletonList(7L));

        assertThrows(IllegalArgumentException.class, () -> service.startOrResume("learner", 3L, request));

        verify(sessionRepository, never()).save(any(ActiveQuizSession.class));
    }

    @Test
    void activeSessionLookupDistinguishesMissingAndExpiredSessions() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(sessionRepository.findByUserIdAndQuizId(42L, 3L)).thenReturn(Optional.empty());

        assertThrows(ActiveQuizSessionNotFoundException.class, () -> service.getActiveSession("learner", 3L));

        when(sessionRepository.findByUserIdAndQuizId(42L, 3L)).thenReturn(Optional.of(
                activeSession(42L, 3L, "[7]", "{}", System.currentTimeMillis() - 1)));
        assertThrows(ActiveQuizSessionExpiredException.class, () -> service.getActiveSession("learner", 3L));
    }

    @Test
    void activeSessionListFiltersExpiredSessions() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        ActiveQuizSession active = activeSession(42L, 3L, "[7]", "{\"7\":\"Option A\"}",
                System.currentTimeMillis() + 60_000L);
        ActiveQuizSession expired = activeSession(42L, 4L, "[8]", "{}", System.currentTimeMillis() - 1);
        when(sessionRepository.findByUserId(42L)).thenReturn(Arrays.asList(active, expired));

        List<ActiveQuizSessionResponse> result = service.getActiveSessions("learner");

        assertEquals(1, result.size());
        assertEquals(3L, result.get(0).getQuizId());
        assertEquals(Collections.singletonMap(7L, "Option A"), result.get(0).getAnswers());
    }

    @Test
    void sessionQuestionsFollowStoredOrderAndReturnLightweightDtos() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(sessionRepository.findByUserIdAndQuizId(42L, 3L)).thenReturn(Optional.of(
                activeSession(42L, 3L, "[8,7]", "{}", System.currentTimeMillis() + 60_000L)));
        when(questionRepository.findById(8L)).thenReturn(Optional.of(questionWithContent(8L, 3L, "Second")));
        when(questionRepository.findById(7L)).thenReturn(Optional.of(questionWithContent(7L, 3L, "First")));

        List<ActiveQuizQuestionResponse> questions = service.getSessionQuestions("learner", 3L);

        assertEquals(Arrays.asList(8L, 7L), Arrays.asList(
                questions.get(0).getQuesId(), questions.get(1).getQuesId()));
        assertEquals("Second", questions.get(0).getContent());
        assertEquals("Spring Boot", questions.get(0).getQuiz().getTitle());
        assertNotNull(questions.get(0).getQuiz().getCategory());
    }

    @Test
    void sessionQuestionsFailWhenStoredQuestionIsUnavailable() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(sessionRepository.findByUserIdAndQuizId(42L, 3L)).thenReturn(Optional.of(
                activeSession(42L, 3L, "[7]", "{}", System.currentTimeMillis() + 60_000L)));
        when(questionRepository.findById(7L)).thenReturn(Optional.empty());

        assertThrows(ActiveQuizSessionNotFoundException.class,
                () -> service.getSessionQuestions("learner", 3L));
    }

    @Test
    void saveAnswersRejectsValuesThatAreNotQuestionOptions() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(sessionRepository.findByUserIdAndQuizId(42L, 3L)).thenReturn(Optional.of(
                activeSession(42L, 3L, "[7]", "{}", System.currentTimeMillis() + 60_000L)));
        when(questionRepository.findById(7L)).thenReturn(Optional.of(questionForQuiz(3L)));
        ActiveQuizAnswersRequest request = new ActiveQuizAnswersRequest();
        request.setAnswers(Collections.singletonMap(7L, "Not an option"));

        assertThrows(IllegalArgumentException.class, () -> service.saveAnswers("learner", 3L, request));

        verify(sessionRepository, never()).save(any(ActiveQuizSession.class));
    }

    @Test
    void clearSessionDeletesOnlyTheAuthenticatedUsersMatchingSession() {
        User user = new User();
        user.setId(42L);
        ActiveQuizSession session = activeSession(42L, 3L, "[7]", "{}", System.currentTimeMillis() + 60_000L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(sessionRepository.findByUserIdAndQuizId(42L, 3L)).thenReturn(Optional.of(session));

        service.clearSession("learner", 3L);

        verify(sessionRepository).delete(session);
    }

    private Question questionForQuiz(Long quizId) {
        Quiz quiz = new Quiz();
        quiz.setqId(quizId);
        Question question = new Question();
        question.setQuiz(quiz);
        question.setOption1("Option A");
        question.setOption2("Option B");
        question.setOption3("Option C");
        question.setOption4("Option D");
        return question;
    }

    private Question questionWithContent(Long questionId, Long quizId, String content) {
        Question question = questionForQuiz(quizId);
        question.setQuesId(questionId);
        question.setContent(content);
        Quiz quiz = question.getQuiz();
        quiz.setTitle("Spring Boot");
        quiz.setMaxMarks("20");
        com.exam.exam.Category category = new com.exam.exam.Category();
        category.setTitle("Frameworks");
        quiz.setCategory(category);
        return question;
    }

    private ActiveQuizSession activeSession(Long userId, Long quizId, String questionIds,
                                            String answers, long expiresAtEpochMs) {
        ActiveQuizSession session = new ActiveQuizSession();
        session.setUserId(userId);
        session.setQuizId(quizId);
        session.setQuestionIds(questionIds);
        session.setAnswers(answers);
        session.setExpiresAtEpochMs(expiresAtEpochMs);
        return session;
    }
}
