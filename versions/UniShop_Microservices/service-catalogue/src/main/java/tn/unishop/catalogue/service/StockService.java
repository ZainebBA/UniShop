package tn.unishop.catalogue.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.unishop.catalogue.api.ReservationRequest;
import tn.unishop.catalogue.domaine.EvenementTraite;
import tn.unishop.catalogue.domaine.EvenementTraiteRepository;
import tn.unishop.catalogue.domaine.LigneReservation;
import tn.unishop.catalogue.domaine.Produit;
import tn.unishop.catalogue.domaine.ProduitRepository;
import tn.unishop.catalogue.domaine.Reservation;
import tn.unishop.catalogue.domaine.ReservationRepository;
import tn.unishop.catalogue.domaine.StatutReservation;
import tn.unishop.catalogue.evenement.StockFaible;
import tn.unishop.catalogue.web.ConflitException;
import tn.unishop.catalogue.web.RessourceIntrouvableException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Réservation et libération de stock. C'est la SEULE façon de modifier le stock depuis
 * l'extérieur : le service Commande n'accède jamais à la base du catalogue.
 */
@Service
public class StockService {
    private static final Logger LOG = LoggerFactory.getLogger(StockService.class);

    private final ProduitRepository produits;
    private final ReservationRepository reservations;
    private final EvenementTraiteRepository evenementsTraites;
    private final ApplicationEventPublisher evenements;
    private final int seuilStockFaible;

    public StockService(ProduitRepository produits, ReservationRepository reservations,
                        EvenementTraiteRepository evenementsTraites, ApplicationEventPublisher evenements,
                        @Value("${catalogue.seuil-stock-faible:5}") int seuilStockFaible) {
        this.produits = produits;
        this.reservations = reservations;
        this.evenementsTraites = evenementsTraites;
        this.evenements = evenements;
        this.seuilStockFaible = seuilStockFaible;
    }

    /**
     * Réserve TOUTES les lignes ou AUCUNE (transaction locale + verrous).
     * Idempotent : la même référence renvoie la réservation existante.
     */
    @Transactional
    public Reservation reserver(ReservationRequest demande) {
        var existante = reservations.findById(demande.reference());
        if (existante.isPresent()) {
            if (existante.get().getStatut() == StatutReservation.ACTIVE) return existante.get();
            throw new ConflitException("La réservation " + demande.reference() + " a déjà été libérée.");
        }

        Map<Long, Integer> quantites = new TreeMap<>();
        demande.lignes().forEach(l -> quantites.merge(l.produitId(), l.quantite(), Integer::sum));

        Map<Long, Produit> parId = produits.verrouiller(quantites.keySet()).stream()
                .collect(Collectors.toMap(Produit::getId, Function.identity()));
        List<Long> absents = quantites.keySet().stream().filter(id -> !parId.containsKey(id)).toList();
        if (!absents.isEmpty()) throw new RessourceIntrouvableException("Produit(s) introuvable(s) : " + absents);

        Map<String, Object> manquants = new LinkedHashMap<>();
        quantites.forEach((id, q) -> {
            Produit p = parId.get(id);
            if (!p.peutFournir(q)) manquants.put(String.valueOf(id), p.getNom() + " : " + p.getStock() + " disponible(s), " + q + " demandé(s)");
        });
        if (!manquants.isEmpty()) throw new ConflitException("Stock insuffisant.", manquants);

        List<LigneReservation> lignes = new ArrayList<>();
        quantites.forEach((id, q) -> {
            Produit p = parId.get(id);
            p.retirer(q);
            lignes.add(new LigneReservation(id, p.getNom(), q, p.getPrix()));
            if (p.getStock() < seuilStockFaible) {
                // publié APRÈS le commit (voir PublicateurEvenements) : jamais d'événement pour un stock annulé
                evenements.publishEvent(new StockFaible(p.getId(), p.getNom(), p.getStock(), seuilStockFaible));
            }
        });
        Reservation r = reservations.save(new Reservation(demande.reference(), lignes));
        LOG.info("Réservation {} : {} ligne(s), {} TND", r.getReference(), lignes.size(), r.montantTotal());
        return r;
    }

    public Reservation obtenir(String reference) {
        return reservations.findById(reference)
                .orElseThrow(() -> new RessourceIntrouvableException("Réservation " + reference + " introuvable."));
    }

    /** Remet le stock en place. Idempotent : une réservation déjà libérée n'est pas libérée deux fois. */
    @Transactional
    public Reservation liberer(String reference) {
        Reservation r = obtenir(reference);
        if (r.getStatut() == StatutReservation.LIBEREE) return r;
        Map<Long, Produit> parId = produits.verrouiller(r.getLignes().stream().map(LigneReservation::getProduitId).toList())
                .stream().collect(Collectors.toMap(Produit::getId, Function.identity()));
        for (LigneReservation l : r.getLignes()) {
            Produit p = parId.get(l.getProduitId());
            if (p != null) p.remettre(l.getQuantite());
        }
        r.liberer();
        LOG.info("Réservation {} libérée : stock restitué", reference);
        return r;
    }

    /**
     * Réaction à l'événement CommandeAnnulee. L'enregistrement de l'événement traité et la
     * restitution du stock sont dans la MÊME transaction : un message redélivré est ignoré.
     */
    @Transactional
    public void traiterAnnulation(String evenementId, String referenceCommande) {
        if (evenementsTraites.existsById(evenementId)) {
            LOG.info("Événement {} déjà traité : ignoré", evenementId);
            return;
        }
        if (reservations.existsById(referenceCommande)) liberer(referenceCommande);
        else LOG.warn("Annulation de {} : aucune réservation connue", referenceCommande);
        evenementsTraites.save(new EvenementTraite(evenementId, "CommandeAnnulee"));
    }
}
