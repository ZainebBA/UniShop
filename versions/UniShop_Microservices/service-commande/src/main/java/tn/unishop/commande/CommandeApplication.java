package tn.unishop.commande;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Microservice COMMANDES (port 8103) — contexte borné « Commandes ».
 * Coordonne la création d'une commande (saga) avec les services Client et Catalogue,
 * et publie les événements de commande via une boîte d'envoi transactionnelle (outbox).
 */
@SpringBootApplication
@EnableScheduling
public class CommandeApplication {
    public static void main(String[] args) {
        SpringApplication.run(CommandeApplication.class, args);
    }
}
