package fr.pme.troc.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

/** Traitement de bac à sable : journalise l'identifiant et la catégorie, l'événement ne contient aucune donnée personnelle. */
@Component
@ConditionalOnBooleanProperty(name = "troc.messagerie.actif")
public class JournalisationAnnoncePubliee implements TraitementAnnoncePubliee {

    private static final Logger JOURNAL = LoggerFactory.getLogger(JournalisationAnnoncePubliee.class);

    @Override
    public void traiter(AnnoncePubliee evenement) {
        JOURNAL.info("Notification à créer pour l'annonce {} (categorie={}, type={})",
                evenement.annonceId(), evenement.categorie(), evenement.type());
    }
}
