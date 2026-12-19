package tn.unishop.notification.evenement;

import jakarta.jms.ConnectionFactory;
import org.springframework.boot.autoconfigure.jms.DefaultJmsListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.config.DefaultJmsListenerContainerFactory;

/**
 * Abonnements aux topics en mode « durable partagé » (JMS 2.0) : si ce service est arrêté,
 * le broker conserve les événements et les livre au redémarrage ; si plusieurs instances du
 * service tournent, chaque événement n'est traité que par UNE d'entre elles.
 */
@Configuration
public class ConfigurationJms {

    @Bean
    public DefaultJmsListenerContainerFactory abonnementDurable(ConnectionFactory connectionFactory,
                                                                DefaultJmsListenerContainerFactoryConfigurer configurer) {
        DefaultJmsListenerContainerFactory factory = new DefaultJmsListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setPubSubDomain(true);
        factory.setSubscriptionDurable(true);
        factory.setSubscriptionShared(true);
        return factory;
    }
}
