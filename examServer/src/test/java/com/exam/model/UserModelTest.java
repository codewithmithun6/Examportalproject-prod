package com.exam.model;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserModelTest {
    @Test
    void userExposesProfileFieldsAndSpringSecurityState() {
        User user = new User(12L, "learner", "hash", "Alex", "Morgan",
                "learner@example.com", "555-0100", false, "profile.png");

        assertEquals(12L, user.getId());
        assertEquals("learner", user.getUserName());
        assertEquals("learner", user.getUsername());
        assertEquals("hash", user.getPassword());
        assertEquals("Alex", user.getFirstName());
        assertEquals("Morgan", user.getLastName());
        assertEquals("learner@example.com", user.getEmail());
        assertEquals("555-0100", user.getPhone());
        assertEquals("profile.png", user.getProfile());
        assertFalse(user.isEnable());
        assertFalse(user.isEnabled());
        assertTrue(user.isAccountNonExpired());
        assertTrue(user.isAccountNonLocked());
        assertTrue(user.isCredentialsNonExpired());

        user.setId(13L);
        user.setUserName("new-learner");
        user.setPassword("new-hash");
        user.setFirstName("Taylor");
        user.setLastName("Lee");
        user.setEmail("new@example.com");
        user.setPhone("555-0110");
        user.setEnable(true);
        user.setProfile("new-profile.png");
        assertEquals(13L, user.getId());
        assertEquals("new-learner", user.getUsername());
        assertEquals("new-hash", user.getPassword());
        assertEquals("Taylor", user.getFirstName());
        assertEquals("Lee", user.getLastName());
        assertEquals("new@example.com", user.getEmail());
        assertEquals("555-0110", user.getPhone());
        assertTrue(user.isEnabled());
        assertEquals("new-profile.png", user.getProfile());
    }

    @Test
    void userAuthoritiesAreDerivedFromAssignedRoles() {
        User user = new User();
        Role adminRole = new Role(44L, "ADMIN");
        UserRole userRole = new UserRole();
        userRole.setUserRoleId(7L);
        userRole.setUser(user);
        userRole.setRole(adminRole);
        user.setUserRole(Collections.singleton(userRole));

        assertEquals(Set.of("ADMIN"), user.getAuthorities().stream()
                .map(authority -> authority.getAuthority()).collect(Collectors.toSet()));
        assertEquals(7L, userRole.getUserRoleId());
        assertEquals(user, userRole.getUser());
        assertEquals(adminRole, userRole.getRole());
        assertEquals(44L, adminRole.getRoleId());
        assertEquals("ADMIN", adminRole.getRoleName());

        adminRole.setRoleId(45L);
        adminRole.setRoleName("NORMAL");
        adminRole.setUserRole(Collections.singleton(userRole));
        assertEquals(45L, adminRole.getRoleId());
        assertEquals("NORMAL", adminRole.getRoleName());
        assertEquals(Collections.singleton(userRole), adminRole.getUserRole());
    }

    @Test
    void jwtRequestAndResponseExposeTheirValues() {
        JwtRequest request = new JwtRequest("learner", "secret");
        assertEquals("learner", request.getUserName());
        assertEquals("secret", request.getPassword());
        request.setUserName("admin");
        request.setPassword("new-secret");
        assertEquals("admin", request.getUserName());
        assertEquals("new-secret", request.getPassword());

        JwtResponse response = new JwtResponse("token");
        assertEquals("token", response.getToken());
        response.setToken("updated-token");
        assertEquals("updated-token", response.getToken());
    }
}
