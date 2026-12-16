package fr.pme.troc.securite;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * ROUTES DE BAC À SABLE T11 : HORS CONTRAT D'API, À RETIRER EN T17.
 *
 * <p>Servent uniquement à prouver de bout en bout que les jetons Keycloak sont acceptés et que
 * les rôles sont appliqués. Désactivées par défaut : il faut
 * {@code TROC_BAC_A_SABLE_ACTIF=true} pour les exposer.
 */
@RestController
@RequestMapping("/api/v1/bac-a-sable")
@ConditionalOnBooleanProperty(name = "troc.bac-a-sable.actif")
public class BacASableSecuriteController {

    /** Qui suis-je ? Pseudonyme ({@code preferred_username}) et rôles. Rôle membre requis. */
    @GetMapping("/moi")
    @PreAuthorize("hasRole('membre')")
    public Moi moi(JwtAuthenticationToken authentification) {
        List<String> roles = authentification.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith(RolesKeycloakConverter.PREFIXE))
                .map(a -> a.substring(RolesKeycloakConverter.PREFIXE.length()))
                .sorted()
                .toList();
        return new Moi(authentification.getToken().getClaimAsString("preferred_username"), roles);
    }

    /** Route réservée aux modérateurs : 403 pour un simple membre. */
    @GetMapping("/moderation")
    @PreAuthorize("hasRole('moderateur')")
    public Moderation moderation() {
        return new Moderation("ok");
    }

    public record Moi(String pseudonyme, List<String> roles) {
    }

    public record Moderation(String statut) {
    }
}
