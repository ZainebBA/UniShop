package tn.unishop.partenaires.paiement;

import tn.unishop.partenaires.http.HttpErreur;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Simulateur de passerelle de paiement.
 * Règles de démonstration :
 *  - moyenPaiement = "CARTE_REFUSEE"  → paiement refusé (« Carte refusée par la banque »)
 *  - montant > 10 000                  → paiement refusé (« Plafond de paiement dépassé »)
 *  - sinon                             → paiement autorisé
 * Idempotence : une même référence déjà autorisée renvoie la transaction existante
 * (un orchestrateur peut rejouer un appel après une panne sans débiter deux fois).
 */
public class PaiementService {
    public static final BigDecimal PLAFOND = new BigDecimal("10000");

    private final Map<String, Paiement> parTransaction = new ConcurrentHashMap<>();
    private final Map<String, Paiement> autorisesParReference = new ConcurrentHashMap<>();
    private final AtomicInteger sequence = new AtomicInteger(1000);

    public synchronized Paiement payer(DemandePaiement d) {
        if (d == null || d.reference() == null || d.reference().isBlank()) throw new HttpErreur(400, "La référence est obligatoire.");
        if (d.montant() == null || d.montant().signum() <= 0) throw new HttpErreur(400, "Le montant doit être strictement positif.");
        if (d.moyenPaiement() == null || d.moyenPaiement().isBlank()) throw new HttpErreur(400, "Le moyen de paiement est obligatoire.");

        Paiement existant = autorisesParReference.get(d.reference());
        if (existant != null && "AUTORISE".equals(existant.statut())) return existant;

        String motif = null;
        if ("CARTE_REFUSEE".equalsIgnoreCase(d.moyenPaiement())) motif = "Carte refusée par la banque.";
        else if (d.montant().compareTo(PLAFOND) > 0) motif = "Plafond de paiement dépassé (" + PLAFOND + " TND).";

        Paiement p = new Paiement("PAY-" + sequence.incrementAndGet(), d.reference(), d.montant(), d.moyenPaiement(),
                d.client(), motif == null ? "AUTORISE" : "REFUSE", motif, Instant.now());
        parTransaction.put(p.transactionId(), p);
        if (motif == null) autorisesParReference.put(p.reference(), p);
        return p;
    }

    public synchronized Paiement rembourser(String transactionId) {
        Paiement p = trouver(transactionId);
        if ("REMBOURSE".equals(p.statut())) return p; // idempotent
        if (!"AUTORISE".equals(p.statut())) throw new HttpErreur(409, "Seul un paiement autorisé peut être remboursé.");
        Paiement rembourse = p.avecStatut("REMBOURSE");
        parTransaction.put(transactionId, rembourse);
        autorisesParReference.remove(p.reference());
        return rembourse;
    }

    public Paiement trouver(String transactionId) {
        Paiement p = parTransaction.get(transactionId);
        if (p == null) throw new HttpErreur(404, "Transaction " + transactionId + " introuvable.");
        return p;
    }

    public List<Paiement> lister() {
        List<Paiement> liste = new ArrayList<>(parTransaction.values());
        liste.sort((a, b) -> a.transactionId().compareTo(b.transactionId()));
        return liste;
    }
}
