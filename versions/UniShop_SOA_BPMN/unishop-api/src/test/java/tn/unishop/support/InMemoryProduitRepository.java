package tn.unishop.support;

import tn.unishop.model.Produit;
import tn.unishop.repository.ProduitRepository;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/** Implémentation en mémoire : prouve que les services ne dépendent pas de JDBC. */
public class InMemoryProduitRepository implements ProduitRepository {
    private final Map<Integer, Produit> donnees = new TreeMap<>();
    private final Set<Integer> references = new HashSet<>();
    private int sequence;

    public Produit ajouter(String nom, String categorie, String prix, int stock) {
        return save(new Produit(null, nom, "Description de " + nom, new BigDecimal(prix), categorie, stock));
    }

    public void marquerCommeReference(int id) { references.add(id); }

    @Override public List<Produit> findAll() {
        return donnees.values().stream().map(this::copie).sorted(Comparator.comparing(Produit::getNom)).toList();
    }
    @Override public List<Produit> search(String terme) {
        String t = terme.toLowerCase();
        return findAll().stream().filter(p -> p.getNom().toLowerCase().contains(t)
                || p.getCategorie().toLowerCase().contains(t)).toList();
    }
    @Override public List<Produit> findByCategorie(String categorie) {
        return findAll().stream().filter(p -> p.getCategorie().equals(categorie)).toList();
    }
    @Override public List<String> findCategories() {
        return donnees.values().stream().map(Produit::getCategorie).distinct().sorted().toList();
    }
    @Override public Optional<Produit> findById(int id) { return Optional.ofNullable(donnees.get(id)).map(this::copie); }
    @Override public Optional<Produit> findByIdForUpdate(int id) { return findById(id); }
    @Override public Produit save(Produit p) {
        p.setId(++sequence);
        donnees.put(p.getId(), copie(p));
        return p;
    }
    @Override public boolean update(Produit p) {
        if (!donnees.containsKey(p.getId())) return false;
        donnees.put(p.getId(), copie(p));
        return true;
    }
    @Override public boolean deleteById(int id) { return donnees.remove(id) != null; }
    @Override public boolean isReferencedByCommande(int id) { return references.contains(id); }
    @Override public boolean decrementerStock(int id, int quantite) {
        Produit p = donnees.get(id);
        if (p == null || p.getStock() < quantite) return false;
        p.setStock(p.getStock() - quantite);
        return true;
    }
    @Override public void incrementerStock(int id, int quantite) {
        Produit p = donnees.get(id);
        if (p != null) p.setStock(p.getStock() + quantite);
    }

    public int stock(int id) { return donnees.get(id).getStock(); }

    private Produit copie(Produit p) {
        return new Produit(p.getId(), p.getNom(), p.getDescription(), p.getPrix(), p.getCategorie(), p.getStock());
    }
}
