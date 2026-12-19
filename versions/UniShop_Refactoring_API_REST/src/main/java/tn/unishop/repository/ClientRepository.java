package tn.unishop.repository;

import tn.unishop.model.Client;
import java.util.Optional;

/** Contrat d'accès aux clients. */
public interface ClientRepository {
    Optional<Client> findByEmail(String email);
    Client save(Client client);
}
