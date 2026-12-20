package com.exam.service.impl;

import com.exam.model.Role;
import com.exam.model.User;
import com.exam.model.UserRole;
import com.exam.registration.RegistrationRequest;
import com.exam.repository.UserRepository;
import com.exam.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegistrationVerificationServiceImplTest {
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserService userService;
    @Mock
    private JavaMailSender mailSender;

    private BCryptPasswordEncoder passwordEncoder;
    private RegistrationVerificationServiceImpl service;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        service = new RegistrationVerificationServiceImpl(userRepository, userService, passwordEncoder, mailSender);
        ReflectionTestUtils.setField(service, "mailUsername", "noreply@example.com");
    }

    @Test
    void verifiesEmailBeforeCreatingNormalizedLearnerAccount() throws Exception {
        when(userService.createUser(any(User.class), any())).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setUserRole(invocation.getArgument(1));
            return user;
        });
        RegistrationRequest request = validRequest();
        request.setUserName(" learner ");
        request.setFirstName(" Alex ");
        request.setLastName(" Morgan ");
        request.setEmail(" Learner@Example.com ");

        service.sendOtp(request);

        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        User registered = service.verifyAndRegister(" LEARNER@example.com ", otpFrom(mailCaptor.getValue().getText()));

        assertEquals("learner", registered.getUserName());
        assertEquals("Alex", registered.getFirstName());
        assertEquals("Morgan", registered.getLastName());
        assertEquals("learner@example.com", registered.getEmail());
        assertEquals("default.png", registered.getProfile());
        assertEquals(1, registered.getUserRole().size());
        UserRole userRole = registered.getUserRole().iterator().next();
        assertEquals(45L, userRole.getRole().getRoleId());
        assertEquals("NORMAL", userRole.getRole().getRoleName());
        verify(userService).createUser(any(User.class), any());
    }

    @Test
    void validatesRegistrationAndChecksExistingAccountsBeforeSending() {
        assertThrows(IllegalArgumentException.class, () -> service.sendOtp(null));
        RegistrationRequest invalidEmail = validRequest();
        invalidEmail.setEmail("invalid");
        assertThrows(IllegalArgumentException.class, () -> service.sendOtp(invalidEmail));

        when(userRepository.existsByUserName("learner")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.sendOtp(validRequest()));

        verifyNoInteractions(mailSender);
    }

    @Test
    void rejectsIncorrectOtpAndStopsAfterMaximumAttempts() {
        service.sendOtp(validRequest());
        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        String actualOtp = otpFrom(mailCaptor.getValue().getText());
        String incorrectOtp = "000000".equals(actualOtp) ? "000001" : "000000";

        for (int attempt = 0; attempt < 5; attempt++) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.verifyAndRegister("learner@example.com", incorrectOtp));
        }
        IllegalArgumentException locked = assertThrows(IllegalArgumentException.class,
                () -> service.verifyAndRegister("learner@example.com", incorrectOtp));
        org.junit.jupiter.api.Assertions.assertTrue(locked.getMessage().contains("attempts"));
        verifyNoInteractions(userService);
    }

    @Test
    void rejectsAccountRegisteredWhileVerificationWasPending() {
        when(userRepository.existsByEmailIgnoreCase("learner@example.com")).thenReturn(false, true);
        service.sendOtp(validRequest());
        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());

        assertThrows(IllegalArgumentException.class, () -> service.verifyAndRegister(
                "learner@example.com", otpFrom(mailCaptor.getValue().getText())));

        verifyNoInteractions(userService);
    }

    @Test
    void removesPendingRegistrationWhenEmailCannotBeSent() throws Exception {
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        assertThrows(IllegalStateException.class, () -> service.sendOtp(validRequest()));
        assertThrows(IllegalArgumentException.class,
                () -> service.verifyAndRegister("learner@example.com", "123456"));
        verify(userService, never()).createUser(any(User.class), any());
    }

    private RegistrationRequest validRequest() {
        RegistrationRequest request = new RegistrationRequest();
        request.setUserName("learner");
        request.setPassword("password123");
        request.setFirstName("Alex");
        request.setLastName("Morgan");
        request.setEmail("learner@example.com");
        request.setPhone("555-0100");
        return request;
    }

    private String otpFrom(String message) {
        Matcher matcher = Pattern.compile("code is (\\d{6})").matcher(message);
        if (!matcher.find()) {
            throw new AssertionError("Mail did not contain a six-digit OTP");
        }
        return matcher.group(1);
    }
}
