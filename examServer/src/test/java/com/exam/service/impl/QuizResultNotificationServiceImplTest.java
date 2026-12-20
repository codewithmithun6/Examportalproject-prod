package com.exam.service.impl;

import com.exam.exam.QuizAttempt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import javax.mail.Session;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import java.time.LocalDateTime;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuizResultNotificationServiceImplTest {
    @Mock
    private JavaMailSender mailSender;

    private QuizResultNotificationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new QuizResultNotificationServiceImpl(mailSender);
        ReflectionTestUtils.setField(service, "mailUsername", "noreply@example.com");
    }

    @Test
    void sendsResultEmailWithPdfAttachment() throws Exception {
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        QuizAttempt attempt = attempt();

        service.sendResult(attempt);

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        MimeMessage sent = captor.getValue();
        assertEquals("Quiz result: Java basics", sent.getSubject());
        assertEquals("learner@example.com", sent.getRecipients(javax.mail.Message.RecipientType.TO)[0].toString());
        assertTrue(sent.getContent() instanceof MimeMultipart);
        MimeMultipart content = (MimeMultipart) sent.getContent();
        assertEquals(2, content.getCount());
        assertNotNull(content.getBodyPart(1).getFileName());
        assertTrue(content.getBodyPart(1).getFileName().contains("quiz-result-77.pdf"));
    }

    @Test
    void skipsMissingRecipientOrUnconfiguredMailWithoutCreatingMessage() {
        QuizAttempt missingEmail = attempt();
        missingEmail.setEmail("  ");
        service.sendResult(missingEmail);
        service.sendResult(null);

        ReflectionTestUtils.setField(service, "mailUsername", "");
        service.sendResult(attempt());

        verifyNoInteractions(mailSender);
    }

    @Test
    void mailFailureIsLoggedAndDoesNotEscapeTheNotificationService() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(
                new MimeMessage(Session.getInstance(new Properties())));
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(org.mockito.ArgumentMatchers.any(MimeMessage.class));

        service.sendResult(attempt());

        verify(mailSender).send(org.mockito.ArgumentMatchers.any(MimeMessage.class));
    }

    private QuizAttempt attempt() {
        QuizAttempt attempt = new QuizAttempt();
        attempt.setAttemptId(77L);
        attempt.setUserName("learner");
        attempt.setLearnerName("Alex Morgan");
        attempt.setEmail("learner@example.com");
        attempt.setQuizTitle("Java basics");
        attempt.setSubjectName("Programming");
        attempt.setCompletedAt(LocalDateTime.of(2026, 12, 12, 9, 0));
        attempt.setTotalQuestions(10);
        attempt.setMarksGot(8.5);
        attempt.setTotalMarks(10);
        attempt.setPercentage(85);
        attempt.setCorrectAnswers(9);
        attempt.setAttemptedQuestions(10);
        attempt.setUnattemptedQuestions(0);
        attempt.setWrongAnswers(1);
        return attempt;
    }
}
