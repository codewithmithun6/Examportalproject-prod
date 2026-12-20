package com.exam.service.impl;

import com.exam.model.User;
import com.exam.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordRecoveryServiceImplTest {
    @Mock
    private UserRepository userRepository;
    @Mock
    private JavaMailSender mailSender;

    private BCryptPasswordEncoder passwordEncoder;
    private PasswordRecoveryServiceImpl service;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        service = new PasswordRecoveryServiceImpl(userRepository, passwordEncoder, mailSender);
        ReflectionTestUtils.setField(service, "mailUsername", "noreply@example.com");
    }

    @Test
    void recoveryOtpIsNormalizedMailedVerifiedAndConsumedByPasswordReset() {
        User user = new User();
        user.setId(42L);
        user.setPassword("old-hash");
        when(userRepository.findAllByEmailIgnoreCase("learner@example.com"))
                .thenReturn(Collections.singletonList(user));
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));

        service.sendOtp(" Learner@Example.com ");

        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        assertEquals("learner@example.com", mailCaptor.getValue().getTo()[0]);
        String otp = otpFrom(mailCaptor.getValue().getText());

        String resetToken = service.verifyOtp("LEARNER@example.com", otp);
        service.resetPassword("learner@example.com", resetToken, "new-password", "new-password");

        verify(userRepository).save(user);
        org.junit.jupiter.api.Assertions.assertTrue(passwordEncoder.matches("new-password", user.getPassword()));
        assertThrows(IllegalArgumentException.class,
                () -> service.resetPassword("learner@example.com", resetToken, "another-password", "another-password"));
    }

    @Test
    void unknownEmailDoesNotRevealAccountExistenceOrSendMail() {
        when(userRepository.findAllByEmailIgnoreCase("unknown@example.com")).thenReturn(Collections.emptyList());

        service.sendOtp("unknown@example.com");

        verify(mailSender, never()).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
    }

    @Test
    void invalidEmailAndUnconfiguredSmtpFailBeforeSending() {
        assertThrows(IllegalArgumentException.class, () -> service.sendOtp("not-an-email"));
        ReflectionTestUtils.setField(service, "mailUsername", " ");

        assertThrows(IllegalStateException.class, () -> service.sendOtp("learner@example.com"));

        verifyNoInteractions(mailSender);
    }

    @Test
    void enforcesResendCooldownForAnExistingRecovery() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findAllByEmailIgnoreCase("learner@example.com"))
                .thenReturn(Collections.singletonList(user));

        service.sendOtp("learner@example.com");

        assertThrows(IllegalStateException.class, () -> service.sendOtp("learner@example.com"));
        verify(mailSender).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
    }

    @Test
    void rejectsMalformedAndIncorrectCodesAndLocksAfterFiveFailures() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findAllByEmailIgnoreCase("learner@example.com"))
                .thenReturn(Collections.singletonList(user));
        service.sendOtp("learner@example.com");
        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        String actualOtp = otpFrom(mailCaptor.getValue().getText());
        String incorrectOtp = "000000".equals(actualOtp) ? "000001" : "000000";

        assertThrows(IllegalArgumentException.class, () -> service.verifyOtp("learner@example.com", "12"));
        for (int attempt = 0; attempt < 5; attempt++) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.verifyOtp("learner@example.com", incorrectOtp));
        }
        IllegalArgumentException locked = assertThrows(IllegalArgumentException.class,
                () -> service.verifyOtp("learner@example.com", incorrectOtp));
        org.junit.jupiter.api.Assertions.assertTrue(locked.getMessage().contains("attempts exceeded"));
    }

    @Test
    void resetRequiresMatchingPasswordAndValidToken() {
        User user = new User();
        user.setId(42L);
        when(userRepository.findAllByEmailIgnoreCase("learner@example.com"))
                .thenReturn(Collections.singletonList(user));
        service.sendOtp("learner@example.com");
        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        String resetToken = service.verifyOtp("learner@example.com", otpFrom(mailCaptor.getValue().getText()));

        assertThrows(IllegalArgumentException.class,
                () -> service.resetPassword("learner@example.com", resetToken, "short", "short"));
        assertThrows(IllegalArgumentException.class,
                () -> service.resetPassword("learner@example.com", resetToken, "new-password", "other-password"));
        assertThrows(IllegalArgumentException.class,
                () -> service.resetPassword("learner@example.com", "wrong-token", "new-password", "new-password"));
        verify(userRepository, never()).save(user);
    }

    private String otpFrom(String message) {
        Matcher matcher = Pattern.compile("code is (\\d{6})").matcher(message);
        if (!matcher.find()) {
            throw new AssertionError("Mail did not contain a six-digit OTP");
        }
        return matcher.group(1);
    }
}
