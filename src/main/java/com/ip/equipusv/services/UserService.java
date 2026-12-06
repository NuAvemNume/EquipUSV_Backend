package com.ip.equipusv.services;

import com.ip.equipusv.dto.request.UserProfileUpdateRequest;
import com.ip.equipusv.dto.response.UserProfileResponse;
import com.ip.equipusv.entity.User;
import com.ip.equipusv.exceptions.InvalidInstitutionalEmailException;
import com.ip.equipusv.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@Service
public class UserService {

    private static final String EMAIL_TAKEN = "Email is already in use.";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService emailVerificationService;

    @Transactional
    public User createUser(User user) {
        String email = AuthService.normalizeEmail(user.getEmail());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, EMAIL_TAKEN);
        }
        user.setId(null);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        emailVerificationService.issueCode(user);
        return saveUser(user);
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public User getUserById(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id " + id));
    }

    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with email " + email));
    }

    public UserProfileResponse getUserProfile(String email) {
        User user = getUserByEmail(email);

        return new UserProfileResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.isEmailVerified()
        );
    }

    @Transactional
    public User updateUser(UUID id, User updatedUserDetails) {
        User existingUser = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id " + id));

        String email = AuthService.normalizeEmail(updatedUserDetails.getEmail());
        if (!existingUser.getEmail().equalsIgnoreCase(email)
                && userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, EMAIL_TAKEN);
        }

        boolean emailChanged = !existingUser.getEmail().equalsIgnoreCase(email);

        existingUser.setName(updatedUserDetails.getName());
        existingUser.setEmail(email);
        if (emailChanged) {
            emailVerificationService.issueCode(existingUser);
        }
        existingUser.setPassword(passwordEncoder.encode(updatedUserDetails.getPassword()));
        existingUser.setRole(updatedUserDetails.getRole());

        return saveUser(existingUser);
    }


    @Transactional
    public UserProfileResponse updateOwnProfile(
            String currentEmail,
            UserProfileUpdateRequest request
    ) {
        User user = getUserByEmail(currentEmail);

        String email = AuthService.normalizeEmail(request.email());

        if (!InstitutionalEmail.isAllowed(email)) {
            throw new InvalidInstitutionalEmailException(InstitutionalEmail.REQUIREMENT);
        }

        if (!user.getEmail().equalsIgnoreCase(email)
                && userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, EMAIL_TAKEN);
        }

        boolean emailChanged = !user.getEmail().equalsIgnoreCase(email);

        user.setName(request.name());
        user.setEmail(email);
        if (emailChanged) {
            emailVerificationService.issueCode(user);
        }

        User updatedUser = saveUser(user);

        return new UserProfileResponse(
                updatedUser.getId(),
                updatedUser.getName(),
                updatedUser.getEmail(),
                updatedUser.isEmailVerified()
        );
    }


    public void deleteUser(UUID id) {
        if (!userRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id " + id);
        }
        userRepository.deleteById(id);
    }

    private User saveUser(User user) {
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, EMAIL_TAKEN, exception);
        }
    }
}
