package fr.pme.troc.securite;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;

/**
 * Validation RÉELLE des jetons, sans simulation : le vrai bean {@code JwtDecoder} de
 * {@link SecuriteConfig} télécharge les clés publiques (JWKS) sur un petit serveur HTTP local
 * (JDK, aucune dépendance ajoutée) qui joue le rôle de Keycloak. Les jetons sont signés dans le
 * test avec une clé RSA générée à la volée.
 */
@SpringBootTest(properties = "troc.bac-a-sable.actif=true")
@AutoConfigureMockMvc
class ValidationJetonTest {

    private static final String EMETTEUR = "http://keycloak.test/realms/pme";
    private static final String AUDIENCE = "troc-service";
    private static final String MOI = "/api/v1/bac-a-sable/moi";

    private static final RSAKey CLE_REALM = genererCle("cle-realm");
    private static final RSAKey CLE_PIRATE = genererCle("cle-pirate");
    private static final HttpServer SERVEUR_JWKS = demarrerServeurJwks();

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registre) {
        registre.add("troc.securite.emetteur", () -> EMETTEUR);
        registre.add("troc.securite.audience", () -> AUDIENCE);
        registre.add("troc.securite.jwk-set-uri",
                () -> "http://127.0.0.1:" + SERVEUR_JWKS.getAddress().getPort() + "/certs");
    }

    @AfterAll
    static void arreterServeur() {
        SERVEUR_JWKS.stop(0);
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void jeton_valide_signe_par_le_realm_200() throws Exception {
        mockMvc.perform(get(MOI).header("Authorization", "Bearer " + jeton(claims().build(), CLE_REALM)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pseudonyme").value("lucie_m"));
    }

    @Test
    void mauvais_emetteur_401() throws Exception {
        String jeton = jeton(claims().issuer("http://autre-keycloak/realms/pme").build(), CLE_REALM);
        attendre401(jeton);
    }

    @Test
    void mauvaise_audience_401() throws Exception {
        String jeton = jeton(claims().audience(List.of("account", "autre-service")).build(), CLE_REALM);
        attendre401(jeton);
    }

    @Test
    void audience_absente_401() throws Exception {
        String jeton = jeton(claims().audience((String) null).build(), CLE_REALM);
        attendre401(jeton);
    }

    @Test
    void jeton_expire_401() throws Exception {
        // Expiré depuis 10 minutes : au-delà de la tolérance d'horloge de 60 s.
        Instant maintenant = Instant.now();
        String jeton = jeton(claims()
                .issueTime(Date.from(maintenant.minusSeconds(900)))
                .expirationTime(Date.from(maintenant.minusSeconds(600)))
                .build(), CLE_REALM);
        attendre401(jeton);
    }

    @Test
    void signature_par_une_cle_inconnue_401() throws Exception {
        attendre401(jeton(claims().build(), CLE_PIRATE));
    }

    @Test
    void algorithme_symetrique_hs256_refuse_401() throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims().build());
        jwt.sign(new MACSigner(new byte[32]));
        attendre401(jwt.serialize());
    }

    @Test
    void jeton_altere_401() throws Exception {
        String jeton = jeton(claims().build(), CLE_REALM);
        String[] parties = jeton.split("\\.");
        String chargeAlteree = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                claims().claim("realm_access", Map.of("roles", List.of("membre", "moderateur", "admin")))
                        .build().toString().getBytes(StandardCharsets.UTF_8));
        attendre401(parties[0] + "." + chargeAlteree + "." + parties[2]);
    }

    private void attendre401(String jeton) throws Exception {
        mockMvc.perform(get(MOI).header("Authorization", "Bearer " + jeton))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.equalTo("Bearer error=\"invalid_token\"")))
                .andExpect(jsonPath("$.status").value(401));
    }

    /** Claims d'un jeton d'accès Keycloak valide pour lucie_m (membre). */
    private static JWTClaimsSet.Builder claims() {
        Instant maintenant = Instant.now();
        return new JWTClaimsSet.Builder()
                .issuer(EMETTEUR)
                .audience(List.of(AUDIENCE, "account"))
                .subject(UUID.randomUUID().toString())
                .issueTime(Date.from(maintenant))
                .expirationTime(Date.from(maintenant.plusSeconds(300)))
                .claim("azp", "troc-tests")
                .claim("typ", "Bearer")
                .claim("preferred_username", "lucie_m")
                .claim("realm_access", Map.of("roles", List.of("membre")));
    }

    private static String jeton(JWTClaimsSet claims, RSAKey cle) throws JOSEException {
        JWSHeader entete = new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(JOSEObjectType.JWT).keyID(cle.getKeyID()).build();
        SignedJWT jwt = new SignedJWT(entete, claims);
        jwt.sign(new RSASSASigner(cle));
        return jwt.serialize();
    }

    private static RSAKey genererCle(String kid) {
        try {
            return new RSAKeyGenerator(2048).keyID(kid).generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Sert la clé PUBLIQUE du realm uniquement, comme /protocol/openid-connect/certs de Keycloak. */
    private static HttpServer demarrerServeurJwks() {
        try {
            HttpServer serveur = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            byte[] jwks = new JWKSet(CLE_REALM.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            serveur.createContext("/certs", echange -> {
                echange.getResponseHeaders().add("Content-Type", "application/json");
                echange.sendResponseHeaders(200, jwks.length);
                try (OutputStream corps = echange.getResponseBody()) {
                    corps.write(jwks);
                }
            });
            serveur.start();
            return serveur;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
