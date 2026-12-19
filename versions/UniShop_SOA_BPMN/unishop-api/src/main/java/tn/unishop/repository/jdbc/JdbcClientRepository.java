package tn.unishop.repository.jdbc;

import tn.unishop.model.Client;
import tn.unishop.repository.ClientRepository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

/** Implémentation JDBC de {@link ClientRepository}. */
public class JdbcClientRepository implements ClientRepository {
    private final JdbcTransactionManager jdbc;

    public JdbcClientRepository(JdbcTransactionManager jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Client> findByEmail(String email) {
        return jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id, nom, email FROM Client WHERE LOWER(email) = LOWER(?) ORDER BY id LIMIT 1")) {
                ps.setString(1, email);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next()
                            ? Optional.of(new Client(rs.getInt("id"), rs.getString("nom"), rs.getString("email")))
                            : Optional.empty();
                }
            }
        });
    }

    @Override
    public Client save(Client client) {
        return jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO Client(nom, email) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, client.getNom());
                ps.setString(2, client.getEmail());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("Identifiant client non généré.");
                    client.setId(keys.getInt(1));
                }
                return client;
            }
        });
    }
}
