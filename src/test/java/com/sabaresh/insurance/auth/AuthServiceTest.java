package com.sabaresh.insurance.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private UserAccountRepository userAccountRepository;
    private JwtTokenService jwtTokenService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userAccountRepository = mock(UserAccountRepository.class);
        jwtTokenService = mock(JwtTokenService.class);
        authService = new AuthService(userAccountRepository, new BCryptPasswordEncoder(4), jwtTokenService);
    }

    @Test
    void loginNormalizesEmailAndIssuesTokenAfterPasswordVerification() {
        String passwordHash = new BCryptPasswordEncoder(4).encode("very-secure-password");
        UserAccount account = new UserAccount("member@example.com", passwordHash, UserRole.CUSTOMER, null);
        JwtTokenResponse expected = new JwtTokenResponse("signed-token", "Bearer", java.time.Instant.now());
        when(userAccountRepository.findByEmailIgnoreCase("member@example.com")).thenReturn(Optional.of(account));
        when(jwtTokenService.createToken("member@example.com", UserRole.CUSTOMER, null)).thenReturn(expected);

        JwtTokenResponse result = authService.login(new LoginRequest(" Member@Example.com ", "very-secure-password"));

        assertEquals(expected, result);
        verify(jwtTokenService).createToken("member@example.com", UserRole.CUSTOMER, null);
    }

    @Test
    void loginRejectsIncorrectPasswordWithoutIssuingToken() {
        UserAccount account = new UserAccount(
                "member@example.com",
                new BCryptPasswordEncoder(4).encode("correct-password"),
                UserRole.CUSTOMER,
                null
        );
        when(userAccountRepository.findByEmailIgnoreCase("member@example.com")).thenReturn(Optional.of(account));

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("member@example.com", "incorrect-password")));
    }

    @Test
    void loginRejectsPasswordsOverBcryptByteLimit() {
        String multiBytePassword = "é".repeat(37);

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("member@example.com", multiBytePassword)));
    }
}
