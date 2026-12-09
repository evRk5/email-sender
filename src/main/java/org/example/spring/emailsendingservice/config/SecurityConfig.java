package org.example.spring.emailsendingservice.config;

import jakarta.servlet.DispatcherType;
import org.example.spring.emailsendingservice.common.endpoints.EmailEndpoints;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(EmailProperties.class)
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, KeycloakJwtConverter converter,
                                           OAuth2ResourceServerProperties resourceServer,
                                           @Value("${springdoc.api-docs.enabled:false}") boolean docsEnabled)
            throws Exception {
        var jwtSettings = resourceServer.getJwt();
        Assert.hasText(jwtSettings.getIssuerUri(), "A JWT issuer URI is required");
        Assert.hasText(jwtSettings.getJwkSetUri(), "A JWT JWK set URI is required");
        Assert.isTrue(jwtSettings.getAudiences() != null
                        && !jwtSettings.getAudiences().isEmpty()
                        && jwtSettings.getAudiences().stream().allMatch(StringUtils::hasText),
                "A JWT audience is required");
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                            .requestMatchers(HttpMethod.GET, "/actuator/health/liveness",
                                    "/actuator/health/readiness").permitAll()
                            .requestMatchers(HttpMethod.GET, EmailEndpoints.BASE, EmailEndpoints.BASE + EmailEndpoints.ID)
                            .hasRole("email-user-role")
                            .requestMatchers(HttpMethod.HEAD, EmailEndpoints.BASE, EmailEndpoints.BASE + EmailEndpoints.ID)
                            .hasRole("email-user-role")
                            .requestMatchers(HttpMethod.POST, EmailEndpoints.BASE).hasRole("email-send-role");
                    if (docsEnabled) {
                        auth.requestMatchers(HttpMethod.GET, "/swagger-ui/**", "/swagger-ui.html",
                                "/v3/api-docs/**", "/v3/api-docs.yaml").permitAll();
                    }
                    auth.anyRequest().denyAll();
                })
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(converter)))
                .build();
    }
}
