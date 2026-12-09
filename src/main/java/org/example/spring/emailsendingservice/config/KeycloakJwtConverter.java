package org.example.spring.emailsendingservice.config;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class KeycloakJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    private final EmailProperties properties;

    public KeycloakJwtConverter(EmailProperties properties) {
        this.properties = properties;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Object resources = jwt.getClaims().get("resource_access");
        if (resources instanceof Map<?, ?> resourceAccess
                && resourceAccess.get(properties.keycloakClientId()) instanceof Map<?, ?> clientAccess
                && clientAccess.get("roles") instanceof Collection<?> roles) {
            var authorities = roles.stream()
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .toList();
            return new JwtAuthenticationToken(jwt, authorities);
        }
        return new JwtAuthenticationToken(jwt, List.of());
    }
}
