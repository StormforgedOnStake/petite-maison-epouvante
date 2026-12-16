package fr.pme.troc.notification;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sérialisation JSON du contrat {@code AnnoncePubliee}. Mapper dédié et strict (propriétés
 * inconnues refusées, comme {@code additionalProperties: false} du schéma ; dates en ISO 8601),
 * volontairement distinct du mapper de l'API pour que le contrat de messagerie ne bouge pas avec lui.
 */
public class CodecAnnoncePubliee {

    private final JsonMapper mapper = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    public byte[] ecrire(AnnoncePubliee evenement) {
        return mapper.writeValueAsBytes(evenement);
    }

    /** @throws MessageInvalideException JSON illisible, champ manquant/inconnu, valeur hors contrat */
    public AnnoncePubliee lire(byte[] corps) {
        try {
            AnnoncePubliee evenement = mapper.readValue(corps, AnnoncePubliee.class);
            if (evenement == null) {
                throw new MessageInvalideException("corps JSON nul", null);
            }
            return evenement;
        } catch (JacksonException | IllegalArgumentException | NullPointerException e) {
            throw new MessageInvalideException("message non conforme au contrat AnnoncePubliee", e);
        }
    }
}
