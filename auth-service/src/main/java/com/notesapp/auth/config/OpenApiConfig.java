package com.notesapp.auth.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.Scopes;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Value("${oauth2.issuer-uri}")
    private String issuerUri;

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                    .title("Notes App — Auth Service API")
                    .description("""
                        OAuth2 Authorization Server for the Notes App.
                        
                        **Authentication Flow:**
                        1. `POST /api/users/register` — create your account
                        2. `POST /oauth2/token` — exchange credentials for JWT access token
                        3. Use `Authorization: Bearer <token>` on all protected endpoints
                        
                        **Token Endpoint:**
                        `POST /oauth2/token`
                        ```
                        Content-Type: application/x-www-form-urlencoded
                        Authorization: Basic <base64(notes-app:notes-app-secret)>
                        
                        grant_type=password&username=john_doe&password=S3cure!Pass
                        ```
                        """)
                    .version("1.0.0")
                    .contact(new Contact()
                        .name("Notes App Team")
                        .email("support@notesapp.com"))
                    .license(new License().name("MIT")))
                .servers(List.of(
                    new Server().url("http://localhost:8081").description("Local Auth Service"),
                    new Server().url("http://localhost:8080/auth-service").description("Via Gateway")
                ))
                .components(new Components()
                    .addSecuritySchemes("oauth2", new SecurityScheme()
                        .type(SecurityScheme.Type.OAUTH2)
                        .description("OAuth2 with Password Grant")
                        .flows(new OAuthFlows()
                            .password(new OAuthFlow()
                                .tokenUrl(issuerUri + "/oauth2/token")
                                .scopes(new Scopes()
                                    .addString("notes:read",  "Read notes")
                                    .addString("notes:write", "Create and edit notes")
                                    .addString("openid",      "OpenID Connect")
                                    .addString("profile",     "User profile")
                                ))
                        )
                    )
                );
    }
}
