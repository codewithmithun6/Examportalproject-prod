package com.exam.registration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RequestDtoTest {
    @Test
    void registrationOtpRequestStoresEmailAndCode() {
        RegistrationOtpRequest request = new RegistrationOtpRequest();
        request.setEmail("learner@example.com");
        request.setOtp("123456");

        assertEquals("learner@example.com", request.getEmail());
        assertEquals("123456", request.getOtp());
    }

    @Test
    void passwordRecoveryRequestStoresAllFields() {
        PasswordRecoveryRequest request = new PasswordRecoveryRequest();
        request.setEmail("learner@example.com");
        request.setOtp("123456");
        request.setResetToken("reset-token");
        request.setNewPassword("new-password");
        request.setConfirmPassword("new-password");

        assertEquals("learner@example.com", request.getEmail());
        assertEquals("123456", request.getOtp());
        assertEquals("reset-token", request.getResetToken());
        assertEquals("new-password", request.getNewPassword());
        assertEquals("new-password", request.getConfirmPassword());
    }
}
