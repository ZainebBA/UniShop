package tn.unishop.catalogue;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Microservice CATALOGUE (port 8101) — contexte borné « Catalogue et stock ».
 * Propriétaire unique des données produits et stock (base H2 dédiée).
 */
@SpringBootApplication
public class CatalogueApplication {
    public static void main(String[] args) {
        SpringApplication.run(CatalogueApplication.class, args);
    }
}
