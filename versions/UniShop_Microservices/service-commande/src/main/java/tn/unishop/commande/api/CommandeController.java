package tn.unishop.commande.api;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.unishop.commande.domaine.Commande;
import tn.unishop.commande.domaine.EvenementSortant;
import tn.unishop.commande.domaine.EvenementSortantRepository;
import tn.unishop.commande.service.CommandeService;

import java.util.List;

/**
 * API PUBLIQUE des commandes.
 * <pre>
 * POST  /api/commandes                     passer une commande              → 201 | 400 | 404 | 409 | 503
 * GET   /api/commandes[?email=]            lister
 * GET   /api/commandes/{id}                détail
 * PATCH /api/commandes/{id}                {"statut":"VALIDEE"}             → 200 | 400 | 404 | 409
 * POST  /api/commandes/{id}/annulation     annuler (stock restitué à terme) → 200 | 404 | 409
 * GET   /api/commandes/evenements          boîte d'envoi (observation pédagogique)
 * </pre>
 */
@RestController
@RequestMapping("/api/commandes")
public class CommandeController {
    private final CommandeService service;
    private final EvenementSortantRepository outbox;

    public CommandeController(CommandeService service, EvenementSortantRepository outbox) {
        this.service = service;
        this.outbox = outbox;
    }

    @PostMapping
    public ResponseEntity<Commande> passer(@Valid @RequestBody CommandeRequest demande) {
        Commande c = service.passerCommande(demande);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(c.getId()).toUri())
                .body(c);
    }

    @GetMapping
    public List<Commande> lister(@RequestParam(required = false) String email) {
        return service.lister(email);
    }

    @GetMapping("/{id:\\d+}")
    public Commande obtenir(@PathVariable Long id) {
        return service.obtenir(id);
    }

    @PatchMapping("/{id:\\d+}")
    public Commande changerStatut(@PathVariable Long id, @Valid @RequestBody StatutRequest demande) {
        return service.changerStatut(id, demande.statut());
    }

    @PostMapping("/{id:\\d+}/annulation")
    public Commande annuler(@PathVariable Long id) {
        return service.annuler(id);
    }

    @GetMapping("/evenements")
    public List<EvenementSortant> evenements() {
        return outbox.findTop100ByOrderByDateCreationDesc();
    }
}
