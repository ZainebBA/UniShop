package tn.unishop.support;

import tn.unishop.model.Commande;
import tn.unishop.model.StatutCommande;
import tn.unishop.repository.CommandeRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryCommandeRepository implements CommandeRepository {
    private final Map<Integer, Commande> commandes = new LinkedHashMap<>();

    @Override public int save(Commande c) {
        int id = commandes.size() + 1;
        c.setId(id);
        c.setDateCommande(LocalDateTime.now());
        commandes.put(id, c);
        return id;
    }
    @Override public Optional<Commande> findById(int id) { return Optional.ofNullable(commandes.get(id)); }
    @Override public List<Commande> findAll() {
        List<Commande> liste = new ArrayList<>(commandes.values());
        liste.sort(Comparator.comparing(Commande::getId).reversed());
        return liste;
    }
    @Override public List<Commande> findByClientEmail(String email) {
        return findAll().stream().filter(c -> c.getClient().getEmail().equalsIgnoreCase(email)).toList();
    }
    @Override public boolean updateStatut(int id, StatutCommande statut) {
        Commande c = commandes.get(id);
        if (c == null) return false;
        c.setStatut(statut);
        return true;
    }
    public int nombre() { return commandes.size(); }
}
