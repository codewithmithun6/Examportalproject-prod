package com.exam.service.impl;

import com.exam.dto.ActiveQuizAnswersRequest;
import com.exam.dto.ActiveQuizQuestionResponse;
import com.exam.dto.ActiveQuizSessionRequest;
import com.exam.dto.ActiveQuizSessionResponse;
import com.exam.exam.ActiveQuizSession;
import com.exam.exam.Question;
import com.exam.model.User;
import com.exam.repository.ActiveQuizSessionRepository;
import com.exam.repository.QuestionRepository;
import com.exam.repository.UserRepository;
import com.exam.service.ActiveQuizSessionService;
import com.exam.service.ActiveQuizSessionExpiredException;
import com.exam.service.ActiveQuizSessionNotFoundException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ActiveQuizSessionServiceImpl implements ActiveQuizSessionService {
    private static final long SECONDS_PER_QUESTION = 120L;

    private final ActiveQuizSessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final QuestionRepository questionRepository;
    private final ObjectMapper objectMapper;

    public ActiveQuizSessionServiceImpl(ActiveQuizSessionRepository sessionRepository,
                                        UserRepository userRepository,
                                        QuestionRepository questionRepository,
                                        ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
        this.questionRepository = questionRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public ActiveQuizSessionResponse startOrResume(String username, Long quizId, ActiveQuizSessionRequest request) {
        User user = requireUser(username);
        List<Long> questionIds = request == null ? null : request.getQuestionIds();
        validateQuestionIds(quizId, questionIds);

        Optional<ActiveQuizSession> existing = sessionRepository.findByUserIdAndQuizId(user.getId(), quizId);
        if (existing.isPresent()) {
            ActiveQuizSession current = existing.get();
            if (current.getExpiresAtEpochMs() > System.currentTimeMillis()) {
                return toResponse(current);
            }
        }

        for (Long questionId : questionIds) {
            Question question = questionRepository.findById(questionId).orElse(null);
            if (question == null || question.getQuiz() == null
                    || !quizId.equals(question.getQuiz().getqId())) {
                throw new IllegalArgumentException("Questions must belong to the requested quiz");
            }
        }

        long now = System.currentTimeMillis();
        ActiveQuizSession session = existing.orElseGet(ActiveQuizSession::new);
        session.setUserId(user.getId());
        session.setQuizId(quizId);
        session.setQuestionIds(writeJson(questionIds));
        session.setAnswers(writeJson(Collections.emptyMap()));
        session.setExpiresAtEpochMs(now + questionIds.size() * SECONDS_PER_QUESTION * 1000L);
        return toResponse(sessionRepository.save(session));
    }

    @Override
    @Transactional
    public ActiveQuizSessionResponse getActiveSession(String username, Long quizId) {
        User user = requireUser(username);
        Optional<ActiveQuizSession> session = sessionRepository.findByUserIdAndQuizId(user.getId(), quizId);
        if (!session.isPresent()) {
            throw new ActiveQuizSessionNotFoundException();
        }
        if (session.get().getExpiresAtEpochMs() <= System.currentTimeMillis()) {
            throw new ActiveQuizSessionExpiredException();
        }
        return toResponse(session.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ActiveQuizSessionResponse> getActiveSessions(String username) {
        User user = requireUser(username);
        long now = System.currentTimeMillis();
        return sessionRepository.findByUserId(user.getId()).stream()
                .filter(session -> session.getExpiresAtEpochMs() > now)
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ActiveQuizQuestionResponse> getSessionQuestions(String username, Long quizId) {
        ActiveQuizSession session = requireActiveSession(username, quizId);
        List<ActiveQuizQuestionResponse> questions = new ArrayList<>();
        for (Long questionId : readQuestionIds(session)) {
            Question question = questionRepository.findById(questionId).orElse(null);
            if (question == null || question.getQuiz() == null
                    || !quizId.equals(question.getQuiz().getqId())) {
                throw new ActiveQuizSessionNotFoundException();
            }
            questions.add(new ActiveQuizQuestionResponse(question));
        }
        return questions;
    }

    @Override
    @Transactional
    public ActiveQuizSessionResponse saveAnswers(String username, Long quizId, ActiveQuizAnswersRequest request) {
        ActiveQuizSession session = requireActiveSession(username, quizId);
        Map<Long, String> submittedAnswers = request == null || request.getAnswers() == null
                ? Collections.emptyMap()
                : request.getAnswers();
        Set<Long> allowedQuestionIds = new HashSet<>(readQuestionIds(session));
        Map<Long, String> validatedAnswers = new HashMap<>();

        for (Map.Entry<Long, String> entry : submittedAnswers.entrySet()) {
            Long questionId = entry.getKey();
            if (questionId == null || !allowedQuestionIds.contains(questionId)) {
                throw new IllegalArgumentException("An answer refers to a question outside this test");
            }
            String answer = entry.getValue();
            if (answer == null || answer.trim().isEmpty()) {
                continue;
            }
            Question question = questionRepository.findById(questionId).orElse(null);
            if (question == null || !isOption(question, answer)) {
                throw new IllegalArgumentException("An answer is not a valid option for this question");
            }
            validatedAnswers.put(questionId, answer);
        }

        session.setAnswers(writeJson(validatedAnswers));
        return toResponse(sessionRepository.save(session));
    }

    @Override
    @Transactional
    public void clearSession(String username, Long quizId) {
        User user = requireUser(username);
        sessionRepository.findByUserIdAndQuizId(user.getId(), quizId).ifPresent(sessionRepository::delete);
    }

    private ActiveQuizSession requireActiveSession(String username, Long quizId) {
        User user = requireUser(username);
        ActiveQuizSession session = sessionRepository.findByUserIdAndQuizId(user.getId(), quizId)
                .orElseThrow(ActiveQuizSessionNotFoundException::new);
        if (session.getExpiresAtEpochMs() <= System.currentTimeMillis()) {
            throw new ActiveQuizSessionExpiredException();
        }
        return session;
    }

    private User requireUser(String username) {
        User user = userRepository.findByUserName(username);
        if (user == null) {
            throw new IllegalArgumentException("Authenticated user account was not found");
        }
        return user;
    }

    private void validateQuestionIds(Long quizId, List<Long> questionIds) {
        if (quizId == null || quizId <= 0 || questionIds == null || questionIds.isEmpty()
                || questionIds.stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(questionIds).size() != questionIds.size()) {
            throw new IllegalArgumentException("A valid quiz and a unique question list are required");
        }
    }

    private boolean isOption(Question question, String answer) {
        return answer.equals(question.getOption1())
                || answer.equals(question.getOption2())
                || answer.equals(question.getOption3())
                || answer.equals(question.getOption4());
    }

    private ActiveQuizSessionResponse toResponse(ActiveQuizSession session) {
        return new ActiveQuizSessionResponse(session.getQuizId(), readQuestionIds(session),
                readAnswers(session), session.getExpiresAtEpochMs());
    }

    private List<Long> readQuestionIds(ActiveQuizSession session) {
        try {
            return objectMapper.readValue(session.getQuestionIds(), new TypeReference<List<Long>>() {});
        } catch (Exception ex) {
            throw new IllegalStateException("Saved test questions could not be read", ex);
        }
    }

    private Map<Long, String> readAnswers(ActiveQuizSession session) {
        try {
            return objectMapper.readValue(session.getAnswers(), new TypeReference<Map<Long, String>>() {});
        } catch (Exception ex) {
            throw new IllegalStateException("Saved test answers could not be read", ex);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Test progress could not be saved", ex);
        }
    }
}
