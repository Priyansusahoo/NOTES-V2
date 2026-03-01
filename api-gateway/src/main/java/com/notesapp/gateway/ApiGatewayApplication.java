package com.notesapp.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * API Gateway — single entry point for all client traffic.
 *
 * Responsibilities:
 * 1. Route requests to the correct downstream service
 * 2. Validate JWT tokens before forwarding (defence in depth)
 * 3. Add authenticated user headers to downstream requests
 *
 * Uses Spring Cloud Gateway (reactive/WebFlux) + Spring OAuth2 Resource Server.
 * JWT validation is identical to the notes-service — uses the public key from JWKS.
 */
@SpringBootApplication
public class ApiGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
