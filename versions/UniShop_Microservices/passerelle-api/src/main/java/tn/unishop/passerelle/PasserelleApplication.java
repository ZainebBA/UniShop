package tn.unishop.passerelle;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Passerelle d'API (port 8080) : POINT D'ENTRÉE UNIQUE des clients.
 * Elle route /api/... vers le bon microservice, masque les API internes, ajoute
 * l'identifiant de corrélation, agrège l'état de santé et sert l'interface web.
 * Écrite avec Spring Boot seul (rôle tenu par Spring Cloud Gateway dans une pile Spring Cloud).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class PasserelleApplication {
    public static void main(String[] args) {
        SpringApplication.run(PasserelleApplication.class, args);
    }
}
