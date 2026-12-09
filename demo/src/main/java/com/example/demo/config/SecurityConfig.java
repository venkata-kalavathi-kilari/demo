package com.example.demo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/", "/*.html", "/*.css", "/*.js").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/audit", "/api/audit/**")
                        .hasAnyRole("ADMIN", "APPROVER")
                        .requestMatchers(HttpMethod.POST, "/api/suppliers")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/suppliers/**")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/orders")
                        .hasAnyRole("REQUESTER", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/orders/*/status")
                        .hasAnyRole("APPROVER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/users", "/api/users/**")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/users")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/users/**")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/suppliers/**")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/**")
                        .hasAnyRole("ADMIN", "APPROVER", "REQUESTER")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .httpBasic(Customizer.withDefaults())
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
