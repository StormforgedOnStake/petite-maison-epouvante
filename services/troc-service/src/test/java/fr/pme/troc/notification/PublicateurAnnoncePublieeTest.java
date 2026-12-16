package fr.pme.troc.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.UUID;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class PublicateurAnnoncePublieeTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-16T10:00:00Z");

    private RabbitTemplate modele;
    private PublicateurAnnoncePubliee publicateur;

    @BeforeEach
    void preparer() {
        modele = mock(RabbitTemplate.class);
        publicateur = new PublicateurAnnoncePubliee(modele, new CodecAnnoncePubliee(),
                new MessagerieProperties(Duration.ofMillis(200)), Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private static AnnoncePubliee evenement(CategorieAnnonce categorie) {
        return new AnnoncePubliee(UUID.randomUUID(), UUID.randomUUID(), categorie, TypeAnnonce.DON,
                MAINTENANT);
    }

    /** Simule le broker : exécute {@code reaction} sur la corrélation lors de l'envoi. */
    private void brokerRepond(Consumer<CorrelationData> reaction) {
        doAnswer(invocation -> {
            reaction.accept(invocation.getArgument(3));
            return null;
        }).when(modele).send(any(String.class), any(String.class), any(Message.class), any(CorrelationData.class));
    }

    private static void ack(CorrelationData correlation) {
        correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
    }

    @Test
    void publie_sur_l_exchange_annonces_avec_la_cle_de_la_categorie() {
        brokerRepond(PublicateurAnnoncePublieeTest::ack);

        String cle = publicateur.publier(evenement(CategorieAnnonce.FIGURINES));

        assertThat(cle).isEqualTo("annonce.publiee.figurines");
        verify(modele).send(eq("annonces"), eq("annonce.publiee.figurines"), any(Message.class),
                any(CorrelationData.class));
    }

    @Test
    void la_cle_suit_la_categorie() {
        brokerRepond(PublicateurAnnoncePublieeTest::ack);

        publicateur.publier(evenement(CategorieAnnonce.AFFICHES));

        verify(modele).send(eq("annonces"), eq("annonce.publiee.affiches"), any(Message.class),
                any(CorrelationData.class));
    }

    @Test
    void le_message_et_la_correlation_portent_le_contrat() {
        brokerRepond(PublicateurAnnoncePublieeTest::ack);
        AnnoncePubliee evenement = evenement(CategorieAnnonce.JEUX);

        publicateur.publier(evenement);

        ArgumentCaptor<Message> message = ArgumentCaptor.forClass(Message.class);
        ArgumentCaptor<CorrelationData> correlation = ArgumentCaptor.forClass(CorrelationData.class);
        verify(modele).send(any(String.class), any(String.class), message.capture(), correlation.capture());
        var proprietes = message.getValue().getMessageProperties();
        assertThat(proprietes.getMessageId()).isEqualTo(evenement.evenementId().toString());
        assertThat(proprietes.getContentType()).isEqualTo("application/json");
        assertThat(proprietes.getHeaders()).containsEntry("type", "AnnoncePubliee");
        assertThat(proprietes.getDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
        assertThat(proprietes.getTimestamp()).isEqualTo(Date.from(MAINTENANT));
        assertThat(new CodecAnnoncePubliee().lire(message.getValue().getBody())).isEqualTo(evenement);
        assertThat(correlation.getValue().getId()).isEqualTo(evenement.evenementId().toString());
    }

    @Test
    void un_nack_du_broker_est_une_publication_echouee() {
        brokerRepond(c -> c.getFuture().complete(new CorrelationData.Confirm(false, "file pleine")));

        assertThatThrownBy(() -> publicateur.publier(evenement(CategorieAnnonce.BD)))
                .isInstanceOf(PublicationEchoueeException.class)
                .hasMessageContaining("nack")
                .hasMessageContaining("file pleine");
    }

    @Test
    void un_message_non_route_retourne_puis_confirme_est_une_publication_echouee() {
        brokerRepond(c -> {
            c.setReturned(new ReturnedMessage(mock(Message.class), 312, "NO_ROUTE", "annonces",
                    "annonce.publiee.bd"));
            ack(c); // RabbitMQ confirme (ack) même un message retourné : le return doit primer
        });

        assertThatThrownBy(() -> publicateur.publier(evenement(CategorieAnnonce.BD)))
                .isInstanceOf(PublicationEchoueeException.class)
                .hasMessageContaining("non routée")
                .hasMessageContaining("NO_ROUTE");
    }

    @Test
    void l_absence_de_confirmation_dans_le_delai_est_une_publication_echouee() {
        brokerRepond(c -> { });

        assertThatThrownBy(() -> publicateur.publier(evenement(CategorieAnnonce.BD)))
                .isInstanceOf(PublicationEchoueeException.class)
                .hasCauseInstanceOf(java.util.concurrent.TimeoutException.class);
    }

    @Test
    void une_erreur_de_connexion_est_une_publication_echouee() {
        doThrow(new AmqpConnectException(new RuntimeException("broker absent")))
                .when(modele).send(any(String.class), any(String.class), any(Message.class),
                        any(CorrelationData.class));

        assertThatThrownBy(() -> publicateur.publier(evenement(CategorieAnnonce.FILMS)))
                .isInstanceOf(PublicationEchoueeException.class)
                .hasCauseInstanceOf(AmqpConnectException.class);
    }

    @Test
    void une_interruption_restaure_le_drapeau_et_echoue() {
        brokerRepond(c -> { });
        Thread.currentThread().interrupt();

        try {
            assertThatThrownBy(() -> publicateur.publier(evenement(CategorieAnnonce.BD)))
                    .isInstanceOf(PublicationEchoueeException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }
}
