package com.sugarfit.template.config;

import com.sugarfit.template.security.JwtAuthenticationFilter;
import com.sugarfit.template.security.JwtProperties;
import com.sugarfit.template.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Toggle JWT auth via security.jwt.enabled (env: JWT_ENABLED).
 * Public endpoints (/health, /actuator/**, Swagger) are always permit-all.
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
@Slf4j
public class SecurityConfig {

    private final JwtProperties jwtProperties;
    private final JwtUtil       jwtUtil;

    private static final String[] PUBLIC_PATTERNS = {
        "/health",
        "/actuator/**",
        "/v3/api-docs/**",
        "/swagger-ui/**",
        "/swagger-ui.html"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable);
        http.sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (jwtProperties.isEnabled()) {
            log.info("JWT authentication is ENABLED");
            http.authorizeHttpRequests(auth -> auth
                    .requestMatchers(PUBLIC_PATTERNS).permitAll()
                    .anyRequest().authenticated());
            http.addFilterBefore(
                    new JwtAuthenticationFilter(jwtUtil),
                    UsernamePasswordAuthenticationFilter.class);
        } else {
            log.info("JWT authentication is DISABLED — all endpoints are open");
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        }

        return http.build();
    }
}
