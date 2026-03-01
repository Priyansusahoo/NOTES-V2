package com.notesapp.gateway.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * Gateway Security — reactive (WebFlux) OAuth2 Resource Server.
 *
 * Note: Spring Cloud Gateway is WebFlux-based, so we use ServerHttpSecurity
 * (not HttpSecurity) and ReactiveJwtDecoder (not JwtDecoder).
 *
 * Token validation here acts as a FIRST gate.
 * Notes-service also validates independently (defence in depth).
 */
@Configuration
@EnableWebFluxSecurity
@Slf4j
public class GatewaySecurityConfig {

    @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}")
    private String issuerUri;

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        http
            .csrf(ServerHttpSecurity.CsrfSpec::disable)
            .authorizeExchange(auth -> auth
                // Public: token endpoint, registration, JWKS, health
                .pathMatchers(
                    "/auth/users/register",
                    "/auth/oauth2/**",
                    "/auth/.well-known/**",
                    "/actuator/health"
                ).permitAll()
                // All other requests require a valid JWT
                .anyExchange().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtDecoder(reactiveJwtDecoder()))
            );

        return http.build();
    }

    @Bean
    public ReactiveJwtDecoder reactiveJwtDecoder() {
        return NimbusReactiveJwtDecoder.withIssuerLocation(issuerUri).build();
    }
}
