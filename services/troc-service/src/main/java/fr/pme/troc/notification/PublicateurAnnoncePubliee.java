package fr.pme.troc.notification;

import java.time.Clock;
import java.util.Date;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Service;

/**
 * Publie {@link AnnoncePubliee} sur l'exchange {@code annonces}.
 *
 * <p>Publisher confirm synchrone et borné : l'appel ne rend la main qu'après la confirmation du
 * broker (ack : message routé vers au moins une file et, pour une file quorum, persisté). Sont
 * des échecs ({@link PublicationEchoueeException}) : un nack, un message retourné parce que non
 * routé ({@code mandatory=true} + returns), un délai dépassé, une connexion impossible. Livraison
 * au moins une fois : en cas d'exception, l'appelant (outbox, T19) republie.
 */
@Service
@ConditionalOnBooleanProperty(name = "troc.messagerie.actif")
public class PublicateurAnnoncePubliee {

    private static final Logger JOURNAL = LoggerFactory.getLogger(PublicateurAnnoncePubliee.class);

    private final RabbitTemplate modele;
    private final CodecAnnoncePubliee codec;
    private final MessagerieProperties proprietes;
    private final Clock horloge;

    public PublicateurAnnoncePubliee(RabbitTemplate modele, CodecAnnoncePubliee codec,
            MessagerieProperties proprietes, Clock horloge) {
        this.modele = modele;
        this.codec = codec;
        this.proprietes = proprietes;
        this.horloge = horloge;
    }

    /** Construit le message AMQP du contrat : corps JSON, content_type, message_id, type, persistant. */
    Message construireMessage(AnnoncePubliee evenement) {
        return MessageBuilder.withBody(codec.ecrire(evenement))
                .setContentType(TopologieMessagerie.CONTENT_TYPE)
                .setMessageId(evenement.evenementId().toString())
                .setHeader("type", TopologieMessagerie.TYPE_MESSAGE)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                // Propriété « timestamp » AMQP 0-9-1 : précision d'une seconde.
                .setTimestamp(Date.from(horloge.instant()))
                .build();
    }

    /**
     * @return la clé de routage utilisée
     * @throws PublicationEchoueeException nack, message non routé, délai dépassé ou broker injoignable
     */
    public String publier(AnnoncePubliee evenement) {
        String cle = TopologieMessagerie.cleRoutage(evenement.categorie());
        String contexte = "(evenementId=" + evenement.evenementId() + ", cle=" + cle + ")";
        CorrelationData correlation = new CorrelationData(evenement.evenementId().toString());
        CorrelationData.Confirm confirmation;
        try {
            modele.send(TopologieMessagerie.EXCHANGE, cle, construireMessage(evenement), correlation);
            confirmation = correlation.getFuture().get(proprietes.delaiConfirmation().toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PublicationEchoueeException("publication interrompue " + contexte, e);
        } catch (ExecutionException | TimeoutException | RuntimeException e) {
            throw new PublicationEchoueeException("publication non confirmée " + contexte, e);
        }
        // Un message non routé est d'abord retourné (basic.return) puis confirmé (ack) : tester les deux.
        if (correlation.getReturned() != null) {
            throw new PublicationEchoueeException(
                    "publication non routée " + contexte + " : " + correlation.getReturned().getReplyText(), null);
        }
        if (!confirmation.ack()) {
            throw new PublicationEchoueeException(
                    "publication refusée par le broker (nack) " + contexte + " : " + confirmation.reason(), null);
        }
        JOURNAL.info("AnnoncePubliee publiée et confirmée : evenementId={} annonceId={} cle={}",
                evenement.evenementId(), evenement.annonceId(), cle);
        return cle;
    }
}
