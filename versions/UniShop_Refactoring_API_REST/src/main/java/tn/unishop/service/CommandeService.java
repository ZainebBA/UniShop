package tn.unishop.service;

import tn.unishop.dto.CommandeRequest;
import tn.unishop.dto.LigneRequest;
import tn.unishop.exception.BusinessRuleException;
import tn.unishop.exception.ResourceNotFoundException;
import tn.unishop.exception.StockInsuffisantException;
import tn.unishop.exception.ValidationException;
import tn.unishop.model.Client;
import tn.unishop.model.Commande;
import tn.unishop.model.LigneCommande;
import tn.unishop.model.Produit;
import tn.unishop.model.StatutCommande;
import tn.unishop.repository.ClientRepository;
import tn.unishop.repository.CommandeRepository;
import tn.unishop.repository.ProduitRepository;
import tn.unishop.repository.TransactionManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Cas d'utilisation « commande ». Les règles métier qui étaient mélangées au SQL de
 * CommandeDAO (contrôle du stock, calcul du total, transaction) sont regroupées ici.
 */
public class CommandeService {
    static final int QUANTITE_MAX = 1000;
    static final int LIGNES_MAX = 50;

    private final ProduitRepository produits;
    private final ClientRepository clients;
    private final CommandeRepository commandes;
    private final TransactionManager transactions;

    public CommandeService(ProduitRepository produits, ClientRepository clients,
                           CommandeRepository commandes, TransactionManager transactions) {
        this.produits = produits;
        this.clients = clients;
        this.commandes = commandes;
        this.transactions = transactions;
    }

    /**
     * Passe une commande de manière atomique :
     * 1. validation des données ; 2. verrouillage et contrôle du stock de chaque produit ;
     * 3. décrément du stock ; 4. enregistrement client + commande + lignes.
     * Toute erreur annule l'ensemble (rollback).
     */
    public Commande passerCommande(CommandeRequest requete) {
        Map<Integer, Integer> quantitesParProduit = valider(requete);
        String nom = requete.client().nom().trim();
        String email = requete.client().email().trim();

        return transactions.executeInTransaction(() -> {
            // Contrôle de TOUTES les lignes avant la moindre écriture.
            // TreeMap => produits verrouillés toujours dans le même ordre (évite les interblocages).
            List<LigneCommande> lignes = new ArrayList<>();
            for (Map.Entry<Integer, Integer> e : quantitesParProduit.entrySet()) {
                Produit produit = produits.findByIdForUpdate(e.getKey())
                        .orElseThrow(() -> new ResourceNotFoundException("Produit", e.getKey()));
                if (!produit.estDisponible(e.getValue())) {
                    throw new StockInsuffisantException(produit.getNom(), produit.getStock(), e.getValue());
                }
                lignes.add(new LigneCommande(produit.getId(), produit.getNom(), e.getValue(), produit.getPrix()));
            }
            for (LigneCommande ligne : lignes) {
                if (!produits.decrementerStock(ligne.getProduitId(), ligne.getQuantite())) {
                    throw new BusinessRuleException("Le stock de « " + ligne.getProduitNom() + " » a changé. Veuillez réessayer.");
                }
            }
            Client client = clients.findByEmail(email).orElseGet(() -> clients.save(new Client(null, nom, email)));

            Commande commande = new Commande();
            commande.setClient(client);
            commande.setStatut(StatutCommande.EN_ATTENTE);
            commande.setLignes(lignes);
            commande.setMontantTotal(commande.calculerTotal());
            int id = commandes.save(commande);
            return commandes.findById(id).orElse(commande);
        });
    }

    public Commande obtenir(int id) {
        return commandes.findById(id).orElseThrow(() -> new ResourceNotFoundException("Commande", id));
    }

    /** Liste toutes les commandes, ou celles d'un client si un e-mail est fourni. */
    public List<Commande> lister(String emailClient) {
        return (emailClient == null || emailClient.isBlank())
                ? commandes.findAll()
                : commandes.findByClientEmail(emailClient.trim());
    }

    /** Fait évoluer le statut d'une commande ; une annulation restitue le stock. */
    public Commande changerStatut(int id, String statutDemande) {
        StatutCommande cible = parserStatut(statutDemande);
        return transactions.executeInTransaction(() -> {
            Commande commande = obtenir(id);
            StatutCommande actuel = commande.getStatut();
            if (!actuel.peutPasserA(cible)) {
                throw new BusinessRuleException("Transition interdite : " + actuel + " → " + cible
                        + ". Transitions possibles : " + actuel.suivantsAutorises() + ".");
            }
            if (cible == StatutCommande.ANNULEE) {
                for (LigneCommande ligne : commande.getLignes()) {
                    produits.incrementerStock(ligne.getProduitId(), ligne.getQuantite());
                }
            }
            commandes.updateStatut(id, cible);
            commande.setStatut(cible);
            return commande;
        });
    }

    public Commande annuler(int id) {
        return changerStatut(id, StatutCommande.ANNULEE.name());
    }

    // ----------------------------------------------------------------- validation

    private static StatutCommande parserStatut(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            throw new ValidationException("statut", "Le statut est obligatoire.");
        }
        try {
            return StatutCommande.valueOf(valeur.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ValidationException("statut", "Statut inconnu. Valeurs possibles : "
                    + Arrays.toString(StatutCommande.values()) + ".");
        }
    }

    /** Valide la requête et fusionne les lignes portant sur le même produit. */
    private static Map<Integer, Integer> valider(CommandeRequest r) {
        Validation v = new Validation();
        if (r == null) {
            v.verifier(false, "body", "Le corps de la requête est obligatoire.");
            v.lancerSiErreurs();
        }
        if (r.client() == null) {
            v.verifier(false, "client", "Les informations client sont obligatoires.");
        } else {
            v.requis("client.nom", r.client().nom(), 120)
             .requis("client.email", r.client().email(), 180);
            String email = r.client().email();
            v.verifier(email == null || email.isBlank() || Validation.EMAIL.matcher(email.trim()).matches(),
                    "client.email", "L'adresse e-mail est invalide.");
        }
        List<LigneRequest> lignes = r.lignes();
        v.verifier(lignes != null && !lignes.isEmpty(), "lignes", "La commande doit contenir au moins une ligne.");
        v.verifier(lignes == null || lignes.size() <= LIGNES_MAX, "lignes", "Une commande est limitée à " + LIGNES_MAX + " lignes.");

        Map<Integer, Integer> quantites = new TreeMap<>();
        if (lignes != null) {
            for (int i = 0; i < lignes.size(); i++) {
                LigneRequest l = lignes.get(i);
                String prefixe = "lignes[" + i + "]";
                if (l == null) { v.verifier(false, prefixe, "Ligne vide."); continue; }
                v.verifier(l.produitId() != null && l.produitId() > 0, prefixe + ".produitId", "Identifiant de produit invalide.");
                v.verifier(l.quantite() != null && l.quantite() >= 1 && l.quantite() <= QUANTITE_MAX,
                        prefixe + ".quantite", "La quantité doit être comprise entre 1 et " + QUANTITE_MAX + ".");
                if (l.produitId() != null && l.produitId() > 0 && l.quantite() != null && l.quantite() > 0) {
                    quantites.merge(l.produitId(), l.quantite(), Integer::sum);
                }
            }
        }
        quantites.forEach((produitId, total) -> v.verifier(total <= QUANTITE_MAX, "lignes",
                "Quantité totale trop élevée pour le produit " + produitId + "."));
        v.lancerSiErreurs();
        return quantites;
    }
}
