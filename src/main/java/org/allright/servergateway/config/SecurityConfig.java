package org.allright.servergateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain securityFilterChain(
            ServerHttpSecurity http,
            CorsConfigurationSource corsConfigurationSource,
            @Value("${GATEWAY_DOCS_PUBLIC:false}") boolean docsPublic
    ) {
        return http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(csrf -> csrf.disable())
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .authorizeExchange(auth -> {
                    auth.pathMatchers(HttpMethod.POST,
                            "/api/v1/user/auth/web/login",
                            "/api/v1/user/auth/app/login",
                            "/api/v1/user/auth/web/refresh",
                            "/api/v1/user/auth/app/refresh").permitAll();

                    auth.pathMatchers(HttpMethod.GET,
                            "/actuator/health",
                            "/actuator/health/liveness",
                            "/actuator/health/readiness").permitAll();

                    if (docsPublic) {
                        auth.pathMatchers(HttpMethod.GET,
                                "/swagger-ui.html", "/swagger-ui/**",
                                "/webjars/swagger-ui/**",
                                "/v3/api-docs/swagger-config", "/docs/**").permitAll();
                    }

                    auth.pathMatchers("/api/v1/**").authenticated();
                    auth.anyExchange().denyAll();
                })
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${GATEWAY_CORS_ALLOWED_ORIGINS:}") String configuredOrigins
    ) {
        var allowedOrigins = Arrays.stream(configuredOrigins.split(","))
                .map(String::strip)
                .filter(origin -> !origin.isEmpty())
                .toList();

        var source = new UrlBasedCorsConfigurationSource();
        if (!allowedOrigins.isEmpty()) {
            var configuration = new CorsConfiguration();
            configuration.setAllowedOrigins(allowedOrigins);
            configuration.setAllowedMethods(List.of("GET", "POST", "PATCH"));
            configuration.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, "Idempotency-Key"));
            configuration.setAllowCredentials(true);
            configuration.validateAllowCredentials();
            source.registerCorsConfiguration("/api/v1/**", configuration);
        }
        return source;
    }

    @Bean
    ReactiveJwtDecoder jwtDecoder(@Value("${JWT_SECRET}") String encodedSecret) {
        byte[] key = Base64.getDecoder().decode(encodedSecret);
        if (key.length < 32 || key.length >= 48) {
            throw new IllegalStateException(
                    "현재 User의 HS256 발급 방식에는 32~47바이트의 JWT 키가 필요합니다."
            );
        }

        var decoder = NimbusReactiveJwtDecoder
                .withSecretKey(new SecretKeySpec(key, "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        Predicate<Object> nonBlankText =
                value -> value instanceof String text && !text.isBlank();

        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(
                new JwtClaimValidator<Instant>("exp", Objects::nonNull),
                new JwtClaimValidator<String>("type", "access"::equals),
                new JwtClaimValidator<Object>("sub", nonBlankText),
                new JwtClaimValidator<Object>("role", nonBlankText),
                new JwtClaimValidator<Object>("tenancyType", nonBlankText),
                new JwtClaimValidator<Object>("tenancyCode", nonBlankText),
                new JwtClaimValidator<Object>("workContext", nonBlankText)
        ));

        return decoder;
    }
}
