package fr.pme.troc.notification;

/**
 * Noms de la topologie RabbitMQ. La topologie elle-même (vhost, exchanges, files, bindings, DLQ,
 * limite de 3 livraisons) est créée par {@code infra/k8s/bacs-a-sable/rabbitmq/config/definitions.json} :
 * le compte applicatif n'a pas le droit de déclarer (principe du moindre privilège). Ces constantes
 * doivent rester identiques à ce fichier et à {@code annonce-publiee.schema.json}.
 *
 * <p>Client AMQP 0-9-1 (Spring AMQP, {@code RabbitTemplate} / {@code @RabbitListener}) : on publie
 * sur l'exchange {@link #EXCHANGE} avec une clé de routage, on consomme la file
 * {@link #FILE_NOTIFICATIONS}. Aucune déclaration depuis le code ({@code RabbitAdmin} désactivé).
 */
public final class TopologieMessagerie {

    public static final String VHOST = "pme";
    public static final String EXCHANGE = "annonces";
    public static final String EXCHANGE_DLX = "annonces.dlx";
    public static final String FILE_NOTIFICATIONS = "troc.notifications";
    public static final String FILE_DLQ = "troc.notifications.dlq";
    public static final String PREFIXE_CLE = "annonce.publiee.";
    public static final String MOTIF_LIAISON = "annonce.publiee.#";
    /** {@code x-delivery-limit} : nombre de REMISES après la 1re livraison (donc 4 livraisons au total, à confirmer par la mesure du README). */
    public static final int LIMITE_LIVRAISONS = 3;
    public static final String TYPE_MESSAGE = "AnnoncePubliee";
    public static final String CONTENT_TYPE = "application/json";

    private TopologieMessagerie() {
    }

    /** {@code annonce.publiee.<categorie en minuscules>}. */
    public static String cleRoutage(CategorieAnnonce categorie) {
        return PREFIXE_CLE + categorie.enMinuscules();
    }
}
