package com.healthcare.healthcare_management_system.config;

import com.healthcare.healthcare_management_system.security.CustomUserDetailsService;
import com.healthcare.healthcare_management_system.security.CustomAuthenticationSuccessHandler;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    private final CustomUserDetailsService userDetailsService;
    private final CustomAuthenticationSuccessHandler successHandler;

    public SecurityConfig(
            CustomUserDetailsService userDetailsService,
            CustomAuthenticationSuccessHandler successHandler) {

        this.userDetailsService = userDetailsService;
        this.successHandler = successHandler;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
                .userDetailsService(userDetailsService)

                .authorizeHttpRequests(auth -> auth

                        // Public pages and static resources
                        .requestMatchers(
                                "/",
                                "/login",
                                "/register",
                                "/css/**",
                                "/js/**",
                                "/images/**"
                        ).permitAll()

                        // Patient-specific pages
                        .requestMatchers("/patient/**")
                        .hasRole("PATIENT")

                        .requestMatchers(
                                "/doctor-availability",
                                "/doctor-availability/**"
                        ).hasAnyRole("ADMIN", "DOCTOR")

                        // Administrator-only pages
                        .requestMatchers(
                                "/doctors/**",
                                "/specialties/**",
                                "/patients/**",
                                "/admin/**"
                        ).hasRole("ADMIN")

                        // Administrator and doctor pages
                        .requestMatchers(
                                "/appointments/**",
                                "/medical-records/**",
                                "/doctor/**"
                        ).hasAnyRole("ADMIN", "DOCTOR")

                        // All remaining pages require authentication
                        .anyRequest().authenticated()
                )

                .formLogin(form -> form
                        .loginPage("/login")
                        .successHandler(successHandler)
                        .permitAll()
                )

                .logout(logout -> logout
                        .logoutSuccessUrl("/?logout")
                        .permitAll()
                );

        return http.build();
    }
}
