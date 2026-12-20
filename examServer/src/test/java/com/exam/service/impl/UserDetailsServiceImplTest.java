package com.exam.service.impl;

import com.exam.model.Role;
import com.exam.model.User;
import com.exam.model.UserRole;
import com.exam.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDetailsServiceImplTest {
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserDetailsServiceImpl service;

    @Test
    void loadsByUsernameAndExposesGrantedRoles() {
        User user = new User();
        user.setUserName("learner");
        UserRole userRole = new UserRole();
        userRole.setRole(new Role(45L, "NORMAL"));
        user.getUserRole().add(userRole);
        when(userRepository.findByUserName("learner")).thenReturn(user);

        assertSame(user, service.loadUserByUsername(" learner "));
        assertEquals("NORMAL", user.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    void loadsByCaseInsensitiveEmailOnlyWhenUnique() {
        User user = new User();
        when(userRepository.findByUserName("learner@example.com")).thenReturn(null);
        when(userRepository.findAllByEmailIgnoreCase("learner@example.com"))
                .thenReturn(Collections.singletonList(user));

        assertSame(user, service.loadUserByUsername(" learner@example.com "));
        verify(userRepository).findAllByEmailIgnoreCase("learner@example.com");
    }

    @Test
    void rejectsBlankUnknownAndAmbiguousIdentifiers() {
        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("  "));
        when(userRepository.findByUserName("unknown")).thenReturn(null);
        when(userRepository.findAllByEmailIgnoreCase("unknown")).thenReturn(Collections.emptyList());
        when(userRepository.findByUserName("shared@example.com")).thenReturn(null);
        when(userRepository.findAllByEmailIgnoreCase("shared@example.com"))
                .thenReturn(java.util.Arrays.asList(new User(), new User()));

        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("unknown"));
        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("shared@example.com"));
    }
}
