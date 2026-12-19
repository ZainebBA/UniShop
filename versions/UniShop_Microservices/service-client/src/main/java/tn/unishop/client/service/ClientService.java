package tn.unishop.client.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.unishop.client.api.ClientRequest;
import tn.unishop.client.domaine.Client;
import tn.unishop.client.domaine.ClientRepository;
import tn.unishop.client.domaine.EvenementTraite;
import tn.unishop.client.domaine.EvenementTraiteRepository;
import tn.unishop.client.web.ConflitException;
import tn.unishop.client.web.RessourceIntrouvableException;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ClientService {
    private static final Logger LOG = LoggerFactory.getLogger(ClientService.class);
    private final ClientRepository clients;
    private final EvenementTraiteRepository evenementsTraites;

    public ClientService(ClientRepository clients, EvenementTraiteRepository evenementsTraites) {
        this.clients = clients;
        this.evenementsTraites = evenementsTraites;
    }

    public List<Client> lister() { return clients.findAllByOrderByIdAsc(); }

    public Client obtenir(Long id) {
        return clients.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Client " + id + " introuvable."));
    }

    public Client parEmail(String email) {
        return clients.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new RessourceIntrouvableException("Aucun client pour " + email + "."));
    }

    @Transactional
    public Client inscrire(ClientRequest r) {
        if (clients.findByEmailIgnoreCase(r.email().trim()).isPresent()) {
            throw new ConflitException("Un client existe déjà avec l'e-mail " + r.email() + ".");
        }
        return clients.save(new Client(r.nom(), r.email()));
    }

    /** API interne : retrouve le client par e-mail ou l'inscrit (appelée par le service Commande). */
    @Transactional
    public Client identifier(ClientRequest r) {
        return clients.findByEmailIgnoreCase(r.email().trim()).orElseGet(() -> clients.save(new Client(r.nom(), r.email())));
    }

    /** Mise à jour des statistiques sur événement, idempotente (même transaction que la mémoire des événements). */
    @Transactional
    public void appliquerEvenementCommande(String evenementId, String type, Long clientId, BigDecimal montant) {
        if (evenementsTraites.existsById(evenementId)) {
            LOG.info("Événement {} déjà traité : ignoré", evenementId);
            return;
        }
        clients.findById(clientId).ifPresentOrElse(c -> {
            if ("CommandeCreee".equals(type)) c.enregistrerAchat(montant);
            else if ("CommandeAnnulee".equals(type)) c.annulerAchat(montant);
        }, () -> LOG.warn("{} : client {} inconnu", type, clientId));
        evenementsTraites.save(new EvenementTraite(evenementId, type));
    }
}
