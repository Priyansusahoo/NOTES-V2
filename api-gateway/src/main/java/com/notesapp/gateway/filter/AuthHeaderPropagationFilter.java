package com.notesapp.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Global filter that runs on every routed request.
 *
 * After JWT is validated, extracts user info from the security context
 * and adds downstream headers so services know who is calling.
 *
 * Headers added:
 *   X-Auth-User-Id:   <user UUID from sub claim>
 *   X-Auth-Username:  <username from username claim>
 *
 * This is more efficient than each service re-extracting from token.
 */
@Component
@Slf4j
public class AuthHeaderPropagationFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .filter(auth -> auth instanceof JwtAuthenticationToken)
                .cast(JwtAuthenticationToken.class)
                .map(jwtAuth -> {
                    Jwt jwt = jwtAuth.getToken();
                    String userId   = jwt.getSubject();
                    String username = jwt.getClaimAsString("username");

                    log.debug("Gateway forwarding request — user: {}, path: {}",
                            username, exchange.getRequest().getPath());

                    ServerHttpRequest mutated = exchange.getRequest().mutate()
                            .header("X-Auth-User-Id",  userId   != null ? userId   : "")
                            .header("X-Auth-Username", username != null ? username : "")
                            .build();
                    return exchange.mutate().request(mutated).build();
                })
                .defaultIfEmpty(exchange)
                .flatMap(chain::filter);
    }

    @Override
    public int getOrder() {
        return -100;  // Run before routing filters
    }
}
