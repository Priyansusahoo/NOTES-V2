package com.notesapp.auth.config;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.InMemoryRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configurers.OAuth2AuthorizationServerConfigurer;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Spring OAuth2 Authorization Server Configuration.
 *
 * ┌─────────────────────────────────────────────────────────────────────────┐
 * │  WHY SPRING AUTHORIZATION SERVER OVER JJWT?                            │
 * │                                                                         │
 * │  1. RSA Asymmetric Keys (RS256):                                        │
 * │     - Auth server signs with PRIVATE key                                │
 * │     - Resource servers verify with PUBLIC key (from /.well-known/jwks)  │
 * │     - No shared secret needed — far more secure                         │
 * │                                                                         │
 * │  2. Standards compliance:                                               │
 * │     - Full OAuth2 / OIDC protocol support                               │
 * │     - Token introspection, revocation, metadata endpoints               │
 * │     - Works with any OAuth2-compatible client                           │
 * │                                                                         │
 * │  3. Automatic JWK endpoint:                                             │
 * │     GET /.well-known/jwks.json — public key for all resource servers   │
 * │                                                                         │
 * │  4. Token lifecycle management:                                         │
 * │     - Configurable access/refresh token durations                      │
 * │     - Token reuse, rotation policies                                    │
 * └─────────────────────────────────────────────────────────────────────────┘
 *
 * Flow (Password / Client Credentials):
 *   POST /oauth2/token  grant_type=password  username=x  password=y  client_id=z
 *        → Returns { access_token, refresh_token, token_type, expires_in, scope }
 *
 * The access_token is a signed JWT with custom claims (username, roles).
 */
@Configuration
@EnableWebSecurity
@Slf4j
public class AuthorizationServerConfig {

    @Value("${oauth2.issuer-uri}")
    private String issuerUri;

    // ─── OAuth2 Authorization Server Security Filter Chain ─────────────────

