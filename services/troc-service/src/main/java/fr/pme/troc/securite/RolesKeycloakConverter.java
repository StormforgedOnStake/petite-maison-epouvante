package fr.pme.troc.securite;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Traduit les rôles de realm Keycloak en autorités Spring Security.
 *
 * <p>Keycloak place les rôles dans {@code realm_access.roles} ; Spring attend des autorités
 * préfixées {@code ROLE_} pour {@code hasRole(...)}. Exemple : {@code moderateur} devient
 * {@code ROLE_moderateur}. Un claim absent ou mal formé donne une liste vide (aucun droit),
 * jamais une erreur : on refuse par défaut.
 */
public class RolesKeycloakConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    static final String PREFIXE = "ROLE_";

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        Object realmAccess = jwt.getClaims().get("realm_access");
        if (!(realmAccess instanceof Map<?, ?> map) || !(map.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .filter(role -> !role.isBlank())
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority(PREFIXE + role))
                .toList();
    }
}
