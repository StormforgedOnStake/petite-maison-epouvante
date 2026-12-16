package fr.pme.troc.notification;

import java.net.URI;
import java.time.Clock;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * ROUTE DE BAC À SABLE T12 : HORS CONTRAT D'API, À RETIRER EN T17/T19 (la publication réelle
 * viendra de la modération, via l'outbox). Déclenche la publication d'un événement de test.
 * Exige {@code TROC_MESSAGERIE_ACTIF=true} ET {@code TROC_BAC_A_SABLE_ACTIF=true}, rôle moderateur
 * (contrôlé dès la chaîne de filtres : 401, puis 403, puis 400).
 */
@RestController
@RequestMapping("/api/v1/bac-a-sable")
@ConditionalOnBooleanProperty(name = { "troc.messagerie.actif", "troc.bac-a-sable.actif" })
public class BacASableNotificationController {

    private static final Logger JOURNAL = LoggerFactory.getLogger(BacASableNotificationController.class);

    private final PublicateurAnnoncePubliee publicateur;
    private final Clock horloge;

    public BacASableNotificationController(PublicateurAnnoncePubliee publicateur, Clock horloge) {
        this.publicateur = publicateur;
        this.horloge = horloge;
    }

    @PostMapping("/annonce-publiee")
    @PreAuthorize("hasRole('moderateur')")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Publication publier(@Valid @RequestBody DemandePublication demande) {
        AnnoncePubliee evenement = new AnnoncePubliee(UUID.randomUUID(), UUID.randomUUID(), demande.categorie(),
                demande.type(), horloge.instant());
        String cle = publicateur.publier(evenement);
        return new Publication(evenement.evenementId(), evenement.annonceId(), cle);
    }

    /** Le broker n'a pas confirmé : 503 (et non 500), l'appelant peut réessayer. */
    @ExceptionHandler(PublicationEchoueeException.class)
    public ResponseEntity<ProblemDetail> publicationEchouee(PublicationEchoueeException e) {
        JOURNAL.warn("Publication non confirmée : {} (cause : {})", e.getMessage(),
                e.getCause() == null ? "-" : e.getCause().getClass().getSimpleName());
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "La messagerie n'a pas confirmé la publication.");
        probleme.setType(URI.create("https://troc.petitemaisonepouvante.com/erreurs/messagerie-indisponible"));
        probleme.setTitle("Messagerie indisponible");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON).body(probleme);
    }

    public record DemandePublication(
            @NotNull CategorieAnnonce categorie,
            @NotNull TypeAnnonce type) {
    }

    public record Publication(UUID evenementId, UUID annonceId, String cleRoutage) {
    }
}
