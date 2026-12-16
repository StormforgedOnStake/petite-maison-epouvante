package fr.pme.troc.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * TEST D'INTÉGRATION MANUEL contre un vrai RabbitMQ (non exécuté par défaut : il faut
 * {@code TROC_TEST_BROKER_ACTIF=true}, plus {@code SPRING_RABBITMQ_HOST/USERNAME/PASSWORD} du compte
 * {@code troc}). Prérequis : broker démarré avec definitions.json, AUCUN autre consommateur sur
 * {@code troc.notifications}. Lancement : voir {@code infra/k8s/bacs-a-sable/rabbitmq/README.md}.
 *
 * <p>Client AMQP 0-9-1 (Spring AMQP). Prouve la limite de livraisons : un traitement qui échoue
 * toujours fait un nack avec remise ; la file quorum compte chaque remise, donc chaque message est
 * reçu 1 + 3 fois ({@code x-delivery-limit = 3}), puis le broker l'envoie en DLQ.
 */
@EnabledIfEnvironmentVariable(named = "TROC_TEST_BROKER_ACTIF", matches = "true")
@SpringBootTest(properties = "troc.messagerie.actif=true")
class BrokerReelManuelTest {

    static final AtomicInteger APPELS = new AtomicInteger();

    @TestConfiguration
    static class TraitementEnEchec {
        @Bean
        @Primary
        TraitementAnnoncePubliee traitementQuiEchoue() {
            return evenement -> {
                APPELS.incrementAndGet();
                throw new IllegalStateException("echec simulé");
            };
        }
    }

    @Autowired
    private PublicateurAnnoncePubliee publicateur;

    @Test
    void un_traitement_toujours_en_echec_recoit_chaque_message_1_plus_3_fois_puis_dlq() throws InterruptedException {
        // 12 messages > prefetch (10) : prouve que le consommateur continue à être alimenté après des échecs.
        int messages = 12;
        for (int i = 0; i < messages; i++) {
            publicateur.publier(new AnnoncePubliee(UUID.randomUUID(), UUID.randomUUID(), CategorieAnnonce.AUTRE,
                    TypeAnnonce.DON, Instant.now()));
        }

        // x-delivery-limit = 3 : 1re livraison + 3 remises = 4 livraisons par message, puis dead-letter.
        int attendu = messages * (1 + TopologieMessagerie.LIMITE_LIVRAISONS);
        await().atMost(Duration.ofSeconds(30)).until(() -> APPELS.get() >= attendu);
        Thread.sleep(3000); // laisse une éventuelle livraison en trop se produire
        assertThat(APPELS.get()).isEqualTo(attendu);
    }
}
