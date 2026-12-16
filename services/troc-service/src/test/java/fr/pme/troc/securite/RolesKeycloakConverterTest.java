package fr.pme.troc.securite;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class RolesKeycloakConverterTest {

    private final RolesKeycloakConverter convertisseur = new RolesKeycloakConverter();

    private static Jwt jwtAvec(String claim, Object valeur) {
        return Jwt.withTokenValue("jeton").header("alg", "RS256").claim("sub", "x").claim(claim, valeur).build();
    }

    private List<String> autorites(Jwt jwt) {
        return convertisseur.convert(jwt).stream().map(GrantedAuthority::getAuthority).toList();
    }

    @Test
    void roles_de_realm_prefixes_role() {
        Jwt jwt = jwtAvec("realm_access", Map.of("roles", List.of("membre", "moderateur")));
        assertThat(autorites(jwt)).containsExactly("ROLE_membre", "ROLE_moderateur");
    }

    @Test
    void claim_absent_aucune_autorite() {
        assertThat(autorites(jwtAvec("autre", "x"))).isEmpty();
    }

    @Test
    void claim_mal_forme_aucune_autorite() {
        assertThat(autorites(jwtAvec("realm_access", "membre"))).isEmpty();
        assertThat(autorites(jwtAvec("realm_access", Map.of("roles", "membre")))).isEmpty();
    }

    @Test
    void valeurs_non_textuelles_ou_vides_ignorees() {
        Jwt jwt = jwtAvec("realm_access", Map.of("roles", Arrays.asList("membre", 42, " ", "admin")));
        assertThat(autorites(jwt)).containsExactly("ROLE_membre", "ROLE_admin");
    }

    @Test
    void les_scopes_ne_donnent_pas_de_role() {
        Jwt jwt = jwtAvec("scope", "openid profile moderateur");
        assertThat(autorites(jwt)).isEmpty();
    }
}
