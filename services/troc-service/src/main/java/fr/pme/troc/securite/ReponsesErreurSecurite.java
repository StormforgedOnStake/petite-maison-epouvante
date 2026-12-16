package fr.pme.troc.securite;

import java.io.IOException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import tools.jackson.databind.json.JsonMapper;

/**
 * Réponses 401 et 403 au format RFC 9457 ({@code application/problem+json}).
 *
 * <p>401 : l'en-tête {@code WWW-Authenticate} (RFC 6750) est volontairement générique,
 * {@code Bearer} sans jeton, {@code Bearer error="invalid_token"} avec un jeton refusé. Il ne
 * reprend ni {@code error_description} ni {@code resource_metadata} : la cause précise
 * (signature, émetteur, audience, expiration) n'est pas révélée au client, elle reste dans les
 * logs du serveur. 403 : l'en-tête standard de Spring ({@code insufficient_scope}) est conservé.
 * Le corps est toujours un problem+json générique.
 */
public final class ReponsesErreurSecurite {

    /** Base des URI de type d'erreur (contrat L5 : {@code .../erreurs/<code>}). */
    public static final String BASE_TYPE = "https://troc.petitemaisonepouvante.com/erreurs/";

    private ReponsesErreurSecurite() {
    }

    public static AuthenticationEntryPoint nonAuthentifie(JsonMapper jsonMapper) {
        return (HttpServletRequest requete, HttpServletResponse reponse, AuthenticationException e) -> {
            // Jeton présenté mais refusé (OAuth2AuthenticationException) vs aucun jeton.
            reponse.setHeader(HttpHeaders.WWW_AUTHENTICATE,
                    e instanceof OAuth2AuthenticationException ? "Bearer error=\"invalid_token\"" : "Bearer");
            ecrire(jsonMapper, requete, reponse, HttpStatus.UNAUTHORIZED, "non-authentifie",
                    "Authentification requise",
                    "Un jeton d'accès valide (en-tête Authorization: Bearer) est requis.");
        };
    }

    public static AccessDeniedHandler accesRefuse(JsonMapper jsonMapper) {
        BearerTokenAccessDeniedHandler standard = new BearerTokenAccessDeniedHandler();
        return (HttpServletRequest requete, HttpServletResponse reponse, AccessDeniedException e) -> {
            standard.handle(requete, reponse, e);
            ecrire(jsonMapper, requete, reponse, HttpStatus.FORBIDDEN, "acces-refuse",
                    "Accès refusé",
                    "Votre rôle ne permet pas cette opération.");
        };
    }

    private static void ecrire(JsonMapper jsonMapper, HttpServletRequest requete, HttpServletResponse reponse,
                               HttpStatus statut, String code, String titre, String detail) throws IOException {
        Map<String, Object> probleme = new LinkedHashMap<>();
        probleme.put("type", URI.create(BASE_TYPE + code).toString());
        probleme.put("title", titre);
        probleme.put("status", statut.value());
        probleme.put("detail", detail);
        probleme.put("instance", requete.getRequestURI());
        reponse.setStatus(statut.value());
        reponse.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        reponse.setCharacterEncoding("UTF-8");
        jsonMapper.writeValue(reponse.getOutputStream(), probleme);
    }
}
