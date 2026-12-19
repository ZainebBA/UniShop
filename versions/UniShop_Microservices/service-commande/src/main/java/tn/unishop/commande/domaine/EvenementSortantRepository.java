package tn.unishop.commande.domaine;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EvenementSortantRepository extends JpaRepository<EvenementSortant, String> {
    List<EvenementSortant> findTop50ByDatePublicationIsNullOrderByDateCreationAsc();
    List<EvenementSortant> findTop100ByOrderByDateCreationDesc();
    long countByDatePublicationIsNull();
}
