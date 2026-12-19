package tn.unishop.commande.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tn.unishop.commande.api.CommandeRequest;
import tn.unishop.commande.domaine.Commande;
import tn.unishop.commande.domaine.CommandeRepository;
import tn.unishop.commande.domaine.EvenementSortantRepository;
import tn.unishop.commande.domaine.LigneCommande;
import tn.unishop.commande.domaine.StatutCommande;
import tn.unishop.commande.evenement.FabriqueEvenements;
import tn.unishop.commande.integration.CatalogueClient;
import tn.unishop.commande.integration.CatalogueClient.LigneDemandee;
import tn.unishop.commande.integration.CatalogueClient.Reservation;
import tn.unishop.commande.integration.ClientClient;
import tn.unishop.commande.integration.ClientClient.ClientInfo;
import tn.unishop.commande.web.ConflitException;
import tn.unishop.commande.web.RessourceIntrouvableException;
import tn.unishop.commande.web.ServiceIndisponibleException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Cas d'utilisation des commandes.
 *
 * Création = SAGA orchestrée par ce service (pas de transaction distribuée) :
 * <ol>
 *   <li>identifier le client            — REST synchrone → service Client</li>
 *   <li>réserver le stock (tout ou rien) — REST synchrone → service Catalogue</li>
 *   <li>enregistrer la commande + l'événement CommandeCreee — transaction LOCALE</li>
 *   <li>si l'étape 3 échoue : COMPENSER l'étape 2 (libération du stock)</li>
 * </ol>
 * Aucune transaction de base n'est ouverte pendant les appels distants.
 */
@Service
public class CommandeService {
    private static final Logger LOG = LoggerFactory.getLogger(CommandeService.class);
    private static final DateTimeFormatter JOUR = DateTimeFormatter.BASIC_ISO_DATE;

    private final CommandeRepository commandes;
    private final EvenementSortantRepository outbox;
    private final FabriqueEvenements evenements;
    private final CatalogueClient catalogue;
    private final ClientClient clients;
    private final TransactionTemplate transaction;

    public CommandeService(CommandeRepository commandes, EvenementSortantRepository outbox, FabriqueEvenements evenements,
                           CatalogueClient catalogue, ClientClient clients, TransactionTemplate transaction) {
        this.commandes = commandes;
        this.outbox = outbox;
        this.evenements = evenements;
        this.catalogue = catalogue;
        this.clients = clients;
        this.transaction = transaction;
    }

    public Commande passerCommande(CommandeRequest demande) {
        String numero = "CMD-" + LocalDate.now().format(JOUR) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        // 1. Client (crée le client s'il n'existe pas : opération idempotente côté service Client)
        ClientInfo client = clients.identifier(demande.client().nom().trim(), demande.client().email().trim());

        // 2. Stock : le catalogue réserve tout ou rien et renvoie les prix à figer
        List<LigneDemandee> lignes = demande.lignes().stream().map(l -> new LigneDemandee(l.produitId(), l.quantite())).toList();
        Reservation reservation;
        try {
            reservation = catalogue.reserver(numero, lignes);
        } catch (ServiceIndisponibleException e) {
            // Délai dépassé : le catalogue a PEUT-ÊTRE réservé. On compense par précaution (libération idempotente).
            catalogue.libererSansEchec(numero);
            throw e;
        }

        // 3. Commande + événement dans UNE transaction locale (outbox)
        try {
            Commande commande = transaction.execute(statut -> {
                Commande c = commandes.save(new Commande(numero, client.id(), client.nom(), client.email(),
                        reservation.lignes().stream()
                                .map(l -> new LigneCommande(l.produitId(), l.produitNom(), l.quantite(), l.prixUnitaire()))
                                .toList()));
                outbox.save(evenements.commandeCreee(c));
                return c;
            });
            LOG.info("Commande {} créée pour le client {} : {} TND", numero, client.id(), commande.getMontantTotal());
            return commande;
        } catch (RuntimeException e) {
            // 4. Compensation de l'étape 2
            LOG.error("Échec d'enregistrement de {} : compensation de la réservation", numero, e);
            catalogue.libererSansEchec(numero);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public Commande obtenir(Long id) {
        return commandes.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Commande " + id + " introuvable."));
    }

    @Transactional(readOnly = true)
    public List<Commande> lister(String email) {
        return email == null || email.isBlank() ? commandes.findAllByOrderByIdDesc()
                : commandes.findByClientEmailIgnoreCaseOrderByIdDesc(email.trim());
    }

    /**
     * Changement de statut. Une annulation ne rappelle PAS le catalogue de façon synchrone :
     * elle publie CommandeAnnulee, que le catalogue (stock) et le service Client (statistiques)
     * traitent de façon asynchrone — cohérence à terme.
     */
    @Transactional
    public Commande changerStatut(Long id, String statutDemande) {
        StatutCommande cible = parser(statutDemande);
        Commande c = obtenir(id);
        StatutCommande ancien;
        try {
            ancien = c.changerStatut(cible);
        } catch (IllegalStateException e) {
            throw new ConflitException(e.getMessage());
        }
        outbox.save(cible == StatutCommande.ANNULEE
                ? evenements.commandeAnnulee(c, ancien.name())
                : evenements.statutModifie(c, ancien.name()));
        LOG.info("Commande {} : {} → {}", c.getNumero(), ancien, cible);
        return c;
    }

    @Transactional
    public Commande annuler(Long id) {
        return changerStatut(id, StatutCommande.ANNULEE.name());
    }

    private static StatutCommande parser(String valeur) {
        try {
            return StatutCommande.valueOf(valeur.trim().toUpperCase());
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Statut inconnu « " + valeur + " ». Valeurs possibles : "
                    + Arrays.toString(StatutCommande.values()));
        }
    }
}
