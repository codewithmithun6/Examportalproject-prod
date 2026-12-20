package com.exam.service.impl;

import com.exam.helper.UserFoundException;
import com.exam.model.Role;
import com.exam.model.User;
import com.exam.model.UserRole;
import com.exam.passwordhandler.ProfileUpdateRequest;
import com.exam.repository.RoleRepository;
import com.exam.repository.UserRepository;
import com.exam.service.ProfilePictureStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.io.IOException;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {
    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private BCryptPasswordEncoder passwordEncoder;
    @Mock
    private ProfilePictureStorageService profilePictureStorageService;

    @InjectMocks
    private UserServiceImpl service;

    @Test
    void createUserPersistsRolesBeforeTheUser() throws Exception {
        User user = new User();
        user.setUserName("new-learner");
        Role role = new Role(45L, "NORMAL");
        UserRole userRole = new UserRole();
        userRole.setUser(user);
        userRole.setRole(role);
        when(userRepository.findByUserName("new-learner")).thenReturn(null);
        when(roleRepository.save(role)).thenReturn(role);
        when(userRepository.save(user)).thenReturn(user);

        User created = service.createUser(user, Collections.singleton(userRole));

        assertSame(user, created);
        assertEquals(1, user.getUserRole().size());
        verify(roleRepository).save(role);
        verify(userRepository).save(user);
    }

    @Test
    void createUserRejectsDuplicateUsernameWithoutSaving() {
        User user = new User();
        user.setUserName("existing");
        when(userRepository.findByUserName("existing")).thenReturn(new User());

        assertThrows(UserFoundException.class, () -> service.createUser(user, Collections.emptySet()));

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(roleRepository);
    }

    @Test
    void changePasswordValidatesConfirmationBeforeLoadingUser() {
        assertThrows(IllegalArgumentException.class,
                () -> service.changePassword("learner", "old", "new-pass", "different"));

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void changePasswordEncodesAndStoresTheNewPassword() {
        User user = new User();
        user.setPassword("old-hash");
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(passwordEncoder.matches("old-pass", "old-hash")).thenReturn(true);
        when(passwordEncoder.encode("new-pass")).thenReturn("new-hash");

        service.changePassword("learner", "old-pass", "new-pass", "new-pass");

        assertEquals("new-hash", user.getPassword());
        verify(userRepository).save(user);
    }

    @Test
    void changePasswordRejectsIncorrectOldPassword() {
        User user = new User();
        user.setPassword("old-hash");
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(passwordEncoder.matches("wrong", "old-hash")).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
                () -> service.changePassword("learner", "wrong", "new-pass", "new-pass"));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void updateProfileTrimsFieldsAndStoresAnOptionalPicture() throws IOException {
        User user = new User();
        when(userRepository.findByUserName("learner")).thenReturn(user);
        when(profilePictureStorageService.store(any())).thenReturn("/uploads/profile.png");
        ProfileUpdateRequest request = profileRequest();
        request.setFirstName("  Alex ");
        request.setLastName(" Morgan  ");
        request.setEmail(" alex@example.com ");
        request.setPhone(" 555-0100 ");
        request.setProfilePicture(new MockMultipartFile("profilePicture", "photo.png",
                "image/png", new byte[]{1, 2, 3}));

        service.updateProfile("learner", request);

        assertEquals("Alex", user.getFirstName());
        assertEquals("Morgan", user.getLastName());
        assertEquals("alex@example.com", user.getEmail());
        assertEquals("555-0100", user.getPhone());
        assertEquals("/uploads/profile.png", user.getProfile());
        verify(userRepository).save(user);
    }

    @Test
    void updateProfileRejectsInvalidEmailBeforeLookingUpUser() {
        ProfileUpdateRequest request = profileRequest();
        request.setEmail("not-an-email");

        assertThrows(IllegalArgumentException.class, () -> service.updateProfile("learner", request));

        verifyNoInteractions(userRepository, profilePictureStorageService);
    }

    @Test
    void updateProfileSurfacesPictureStorageFailure() throws IOException {
        when(userRepository.findByUserName("learner")).thenReturn(new User());
        when(profilePictureStorageService.store(any())).thenThrow(new IOException("disk unavailable"));
        ProfileUpdateRequest request = profileRequest();
        request.setProfilePicture(new MockMultipartFile("profilePicture", "photo.png",
                "image/png", new byte[]{1}));

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> service.updateProfile("learner", request));

        assertEquals("Unable to save profile picture", error.getMessage());
        verify(userRepository, never()).save(any(User.class));
    }

    private ProfileUpdateRequest profileRequest() {
        ProfileUpdateRequest request = new ProfileUpdateRequest();
        request.setFirstName("Alex");
        request.setLastName("Morgan");
        request.setEmail("alex@example.com");
        request.setPhone("555-0100");
        return request;
    }
}
