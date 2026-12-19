package tn.unishop.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Configuration de la base. Ordre de priorité pour chaque clé :
 * 1. propriété système JVM (-Ddb.url=...)
 * 2. variable d'environnement (DB_URL, DB_USER, DB_PASSWORD)
 * 3. fichier db.properties du classpath
 * Le mot de passe n'est donc plus obligatoirement écrit en dur dans le WAR.
 */
public record DatabaseConfig(String url, String user, String password) {

    public static DatabaseConfig load() {
        Properties fichier = new Properties();
        try (InputStream in = DatabaseConfig.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in != null) fichier.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("Lecture de db.properties impossible.", e);
        }
        String url = valeur("db.url", fichier);
        String user = valeur("db.user", fichier);
        String password = valeur("db.password", fichier);
        if (url == null || url.isBlank()) throw new IllegalStateException("Propriété manquante : db.url");
        if (user == null || user.isBlank()) throw new IllegalStateException("Propriété manquante : db.user");
        return new DatabaseConfig(url.trim(), user.trim(), password == null ? "" : password);
    }

    private static String valeur(String cle, Properties fichier) {
        String sys = System.getProperty(cle);
        if (sys != null) return sys;
        String env = System.getenv(cle.toUpperCase().replace('.', '_'));
        if (env != null) return env;
        return fichier.getProperty(cle);
    }

    /** Ne jamais afficher le mot de passe dans les journaux. */
    @Override public String toString() { return "DatabaseConfig{url='" + url + "', user='" + user + "'}"; }
}
