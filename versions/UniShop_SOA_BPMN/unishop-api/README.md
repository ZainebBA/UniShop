# UniShop v2 — Refactoring et API REST

Application pédagogique de vente en ligne en **Jakarta Servlets, JSP/JSTL, JDBC et MySQL**
(sans Spring), refactorisée en couches et dotée d'une **API REST JSON** testée.

> Évaluation 2 — Refactoring et mise en place d'une API REST
> - Analyse du code initial et de ses limites : [`docs/1-ANALYSE-ET-REFACTORING.md`](docs/1-ANALYSE-ET-REFACTORING.md)
> - Documentation de l'API : [`docs/2-API-REST.md`](docs/2-API-REST.md) · [`docs/openapi.yaml`](docs/openapi.yaml)
> - Stratégie et rapport de tests : [`docs/3-RAPPORT-DE-TESTS.md`](docs/3-RAPPORT-DE-TESTS.md)

## Environnement
- JDK 17 ou supérieur · Maven 3.9+ · Apache Tomcat 11.x · MySQL 8.x
- Les tests (`mvn test`) n'ont besoin **ni de MySQL ni de Tomcat** : ils utilisent H2 en mémoire
  et un Tomcat embarqué.

## Démarrage rapide
1. **Base** : exécuter `database/unishop_db.sql` dans MySQL (crée `unishop_db` + 4 produits).
2. **Connexion** : adapter `src/main/resources/db.properties`, ou sans recompiler :
   `-Ddb.password=…` dans `CATALINA_OPTS`, ou variables d'environnement `DB_URL`, `DB_USER`, `DB_PASSWORD`.
3. **Tests + WAR** : `mvn clean package` → `target/UniShop.war` (les 50 tests sont exécutés).
4. **Déploiement** : copier le WAR dans `webapps/` de Tomcat, démarrer Tomcat.

| URL | Rôle |
|-----|------|
| `http://localhost:8080/UniShop/produits` | Site (JSP) : catalogue, recherche, fiche, commande |
| `http://localhost:8080/UniShop/api` | Index de l'API REST |
| `http://localhost:8080/UniShop/api/health` | État de l'application et de la base |
| `http://localhost:8080/UniShop/api-client.html` | Client JavaScript qui consomme l'API (panier multi-produits, annulation) |

## API REST (résumé)

| Méthode | Endpoint | Description |
|---------|----------|-------------|
| GET | `/api/produits?q=&categorie=` | Lister / rechercher |
| POST | `/api/produits` | Créer (201 + Location) |
| GET / PUT / DELETE | `/api/produits/{id}` | Lire / modifier / supprimer |
| GET | `/api/categories`, `/api/categories/{nom}/produits` | Catégories |
| GET | `/api/commandes?email=` | Lister les commandes |
| POST | `/api/commandes` | Passer une commande multi-produits (transactionnelle) |
| GET / PATCH | `/api/commandes/{id}` | Lire / changer le statut |
| POST | `/api/commandes/{id}/annulation` | Annuler et restituer le stock |

Erreurs au format JSON unique : 400 (détail par champ), 404, 405, 409 (règle métier), 415, 500.

## Architecture

```
src/main/java/tn/unishop
├── config/            AppContext (assemblage des dépendances), AppContextListener,
│                      DatabaseConfig, ConnectionFactory
├── model/             Produit, Client, Commande, LigneCommande, StatutCommande
├── dto/               objets d'entrée/sortie de l'API (records) + ApiError
├── exception/         Validation(400) · ResourceNotFound(404) · BusinessRule/StockInsuffisant(409) · DataAccess(500)
├── repository/        interfaces ProduitRepository, ClientRepository, CommandeRepository, TransactionManager
│   └── jdbc/          implémentations JDBC + JdbcTransactionManager
├── service/           ProduitService, CommandeService  ← toutes les règles métier
└── web/
    ├── view/          Servlets MVC des pages JSP (allégées)
    ├── api/           Servlets REST + socle AbstractApiServlet, ApiRequest, JsonMapper, ApiExceptionMapper
    └── filter/        EncodingFilter, CorsFilter
src/main/webapp        JSP + fragments, erreur.jsp, web.xml, api-client.html
src/test/java          tests unitaires, JDBC (H2), bout en bout (Tomcat embarqué)
tests-api/             test-api.sh (curl), collection Postman, api-tests.http
docs/                  analyse, documentation API, OpenAPI, rapport de tests
```

Les pages JSP et l'API REST appellent **les mêmes services** : une règle (stock, total,
statut) n'est écrite qu'une fois.

## Tests

```bash
mvn test                                  # 22 unitaires + 9 JDBC/H2 + 19 bout en bout HTTP
./tests-api/test-api.sh                   # recette curl sur l'application déployée
```
Postman : importer `tests-api/UniShop.postman_collection.json`, puis *Run collection*.

## Notes
- Packages `jakarta.servlet.*` (Tomcat 10.1/11) ; JSTL 3 (`jakarta.tags.core`).
- L'API est ouverte (pas d'authentification) : c'est un support pédagogique. Avant une mise en
  production : authentification sur les opérations d'écriture, CSRF sur les formulaires,
  pool de connexions, HTTPS.
