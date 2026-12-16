package fr.pme.troc.notification;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Événement « une annonce vient d'être publiée » (contrat :
 * {@code docs/api/evenements/annonce-publiee.schema.json}).
 *
 * <p>Minimisation RGPD (L5 §6) : aucune donnée personnelle ni texte libre (ni titre, ni auteur).
 * Le consommateur relit titre et auteur en base à partir de {@code annonceId}. Les contraintes du
 * schéma sont contrôlées à la construction : un événement invalide ne peut ni être publié, ni être lu.
 *
 * @param evenementId identifiant unique de l'événement (repris dans {@code message_id})
 * @param annonceId   annonce publiée
 * @param categorie   catégorie de l'annonce
 * @param type        échange ou don
 * @param publieeLe   date de publication, UTC
 */
public record AnnoncePubliee(
        UUID evenementId,
        UUID annonceId,
        CategorieAnnonce categorie,
        TypeAnnonce type,
        Instant publieeLe) {

    public AnnoncePubliee {
        Objects.requireNonNull(evenementId, "evenementId obligatoire");
        Objects.requireNonNull(annonceId, "annonceId obligatoire");
        Objects.requireNonNull(categorie, "categorie obligatoire");
        Objects.requireNonNull(type, "type obligatoire");
        Objects.requireNonNull(publieeLe, "publieeLe obligatoire");
    }
}
