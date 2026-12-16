package fr.pme.troc.notification;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Validateur JSON Schema minimal (aucune dépendance ajoutée) : il lit le VRAI fichier
 * {@code docs/api/evenements/annonce-publiee.schema.json} et applique les mots-clés qu'il
 * utilise : type, required, additionalProperties, properties, enum, minLength, maxLength,
 * format (uuid, date-time). Un mot-clé inconnu fait échouer le test : si le schéma évolue avec
 * un mot-clé non géré, il faut compléter ce validateur plutôt que laisser passer sans contrôle.
 */
final class ValidateurSchemaJson {

    private static final List<String> MOTS_CLES_CONNUS = List.of("$schema", "$id", "title", "description", "type",
            "additionalProperties", "required", "properties", "examples", "format", "enum", "minLength", "maxLength");

    static final Path CHEMIN_SCHEMA = Path.of("..", "..", "docs", "api", "evenements", "annonce-publiee.schema.json");

    private final JsonNode schema;

    ValidateurSchemaJson(JsonNode schema) {
        this.schema = schema;
    }

    static ValidateurSchemaJson annoncePubliee(JsonMapper mapper) throws IOException {
        return new ValidateurSchemaJson(mapper.readTree(Files.readString(CHEMIN_SCHEMA)));
    }

    JsonNode schema() {
        return schema;
    }

    /** @return la liste des violations (vide si le document est conforme) */
    List<String> valider(JsonNode document) {
        List<String> erreurs = new ArrayList<>();
        valider(schema, document, "$", erreurs);
        return erreurs;
    }

    private void valider(JsonNode regle, JsonNode valeur, String chemin, List<String> erreurs) {
        regle.propertyNames().forEach(mot -> {
            if (!MOTS_CLES_CONNUS.contains(mot)) {
                throw new IllegalStateException("mot-clé de schéma non géré par le validateur de test : " + mot);
            }
        });
        String type = regle.path("type").asString("");
        if ("object".equals(type)) {
            if (!valeur.isObject()) {
                erreurs.add(chemin + " : objet attendu");
                return;
            }
            regle.path("required").forEach(r -> {
                if (!valeur.has(r.asString())) {
                    erreurs.add(chemin + "." + r.asString() + " : obligatoire");
                }
            });
            JsonNode proprietes = regle.path("properties");
            valeur.propertyNames().forEach(nom -> {
                if (proprietes.has(nom)) {
                    valider(proprietes.get(nom), valeur.get(nom), chemin + "." + nom, erreurs);
                } else if (regle.path("additionalProperties").isBoolean()
                        && !regle.path("additionalProperties").asBoolean()) {
                    erreurs.add(chemin + "." + nom + " : propriété non autorisée");
                }
            });
        } else if ("string".equals(type)) {
            if (!valeur.isString()) {
                erreurs.add(chemin + " : chaîne attendue");
                return;
            }
            String texte = valeur.asString();
            if (regle.has("minLength") && texte.length() < regle.get("minLength").asInt()) {
                erreurs.add(chemin + " : trop court");
            }
            if (regle.has("maxLength") && texte.length() > regle.get("maxLength").asInt()) {
                erreurs.add(chemin + " : trop long");
            }
            if (regle.has("enum")) {
                boolean present = false;
                for (JsonNode autorise : regle.get("enum")) {
                    present |= autorise.asString().equals(texte);
                }
                if (!present) {
                    erreurs.add(chemin + " : valeur hors énumération (" + texte + ")");
                }
            }
            if (regle.has("format")) {
                verifierFormat(regle.get("format").asString(), texte, chemin, erreurs);
            }
        } else {
            throw new IllegalStateException("type de schéma non géré par le validateur de test : " + type);
        }
    }

    private static void verifierFormat(String format, String texte, String chemin, List<String> erreurs) {
        try {
            switch (format) {
                case "uuid" -> {
                    // Forme canonique 8-4-4-4-12 imposée (UUID.fromString est plus laxiste).
                    if (!texte.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")) {
                        erreurs.add(chemin + " : UUID mal formé");
                    }
                }
                case "date-time" -> OffsetDateTime.parse(texte);
                default -> throw new IllegalStateException("format non géré par le validateur de test : " + format);
            }
        } catch (java.time.format.DateTimeParseException e) {
            erreurs.add(chemin + " : format " + format + " invalide (" + texte + ")");
        }
    }
}
