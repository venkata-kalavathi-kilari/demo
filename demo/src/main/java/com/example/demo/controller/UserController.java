package com.example.demo.controller;

import com.example.demo.model.AppUser;
import com.example.demo.model.AuditLog;
import com.example.demo.repository.AppUserRepository;
import com.example.demo.repository.AuditLogRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class UserController {
    private final AppUserRepository users;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;

    public UserController(AppUserRepository users, AuditLogRepository auditLogRepository,
                          PasswordEncoder passwordEncoder) {
        this.users = users;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/users")
    public List<Map<String, Object>> listUsers() {
        return users.findAll().stream().map(this::safeUserView).toList();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createUser(@Valid @RequestBody CreateUserRequest request,
                                          org.springframework.security.core.Authentication actor) {
        if (users.existsByUsernameIgnoreCase(request.username().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already registered");
        }
        if (users.existsByEmailIgnoreCase(request.email().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }
        String role = request.role().trim().toUpperCase();
        if (!List.of("ADMIN", "APPROVER", "REQUESTER").contains(role)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role must be ADMIN, APPROVER, or REQUESTER");
        }
        AppUser created = users.save(new AppUser(request.username().trim(),
                passwordEncoder.encode(request.password()), role, request.email().trim().toLowerCase()));
        auditLogRepository.save(new AuditLog("USER", created.getId(), "CREATED", actor.getName(),
                "Created " + role + " account " + created.getUsername()));
        return safeUserView(created);
    }

    @PatchMapping("/users/{id}/enabled")
    public Map<String, Object> setEnabled(@PathVariable Long id, @RequestParam boolean enabled,
                                          org.springframework.security.core.Authentication actor) {
        AppUser user = users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (!enabled && user.getUsername().equals(actor.getName())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot disable your own account");
        }
        user.setEnabled(enabled);
        AppUser saved = users.save(user);
        auditLogRepository.save(new AuditLog("USER", saved.getId(),
                enabled ? "ENABLED" : "DISABLED", actor.getName(), saved.getUsername()));
        return safeUserView(saved);
    }

    private Map<String, Object> safeUserView(AppUser user) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", user.getId());
        result.put("username", user.getUsername());
        result.put("role", user.getRole());
        result.put("email", user.getEmail());
        result.put("enabled", user.isEnabled());
        result.put("createdAt", user.getCreatedAt());
        return result;
    }

    public record CreateUserRequest(
            @NotBlank @Size(min = 3, max = 80) String username,
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank @Size(min = 12, max = 72) String password,
            @NotBlank @Pattern(regexp = "(?i)ADMIN|APPROVER|REQUESTER") String role) {}
}
