package com.lazurde.einvoice.core;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@Profile("core")
public class CoreSecurityConfig {
    @Bean
    io.swagger.v3.oas.models.OpenAPI coreOpenApi() {
        return new io.swagger.v3.oas.models.OpenAPI()
            .components(new io.swagger.v3.oas.models.Components().addSecuritySchemes("bearerAuth",
                new io.swagger.v3.oas.models.security.SecurityScheme().type(io.swagger.v3.oas.models.security.SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
            .addSecurityItem(new io.swagger.v3.oas.models.security.SecurityRequirement().addList("bearerAuth"));
    }
    @Bean
    JwtDecoder jwtDecoder(@Value("${security.issuer}") String issuer,
                          @Value("${security.jwk-set-uri}") String jwks,
                          @Value("${security.audience}") String audience) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwks).build();
        decoder.setJwtValidator(JwtPolicy.validator(issuer, audience));
        return decoder;
    }
    @Bean
    SecurityFilterChain coreFilterChain(HttpSecurity http) throws Exception {
        // Stateless bearer API; no cookies/session-based authentication is accepted.
        return http.csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/v1/platform/status", "/actuator/health").permitAll()
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())).build();
    }
}
