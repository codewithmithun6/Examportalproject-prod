package com.exam.controller;

import com.exam.config.JwtUtils;
import com.exam.dto.ActiveQuizAnswersRequest;
import com.exam.dto.ActiveQuizQuestionResponse;
import com.exam.dto.ActiveQuizSessionRequest;
import com.exam.dto.ActiveQuizSessionResponse;
import com.exam.exam.Category;
import com.exam.exam.Feedback;
import com.exam.exam.FeedbackStatus;
import com.exam.exam.Question;
import com.exam.exam.Quiz;
import com.exam.feedback.FeedbackStatusUpdateRequest;
import com.exam.feedback.FeedbackSubmissionRequest;
import com.exam.helper.UserFoundException;
import com.exam.model.JwtRequest;
import com.exam.model.JwtResponse;
import com.exam.model.User;
import com.exam.passwordhandler.ChangePasswordRequest;
import com.exam.passwordhandler.ProfileUpdateRequest;
import com.exam.registration.PasswordRecoveryRequest;
import com.exam.registration.RegistrationOtpRequest;
import com.exam.registration.RegistrationRequest;
import com.exam.service.ActiveQuizSessionExpiredException;
import com.exam.service.ActiveQuizSessionNotFoundException;
import com.exam.service.ActiveQuizSessionService;
import com.exam.service.CategoryService;
import com.exam.service.FeedbackService;
import com.exam.service.PasswordRecoveryService;
import com.exam.service.QuestionImportService;
import com.exam.service.QuestionService;
import com.exam.service.QuizAttemptService;
import com.exam.service.QuizService;
import com.exam.service.RegistrationVerificationService;
import com.exam.service.UserService;
import com.exam.service.impl.UserDetailsServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.IOException;
import java.security.Principal;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ControllerLayerTest {
    @Mock private CategoryService categoryService;
    @Mock private QuizService quizService;
    @Mock private QuestionService questionService;
    @Mock private QuizAttemptService quizAttemptService;
    @Mock private QuestionImportService questionImportService;
    @Mock private ActiveQuizSessionService activeQuizSessionService;
    @Mock private FeedbackService feedbackService;
    @Mock private UserService userService;
    @Mock private RegistrationVerificationService registrationVerificationService;
    @Mock private PasswordRecoveryService passwordRecoveryService;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private UserDetailsServiceImpl userDetailsService;
    @Mock private JwtUtils jwtUtils;

    @InjectMocks private CategoryController categoryController;
    @InjectMocks private QuizController quizController;
    @InjectMocks private QuestionController questionController;
    @InjectMocks private FeedbackController feedbackController;
    @InjectMocks private UserController userController;
    @InjectMocks private AuthenticationController authenticationController;

    @Test
    void categoryEndpointsDelegateAndApplyThePathIdOnUpdate() {
        Category category = new Category("Framework", "Java frameworks");
        when(categoryService.addCategory(category)).thenReturn(category);
        when(categoryService.updateCategory(category)).thenReturn(category);
        when(categoryService.getCategory(7L)).thenReturn(category);

        assertSame(category, categoryController.addCategory(category).getBody());
        assertSame(category, categoryController.updateCategory(7L, category));
        assertEquals(7L, category.getCid());
        assertSame(category, categoryController.getCategory(7L));
        categoryController.deleteCategory(7L);

        verify(categoryService).getCategory(7L);
        verify(categoryService).deleteCategory(7L);
    }

    @Test
    void quizEndpointsHandleSearchAndCategoryFilters() {
        Quiz quiz = new Quiz();
        java.util.List<Quiz> quizzes = Collections.singletonList(quiz);
        java.util.Set<Quiz> quizSet = Collections.singleton(quiz);
        when(quizService.addQuiz(quiz)).thenReturn(quiz);
        when(quizService.updateQuiz(quiz)).thenReturn(quiz);
        when(quizService.getQuizzes()).thenReturn(quizSet);
        when(quizService.searchQuizzes("spring")).thenReturn(quizzes);
        when(quizService.getQuiz(8L)).thenReturn(quiz);
        when(quizService.getActiveQuizzes()).thenReturn(quizzes);
        when(quizService.getQuizzesOfCategory(any(Category.class))).thenReturn(quizzes);
        when(quizService.getActiveQuizzesOfCategory(any(Category.class))).thenReturn(quizzes);

        assertSame(quiz, quizController.addQuiz(quiz).getBody());
        assertSame(quiz, quizController.updateQuiz(quiz).getBody());
        assertSame(quizSet, quizController.getQuizzes().getBody());
        assertSame(quizzes, quizController.searchQuizzes("spring").getBody());
        assertSame(quiz, quizController.getQuiz(8L).getBody());
        assertSame(quizzes, quizController.getActiveQuizzes());
        assertSame(quizzes, quizController.getQuizzesOfCategory(8L));
        assertSame(quizzes, quizController.getActiveQuizzesOfCategory(8L));
        quizController.deleteQuiz(8L);

        verify(quizService).searchQuizzes("spring");
        verify(quizService).getQuizzes();
        verify(quizService).getQuiz(8L);
        verify(quizService).deleteQuiz(8L);
        verify(quizService).getActiveQuizzes();
        verify(quizService).getQuizzesOfCategory(org.mockito.ArgumentMatchers.argThat(c -> c.getCid().equals(8L)));
    }

    @Test
    void questionEndpointsLimitTheTestQuestionListAndReturnAdminQuestions() {
        Quiz quiz = new Quiz();
        Question question = new Question();
        quiz.setNumberOfQuestions("1");
        quiz.setQuestions(new java.util.LinkedHashSet<>(Arrays.asList(new Question(), new Question())));
        when(quizService.getQuiz(4L)).thenReturn(quiz);
        when(questionService.getQuestionsOfQuiz(any(Quiz.class))).thenReturn(Collections.singleton(new Question()));
        when(questionService.addQuestion(question)).thenReturn(question);
        when(questionService.updateQuestion(question)).thenReturn(question);
        when(questionService.getQuestion(6L)).thenReturn(question);

        assertSame(question, questionController.addQuestion(question).getBody());
        assertSame(question, questionController.updateQuestion(question).getBody());
        assertSame(question, questionController.getQuestion(6L));
        ResponseEntity<?> testQuestions = questionController.getQuestionsOfQuiz(4L);
        assertEquals(HttpStatus.OK, testQuestions.getStatusCode());
        assertEquals(1, ((java.util.List<?>) testQuestions.getBody()).size());
        assertEquals(1, ((java.util.Set<?>) questionController.getQuestionsOfQuizAdmin(4L).getBody()).size());
        verify(questionService).getQuestionsOfQuiz(org.mockito.ArgumentMatchers.argThat(q -> q.getqId().equals(4L)));
        questionController.deleteQuestion(6L);
        verify(questionService).deleteQuestion(6L);
    }

    @Test
    void questionEvaluationClearsSessionOnlyAfterSuccessfulEvaluation() {
        Question submitted = new Question();
        Quiz quiz = new Quiz();
        quiz.setqId(4L);
        submitted.setQuiz(quiz);
        Map<String, Object> result = new HashMap<>();
        result.put("attemptId", 1L);
        when(quizAttemptService.evaluateAndSave(Collections.singletonList(submitted), "learner"))
                .thenReturn(result);

        ResponseEntity<?> response = questionController.evalQuiz(
                Collections.singletonList(submitted), principal("learner"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(result, response.getBody());
        verify(activeQuizSessionService).clearSession("learner", 4L);

        when(quizAttemptService.evaluateAndSave(Collections.singletonList(submitted), "learner"))
                .thenThrow(new IllegalArgumentException("Invalid submission"));
        ResponseEntity<?> invalid = questionController.evalQuiz(
                Collections.singletonList(submitted), principal("learner"));
        assertEquals(HttpStatus.BAD_REQUEST, invalid.getStatusCode());
        verify(activeQuizSessionService).clearSession("learner", 4L);
    }

    @Test
    void questionImportMapsSuccessValidationAndIoFailuresToHttpResponses() throws IOException {
        MockMultipartFile file = new MockMultipartFile("file", "questions.csv", "text/csv", new byte[]{1});
        when(questionImportService.importQuestions(4L, file)).thenReturn(3);

        ResponseEntity<?> success = questionController.importQuestions(4L, file);
        assertEquals(HttpStatus.OK, success.getStatusCode());
        assertEquals(Collections.singletonMap("importedCount", 3), success.getBody());

        org.mockito.Mockito.doThrow(new IllegalArgumentException("Invalid headers"))
                .when(questionImportService).importQuestions(4L, file);
        assertEquals(HttpStatus.BAD_REQUEST, questionController.importQuestions(4L, file).getStatusCode());

        org.mockito.Mockito.doThrow(new IOException("read failed"))
                .when(questionImportService).importQuestions(4L, file);
        ResponseEntity<?> ioFailure = questionController.importQuestions(4L, file);
        assertEquals(HttpStatus.BAD_REQUEST, ioFailure.getStatusCode());
        assertEquals(Collections.singletonMap("message", "Unable to read the uploaded file"), ioFailure.getBody());
    }

    @Test
    void activeSessionEndpointsMapMissingExpiredAndInvalidCases() {
        ActiveQuizSessionResponse session = new ActiveQuizSessionResponse();
        when(activeQuizSessionService.getActiveSession("learner", 3L)).thenReturn(session);
        when(activeQuizSessionService.getActiveSessions("learner")).thenReturn(Collections.singletonList(session));
        when(activeQuizSessionService.getSessionQuestions("learner", 3L))
                .thenReturn(Collections.singletonList(new ActiveQuizQuestionResponse(new Question())));
        assertSame(session, questionController.getActiveTest(3L, principal("learner")).getBody());
        assertEquals(Collections.singletonList(session),
                questionController.getActiveTests(principal("learner")).getBody());
        assertEquals(1, ((java.util.List<?>) questionController
                .getActiveTestQuestions(3L, principal("learner")).getBody()).size());

        when(activeQuizSessionService.getActiveSession("learner", 4L))
                .thenThrow(new ActiveQuizSessionExpiredException());
        assertEquals(HttpStatus.GONE, questionController.getActiveTest(4L, principal("learner")).getStatusCode());

        when(activeQuizSessionService.getActiveSession("learner", 5L))
                .thenThrow(new ActiveQuizSessionNotFoundException());
        assertEquals(HttpStatus.NOT_FOUND, questionController.getActiveTest(5L, principal("learner")).getStatusCode());

        when(activeQuizSessionService.getSessionQuestions("learner", 4L))
                .thenThrow(new ActiveQuizSessionExpiredException());
        assertEquals(HttpStatus.GONE,
                questionController.getActiveTestQuestions(4L, principal("learner")).getStatusCode());

        when(activeQuizSessionService.getSessionQuestions("learner", 5L))
                .thenThrow(new IllegalArgumentException("Missing"));
        assertEquals(HttpStatus.NOT_FOUND,
                questionController.getActiveTestQuestions(5L, principal("learner")).getStatusCode());
    }

    @Test
    void activeSessionStartAndAnswerErrorsReturnBadRequest() {
        ActiveQuizSessionRequest startRequest = new ActiveQuizSessionRequest();
        ActiveQuizSessionResponse session = new ActiveQuizSessionResponse();
        when(activeQuizSessionService.startOrResume("learner", 3L, startRequest)).thenReturn(session);
        assertSame(session, questionController.startOrResumeTest(3L, startRequest, principal("learner")).getBody());
        when(activeQuizSessionService.startOrResume("learner", 4L, startRequest))
                .thenThrow(new IllegalArgumentException("Invalid questions"));
        assertEquals(HttpStatus.BAD_REQUEST,
                questionController.startOrResumeTest(4L, startRequest, principal("learner")).getStatusCode());

        ActiveQuizAnswersRequest answersRequest = new ActiveQuizAnswersRequest();
        when(activeQuizSessionService.saveAnswers("learner", 3L, answersRequest)).thenReturn(session);
        assertSame(session, questionController.saveActiveTestAnswers(3L, answersRequest, principal("learner")).getBody());
        when(activeQuizSessionService.saveAnswers("learner", 4L, answersRequest))
                .thenThrow(new IllegalArgumentException("Invalid answer"));
        assertEquals(HttpStatus.BAD_REQUEST,
                questionController.saveActiveTestAnswers(4L, answersRequest, principal("learner")).getStatusCode());

        ResponseEntity<?> cleared = questionController.clearActiveTest(4L, principal("learner"));
        assertEquals(HttpStatus.NO_CONTENT, cleared.getStatusCode());
        verify(activeQuizSessionService).clearSession("learner", 4L);
    }

    @Test
    void attemptsEndpointsUsePrincipalAndOptionalQuizFilter() {
        when(quizAttemptService.getUserAttempts("learner")).thenReturn(Collections.emptyList());
        when(quizAttemptService.getAllAttempts(null)).thenReturn(Collections.emptyList());
        when(quizAttemptService.getAllAttempts(4L)).thenReturn(Collections.emptyList());

        questionController.getMyAttempts(principal("learner"));
        questionController.getAllAttempts(null);
        questionController.getAllAttempts(4L);

        verify(quizAttemptService).getUserAttempts("learner");
        verify(quizAttemptService).getAllAttempts(null);
        verify(quizAttemptService).getAllAttempts(4L);
    }

    @Test
    void feedbackControllerMapsSubmissionAndStatusOutcomes() {
        FeedbackSubmissionRequest submission = new FeedbackSubmissionRequest();
        Feedback feedback = new Feedback();
        java.util.List<Feedback> feedbackList = Collections.singletonList(feedback);
        when(feedbackService.submit("learner", submission)).thenReturn(feedback);
        when(feedbackService.getMyFeedback("learner")).thenReturn(feedbackList);
        when(feedbackService.getAllFeedback()).thenReturn(feedbackList);
        when(feedbackService.updateStatus(7L, FeedbackStatus.REVIEWED)).thenReturn(feedback);
        assertEquals(HttpStatus.CREATED,
                feedbackController.submitFeedback(submission, principal("learner")).getStatusCode());
        assertSame(feedbackList, feedbackController.getMyFeedback(principal("learner")).getBody());
        assertSame(feedbackList, feedbackController.getAllFeedback().getBody());

        when(feedbackService.submit("learner", submission))
                .thenThrow(new IllegalArgumentException("Invalid feedback"));
        assertEquals(HttpStatus.BAD_REQUEST,
                feedbackController.submitFeedback(submission, principal("learner")).getStatusCode());

        FeedbackStatusUpdateRequest missingStatus = new FeedbackStatusUpdateRequest();
        assertEquals(HttpStatus.BAD_REQUEST, feedbackController.updateStatus(7L, missingStatus).getStatusCode());
        FeedbackStatusUpdateRequest statusRequest = new FeedbackStatusUpdateRequest();
        statusRequest.setStatus(FeedbackStatus.REVIEWED);
        assertSame(feedback, feedbackController.updateStatus(7L, statusRequest).getBody());
        doThrow(new IllegalArgumentException("Feedback was not found"))
                .when(feedbackService).updateStatus(7L, FeedbackStatus.REVIEWED);
        assertEquals(HttpStatus.NOT_FOUND, feedbackController.updateStatus(7L, statusRequest).getStatusCode());
    }

    @Test
    void userControllerMapsRegistrationRecoveryAndProfileResponses() throws Exception {
        assertEquals("Welcome to exam portal", userController.home());
        assertEquals(HttpStatus.GONE, userController.createUserWithoutVerification().getStatusCode());

        RegistrationRequest registration = new RegistrationRequest();
        doNothing().when(registrationVerificationService).sendOtp(registration);
        assertEquals(HttpStatus.OK, userController.sendRegistrationOtp(registration).getStatusCode());
        doThrow(new IllegalArgumentException("Invalid registration"))
                .when(registrationVerificationService).sendOtp(registration);
        assertEquals(HttpStatus.BAD_REQUEST, userController.sendRegistrationOtp(registration).getStatusCode());

        RegistrationOtpRequest registrationOtp = new RegistrationOtpRequest();
        registrationOtp.setEmail("learner@example.com");
        registrationOtp.setOtp("123456");
        User registered = new User();
        org.mockito.Mockito.doReturn(registered).when(registrationVerificationService)
                .verifyAndRegister("learner@example.com", "123456");
        assertEquals(HttpStatus.OK,
                userController.verifyRegistrationOtp(registrationOtp).getStatusCode());
        doThrow(new IllegalArgumentException("Incorrect code")).when(registrationVerificationService)
                .verifyAndRegister("learner@example.com", "123456");
        assertEquals(HttpStatus.BAD_REQUEST,
                userController.verifyRegistrationOtp(registrationOtp).getStatusCode());
        doThrow(new Exception("Registration failed")).when(registrationVerificationService)
                .verifyAndRegister("learner@example.com", "123456");
        assertEquals(HttpStatus.CONFLICT,
                userController.verifyRegistrationOtp(registrationOtp).getStatusCode());

        PasswordRecoveryRequest recovery = new PasswordRecoveryRequest();
        recovery.setEmail("learner@example.com");
        doNothing().when(passwordRecoveryService).sendOtp("learner@example.com");
        assertEquals(HttpStatus.OK, userController.sendPasswordRecoveryOtp(recovery).getStatusCode());
        doThrow(new IllegalArgumentException("Invalid email"))
                .when(passwordRecoveryService).sendOtp("learner@example.com");
        assertEquals(HttpStatus.BAD_REQUEST, userController.sendPasswordRecoveryOtp(recovery).getStatusCode());
        doThrow(new IllegalStateException("smtp unavailable"))
                .when(passwordRecoveryService).sendOtp("learner@example.com");
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, userController.sendPasswordRecoveryOtp(recovery).getStatusCode());

        recovery.setOtp("123456");
        when(passwordRecoveryService.verifyOtp("learner@example.com", "123456")).thenReturn("reset-token");
        assertEquals("reset-token", userController.verifyPasswordRecoveryOtp(recovery).getBody());
        doThrow(new IllegalArgumentException("Invalid code"))
                .when(passwordRecoveryService).verifyOtp("learner@example.com", "123456");
        assertEquals(HttpStatus.BAD_REQUEST, userController.verifyPasswordRecoveryOtp(recovery).getStatusCode());

        recovery.setResetToken("reset-token");
        recovery.setNewPassword("new-password");
        recovery.setConfirmPassword("new-password");
        assertEquals(HttpStatus.OK, userController.resetForgottenPassword(recovery).getStatusCode());
        doThrow(new IllegalArgumentException("Passwords do not match"))
                .when(passwordRecoveryService)
                .resetPassword("learner@example.com", "reset-token", "new-password", "new-password");
        assertEquals(HttpStatus.BAD_REQUEST, userController.resetForgottenPassword(recovery).getStatusCode());

        ChangePasswordRequest change = new ChangePasswordRequest();
        doNothing().when(userService).changePassword("learner", null, null, null);
        assertEquals(HttpStatus.OK, userController.changePassword(change, principal("learner")).getStatusCode());
        doThrow(new IllegalArgumentException("Invalid old password"))
                .when(userService).changePassword("learner", null, null, null);
        assertEquals(HttpStatus.BAD_REQUEST,
                userController.changePassword(change, principal("learner")).getStatusCode());

        ProfileUpdateRequest profile = new ProfileUpdateRequest();
        doNothing().when(userService).updateProfile("learner", profile);
        assertEquals(HttpStatus.OK,
                userController.updateCurrentProfile(profile, principal("learner")).getStatusCode());
        doThrow(new IllegalArgumentException("Invalid profile"))
                .when(userService).updateProfile("learner", profile);
        assertEquals(HttpStatus.BAD_REQUEST,
                userController.updateCurrentProfile(profile, principal("learner")).getStatusCode());
        doThrow(new IllegalStateException("storage failed")).when(userService).updateProfile("learner", profile);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                userController.updateCurrentProfile(profile, principal("learner")).getStatusCode());

        when(userService.getUser("learner")).thenReturn(registered);
        when(userService.getUserById(7L)).thenReturn(registered);
        when(userService.updateUser(registered)).thenReturn(registered);
        assertSame(registered, userController.getUser("learner"));
        assertSame(registered, userController.getUserById(7L));
        assertSame(registered, userController.updateUser(registered).getBody());
        userController.deleteUser(7L);
        verify(userService).deleteUser(7L);
    }

    @Test
    void authenticationControllerAuthenticatesThenIssuesToken() throws Exception {
        User user = new User();
        user.setUserName("learner");
        when(userDetailsService.loadUserByUsername("learner")).thenReturn(user);
        when(jwtUtils.generateToken(user)).thenReturn("signed-token");

        ResponseEntity<?> response = authenticationController.generateToken(new JwtRequest("learner", "password"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("signed-token", ((JwtResponse) response.getBody()).getToken());
        verify(authenticationManager).authenticate(any());
    }

    @Test
    void authenticationControllerDoesNotIssueTokenForBadCredentials() {
        org.mockito.Mockito.doThrow(new BadCredentialsException("bad credentials"))
                .when(authenticationManager).authenticate(any());

        assertThrows(Exception.class,
                () -> authenticationController.generateToken(new JwtRequest("learner", "wrong")));
        verifyNoInteractions(jwtUtils);
    }

    @Test
    void currentUserUsesTheAuthenticatedPrincipal() {
        User user = new User();
        when(userDetailsService.loadUserByUsername("learner")).thenReturn(user);

        assertSame(user, authenticationController.getCurrentUser(principal("learner")));
        verify(userDetailsService).loadUserByUsername("learner");
    }

    @Test
    void userFoundExceptionHandlerReturnsItsMessage() {
        UserFoundException exception = new UserFoundException("Already registered");

        ResponseEntity<?> response = userController.exceptionHandler(exception);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Already registered", response.getBody());
    }

    private Principal principal(String name) {
        return () -> name;
    }
}
