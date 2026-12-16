package fr.pme.troc.notification;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Active la messagerie RabbitMQ seulement si {@code troc.messagerie.actif=true} (défaut : false),
 * pour que le démarrage et les tests sans broker restent possibles.
 *
 * <p>La connexion est celle de Spring Boot ({@code spring.rabbitmq.*}, AMQP 0-9-1) :
 * {@code CachingConnectionFactory} (reconnexion à la demande), {@code RabbitTemplate} (publisher
 * confirms + returns, voir {@code application.yaml}) et conteneur d'écoute de
 * {@code @RabbitListener} (il retente la connexion toutes les 5 s en arrière-plan : le service
 * démarre même sans broker). La topologie n'est jamais déclarée par le code : {@code dynamic=false}
 * supprime le {@code RabbitAdmin}, elle vient de {@code definitions.json}.
 */
@Configuration
@ConditionalOnBooleanProperty(name = "troc.messagerie.actif")
@EnableConfigurationProperties(MessagerieProperties.class)
public class MessagerieConfig {

    @Bean
    CodecAnnoncePubliee codecAnnoncePubliee() {
        return new CodecAnnoncePubliee();
    }
}
