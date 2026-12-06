package com.ip.equipusv.services;

import com.ip.equipusv.dto.request.LoginRequest;
import com.ip.equipusv.dto.request.RegisterRequest;
import com.ip.equipusv.dto.response.LoginResponse;
import com.ip.equipusv.dto.response.RegisterResponse;
import com.ip.equipusv.entity.User;
import com.ip.equipusv.enums.Role;
import com.ip.equipusv.exceptions.InvalidInstitutionalEmailException;
import com.ip.equipusv.repositories.UserRepository;
import com.ip.equipusv.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtService jwtService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private EmailVerificationService emailVerificationService;

    @InjectMocks
    private AuthService authService;

    @Test
    void login_shouldReturnTokenForValidCredentials() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("user@example.com");
        user.setRole(Role.USER);
        user.setEmailVerified(true);

        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user.getId(), "user@example.com", "USER")).thenReturn("jwt");

        LoginResponse response = authService.login(new LoginRequest(" User@Example.com ", "password123"));

        assertThat(response.token()).isEqualTo("jwt");
        assertThat(response.emailVerified()).isTrue();
    }

    @Test
    void login_shouldThrowUnauthorizedForBadCredentials() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("user@example.com", "wrong")))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.UNAUTHORIZED);

        verifyNoInteractions(jwtService);
    }

    @Test
    void register_shouldNormalizeEmailAndEncodePassword() {
        when(userRepository.existsByEmailIgnoreCase("new@student.usv.ro")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        RegisterResponse response = authService.register(
                new RegisterRequest("New User", "  New@Student.USV.ro", "password123"));

        assertThat(response.email()).isEqualTo("new@student.usv.ro");
        assertThat(response.role()).isEqualTo("USER");
        assertThat(response.emailVerified()).isFalse();
        verify(emailVerificationService).issueCode(any(User.class));
    }

    @Test
    void register_shouldThrowConflictWhenEmailExistsInAnyCase() {
        when(userRepository.existsByEmailIgnoreCase("taken@usv.ro")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("User", "TAKEN@usv.ro", "password123")))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.CONFLICT);

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void register_shouldThrowConflictWhenUniqueConstraintFails() {
        when(userRepository.existsByEmailIgnoreCase("race@usm.md")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("User", "race@usm.md", "password123")))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.CONFLICT);
    }

    @Test
    void register_shouldRejectNonInstitutionalEmail() {
        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("User", "someone@gmail.com", "password123")))
                .isInstanceOf(InvalidInstitutionalEmailException.class);

        verifyNoInteractions(emailVerificationService);
        verify(userRepository, never()).saveAndFlush(any());
    }
}
