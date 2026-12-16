package fr.pme.troc.notification;

/** Le broker n'a pas confirmé la publication (refus, message non routé, délai dépassé). */
public class PublicationEchoueeException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PublicationEchoueeException(String message, Throwable cause) {
        super(message, cause);
    }
}
