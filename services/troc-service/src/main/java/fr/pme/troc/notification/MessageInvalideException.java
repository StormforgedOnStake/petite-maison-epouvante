package fr.pme.troc.notification;

/** Le contenu d'un message reçu ne respecte pas le contrat {@code AnnoncePubliee}. */
public class MessageInvalideException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public MessageInvalideException(String message, Throwable cause) {
        super(message, cause);
    }
}
