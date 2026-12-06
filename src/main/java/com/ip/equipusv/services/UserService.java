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
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@Service
public class UserService {

    private static final String EMAIL_TAKEN = "Email is already in use.";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public User createUser(User user) {
        String email = AuthService.normalizeEmail(user.getEmail());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, EMAIL_TAKEN);
        }
        user.setId(null);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(user.getPassword()));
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
                user.getEmail()
        );
    }

    public User updateUser(UUID id, User updatedUserDetails) {
        User existingUser = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id " + id));

        String email = AuthService.normalizeEmail(updatedUserDetails.getEmail());
        if (!existingUser.getEmail().equalsIgnoreCase(email)
                && userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, EMAIL_TAKEN);
        }

        existingUser.setName(updatedUserDetails.getName());
        existingUser.setEmail(email);
        existingUser.setPassword(passwordEncoder.encode(updatedUserDetails.getPassword()));
        existingUser.setRole(updatedUserDetails.getRole());

        return saveUser(existingUser);
    }


    public UserProfileResponse updateOwnProfile(
            String currentEmail,
            UserProfileUpdateRequest request
    ) {
        User user = getUserByEmail(currentEmail);

        String email = AuthService.normalizeEmail(request.email());

        if (!email.endsWith("@usv.ro") && !email.endsWith("@usm.ro")) {
            throw new InvalidInstitutionalEmailException(
                    "Email must belong to usv.ro or usm.ro."
            );
        }

        if (!user.getEmail().equalsIgnoreCase(email)
                && userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, EMAIL_TAKEN);
        }

        user.setName(request.name());
        user.setEmail(email);

        User updatedUser = saveUser(user);

        return new UserProfileResponse(
                updatedUser.getId(),
                updatedUser.getName(),
                updatedUser.getEmail()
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
