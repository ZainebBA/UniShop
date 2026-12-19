package tn.unishop.repository;

import tn.unishop.model.Commande;
import tn.unishop.model.StatutCommande;
import java.util.List;
import java.util.Optional;

/** Contrat d'accès aux commandes et à leurs lignes. */
public interface CommandeRepository {
    /** Enregistre la commande et ses lignes ; renvoie l'identifiant généré. */
    int save(Commande commande);
    Optional<Commande> findById(int id);
    List<Commande> findAll();
    List<Commande> findByClientEmail(String email);
    boolean updateStatut(int id, StatutCommande statut);
}
