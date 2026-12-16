package fr.pme.troc.securite;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Règles d'accès de l'API : jetons simulés par spring-security-test ({@code jwt()}), rôles
 * passés par le vrai convertisseur {@link RolesKeycloakConverter}. La validation cryptographique
 * (iss, aud, exp, signature) est prouvée à part dans {@link ValidationJetonTest}.
 */
@SpringBootTest(properties = "troc.bac-a-sable.actif=true")
@AutoConfigureMockMvc
class SecuriteApiTest {

    private static final String MOI = "/api/v1/bac-a-sable/moi";
    private static final String MODERATION = "/api/v1/bac-a-sable/moderation";

    @Autowired
    private MockMvc mockMvc;

    /** Jeton simulé tel que Keycloak le produirait : rôles dans realm_access.roles. */
    private static JwtRequestPostProcessor jeton(String pseudo, String... roles) {
        return jwt()
                .jwt(j -> j.claim("preferred_username", pseudo)
                        .claim("realm_access", Map.of("roles", List.of(roles))))
                .authorities(new RolesKeycloakConverter());
    }

    @Test
    void sans_jeton_401_en_problem_json_avec_en_tete_bearer() throws Exception {
        mockMvc.perform(get(MOI))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.equalTo("Bearer")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(ReponsesErreurSecurite.BASE_TYPE + "non-authentifie"))
                .andExpect(jsonPath("$.title").value("Authentification requise"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.instance").value(MOI));
    }

    @Test
    void jeton_invalide_401_avec_en_tete_generique_sans_cause_ni_metadonnees() throws Exception {
        mockMvc.perform(get(MOI).header("Authorization", "Bearer pas-un-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.equalTo("Bearer error=\"invalid_token\"")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(ReponsesErreurSecurite.BASE_TYPE + "non-authentifie"));
    }

    @Test
    void route_api_inconnue_sans_jeton_401_et_pas_404() throws Exception {
        // On ne révèle pas l'existence des routes à un client anonyme.
        mockMvc.perform(get("/api/v1/inconnue")).andExpect(status().isUnauthorized());
    }

    @Test
    void membre_obtient_son_pseudonyme_et_ses_roles() throws Exception {
        mockMvc.perform(get(MOI).with(jeton("lucie_m", "membre", "default-roles-pme")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pseudonyme").value("lucie_m"))
                .andExpect(jsonPath("$.roles", contains("default-roles-pme", "membre")));
    }

    @Test
    void membre_sur_route_moderateur_403_en_problem_json() throws Exception {
        mockMvc.perform(get(MODERATION).with(jeton("lucie_m", "membre")))
                .andExpect(status().isForbidden())
                .andExpect(header().string("WWW-Authenticate", containsString("insufficient_scope")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(ReponsesErreurSecurite.BASE_TYPE + "acces-refuse"))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void moderateur_sur_route_moderateur_200() throws Exception {
        mockMvc.perform(get(MODERATION).with(jeton("nadia_mod", "membre", "moderateur")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ok"));
    }

    @Test
    void admin_sans_role_membre_403_sur_route_membre() throws Exception {
        // Pas d'héritage implicite : admin n'est pas membre tant que Keycloak ne lui donne pas le rôle.
        mockMvc.perform(get(MOI).with(jeton("admin_pme", "admin"))).andExpect(status().isForbidden());
    }

    @Test
    void jeton_sans_claim_de_roles_403() throws Exception {
        mockMvc.perform(get(MOI).with(jwt().authorities(new RolesKeycloakConverter())))
                .andExpect(status().isForbidden());
    }

    @Test
    void api_sans_etat_ni_csrf_aucun_cookie_de_session() throws Exception {
        // POST sans jeton CSRF : la chaîne /api/** ne le réclame pas (405 = la requête a atteint MVC).
        mockMvc.perform(post(MOI).with(jeton("lucie_m", "membre")))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void ping_public_sans_jeton() throws Exception {
        mockMvc.perform(get("/api/v1/ping")).andExpect(status().isOk());
    }

    @Test
    void sondes_et_info_publiques() throws Exception {
        mockMvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/info")).andExpect(status().isOk());
    }

    @Test
    void hors_api_csrf_reste_actif() throws Exception {
        // Chaîne par défaut (futur front à session) : un POST sans jeton CSRF est refusé.
        mockMvc.perform(post("/actuator/info"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void hors_api_route_non_publique_401() throws Exception {
        mockMvc.perform(get("/une-page"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }
}
