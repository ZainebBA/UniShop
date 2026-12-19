package tn.unishop.commande.integration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tn.unishop.commande.web.CorrelationFilter;

import java.time.Duration;

/**
 * Clients REST vers les autres microservices. Les adresses viennent de la configuration
 * (services.*.url) : découverte statique, suffisante sans orchestrateur de conteneurs.
 * Délais courts : un service lent ne doit pas bloquer les threads du service Commande.
 */
@Configuration
public class ConfigurationClientsRest {

    /** Propage l'identifiant de corrélation et fixe des délais sur tous les RestClient. */
    @Bean
    public RestClientCustomizer correlationEtDelais(@Value("${services.delai-connexion-ms:2000}") long connexion,
                                                    @Value("${services.delai-lecture-ms:5000}") long lecture) {
        return builder -> {
            SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
            fabrique.setConnectTimeout(Duration.ofMillis(connexion));
            fabrique.setReadTimeout(Duration.ofMillis(lecture));
            builder.requestFactory(fabrique)
                   .requestInterceptor((requete, corps, execution) -> {
                       requete.getHeaders().set(CorrelationFilter.ENTETE, CorrelationFilter.courant());
                       return execution.execute(requete, corps);
                   });
        };
    }

    @Bean
    public RestClient catalogueRestClient(RestClient.Builder builder, @Value("${services.catalogue.url}") String url) {
        return builder.clone().baseUrl(url).build();
    }

    @Bean
    public RestClient clientRestClient(RestClient.Builder builder, @Value("${services.client.url}") String url) {
        return builder.clone().baseUrl(url).build();
    }
}
