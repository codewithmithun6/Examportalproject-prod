package com.exam.service.impl;

import com.exam.exam.Feedback;
import com.exam.exam.FeedbackCategory;
import com.exam.exam.FeedbackStatus;
import com.exam.exam.QuizAttempt;
import com.exam.feedback.FeedbackSubmissionRequest;
import com.exam.model.User;
import com.exam.repository.FeedbackRepository;
import com.exam.repository.QuizAttemptRepository;
import com.exam.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeedbackServiceImplTest {
    @Mock
    private FeedbackRepository feedbackRepository;

    @Mock
    private QuizAttemptRepository quizAttemptRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private FeedbackServiceImpl feedbackService;

    @Test
    void submitStoresAuthenticatedUserDetailsAndNewStatus() {
        User user = new User();
        user.setId(42L);
        user.setUserName("learner");
        user.setFirstName("Alex");
        user.setLastName("Morgan");
        user.setEmail("alex@example.com");
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(feedbackRepository.save(any(Feedback.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Feedback saved = feedbackService.submit("learner", request(5, "The quiz page is easy to use."));

        assertEquals(42L, saved.getUserId());
        assertEquals("Alex Morgan", saved.getFullName());
        assertEquals("alex@example.com", saved.getUserEmail());
        assertEquals(FeedbackCategory.GENERAL, saved.getCategory());
        assertEquals(5, saved.getRating());
        assertEquals("The quiz page is easy to use.", saved.getMessage());
        assertEquals("NEW", saved.getStatus().name());
    }

    @Test
    void submitRejectsInvalidRatingBeforeReadingUser() {
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.submit("learner", request(6, "The quiz page is easy to use.")));

        verifyNoInteractions(userRepository, feedbackRepository);
    }

    @Test
    void myFeedbackIsScopedToAuthenticatedUserId() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);

        feedbackService.getMyFeedback("learner");

        verify(feedbackRepository).findByUserIdOrderBySubmittedAtDesc(42L);
    }

    @Test
    void examFeedbackRequiresAnAttemptOwnedByTheAuthenticatedUser() {
        User user = new User();
        user.setId(42L);
        user.setUserName("learner");
        when(userRepository.findByUserName("learner")).thenReturn(user);

        QuizAttempt attempt = new QuizAttempt();
        attempt.setAttemptId(8L);
        attempt.setUserId(99L);
        when(quizAttemptRepository.findById(8L)).thenReturn(java.util.Optional.of(attempt));

        FeedbackSubmissionRequest request = request(5, "The quiz experience was good.");
        request.setCategory(FeedbackCategory.EXAM_EXPERIENCE);
        request.setAttemptId(8L);

        assertThrows(IllegalArgumentException.class, () -> feedbackService.submit("learner", request));
    }

    @Test
    void examFeedbackIsLinkedToTheCompletedAttempt() {
        User user = new User();
        user.setId(42L);
        user.setUserName("learner");
        when(userRepository.findByUserName("learner")).thenReturn(user);

        QuizAttempt attempt = new QuizAttempt();
        attempt.setAttemptId(8L);
        attempt.setUserId(42L);
        attempt.setQuizId(3L);
        attempt.setQuizTitle("Math practice");
        when(quizAttemptRepository.findById(8L)).thenReturn(java.util.Optional.of(attempt));
        when(feedbackRepository.findByAttemptId(8L)).thenReturn(java.util.Optional.empty());
        when(feedbackRepository.save(any(Feedback.class))).thenAnswer(invocation -> invocation.getArgument(0));

        FeedbackSubmissionRequest request = request(4, "The exam instructions were clear.");
        request.setCategory(FeedbackCategory.EXAM_EXPERIENCE);
        request.setAttemptId(8L);

        Feedback saved = feedbackService.submit("learner", request);

        assertEquals(8L, saved.getAttemptId());
        assertEquals(3L, saved.getQuizId());
        assertEquals("Math practice", saved.getQuizTitle());
        assertEquals(FeedbackCategory.EXAM_EXPERIENCE, saved.getCategory());
    }

    @Test
    void submitRejectsShortMessageAndMissingCategoryBeforeUserLookup() {
        FeedbackSubmissionRequest shortMessage = request(4, "short");

        assertThrows(IllegalArgumentException.class, () -> feedbackService.submit("learner", shortMessage));

        FeedbackSubmissionRequest missingCategory = request(4, "A sufficiently long message.");
        missingCategory.setCategory(null);
        assertThrows(IllegalArgumentException.class, () -> feedbackService.submit("learner", missingCategory));
        verifyNoInteractions(userRepository, feedbackRepository, quizAttemptRepository);
    }

    @Test
    void repeatedExamFeedbackReturnsTheExistingFeedback() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findByUserName("learner")).thenReturn(user);
        QuizAttempt attempt = new QuizAttempt();
        attempt.setAttemptId(8L);
        attempt.setUserId(42L);
        when(quizAttemptRepository.findById(8L)).thenReturn(java.util.Optional.of(attempt));
        Feedback existing = new Feedback();
        existing.setAttemptId(8L);
        when(feedbackRepository.findByAttemptId(8L)).thenReturn(java.util.Optional.of(existing));
        FeedbackSubmissionRequest request = request(5, "A sufficiently long message.");
        request.setCategory(FeedbackCategory.EXAM_EXPERIENCE);
        request.setAttemptId(8L);

        assertSame(existing, feedbackService.submit("learner", request));

        verify(feedbackRepository, never()).save(any(Feedback.class));
    }

    @Test
    void statusUpdateRequiresExistingFeedbackAndPersistsNewStatus() {
        Feedback feedback = new Feedback();
        when(feedbackRepository.findById(12L)).thenReturn(java.util.Optional.of(feedback));
        when(feedbackRepository.save(feedback)).thenReturn(feedback);

        assertSame(feedback, feedbackService.updateStatus(12L, FeedbackStatus.REVIEWED));
        assertEquals(FeedbackStatus.REVIEWED, feedback.getStatus());

        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.updateStatus(13L, FeedbackStatus.REVIEWED));
        assertThrows(IllegalArgumentException.class, () -> feedbackService.updateStatus(12L, null));
    }

    @Test
    void allFeedbackIsReturnedInRepositoryOrder() {
        java.util.List<Feedback> feedback = java.util.Collections.singletonList(new Feedback());
        when(feedbackRepository.findAllByOrderBySubmittedAtDesc()).thenReturn(feedback);

        assertSame(feedback, feedbackService.getAllFeedback());

        verify(feedbackRepository).findAllByOrderBySubmittedAtDesc();
    }

    private FeedbackSubmissionRequest request(int rating, String message) {
        FeedbackSubmissionRequest request = new FeedbackSubmissionRequest();
        request.setCategory(FeedbackCategory.GENERAL);
        request.setRating(rating);
        request.setMessage(message);
        return request;
    }
}
