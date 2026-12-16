package fr.pme.troc.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Messagerie ACTIVE mais broker ABSENT (port fermé) : l'application démarre, le conteneur d'écoute
 * est lancé (il retente en arrière-plan), la readiness reste UP, la santé globale est DOWN à cause de
 * l'indicateur « rabbit » (détail masqué : show-details=never ; seul /actuator/health est touché), et une publication échoue proprement.
 * Vérifie aussi la configuration des publisher confirms et l'absence de RabbitAdmin.
 */
@SpringBootTest(properties = {
        "troc.messagerie.actif=true",
        "spring.rabbitmq.host=127.0.0.1",
        "spring.rabbitmq.port=1",
        "spring.rabbitmq.connection-timeout=500ms",
        "troc.messagerie.delai-confirmation=1s"
})
@AutoConfigureMockMvc
class MessagerieSansBrokerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PublicateurAnnoncePubliee publicateur;
    @Autowired
    private CachingConnectionFactory connexions;
    @Autowired
    private RabbitListenerEndpointRegistry registre;
    @Autowired(required = false)
    private AmqpAdmin admin;

    @Test
    void l_application_demarre_et_le_conteneur_d_ecoute_est_lance() {
        assertThat(registre.getListenerContainers()).hasSize(1);
        assertThat(registre.getListenerContainers().iterator().next().isRunning()).isTrue();
    }

    @Test
    void la_readiness_ne_depend_pas_du_broker() throws Exception {
        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk());
    }

    @Test
    void la_sante_globale_est_down_a_cause_de_rabbit_mais_pas_la_readiness() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"));
    }

    @Test
    void les_publisher_confirms_et_returns_sont_actives_et_rien_n_est_declare() {
        assertThat(connexions.isPublisherConfirms()).isTrue();
        assertThat(connexions.isPublisherReturns()).isTrue();
        assertThat(admin).as("pas de RabbitAdmin : topologie = definitions.json").isNull();
    }

    @Test
    void une_publication_sans_broker_echoue_proprement() {
        AnnoncePubliee evenement = new AnnoncePubliee(UUID.randomUUID(), UUID.randomUUID(), CategorieAnnonce.BD,
                TypeAnnonce.DON, Instant.now());

        assertThatThrownBy(() -> publicateur.publier(evenement)).isInstanceOf(PublicationEchoueeException.class);
    }
}
