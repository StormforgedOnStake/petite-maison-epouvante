package fr.pme.troc.securite;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * Réglages de validation des jetons (préfixe {@code troc.securite}).
 *
 * @param emetteur   valeur attendue du claim {@code iss}, ex. {@code https://auth.pme.localhost/realms/pme}
 * @param audience   valeur qui doit figurer dans le claim {@code aud} ({@code troc-service})
 * @param jwkSetUri  URL des clés publiques du realm ; vide = déduite de l'émetteur. Distincte de
 *                   l'émetteur pour que troc-service puisse joindre Keycloak par le réseau interne
 *                   du cluster alors que le jeton porte l'URL publique.
 */
@ConfigurationProperties(prefix = "troc.securite")
public record SecuriteProperties(String emetteur, String audience, String jwkSetUri) {

    public SecuriteProperties {
        if (!StringUtils.hasText(emetteur)) {
            throw new IllegalArgumentException("troc.securite.emetteur est obligatoire");
        }
        if (!StringUtils.hasText(audience)) {
            throw new IllegalArgumentException("troc.securite.audience est obligatoire");
        }
    }

    /** URL JWKS effective : la valeur configurée, sinon le point de terminaison standard de Keycloak. */
    public String jwkSetUriEffective() {
        return StringUtils.hasText(jwkSetUri) ? jwkSetUri : emetteur + "/protocol/openid-connect/certs";
    }
}
