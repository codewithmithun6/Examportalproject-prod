package com.exam.config;

import com.exam.service.impl.UserDetailsServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtComponentsTest {
    private final JwtUtils jwtUtils = new JwtUtils();

    @Mock
    private UserDetailsServiceImpl userDetailsService;
    @Mock
    private JwtUtils filterJwtUtils;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void generatedTokenExposesSubjectAndFutureExpiration() {
        UserDetails user = User.withUsername("learner").password("hash").authorities("NORMAL").build();
        String token = jwtUtils.generateToken(user);

        assertEquals("learner", jwtUtils.extractUsername(token));
        assertTrue(jwtUtils.extractExpiration(token).after(new java.util.Date()));
        assertTrue(jwtUtils.validateToken(token, user));
        assertFalse(jwtUtils.validateToken(token,
                User.withUsername("another-user").password("hash").authorities("NORMAL").build()));
    }

    @Test
    void validBearerTokenCreatesAuthenticationAndContinuesFilterChain() throws Exception {
        JwtAuthenticationFilter filter = newFilter();
        UserDetails user = User.withUsername("learner").password("hash").authorities("NORMAL").build();
        when(filterJwtUtils.extractUsername("token")).thenReturn("learner");
        when(userDetailsService.loadUserByUsername("learner")).thenReturn(user);
        when(filterJwtUtils.validateToken("token", user)).thenReturn(true);
        MockHttpServletRequest request = requestWithAuthorization("Bearer token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals("learner", SecurityContextHolder.getContext().getAuthentication().getName());
        assertNotNull(chain.getRequest());
        verify(filterJwtUtils).validateToken("token", user);
    }

    @Test
    void invalidAndMalformedTokensDoNotAuthenticateButStillContinue() throws Exception {
        JwtAuthenticationFilter filter = newFilter();
        UserDetails user = User.withUsername("learner").password("hash").authorities("NORMAL").build();
        when(filterJwtUtils.extractUsername("invalid")).thenReturn("learner");
        when(userDetailsService.loadUserByUsername("learner")).thenReturn(user);
        when(filterJwtUtils.validateToken("invalid", user)).thenReturn(false);
        MockFilterChain invalidChain = new MockFilterChain();

        filter.doFilter(requestWithAuthorization("Bearer invalid"),
                new MockHttpServletResponse(), invalidChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(invalidChain.getRequest());

        SecurityContextHolder.clearContext();
        when(filterJwtUtils.extractUsername("malformed"))
                .thenThrow(new IllegalArgumentException("Invalid JWT"));
        MockFilterChain malformedChain = new MockFilterChain();
        filter.doFilter(requestWithAuthorization("Bearer malformed"),
                new MockHttpServletResponse(), malformedChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(malformedChain.getRequest());
        verify(userDetailsService, never()).loadUserByUsername("malformed");
    }

    @Test
    void absentOrNonBearerHeaderPreservesExistingAuthentication() throws Exception {
        JwtAuthenticationFilter filter = newFilter();
        UsernamePasswordAuthenticationToken existing =
                new UsernamePasswordAuthenticationToken("existing", null, Collections.emptyList());
        SecurityContextHolder.getContext().setAuthentication(existing);
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(requestWithAuthorization("Basic token"),
                new MockHttpServletResponse(), chain);

        assertEquals(existing, SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(chain.getRequest());
        verify(userDetailsService, never()).loadUserByUsername("existing");
    }

    private JwtAuthenticationFilter newFilter() {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter();
        ReflectionTestUtils.setField(filter, "userDetailsService", userDetailsService);
        ReflectionTestUtils.setField(filter, "jwtUtil", filterJwtUtils);
        return filter;
    }

    private MockHttpServletRequest requestWithAuthorization(String authorization) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", authorization);
        return request;
    }
}
