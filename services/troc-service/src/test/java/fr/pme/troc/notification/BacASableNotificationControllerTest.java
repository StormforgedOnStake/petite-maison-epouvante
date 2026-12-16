package fr.pme.troc.notification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import fr.pme.troc.securite.RolesKeycloakConverter;

/**
 * Route de bac à sable de publication. Le publicateur est simulé et les conteneurs d'écoute ne
 * démarrent pas : aucun broker n'est nécessaire.
 */
@SpringBootTest(properties = {
        "troc.messagerie.actif=true",
        "troc.bac-a-sable.actif=true",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@AutoConfigureMockMvc
class BacASableNotificationControllerTest {

    private static final String URL = "/api/v1/bac-a-sable/annonce-publiee";
    private static final String CORPS = "{\"categorie\":\"FIGURINES\",\"type\":\"ECHANGE\"}";

    private static final String INVALIDE = "{\"categorie\":\"FIGURINES\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PublicateurAnnoncePubliee publicateur;

    private static JwtRequestPostProcessor jeton(String sub, String... roles) {
        return jwt()
                .jwt(j -> j.subject(sub).claim("realm_access", Map.of("roles", List.of(roles))))
                .authorities(new RolesKeycloakConverter());
    }

    @Test
    void un_moderateur_declenche_la_publication() throws Exception {
        when(publicateur.publier(any())).thenReturn("annonce.publiee.figurines");

        mockMvc.perform(post(URL).with(jeton("sub-nadia", "membre", "moderateur"))
                        .contentType(MediaType.APPLICATION_JSON).content(CORPS))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.cleRoutage").value("annonce.publiee.figurines"))
                .andExpect(jsonPath("$.evenementId").isNotEmpty());

        ArgumentCaptor<AnnoncePubliee> capture = ArgumentCaptor.forClass(AnnoncePubliee.class);
        verify(publicateur).publier(capture.capture());
        org.assertj.core.api.Assertions.assertThat(capture.getValue().categorie()).isEqualTo(CategorieAnnonce.FIGURINES);
    }

    @Test
    void un_simple_membre_est_refuse() throws Exception {
        mockMvc.perform(post(URL).with(jeton("sub-lucie", "membre"))
                        .contentType(MediaType.APPLICATION_JSON).content(CORPS))
                .andExpect(status().isForbidden());

        verifyNoInteractions(publicateur);
    }

    @Test
    void un_simple_membre_avec_corps_invalide_recoit_403_et_non_400() throws Exception {
        mockMvc.perform(post(URL).with(jeton("sub-lucie", "membre"))
                        .contentType(MediaType.APPLICATION_JSON).content(INVALIDE))
                .andExpect(status().isForbidden());

        verifyNoInteractions(publicateur);
    }

    @Test
    void sans_jeton_avec_corps_invalide_401() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(INVALIDE))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sans_jeton_401() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(CORPS))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(publicateur);
    }

    @Test
    void une_demande_invalide_est_refusee_en_400() throws Exception {
        mockMvc.perform(post(URL).with(jeton("sub-nadia", "membre", "moderateur"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALIDE))
                .andExpect(status().isBadRequest());

        verify(publicateur, never()).publier(any());
    }

    @Test
    void une_publication_non_confirmee_donne_503_problem_json() throws Exception {
        when(publicateur.publier(any())).thenThrow(new PublicationEchoueeException("pas de confirmation", null));

        mockMvc.perform(post(URL).with(jeton("sub-nadia", "membre", "moderateur"))
                        .contentType(MediaType.APPLICATION_JSON).content(CORPS))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Messagerie indisponible"));
    }
}
