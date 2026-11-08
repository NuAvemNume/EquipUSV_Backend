package com.ip.equipusv.services;

import com.ip.equipusv.entity.User;
import com.ip.equipusv.repositories.UserRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // CREATE
    public User createUser(User user) {
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new IllegalArgumentException("Email is already in use.");
        }
        return userRepository.save(user);
    }

    // READ (All)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    // READ (By ID)
    public Optional<User> getUserById(UUID id) {
        return userRepository.findById(id);
    }

    // READ (By Email)
    public Optional<User> getUserByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    // UPDATE
    public User updateUser(UUID id, User updatedUserDetails) {
        return userRepository.findById(id).map(existingUser -> {
            existingUser.setName(updatedUserDetails.getName());
            existingUser.setPassword(updatedUserDetails.getPassword()); // Remember to encode passwords in a real app
            existingUser.setRole(updatedUserDetails.getRole());

            // Only update email if it's new and doesn't conflict
            if (!existingUser.getEmail().equals(updatedUserDetails.getEmail()) &&
                    !userRepository.existsByEmail(updatedUserDetails.getEmail())) {
                existingUser.setEmail(updatedUserDetails.getEmail());
            }

            return userRepository.save(existingUser);
        }).orElseThrow(() -> new RuntimeException("User not found with id " + id));
    }

    // DELETE
    public void deleteUser(UUID id) {
        if (!userRepository.existsById(id)) {
            throw new RuntimeException("User not found with id " + id);
        }
        userRepository.deleteById(id);
    }
}