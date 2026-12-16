package fr.pme.troc.securite;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import tools.jackson.databind.json.JsonMapper;

/**
 * Sécurité HTTP de troc-service (T11, ADR-0006).
 *
 * <ul>
 *   <li>Chaîne 1, {@code /api/**} : resource server OAuth2 sans état. Chaque requête porte un JWT
 *       Keycloak vérifié (signature RS256, {@code iss}, {@code aud}, {@code exp}/{@code nbf}).
 *       Pas de session ni de cookie, donc CSRF désactivé <strong>pour cette chaîne seulement</strong>.</li>
 *   <li>Chaîne 2, tout le reste : sondes {@code /actuator/health/**} et {@code /actuator/info}
 *       publiques, tout autre chemin refusé sans authentification. CSRF reste actif (le futur
 *       front Thymeleaf utilisera une session).</li>
 * </ul>
 * Les rôles des routes modérateur sont vérifiés dans la chaîne de filtres (ordre 401, 403, 400) ;
 * {@code @PreAuthorize} ({@link EnableMethodSecurity}) les revérifie sur les méthodes et porte
 * les rôles fins des autres routes.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(SecuriteProperties.class)
public class SecuriteConfig {

    @Bean
    @Order(1)
    SecurityFilterChain chaineApi(HttpSecurity http, JwtAuthenticationConverter convertisseur, JsonMapper jsonMapper)
            throws Exception {
        http.securityMatcher("/api/**")
                .authorizeHttpRequests(auth -> auth
                        // Sonde de fumée du sprint 0 : aucune donnée, utilisée sans jeton par les tests de déploiement.
                        .requestMatchers(HttpMethod.GET, "/api/v1/ping").permitAll()
                        // Routes réservées aux modérateurs : rôle contrôlé ICI, avant la validation du corps
                        // (@Valid), pour respecter l'ordre du contrat 401 -> 403 -> 400. @PreAuthorize sur
                        // les méthodes reste en défense en profondeur.
                        // T18 : ajouter ici GET /api/v1/annonces/en-attente et POST /api/v1/annonces/*/moderation.
                        .requestMatchers("/api/v1/bac-a-sable/moderation", "/api/v1/bac-a-sable/annonce-publiee")
                                .hasRole("moderateur")
                        .anyRequest().authenticated())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .oauth2ResourceServer(rs -> rs
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(convertisseur))
                        .authenticationEntryPoint(ReponsesErreurSecurite.nonAuthentifie(jsonMapper))
                        .accessDeniedHandler(ReponsesErreurSecurite.accesRefuse(jsonMapper)))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(ReponsesErreurSecurite.nonAuthentifie(jsonMapper))
                        .accessDeniedHandler(ReponsesErreurSecurite.accesRefuse(jsonMapper)));
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain chaineParDefaut(HttpSecurity http, JsonMapper jsonMapper) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(ReponsesErreurSecurite.nonAuthentifie(jsonMapper))
                        .accessDeniedHandler(ReponsesErreurSecurite.accesRefuse(jsonMapper)));
        return http.build();
    }

    /**
     * Décodeur JWT construit à partir de l'URL JWKS : les clés sont téléchargées à la première
     * requête authentifiée, pas au démarrage. Le service (et ses tests) démarre donc sans Keycloak.
     */
    @Bean
    JwtDecoder jwtDecoder(SecuriteProperties proprietes) {
        NimbusJwtDecoder decodeur = NimbusJwtDecoder.withJwkSetUri(proprietes.jwkSetUriEffective())
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decodeur.setJwtValidator(JwtValidators.createDefaultWithValidators(
                new JwtIssuerValidator(proprietes.emetteur()),
                new JwtAudienceValidator(proprietes.audience())));
        return decodeur;
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter convertisseur = new JwtAuthenticationConverter();
        convertisseur.setJwtGrantedAuthoritiesConverter(new RolesKeycloakConverter());
        // Le nom du principal reste « sub » (identifiant stable) ; le pseudonyme est lu à part.
        return convertisseur;
    }
}
