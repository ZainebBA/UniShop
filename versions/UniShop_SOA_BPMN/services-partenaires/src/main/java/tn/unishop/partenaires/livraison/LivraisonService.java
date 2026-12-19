package tn.unishop.partenaires.livraison;

import tn.unishop.partenaires.http.HttpErreur;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

/**
 * Simulateur de transporteur. La livraison est confirmée automatiquement après un délai
 * (30 s par défaut), puis l'appelant est prévenu de façon ASYNCHRONE via son URL de rappel
 * (3 tentatives espacées de 10 s si l'appelant ne répond pas 2xx).
 */
public class LivraisonService {
    private static final Logger LOG = Logger.getLogger(LivraisonService.class.getName());
    private static final int TENTATIVES = 3;

    private final Map<String, Livraison> livraisons = new ConcurrentHashMap<>();
    private final AtomicInteger sequence = new AtomicInteger(5000);
    private final ScheduledExecutorService planificateur = Executors.newScheduledThreadPool(2);
    private final CallbackClient callback;
    private final Duration delaiConfirmation;
    private final Duration delaiEntreTentatives;

    public LivraisonService(CallbackClient callback, Duration delaiConfirmation, Duration delaiEntreTentatives) {
        this.callback = callback;
        this.delaiConfirmation = delaiConfirmation;
        this.delaiEntreTentatives = delaiEntreTentatives;
    }

    public Livraison planifier(DemandeLivraison d) {
        if (d == null || d.commandeId() == null) throw new HttpErreur(400, "commandeId est obligatoire.");
        if (d.adresse() == null || d.adresse().isBlank()) throw new HttpErreur(400, "L'adresse de livraison est obligatoire.");
        String numero = "TRK-" + sequence.incrementAndGet();
        Livraison l = new Livraison(numero, d.commandeId(), d.client(), d.adresse().trim(), "UniExpress",
                "PLANIFIEE", LocalDate.now().plusDays(3), d.callbackUrl(),
                d.callbackUrl() == null ? "SANS_RAPPEL" : "EN_ATTENTE", Instant.now());
        livraisons.put(numero, l);
        if (!delaiConfirmation.isNegative()) {
            planificateur.schedule(() -> confirmer(numero), delaiConfirmation.toMillis(), TimeUnit.MILLISECONDS);
        }
        return l;
    }

    /** Confirme la livraison (automatiquement après le délai, ou manuellement pour la démonstration). */
    public Livraison confirmer(String numero) {
        Livraison l = trouver(numero);
        if ("LIVREE".equals(l.statut())) return l;
        Livraison livree = l.avec("LIVREE", l.etatRappel());
        livraisons.put(numero, livree);
        if (livree.callbackUrl() != null) rappeler(numero, 1);
        return livree;
    }

    private void rappeler(String numero, int tentative) {
        Livraison l = livraisons.get(numero);
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("commandeId", l.commandeId());
        message.put("numeroSuivi", l.numeroSuivi());
        message.put("dateLivraison", LocalDate.now().toString());
        int code = callback.envoyer(l.callbackUrl(), message);
        if (code >= 200 && code < 300) {
            livraisons.put(numero, l.avec(l.statut(), "ACQUITTE"));
            LOG.info(() -> "Livraison " + numero + " : rappel acquitté (" + code + ").");
        } else if (tentative < TENTATIVES) {
            livraisons.put(numero, l.avec(l.statut(), "NOUVELLE_TENTATIVE_" + (tentative + 1)));
            planificateur.schedule(() -> rappeler(numero, tentative + 1), delaiEntreTentatives.toMillis(), TimeUnit.MILLISECONDS);
        } else {
            livraisons.put(numero, l.avec(l.statut(), "ECHEC_RAPPEL"));
            LOG.warning(() -> "Livraison " + numero + " : rappel en échec après " + TENTATIVES + " tentatives.");
        }
    }

    public Livraison trouver(String numero) {
        Livraison l = livraisons.get(numero);
        if (l == null) throw new HttpErreur(404, "Livraison " + numero + " introuvable.");
        return l;
    }

    public List<Livraison> lister() {
        List<Livraison> liste = new ArrayList<>(livraisons.values());
        liste.sort((a, b) -> a.numeroSuivi().compareTo(b.numeroSuivi()));
        return liste;
    }

    public void arreter() { planificateur.shutdownNow(); }
}
