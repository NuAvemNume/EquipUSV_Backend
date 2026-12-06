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
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String INVALID_CREDENTIALS = "Invalid email or password";
    private static final String EMAIL_TAKEN = "Email is already registered";
    private static final String INVALID_INSTITUTIONAL_EMAIL =
            "Registration requires an institutional email address (@usv.ro or @usm.ro)";

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    public LoginResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password())
            );
        } catch (AuthenticationException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS);
        }

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS));

        String token = jwtService.generateToken(
                user.getId(),
                user.getEmail(),
                user.getRole().name()
        );

        return new LoginResponse(token, "Bearer");
    }

    public RegisterResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());

        if (!hasAllowedInstitutionalDomain(email)) {
            throw new InvalidInstitutionalEmailException(INVALID_INSTITUTIONAL_EMAIL);
        }

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, EMAIL_TAKEN);
        }

        User user = new User();
        user.setName(request.name());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);

        User savedUser;
        try {
            savedUser = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, EMAIL_TAKEN, exception);
        }

        return new RegisterResponse(
                savedUser.getId(),
                savedUser.getName(),
                savedUser.getEmail(),
                savedUser.getRole().name()
        );
    }

    static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean hasAllowedInstitutionalDomain(String email) {
        return email.endsWith("@usv.ro") || email.endsWith("@usm.ro");
    }
}
