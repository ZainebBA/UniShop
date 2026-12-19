package tn.unishop.orchestrateur.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.unishop.orchestrateur.client.HttpPartenairesApi;
import tn.unishop.orchestrateur.client.HttpUniShopApi;
import tn.unishop.orchestrateur.client.JsonHttpClient;
import tn.unishop.orchestrateur.client.PartenairesApi;
import tn.unishop.orchestrateur.client.UniShopApi;

import java.time.Duration;

/** Déclare les clients des services Web à partir des adresses configurées (registre de services minimal). */
@Configuration
public class ClientsConfig {

    @Bean
    public UniShopApi uniShopApi(OrchestrateurProperties props) {
        return new HttpUniShopApi(new JsonHttpClient("API UniShop", props.unishopApiUrl(), timeout(props)));
    }

    @Bean
    public PartenairesApi partenairesApi(OrchestrateurProperties props) {
        String url = props.partenairesUrl();
        return new HttpPartenairesApi(
                new JsonHttpClient("Service Paiement", url, timeout(props)),
                new JsonHttpClient("Service Livraison", url, timeout(props)),
                new JsonHttpClient("Service Notification", url, timeout(props)));
    }

    private static Duration timeout(OrchestrateurProperties props) {
        return Duration.ofSeconds(props.timeoutSecondes() > 0 ? props.timeoutSecondes() : 10);
    }
}
