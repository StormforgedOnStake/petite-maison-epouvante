package fr.pme.troc.notification;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Propriétés {@code troc.messagerie.*}. La connexion elle-même est {@code spring.rabbitmq.*}
 * (variables {@code SPRING_RABBITMQ_HOST}, {@code _PORT}, {@code _USERNAME}, {@code _PASSWORD},
 * {@code _VIRTUAL_HOST}).
 *
 * @param delaiConfirmation attente maximale de la confirmation (« publisher confirm ») du broker
 *                          lors d'une publication
 */
@ConfigurationProperties("troc.messagerie")
public record MessagerieProperties(@DefaultValue("5s") Duration delaiConfirmation) {
}
