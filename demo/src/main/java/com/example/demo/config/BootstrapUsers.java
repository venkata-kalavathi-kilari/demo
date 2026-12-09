package com.example.demo.config;

import com.example.demo.model.AppUser;
import com.example.demo.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class BootstrapUsers {
    @Bean
    CommandLineRunner seedProcurementAccounts(
            AppUserRepository users,
            PasswordEncoder encoder,
            @Value("${procurement.security.admin-password}") String adminPassword,
            @Value("${procurement.security.approver-password}") String approverPassword,
            @Value("${procurement.security.requester-password}") String requesterPassword) {
        return args -> {
            if (adminPassword.length() < 12 || approverPassword.length() < 12 || requesterPassword.length() < 12
                    || adminPassword.equals(approverPassword) || adminPassword.equals(requesterPassword)
                    || approverPassword.equals(requesterPassword)) {
                throw new IllegalStateException("Configure three unique procurement passwords of at least 12 characters.");
            }
            addIfMissing(users, encoder, "admin", adminPassword, "ADMIN", "admin@procurement.local");
            addIfMissing(users, encoder, "approver", approverPassword, "APPROVER", "approver@procurement.local");
            addIfMissing(users, encoder, "requester", requesterPassword, "REQUESTER", "requester@procurement.local");
        };
    }

    private void addIfMissing(AppUserRepository users, PasswordEncoder encoder, String username,
                              String rawPassword, String role, String email) {
        if (!users.existsByUsernameIgnoreCase(username)) {
            users.save(new AppUser(username, encoder.encode(rawPassword), role, email));
        }
    }
}
