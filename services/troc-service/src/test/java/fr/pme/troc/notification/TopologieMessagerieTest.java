package fr.pme.troc.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class TopologieMessagerieTest {

    @ParameterizedTest
    @CsvSource({
            "FIGURINES,annonce.publiee.figurines",
            "BD,annonce.publiee.bd",
            "FILMS,annonce.publiee.films",
            "JEUX,annonce.publiee.jeux",
            "AFFICHES,annonce.publiee.affiches",
            "AUTRE,annonce.publiee.autre"
    })
    void la_cle_de_routage_porte_la_categorie_en_minuscules(CategorieAnnonce categorie, String attendue) {
        assertThat(TopologieMessagerie.cleRoutage(categorie)).isEqualTo(attendue);
    }

    @Test
    void toute_cle_est_couverte_par_la_liaison_de_la_file() {
        // « annonce.publiee.# » : préfixe commun à toutes les clés.
        for (CategorieAnnonce c : CategorieAnnonce.values()) {
            assertThat(TopologieMessagerie.cleRoutage(c))
                    .startsWith(TopologieMessagerie.MOTIF_LIAISON.replace("#", ""));
        }
    }

    /** Les constantes du code doivent rester identiques à la topologie réellement déployée. */
    @Test
    void les_noms_correspondent_a_definitions_json() throws IOException {
        Path fichier = Path.of("..", "..", "infra", "k8s", "bacs-a-sable", "rabbitmq", "config", "definitions.json");
        JsonNode definitions = JsonMapper.builder().build().readTree(Files.readString(fichier));

        assertThat(definitions.get("vhosts").get(0).get("name").asString()).isEqualTo(TopologieMessagerie.VHOST);
        assertThat(noms(definitions.get("exchanges"))).containsExactlyInAnyOrder(TopologieMessagerie.EXCHANGE,
                TopologieMessagerie.EXCHANGE_DLX);
        assertThat(noms(definitions.get("queues"))).containsExactlyInAnyOrder(TopologieMessagerie.FILE_NOTIFICATIONS,
                TopologieMessagerie.FILE_DLQ);
        JsonNode file = definitions.get("queues").valueStream()
                .filter(q -> TopologieMessagerie.FILE_NOTIFICATIONS.equals(q.get("name").asString()))
                .findFirst().orElseThrow();
        assertThat(file.get("arguments").get("x-queue-type").asString()).isEqualTo("quorum");
        assertThat(file.get("arguments").get("x-dead-letter-exchange").asString()).isEqualTo(TopologieMessagerie.EXCHANGE_DLX);
        assertThat(file.get("arguments").get("x-delivery-limit").asInt()).isEqualTo(TopologieMessagerie.LIMITE_LIVRAISONS);
        assertThat(definitions.get("bindings").valueStream().map(b -> b.get("routing_key").asString()))
                .contains(TopologieMessagerie.MOTIF_LIAISON);
        assertThat(definitions.has("users")).as("aucun utilisateur ni hash de mot de passe versionné").isFalse();
    }

    private static java.util.List<String> noms(JsonNode tableau) {
        return tableau.valueStream().map(n -> n.get("name").asString()).toList();
    }
}
