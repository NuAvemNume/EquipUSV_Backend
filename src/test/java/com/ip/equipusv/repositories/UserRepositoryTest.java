
package com.ip.equipusv.repositories;

import com.ip.equipusv.entity.User;
import com.ip.equipusv.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setName("Test User");
        user.setEmail("test@example.com");
        user.setPassword("password123");
        user.setRole(Role.USER);

        userRepository.save(user);
    }

    @Test
    void findByEmail_shouldReturnUserWhenEmailExists() {
        Optional<User> result =
                userRepository.findByEmail("test@example.com");

        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("Test User");
        assertThat(result.get().getEmail()).isEqualTo("test@example.com");
    }

    @Test
    void findByEmail_shouldReturnEmptyWhenEmailDoesNotExist() {
        Optional<User> result =
                userRepository.findByEmail("unknown@example.com");

        assertThat(result).isEmpty();
    }

    @Test
    void findByRole_shouldReturnOnlyUsersWithMatchingRole() {
        User admin = new User();
        admin.setName("Test Admin");
        admin.setEmail("admin@example.com");
        admin.setPassword("password123");
        admin.setRole(Role.ADMIN);

        userRepository.save(admin);

        List<User> result = userRepository.findByRole(Role.USER);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getRole()).isEqualTo(Role.USER);
    }

    @Test
    void existsByEmail_shouldReturnTrueWhenEmailExists() {
        boolean result = userRepository.existsByEmail("test@example.com");

        assertThat(result).isTrue();
    }

    @Test
    void findByEmailIgnoreCase_shouldMatchRegardlessOfCase() {
        Optional<User> result =
                userRepository.findByEmailIgnoreCase("TEST@Example.com");

        assertThat(result).isPresent();
        assertThat(result.get().getEmail()).isEqualTo("test@example.com");
    }

    @Test
    void existsByEmailIgnoreCase_shouldMatchRegardlessOfCase() {
        assertThat(userRepository.existsByEmailIgnoreCase("Test@EXAMPLE.com")).isTrue();
        assertThat(userRepository.existsByEmailIgnoreCase("other@example.com")).isFalse();
    }

    @Test
    void existsByEmail_shouldReturnFalseWhenEmailDoesNotExist() {
        boolean result = userRepository.existsByEmail("unknown@example.com");

        assertThat(result).isFalse();
    }
}
