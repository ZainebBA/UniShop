package tn.unishop.bus;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jms.artemis.ArtemisConfigurationCustomizer;
import org.springframework.context.annotation.Bean;

/**
 * Bus d'événements de UniShop : un broker ActiveMQ Artemis EMBARQUÉ dans une application Spring Boot.
 * Il évite d'installer RabbitMQ ou Docker pour la démonstration, tout en offrant un vrai broker
 * (topics, abonnements durables, persistance des messages sur disque).
 * <ul>
 *   <li>Messagerie : tcp://localhost:61616 (protocole Artemis/JMS)</li>
 *   <li>Santé : http://localhost:8090/actuator/health</li>
 * </ul>
 * Les microservices métier n'en dépendent qu'à travers l'URL du broker (spring.artemis.broker-url).
 */
@SpringBootApplication
public class BusEvenementsApplication {

    public static void main(String[] args) {
        SpringApplication.run(BusEvenementsApplication.class, args);
    }

    /** Ouvre un accepteur TCP pour que les autres processus puissent se connecter au broker embarqué. */
    @Bean
    public ArtemisConfigurationCustomizer accepteurTcp(@Value("${bus.port-tcp:61616}") int port) {
        return configuration -> {
            try {
                configuration.addAcceptorConfiguration("tcp", "tcp://0.0.0.0:" + port);
            } catch (Exception e) {
                throw new IllegalStateException("Impossible d'ouvrir le port " + port + " du broker", e);
            }
        };
    }
}