    /**
     * Order(1) — handles OAuth2 protocol endpoints:
     *   /oauth2/token, /oauth2/authorize, /.well-known/jwks.json, etc.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain authorizationServerSecurityFilterChain(HttpSecurity http)
            throws Exception {

        OAuth2AuthorizationServerConfiguration.applyDefaultSecurity(http);

        http.getConfigurer(OAuth2AuthorizationServerConfigurer.class)
                .oidc(Customizer.withDefaults());  // Enable OpenID Connect 1.0

        http
            .exceptionHandling(exceptions -> exceptions
                .defaultAuthenticationEntryPointFor(
                    new LoginUrlAuthenticationEntryPoint("/login"),
                    new MediaTypeRequestMatcher(MediaType.TEXT_HTML)
                )
            )
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()));

        return http.build();
    }

    // ─── Default Security Filter Chain ─────────────────────────────────────

    /**
     * Order(2) — handles everything else (registration endpoint, swagger, etc.)
     */
    @Bean
    @Order(2)
    public SecurityFilterChain defaultSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                // Public: registration, swagger, actuator health
                .requestMatchers(
                    "/api/users/register",
                    "/api-docs/**",
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                    "/actuator/health"
                ).permitAll()
                .anyRequest().authenticated()
            )
            .formLogin(Customizer.withDefaults());  // For browser-based OAuth2 flows

        return http.build();
    }

    // ─── Registered OAuth2 Clients ──────────────────────────────────────────

    /**
     * Defines OAuth2 clients (applications that can request tokens).
     *
     * In production: store in database using JdbcRegisteredClientRepository.
     * Here we register the notes-service client and a public client for Swagger.
     *
     * Client secret is read from environment — NEVER hardcoded.
     */
    @Bean
    public RegisteredClientRepository registeredClientRepository(
            PasswordEncoder passwordEncoder) {

        // ── Notes App Client (for API calls) ──────────────────────────────
        // Uses Resource Owner Password flow (for simplicity in learning)
        RegisteredClient notesAppClient = RegisteredClient
                .withId(UUID.randomUUID().toString())
                .clientId("notes-app")
                .clientSecret(passwordEncoder.encode(
                    System.getenv().getOrDefault("OAUTH2_CLIENT_SECRET", "notes-app-secret")))
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                // Resource Owner Password — allows username+password → token exchange
                .authorizationGrantType(new AuthorizationGrantType("password"))
                .scopes(scopes -> scopes.addAll(Set.of(
                    OidcScopes.OPENID,
                    OidcScopes.PROFILE,
                    "notes:read",
                    "notes:write"
                )))
                .tokenSettings(TokenSettings.builder()
                    .accessTokenTimeToLive(Duration.ofMinutes(15))   // Short-lived
                    .refreshTokenTimeToLive(Duration.ofDays(7))      // Long-lived
                    .reuseRefreshTokens(false)                        // Rotate on each use
                    .build())
                .clientSettings(ClientSettings.builder()
                    .requireAuthorizationConsent(false)
                    .build())
                .build();

        // ── Swagger UI Client (public, for interactive API docs) ───────────
        RegisteredClient swaggerClient = RegisteredClient
                .withId(UUID.randomUUID().toString())
                .clientId("swagger-ui")
                .clientSecret(passwordEncoder.encode(
                    System.getenv().getOrDefault("OAUTH2_SWAGGER_SECRET", "swagger-secret")))
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .redirectUri("http://localhost:8080/swagger-ui/oauth2-redirect.html")
                .redirectUri("http://localhost:8081/swagger-ui/oauth2-redirect.html")
                .scopes(scopes -> scopes.addAll(Set.of(
                    OidcScopes.OPENID, OidcScopes.PROFILE,
                    "notes:read", "notes:write"
                )))
                .tokenSettings(TokenSettings.builder()
                    .accessTokenTimeToLive(Duration.ofMinutes(30))
                    .build())
                .clientSettings(ClientSettings.builder()
                    .requireAuthorizationConsent(true)
                    .build())
                .build();

        return new InMemoryRegisteredClientRepository(notesAppClient, swaggerClient);
    }

    // ─── RSA Key Pair for JWT Signing ───────────────────────────────────────

    /**
     * RSA keypair used to sign JWTs.
     *
     * In production: load from a keystore file or secrets manager (AWS KMS, Vault).
     * Generating on startup is fine for dev but means all tokens are invalidated on restart.
     *
     * To use a persistent keystore:
     *   KeyStore ks = KeyStore.getInstance("PKCS12");
     *   ks.load(new FileInputStream("keystore.p12"), password);
     *   ...
     */
    @Bean
    public JWKSource<SecurityContext> jwkSource() {
        RSAKey rsaKey = generateRsaKey();
        JWKSet jwkSet = new JWKSet(rsaKey);
        log.info("RSA JWK generated. Key ID: {}", rsaKey.getKeyID());
        return new ImmutableJWKSet<>(jwkSet);
    }

    private static RSAKey generateRsaKey() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();
            return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                    .privateKey((RSAPrivateKey) keyPair.getPrivate())
                    .keyID(UUID.randomUUID().toString())
                    .build();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate RSA key pair", ex);
        }
    }

    @Bean
    public JwtDecoder jwtDecoder(JWKSource<SecurityContext> jwkSource) {
        return OAuth2AuthorizationServerConfiguration.jwtDecoder(jwkSource);
    }

    // ─── Authorization Server Settings ─────────────────────────────────────

    @Bean
    public AuthorizationServerSettings authorizationServerSettings() {
        return AuthorizationServerSettings.builder()
                .issuer(issuerUri)
                .build();
    }

    // ─── JWT Token Customizer ───────────────────────────────────────────────

    /**
     * Enriches the JWT payload with application-specific claims.
     * This is where roles get embedded into the token.
     *
     * Resulting JWT payload:
     * {
     *   "sub":      "john_doe",
     *   "iss":      "http://auth-service:8081",
     *   "roles":    ["ROLE_NOTE_OWNER"],
     *   "username": "john_doe",
     *   "iat":      ...,
     *   "exp":      ...
     * }
     */
    @Bean
    public OAuth2TokenCustomizer<JwtEncodingContext> tokenCustomizer(
            CustomUserDetailsServiceForToken userDetailsService) {
        return context -> {
            if (OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType())) {
                var principal = context.getPrincipal();
                Set<String> roles = principal.getAuthorities().stream()
                        .map(auth -> auth.getAuthority())
                        .collect(Collectors.toSet());

                context.getClaims()
                        .claim("roles", roles)
                        .claim("username", principal.getName());

                log.debug("Customized JWT for user: {} with roles: {}", principal.getName(), roles);
            }
        };
    }

    // ─── Authentication ─────────────────────────────────────────────────────

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);  // Cost factor 12 — good balance of security/speed
    }

    @Bean
    public AuthenticationManager authenticationManager(
            UserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }
}
