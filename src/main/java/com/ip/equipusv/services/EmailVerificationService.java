package com.ip.equipusv.services;

import com.ip.equipusv.config.EmailVerificationProperties;
import com.ip.equipusv.entity.User;
import com.ip.equipusv.events.VerificationCodeIssuedEvent;
import com.ip.equipusv.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    static final String INVALID_CODE = "Invalid or expired verification code";
    static final String TOO_MANY_ATTEMPTS = "Too many incorrect attempts; request a new verification code";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;
    private final EmailVerificationProperties properties;
    private final Clock clock;

    /**
     * Marks the user unverified, stores a fresh hashed code on the entity (the caller saves it)
     * and schedules the code to be e-mailed once the surrounding transaction commits.
     */
    public void issueCode(User user) {
        Instant now = clock.instant();
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));

        user.setEmailVerified(false);
        user.setVerificationCodeHash(passwordEncoder.encode(code));
        user.setVerificationCodeExpiresAt(now.plus(properties.codeTtl()));
        user.setVerificationCodeSentAt(now);
        user.setVerificationAttempts(0);

        eventPublisher.publishEvent(new VerificationCodeIssuedEvent(
                user.getEmail(),
                user.getName(),
                code,
                user.getVerificationCodeExpiresAt()
        ));
    }

    /** Failed attempts must be persisted even though the request ends with an error. */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void verify(String rawEmail, String code) {
        User user = userRepository.findByEmailIgnoreCase(AuthService.normalizeEmail(rawEmail))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_CODE));

        if (user.isEmailVerified()) {
            return;
        }

        if (user.getVerificationCodeHash() == null
                || user.getVerificationCodeExpiresAt() == null
                || !clock.instant().isBefore(user.getVerificationCodeExpiresAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_CODE);
        }

        if (user.getVerificationAttempts() >= properties.maxAttempts()) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, TOO_MANY_ATTEMPTS);
        }

        if (!passwordEncoder.matches(code, user.getVerificationCodeHash())) {
            user.setVerificationAttempts(user.getVerificationAttempts() + 1);
            userRepository.save(user);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_CODE);
        }

        user.setEmailVerified(true);
        user.setVerificationCodeHash(null);
        user.setVerificationCodeExpiresAt(null);
        user.setVerificationAttempts(0);
        userRepository.save(user);
    }

    /**
     * Sends a new code to an unverified account. Unknown or already verified addresses are
     * ignored silently so the endpoint cannot be used to discover registered e-mails.
     */
    @Transactional
    public void resend(String rawEmail) {
        userRepository.findByEmailIgnoreCase(AuthService.normalizeEmail(rawEmail))
                .filter(user -> !user.isEmailVerified())
                .ifPresent(user -> {
                    Instant lastSent = user.getVerificationCodeSentAt();
                    if (lastSent != null
                            && clock.instant().isBefore(lastSent.plus(properties.resendCooldown()))) {
                        throw new ResponseStatusException(
                                HttpStatus.TOO_MANY_REQUESTS,
                                "Please wait before requesting another verification code"
                        );
                    }
                    issueCode(user);
                    userRepository.save(user);
                });
    }
}
