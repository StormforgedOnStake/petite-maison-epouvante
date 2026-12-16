package fr.pme.troc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Point d'entrée du service « espace de troc » de La Petite Maison de l'Épouvante.
 */
@SpringBootApplication
public class TrocServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TrocServiceApplication.class, args);
    }
}
