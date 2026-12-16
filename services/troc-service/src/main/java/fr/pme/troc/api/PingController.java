package fr.pme.troc.api;

import java.time.Clock;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint de fumée du sprint 0 : prouve que le service, la CI et le déploiement
 * fonctionnent de bout en bout avant l'arrivée des user stories.
 */
@RestController
@RequestMapping("/api/v1")
public class PingController {

    private final String serviceName;
    private final Clock clock;

    public PingController(@Value("${spring.application.name}") String serviceName, Clock clock) {
        this.serviceName = serviceName;
        this.clock = clock;
    }

    @GetMapping("/ping")
    public PingResponse ping() {
        return new PingResponse(serviceName, "ok", Instant.now(clock));
    }

    public record PingResponse(String service, String status, Instant timestamp) {
    }
}
