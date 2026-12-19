package tn.unishop.partenaires;

import com.sun.net.httpserver.HttpServer;
import tn.unishop.partenaires.http.Echange;
import tn.unishop.partenaires.http.Ressource;
import tn.unishop.partenaires.livraison.CallbackClient;
import tn.unishop.partenaires.livraison.LivraisonRessource;
import tn.unishop.partenaires.livraison.LivraisonService;
import tn.unishop.partenaires.notification.NotificationRessource;
import tn.unishop.partenaires.notification.NotificationService;
import tn.unishop.partenaires.paiement.PaiementRessource;
import tn.unishop.partenaires.paiement.PaiementService;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Démarre les trois services partenaires sur un même port (8082 par défaut).
 * Configuration (propriété JVM ou variable d'environnement) :
 *   PORT / -Dport                                      (8082)
 *   LIVRAISON_DELAI_SECONDES / -Dlivraison.delai.secondes   (30 ; -1 = confirmation manuelle uniquement)
 */
public final class ServicesPartenairesApplication {
    private final HttpServer serveur;
    private final LivraisonService livraisons;
    private final ExecutorService executeur = Executors.newFixedThreadPool(8);

    public ServicesPartenairesApplication(int port, Duration delaiLivraison, Duration delaiEntreRappels) throws IOException {
        livraisons = new LivraisonService(new CallbackClient(), delaiLivraison, delaiEntreRappels);
        serveur = HttpServer.create(new InetSocketAddress(port), 0);
        serveur.createContext("/paiements", new PaiementRessource(new PaiementService()));
        serveur.createContext("/livraisons", new LivraisonRessource(livraisons));
        serveur.createContext("/notifications", new NotificationRessource(new NotificationService()));
        serveur.createContext("/health", new Ressource() {
            @Override protected void traiter(Echange e) throws IOException {
                e.repondre(200, Map.of("status", "UP", "services", new String[] {"paiement", "livraison", "notification"}));
            }
        });
        serveur.setExecutor(executeur);
    }

    public ServicesPartenairesApplication demarrer() {
        serveur.start();
        return this;
    }

    public int port() { return serveur.getAddress().getPort(); }

    public void arreter() {
        serveur.stop(0);
        executeur.shutdownNow();
        livraisons.arreter();
    }

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(config("port", "PORT", "8082"));
        long delai = Long.parseLong(config("livraison.delai.secondes", "LIVRAISON_DELAI_SECONDES", "30"));
        ServicesPartenairesApplication app = new ServicesPartenairesApplication(port,
                Duration.ofSeconds(delai), Duration.ofSeconds(10)).demarrer();
        System.out.println("Services partenaires démarrés sur http://localhost:" + app.port()
                + "  (/paiements, /livraisons, /notifications, /health) — confirmation de livraison après "
                + (delai < 0 ? "appel manuel" : delai + " s"));
    }

    private static String config(String propriete, String env, String defaut) {
        String v = System.getProperty(propriete);
        if (v == null) v = System.getenv(env);
        return v == null ? defaut : v;
    }
}
