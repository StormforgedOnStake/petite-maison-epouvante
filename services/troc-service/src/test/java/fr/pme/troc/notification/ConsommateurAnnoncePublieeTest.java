package fr.pme.troc.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.annotation.RabbitListener;

class ConsommateurAnnoncePublieeTest {

    private final CodecAnnoncePubliee codec = new CodecAnnoncePubliee();
    private final SimpleMeterRegistry registre = new SimpleMeterRegistry();
    private TraitementAnnoncePubliee traitement;
    private ConsommateurAnnoncePubliee consommateur;

    @BeforeEach
    void preparer() {
        traitement = mock(TraitementAnnoncePubliee.class);
        consommateur = new ConsommateurAnnoncePubliee(codec, traitement, registre,
                Clock.fixed(Instant.parse("2026-12-16T10:00:00.250Z"), ZoneOffset.UTC));
    }

    private static Message message(byte[] corps) {
        return MessageBuilder.withBody(corps).setMessageId("m-1").setContentType("application/json").build();
    }

    private double compte(String resultat) {
        var compteur = registre.find(ConsommateurAnnoncePubliee.COMPTEUR).tag("resultat", resultat).counter();
        return compteur == null ? 0 : compteur.count();
    }

    private static AnnoncePubliee evenement(CategorieAnnonce categorie) {
        return new AnnoncePubliee(UUID.randomUUID(), UUID.randomUUID(), categorie, TypeAnnonce.ECHANGE,
                Instant.parse("2026-12-16T10:00:00Z"));
    }

    @Test
    void un_message_valide_est_traite_et_compte() {
        AnnoncePubliee evenement = evenement(CategorieAnnonce.FILMS);

        consommateur.recevoir(message(codec.ecrire(evenement)));

        verify(traitement).traiter(evenement);
        assertThat(compte("traitee")).isEqualTo(1);
        assertThat(compte("invalide")).isZero();
    }

    @Test
    void un_json_illisible_est_rejete_sans_remise_donc_vers_la_dlq() {
        Message illisible = message("pas du json".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> consommateur.recevoir(illisible))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class)
                .hasCauseInstanceOf(MessageInvalideException.class);

        verifyNoInteractions(traitement);
        assertThat(compte("invalide")).isEqualTo(1);
    }

    @Test
    void un_json_hors_contrat_est_rejete_sans_remise() {
        String horsContrat = "{\"evenementId\":\"b6a1d2e4-5c3f-4a8e-9d7b-1e2f3a4b5c6d\",\"categorie\":\"VELOS\"}";
        Message message = message(horsContrat.getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> consommateur.recevoir(message))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);

        verifyNoInteractions(traitement);
    }

    @Test
    void un_echec_de_traitement_propage_l_exception_pour_une_remise_en_file() {
        AnnoncePubliee evenement = evenement(CategorieAnnonce.BD);
        IllegalStateException panne = new IllegalStateException("base indisponible");
        doThrow(panne).when(traitement).traiter(any());
        Message message = message(codec.ecrire(evenement));

        // Une exception ordinaire (et NON AmqpRejectAndDontRequeueException) : le conteneur fait un nack
        // avec remise, que le x-delivery-limit de la file quorum borne.
        assertThatThrownBy(() -> consommateur.recevoir(message)).isSameAs(panne);

        assertThat(compte("echec")).isEqualTo(1);
        assertThat(compte("traitee")).isZero();
    }

    @Test
    void le_consommateur_ecoute_la_file_de_notifications() throws NoSuchMethodException {
        Method methode = ConsommateurAnnoncePubliee.class.getMethod("recevoir", Message.class);

        assertThat(methode.getAnnotation(RabbitListener.class).queues())
                .containsExactly(TopologieMessagerie.FILE_NOTIFICATIONS);
    }

    @Test
    void le_traitement_de_bac_a_sable_journalise_sans_lever() {
        new JournalisationAnnoncePubliee().traiter(evenement(CategorieAnnonce.JEUX));
    }
}
