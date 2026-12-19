package tn.unishop.support;

import tn.unishop.model.Client;
import tn.unishop.repository.ClientRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class InMemoryClientRepository implements ClientRepository {
    private final List<Client> clients = new ArrayList<>();

    @Override public Optional<Client> findByEmail(String email) {
        return clients.stream().filter(c -> c.getEmail().equalsIgnoreCase(email)).findFirst();
    }
    @Override public Client save(Client client) {
        client.setId(clients.size() + 1);
        clients.add(client);
        return client;
    }
    public int nombre() { return clients.size(); }
}
