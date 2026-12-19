package tn.unishop.notification.domaine;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    boolean existsByEvenementId(String evenementId);
    List<Notification> findAllByOrderByIdDesc();
    List<Notification> findByDestinataireIgnoreCaseOrderByIdDesc(String destinataire);
}
