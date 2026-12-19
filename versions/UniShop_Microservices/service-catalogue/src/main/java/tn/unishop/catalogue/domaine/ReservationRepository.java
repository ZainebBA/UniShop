package tn.unishop.catalogue.domaine;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservationRepository extends JpaRepository<Reservation, String> {

    @Query("select case when count(l) > 0 then true else false end from Reservation r join r.lignes l where l.produitId = :produitId")
    boolean produitReserve(@Param("produitId") Long produitId);
}
