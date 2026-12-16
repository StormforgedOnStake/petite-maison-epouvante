package fr.pme.troc.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Le JSON produit et lu par {@link CodecAnnoncePubliee} respecte le schéma versionné dans docs/. */
class ContratAnnoncePublieeTest {

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final CodecAnnoncePubliee codec = new CodecAnnoncePubliee();
    private ValidateurSchemaJson schema;

    @BeforeEach
    void chargerSchema() throws IOException {
        schema = ValidateurSchemaJson.annoncePubliee(mapper);
    }

    private static AnnoncePubliee exemple(CategorieAnnonce categorie) {
        return new AnnoncePubliee(UUID.randomUUID(), UUID.randomUUID(), categorie, TypeAnnonce.ECHANGE,
                Instant.parse("2027-03-01T10:20:00Z"));
    }

    @ParameterizedTest
    @EnumSource(CategorieAnnonce.class)
    void le_json_produit_est_conforme_au_schema_pour_chaque_categorie(CategorieAnnonce categorie) {
        JsonNode json = mapper.readTree(codec.ecrire(exemple(categorie)));

        assertThat(schema.valider(json)).isEmpty();
        assertThat(json.get("categorie").asString()).isEqualTo(categorie.name());
    }

    @Test
    void le_json_produit_a_exactement_les_champs_du_contrat_et_une_date_iso() {
        JsonNode json = mapper.readTree(codec.ecrire(exemple(CategorieAnnonce.FIGURINES)));

        assertThat(json.propertyNames()).containsExactlyInAnyOrder("evenementId", "annonceId", "categorie", "type",
                "publieeLe");
        assertThat(json.get("publieeLe").asString()).isEqualTo("2027-03-01T10:20:00Z");
    }

    @Test
    void l_exemple_du_schema_est_lu_par_le_codec() {
        JsonNode exemple = schema.schema().get("examples").get(0);

        assertThat(schema.valider(exemple)).isEmpty();
        AnnoncePubliee lu = codec.lire(mapper.writeValueAsBytes(exemple));
        assertThat(lu.categorie()).isEqualTo(CategorieAnnonce.FIGURINES);
        assertThat(lu.publieeLe()).isEqualTo(Instant.parse("2027-03-01T10:20:00Z"));
    }

    @Test
    void ecriture_puis_lecture_redonnent_l_evenement() {
        AnnoncePubliee evenement = exemple(CategorieAnnonce.BD);

        assertThat(codec.lire(codec.ecrire(evenement))).isEqualTo(evenement);
    }

    @Test
    void les_enumerations_du_code_sont_celles_du_schema() {
        JsonNode proprietes = schema.schema().get("properties");

        assertThat(proprietes.get("categorie").get("enum").valueStream().map(JsonNode::asString))
                .containsExactly(java.util.Arrays.stream(CategorieAnnonce.values()).map(Enum::name).toArray(String[]::new));
        assertThat(proprietes.get("type").get("enum").valueStream().map(JsonNode::asString))
                .containsExactly(java.util.Arrays.stream(TypeAnnonce.values()).map(Enum::name).toArray(String[]::new));
    }

    @Test
    void le_validateur_detecte_bien_les_violations() {
        ObjectNode json = (ObjectNode) mapper.readTree(codec.ecrire(exemple(CategorieAnnonce.JEUX)));
        json.put("categorie", "VELOS");
        json.put("titre", "Figurine Chucky");
        json.put("auteurId", "6c1f0b8e");
        json.put("annonceId", "pas-un-uuid");
        json.put("extra", "x");
        json.remove("publieeLe");

        // catégorie, annonceId, extra, titre et auteurId interdits, publieeLe manquant
        assertThat(schema.valider(json)).hasSize(6);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "pas du json",
            "{}",
            "[]",
            "null",
            // titre et auteurId : données personnelles interdites par le contrat
            "{\"evenementId\":\"b6a1d2e4-5c3f-4a8e-9d7b-1e2f3a4b5c6d\",\"annonceId\":\"3f0c9a52-7a1e-4d4b-9b7e-2f5f1c1d8a10\","
                    + "\"categorie\":\"JEUX\",\"type\":\"DON\",\"titre\":\"Titre ok\",\"auteurId\":\"u\",\"publieeLe\":\"2027-03-01T10:20:00Z\"}",
            // catégorie inconnue
            "{\"evenementId\":\"b6a1d2e4-5c3f-4a8e-9d7b-1e2f3a4b5c6d\",\"annonceId\":\"3f0c9a52-7a1e-4d4b-9b7e-2f5f1c1d8a10\","
                    + "\"categorie\":\"VELOS\",\"type\":\"DON\",\"publieeLe\":\"2027-03-01T10:20:00Z\"}",
            // propriété non prévue (additionalProperties: false)
            "{\"evenementId\":\"b6a1d2e4-5c3f-4a8e-9d7b-1e2f3a4b5c6d\",\"annonceId\":\"3f0c9a52-7a1e-4d4b-9b7e-2f5f1c1d8a10\","
                    + "\"categorie\":\"JEUX\",\"type\":\"DON\",\"publieeLe\":\"2027-03-01T10:20:00Z\",\"email\":\"a@b.fr\"}",
            // date illisible
            "{\"evenementId\":\"b6a1d2e4-5c3f-4a8e-9d7b-1e2f3a4b5c6d\",\"annonceId\":\"3f0c9a52-7a1e-4d4b-9b7e-2f5f1c1d8a10\","
                    + "\"categorie\":\"JEUX\",\"type\":\"DON\",\"publieeLe\":\"demain\"}"
    })
    void un_message_hors_contrat_est_refuse_a_la_lecture(String corps) {
        assertThatThrownBy(() -> codec.lire(corps.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                .isInstanceOf(MessageInvalideException.class);
    }

    @Test
    void un_evenement_hors_contrat_ne_peut_pas_etre_construit() {
        UUID id = UUID.randomUUID();
        Instant maintenant = Instant.now();

        assertThatThrownBy(() -> new AnnoncePubliee(null, id, CategorieAnnonce.BD, TypeAnnonce.DON, maintenant))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AnnoncePubliee(id, id, CategorieAnnonce.BD, TypeAnnonce.DON, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void l_evenement_ne_porte_aucune_donnee_personnelle() {
        assertThat(java.util.Arrays.stream(AnnoncePubliee.class.getRecordComponents()).map(c -> c.getName()))
                .containsExactly("evenementId", "annonceId", "categorie", "type", "publieeLe");
    }
}
