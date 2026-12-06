package com.ip.equipusv.services;

import com.ip.equipusv.entity.User;
import com.ip.equipusv.enums.Role;
import com.ip.equipusv.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private EmailVerificationService emailVerificationService;

    @InjectMocks
    private UserService userService;

    private User user;
    private UUID userId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();

        user = new User();
        user.setName("Test User");
        user.setEmail("test@example.com");
        user.setPassword("password123");
        user.setRole(Role.USER);
    }

    @Test
    void createUser_shouldEncodePasswordNormalizeEmailAndSave() {
        user.setId(UUID.randomUUID());
        user.setEmail("  Test@Example.COM ");
        when(userRepository.existsByEmailIgnoreCase("test@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.saveAndFlush(user)).thenReturn(user);

        User result = userService.createUser(user);

        assertThat(result.getId()).isNull();
        assertThat(result.getEmail()).isEqualTo("test@example.com");
        assertThat(result.getPassword()).isEqualTo("hashed");
        verify(emailVerificationService).issueCode(user);
        verify(userRepository).saveAndFlush(user);
    }

    @Test
    void createUser_shouldThrowConflictWhenEmailAlreadyExists() {
        when(userRepository.existsByEmailIgnoreCase(user.getEmail())).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(user))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.CONFLICT);

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void createUser_shouldThrowConflictWhenUniqueConstraintFails() {
        when(userRepository.existsByEmailIgnoreCase(user.getEmail())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed");
        when(userRepository.saveAndFlush(user))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> userService.createUser(user))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.CONFLICT);
    }

    @Test
    void getAllUsers_shouldReturnAllUsers() {
        when(userRepository.findAll()).thenReturn(List.of(user));

        List<User> result = userService.getAllUsers();

        assertThat(result).containsExactly(user);
    }

    @Test
    void getUserById_shouldReturnUserWhenIdExists() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThat(userService.getUserById(userId)).isEqualTo(user);
    }

    @Test
    void getUserById_shouldThrowNotFoundWhenIdDoesNotExist() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserById(userId))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
    }

    @Test
    void getUserByEmail_shouldReturnUserWhenEmailExists() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));

        assertThat(userService.getUserByEmail(user.getEmail()).getEmail())
                .isEqualTo(user.getEmail());
    }

    @Test
    void getUserByEmail_shouldThrowNotFoundWhenEmailDoesNotExist() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserByEmail("missing@example.com"))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
    }

    @Test
    void updateUser_shouldUpdateUserDetails() {
        User updatedDetails = new User();
        updatedDetails.setName("Updated User");
        updatedDetails.setEmail("Updated@Example.com");
        updatedDetails.setPassword("newpassword");
        updatedDetails.setRole(Role.ADMIN);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmailIgnoreCase("updated@example.com")).thenReturn(false);
        when(passwordEncoder.encode("newpassword")).thenReturn("hashed-new");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        User result = userService.updateUser(userId, updatedDetails);

        assertThat(result.getName()).isEqualTo("Updated User");
        assertThat(result.getEmail()).isEqualTo("updated@example.com");
        assertThat(result.getPassword()).isEqualTo("hashed-new");
        assertThat(result.getRole()).isEqualTo(Role.ADMIN);
        verify(emailVerificationService).issueCode(user);
        verify(userRepository).saveAndFlush(user);
    }

    @Test
    void updateUser_shouldAllowChangingOnlyEmailCase() {
        User updatedDetails = new User();
        updatedDetails.setName("Test User");
        updatedDetails.setEmail("TEST@example.com");
        updatedDetails.setPassword("password123");
        updatedDetails.setRole(Role.USER);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode(anyString())).thenReturn("hashed");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        User result = userService.updateUser(userId, updatedDetails);

        assertThat(result.getEmail()).isEqualTo("test@example.com");
        verify(userRepository, never()).existsByEmailIgnoreCase(anyString());
        verifyNoInteractions(emailVerificationService);
    }

    @Test
    void updateUser_shouldThrowConflictWhenNewEmailIsTaken() {
        User updatedDetails = new User();
        updatedDetails.setName("Updated User");
        updatedDetails.setEmail("taken@example.com");
        updatedDetails.setPassword("newpassword");
        updatedDetails.setRole(Role.USER);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmailIgnoreCase("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.updateUser(userId, updatedDetails))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.CONFLICT);

        assertThat(user.getEmail()).isEqualTo("test@example.com");
        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void updateUser_shouldThrowNotFoundWhenUserDoesNotExist() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.updateUser(userId, user))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void deleteUser_shouldDeleteUserWhenIdExists() {
        when(userRepository.existsById(userId)).thenReturn(true);

        userService.deleteUser(userId);

        verify(userRepository).deleteById(userId);
    }

    @Test
    void deleteUser_shouldThrowNotFoundWhenUserDoesNotExist() {
        when(userRepository.existsById(userId)).thenReturn(false);

        assertThatThrownBy(() -> userService.deleteUser(userId))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);

        verify(userRepository, never()).deleteById(userId);
    }
}
