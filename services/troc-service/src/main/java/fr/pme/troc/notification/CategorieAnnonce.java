package fr.pme.troc.notification;

import java.util.Locale;

/** Catégories d'annonce, identiques à l'énumération du schéma {@code annonce-publiee.schema.json}. */
public enum CategorieAnnonce {
    FIGURINES, BD, FILMS, JEUX, AFFICHES, AUTRE;

    /** Forme minuscule utilisée dans la clé de routage ({@code figurines}). */
    public String enMinuscules() {
        return name().toLowerCase(Locale.ROOT);
    }
}
