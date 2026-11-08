package com.ip.equipusv;

import com.ip.equipusv.entity.User;
import com.ip.equipusv.enums.Role;
import com.ip.equipusv.repositories.UserRepository;
import com.ip.equipusv.services.UserService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class EquipUsvApplication {

    public static void main(String[] args) {
        SpringApplication.run(EquipUsvApplication.class, args);
    }
    @Bean
    CommandLineRunner testDatabaseConnection(UserService userService) {
        return args -> {
            System.out.println("--- Starting Database Test ---");

            try {
                User testUser = new User();
                testUser.setName("Test Student");
                testUser.setEmail("student.test@example.com");
                testUser.setPassword("securepassword123");
                // Replace Role.USER with whatever enum values you actually have in com.ip.equipusv.enums.Role
                testUser.setRole(Role.valueOf("USER"));

                userService.createUser(testUser);
                System.out.println("Success! User saved to database.");
                System.out.println("Total users found: " + userService.getAllUsers().size());
            } catch (Exception e) {
                System.out.println("Test user might already exist or an error occurred: " + e.getMessage());
            }
        };
    }

}
