package tn.unishop.commande.domaine;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CommandeRepository extends JpaRepository<Commande, Long> {
    List<Commande> findAllByOrderByIdDesc();
    List<Commande> findByClientEmailIgnoreCaseOrderByIdDesc(String email);
    Optional<Commande> findByNumero(String numero);
}
