package fr.pme.troc.notification;

import java.time.Clock;
import java.time.Duration;

import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

/**
 * Consomme la file {@code troc.notifications} (AMQP 0-9-1, acquittement automatique à la fin de la
 * méthode, pas de retry Spring).
 *
 * <ul>
 *   <li>message conforme : traité, puis acquitté (retour normal) ;</li>
 *   <li>message non conforme au contrat : {@link AmqpRejectAndDontRequeueException} -> rejet sans
 *       remise -> dead-letter exchange {@code annonces.dlx} -> file {@code troc.notifications.dlq} ;</li>
 *   <li>échec inattendu du traitement : l'exception est propagée, le conteneur fait un nack avec
 *       remise en file ({@code default-requeue-rejected=true}, valeur par défaut). La boucle est
 *       bornée par le {@code x-delivery-limit} de la file quorum : au-delà, le broker envoie le
 *       message en DLQ. Cela suppose une file QUORUM (une file classique remettrait indéfiniment).</li>
 * </ul>
 * Le corps reste en octets ({@link Message} brut, aucun convertisseur) : le contrôle du contrat est
 * fait ici, donc un JSON illisible ne casse pas avant le consommateur. Compteur Micrometer
 * {@code troc.notifications.recues} (étiquette {@code resultat} : traitee, invalide, echec).
 */
@Component
@ConditionalOnBooleanProperty(name = "troc.messagerie.actif")
public class ConsommateurAnnoncePubliee {

    public static final String COMPTEUR = "troc.notifications.recues";

    private static final Logger JOURNAL = LoggerFactory.getLogger(ConsommateurAnnoncePubliee.class);

    private final CodecAnnoncePubliee codec;
    private final TraitementAnnoncePubliee traitement;
    private final MeterRegistry registre;
    private final Clock horloge;

    public ConsommateurAnnoncePubliee(CodecAnnoncePubliee codec, TraitementAnnoncePubliee traitement,
            MeterRegistry registre, Clock horloge) {
        this.codec = codec;
        this.traitement = traitement;
        this.registre = registre;
        this.horloge = horloge;
    }

    @RabbitListener(queues = TopologieMessagerie.FILE_NOTIFICATIONS)
    public void recevoir(Message message) {
        String messageId = message.getMessageProperties().getMessageId();
        AnnoncePubliee evenement;
        try {
            evenement = codec.lire(message.getBody());
        } catch (MessageInvalideException e) {
            compter("invalide");
            // Le détail de l'exception n'est pas journalisé en entier : le corps reçu n'est pas fiable.
            JOURNAL.warn("Message rejeté vers la DLQ (messageId={}) : {} ({})", messageId, e.getMessage(),
                    e.getCause() == null ? "-" : e.getCause().getClass().getSimpleName());
            throw new AmqpRejectAndDontRequeueException("message non conforme au contrat", e);
        }
        try {
            traitement.traiter(evenement);
        } catch (RuntimeException e) {
            compter("echec");
            JOURNAL.error("Echec du traitement, message remis en file (evenementId={}, x-delivery-count={})",
                    evenement.evenementId(), message.getMessageProperties().getHeader("x-delivery-count"), e);
            throw e;
        }
        compter("traitee");
        // Délai entre la date de l'événement (publieeLe, précision ms) et sa réception : la propriété
        // « timestamp » AMQP 0-9-1 n'a qu'une précision d'une seconde, d'où ce choix.
        JOURNAL.info("AnnoncePubliee reçue : evenementId={} annonceId={} categorie={} delaiMs={}",
                evenement.evenementId(), evenement.annonceId(), evenement.categorie(),
                Duration.between(evenement.publieeLe(), horloge.instant()).toMillis());
    }

    private void compter(String resultat) {
        registre.counter(COMPTEUR, "resultat", resultat).increment();
    }
}
