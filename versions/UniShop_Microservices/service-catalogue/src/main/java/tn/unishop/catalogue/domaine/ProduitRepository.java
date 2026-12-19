package tn.unishop.catalogue.domaine;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ProduitRepository extends JpaRepository<Produit, Long> {

    List<Produit> findAllByOrderByNomAsc();

    List<Produit> findByCategorieIgnoreCaseOrderByNomAsc(String categorie);

    @Query("select p from Produit p where lower(p.nom) like lower(concat('%', :terme, '%')) "
         + "or lower(p.categorie) like lower(concat('%', :terme, '%')) order by p.nom")
    List<Produit> rechercher(@Param("terme") String terme);

    @Query("select distinct p.categorie from Produit p order by p.categorie")
    List<String> categories();

    /** Verrou pessimiste, dans l'ordre des identifiants (pas d'interblocage entre deux réservations). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Produit p where p.id in :ids order by p.id")
    List<Produit> verrouiller(@Param("ids") Collection<Long> ids);
}
