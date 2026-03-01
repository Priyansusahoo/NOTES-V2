package com.notesapp.notes;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Notes Service — OAuth2 Resource Server.
 *
 * This service trusts JWTs issued by the Auth Service.
 * It validates tokens by fetching the public key from:
 *   GET {jwt.issuer-uri}/.well-known/jwks.json
 *
 * No shared secret is required. Spring's OAuth2 Resource Server
 * handles the entire token validation pipeline automatically.
 */
@SpringBootApplication
@EnableAsync
public class NotesServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(NotesServiceApplication.class, args);
    }
}
