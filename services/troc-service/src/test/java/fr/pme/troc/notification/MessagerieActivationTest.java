package fr.pme.troc.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

/** Par défaut (troc.messagerie.actif=false) : aucun bean de messagerie, aucune connexion au broker. */
@SpringBootTest
class MessagerieActivationTest {

    @Autowired
    private ApplicationContext contexte;

    @Test
    void sans_activation_aucun_bean_de_messagerie() {
        assertThat(contexte.getBeanNamesForType(PublicateurAnnoncePubliee.class)).isEmpty();
        assertThat(contexte.getBeanNamesForType(ConsommateurAnnoncePubliee.class)).isEmpty();
        assertThat(contexte.getBeanNamesForType(CodecAnnoncePubliee.class)).isEmpty();
        assertThat(contexte.getBeanNamesForType(BacASableNotificationController.class)).isEmpty();
        assertThat(contexte.getBeanNamesForType(MessagerieProperties.class)).isEmpty();
        // Topologie = definitions.json : aucun RabbitAdmin ne doit pouvoir déclarer quoi que ce soit.
        assertThat(contexte.getBeanNamesForType(org.springframework.amqp.core.AmqpAdmin.class)).isEmpty();
    }
}
