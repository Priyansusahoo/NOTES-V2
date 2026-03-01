package com.notesapp.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Auth Service — Spring OAuth2 Authorization Server.
 *
 * This service acts as the Authorization Server in the OAuth2 framework.
 * It issues signed JWT access tokens using RSA keypairs (asymmetric crypto).
 *
 * Other services (Resource Servers) validate tokens using the public key
 * exposed at: GET /.well-known/oauth-authorization-server
 * or:         GET /.well-known/jwks.json
 *
 * No shared secret needed — resource servers only need the public key.
 */
@SpringBootApplication
@EnableAsync
public class AuthServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
