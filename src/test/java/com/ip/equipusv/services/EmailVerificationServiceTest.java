package com.ip.equipusv.services;

import com.ip.equipusv.config.EmailVerificationProperties;
import com.ip.equipusv.entity.User;
import com.ip.equipusv.events.VerificationCodeIssuedEvent;
import com.ip.equipusv.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T10:00:00Z");

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private MutableClock clock;
    private EmailVerificationService service;
    private User user;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(NOW);
        service = new EmailVerificationService(
                userRepository,
                passwordEncoder,
                eventPublisher,
                new EmailVerificationProperties(Duration.ofMinutes(15), Duration.ofSeconds(60), 3),
                clock
        );

        user = new User();
        user.setName("Test User");
        user.setEmail("user@example.com");
    }

    @Test
    void issueCode_shouldStoreHashedCodeAndPublishPlainCode() {
        user.setEmailVerified(true);

        service.issueCode(user);

        String code = publishedCode();
        assertThat(code).matches("\\d{6}");
        assertThat(user.isEmailVerified()).isFalse();
        assertThat(user.getVerificationCodeHash()).isNotEqualTo(code);
        assertThat(passwordEncoder.matches(code, user.getVerificationCodeHash())).isTrue();
        assertThat(user.getVerificationCodeExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        assertThat(user.getVerificationAttempts()).isZero();
    }

    @Test
    void verify_shouldMarkUserVerifiedWithCorrectCode() {
        service.issueCode(user);
        String code = publishedCode();
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));

        service.verify(" User@Example.com ", code);

        assertThat(user.isEmailVerified()).isTrue();
        assertThat(user.getVerificationCodeHash()).isNull();
        verify(userRepository).save(user);
    }

    @Test
    void verify_shouldCountWrongAttemptsAndLockAfterMaximum() {
        service.issueCode(user);
        String code = publishedCode();
        String wrong = code.equals("000000") ? "111111" : "000000";
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));

        for (int attempt = 1; attempt <= 3; attempt++) {
            assertThatThrownBy(() -> service.verify("user@example.com", wrong))
                    .hasFieldOrPropertyWithValue("statusCode", HttpStatus.BAD_REQUEST);
            assertThat(user.getVerificationAttempts()).isEqualTo(attempt);
        }

        assertThatThrownBy(() -> service.verify("user@example.com", code))
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.TOO_MANY_REQUESTS);
        assertThat(user.isEmailVerified()).isFalse();
    }

    @Test
    void verify_shouldRejectExpiredCode() {
        service.issueCode(user);
        String code = publishedCode();
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        clock.advance(Duration.ofMinutes(16));

        assertThatThrownBy(() -> service.verify("user@example.com", code))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.BAD_REQUEST);
        assertThat(user.isEmailVerified()).isFalse();
    }

    @Test
    void verify_shouldRejectUnknownEmail() {
        when(userRepository.findByEmailIgnoreCase("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.verify("nobody@example.com", "123456"))
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.BAD_REQUEST);
    }

    @Test
    void resend_shouldIssueNewCodeAfterCooldown() {
        service.issueCode(user);
        String firstHash = user.getVerificationCodeHash();
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        clock.advance(Duration.ofSeconds(61));

        service.resend("user@example.com");

        assertThat(user.getVerificationCodeHash()).isNotEqualTo(firstHash);
        verify(eventPublisher, times(2)).publishEvent(any(VerificationCodeIssuedEvent.class));
        verify(userRepository).save(user);
    }

    @Test
    void resend_shouldRejectDuringCooldown() {
        service.issueCode(user);
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        clock.advance(Duration.ofSeconds(10));

        assertThatThrownBy(() -> service.resend("user@example.com"))
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.TOO_MANY_REQUESTS);
        verify(eventPublisher, times(1)).publishEvent(any(VerificationCodeIssuedEvent.class));
    }

    @Test
    void resend_shouldSilentlyIgnoreUnknownOrVerifiedAccounts() {
        user.setEmailVerified(true);
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(userRepository.findByEmailIgnoreCase("nobody@example.com")).thenReturn(Optional.empty());

        service.resend("user@example.com");
        service.resend("nobody@example.com");

        verifyNoInteractions(eventPublisher);
        verify(userRepository, never()).save(any());
    }

    private String publishedCode() {
        ArgumentCaptor<VerificationCodeIssuedEvent> captor =
                ArgumentCaptor.forClass(VerificationCodeIssuedEvent.class);
        verify(eventPublisher, atLeastOnce()).publishEvent(captor.capture());
        return captor.getValue().code();
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public Instant instant() {
            return instant;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }
    }
}
