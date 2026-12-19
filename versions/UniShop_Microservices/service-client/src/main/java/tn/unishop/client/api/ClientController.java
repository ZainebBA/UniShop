package tn.unishop.client.api;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.unishop.client.domaine.Client;
import tn.unishop.client.service.ClientService;

import java.util.List;

/**
 * API PUBLIQUE : GET /api/clients[?email=] · GET /api/clients/{id} · POST /api/clients
 * API INTERNE  : POST /api/clients/identification (trouver ou inscrire, pour le service Commande)
 */
@RestController
@RequestMapping("/api/clients")
public class ClientController {
    private final ClientService service;

    public ClientController(ClientService service) {
        this.service = service;
    }

    @GetMapping
    public List<Client> lister(@RequestParam(required = false) String email) {
        return email == null || email.isBlank() ? service.lister() : List.of(service.parEmail(email));
    }

    @GetMapping("/{id}")
    public Client obtenir(@PathVariable Long id) {
        return service.obtenir(id);
    }

    @PostMapping
    public ResponseEntity<Client> inscrire(@Valid @RequestBody ClientRequest requete) {
        Client c = service.inscrire(requete);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(c.getId()).toUri())
                .body(c);
    }

    @PostMapping("/identification")
    public Client identifier(@Valid @RequestBody ClientRequest requete) {
        return service.identifier(requete);
    }
}
