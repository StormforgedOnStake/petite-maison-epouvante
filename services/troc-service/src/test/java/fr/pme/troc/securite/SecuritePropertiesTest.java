package fr.pme.troc.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class SecuritePropertiesTest {

    @Test
    void jwks_deduit_de_l_emetteur_si_absent() {
        var p = new SecuriteProperties("http://localhost:8180/realms/pme", "troc-service", "");
        assertThat(p.jwkSetUriEffective()).isEqualTo("http://localhost:8180/realms/pme/protocol/openid-connect/certs");
    }

    @Test
    void jwks_explicite_prioritaire() {
        var p = new SecuriteProperties("https://auth.pme.localhost/realms/pme", "troc-service",
                "http://keycloak.pme-app.svc.cluster.local:8080/realms/pme/protocol/openid-connect/certs");
        assertThat(p.jwkSetUriEffective()).startsWith("http://keycloak.pme-app.svc.cluster.local");
    }

    @Test
    void emetteur_et_audience_obligatoires() {
        assertThatIllegalArgumentException().isThrownBy(() -> new SecuriteProperties(" ", "troc-service", null));
        assertThatIllegalArgumentException().isThrownBy(() -> new SecuriteProperties("http://x", "", null));
    }
}
