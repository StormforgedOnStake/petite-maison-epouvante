package fr.pme.troc.notification;

/**
 * Traitement métier d'un événement valide. En bac à sable (T12) : simple journalisation
 * ({@link JournalisationAnnoncePubliee}). T19 le remplacera par la création des notifications
 * (idempotente : contrainte d'unicité (membre, annonce), ADR-0012).
 */
@FunctionalInterface
public interface TraitementAnnoncePubliee {

    void traiter(AnnoncePubliee evenement);
}
