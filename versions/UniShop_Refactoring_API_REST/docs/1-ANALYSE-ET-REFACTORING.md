# UniShop — Analyse du code initial et démarche de refactoring

## 1. Structure initiale

```
tn.unishop
├── model/   Produit.java                     (seule classe métier)
├── dao/     ProduitDAO.java, CommandeDAO.java (SQL JDBC)
├── util/    DBUtil.java                      (connexion statique DriverManager)
└── web/     CatalogueServlet, RechercheServlet, DetailProduitServlet, CommandeServlet
webapp/WEB-INF/views/  5 JSP (catalogue, recherche, detailProduit, commande, confirmation)
```

Flux d'une requête : `Servlet → new XxxDAO() → DBUtil.getConnection() → SQL → JSP`.

Le code de départ a des points positifs à conserver : requêtes préparées (pas d'injection SQL),
JSP sans SQL et protégées sous `WEB-INF`, échappement via `<c:out>`, transaction et
`SELECT … FOR UPDATE` lors de la commande, contraintes `CHECK` en base.

## 2. Limites identifiées

| # | Limite | Où | Conséquence |
|---|--------|----|-------------|
| L1 | **Pas de couche service** : les règles métier sont réparties entre la Servlet (validation de l'e-mail) et la DAO (contrôle du stock, calcul du total, gestion de la transaction). | `CommandeServlet`, `CommandeDAO` | Une règle ne peut pas être réutilisée par un autre client (API, mobile) sans la dupliquer. |
| L2 | **Couplage fort** : chaque Servlet fait `new ProduitDAO()` / `new CommandeDAO()`. | 4 Servlets | Impossible de remplacer la base par un double de test. Code non testable. |
| L3 | **DAO « fourre-tout »** : `CommandeDAO.enregistrer(nom, email, produitId, quantite)` mélange SQL, règle métier, transaction et création du client. | `CommandeDAO` | Méthode de 45 lignes, difficile à lire et à faire évoluer. |
| L4 | **Modèle incomplet** : seulement `Produit`. Pas de `Commande`, `Client`, `LigneCommande` ; la commande ne gère qu'**un seul produit**. | `model/` | Le schéma SQL (lignes de commande) est plus riche que le code. |
| L5 | **Erreurs métier déguisées en `SQLException`** (« Stock insuffisant… » est une `SQLException`). Le message d'une vraie erreur SQL peut être affiché à l'utilisateur. | `CommandeDAO`, `CommandeServlet` | Confusion technique / métier, fuite d'informations techniques. |
| L6 | **Duplication** : parsing de l'`id` et blocs `try/catch` répétés dans chaque Servlet ; en-tête HTML copié dans les 5 JSP ; `setCharacterEncoding` manuel. | Servlets, JSP | Maintenance coûteuse, risque d'incohérences. |
| L7 | **Configuration figée** : `DBUtil` statique, mot de passe en clair dans le WAR, échec au chargement de classe (`ExceptionInInitializerError`). | `DBUtil` | Déploiement rigide, pas de changement d'environnement sans recompiler. |
| L8 | **Aucune interface programmatique** : l'application ne produit que du HTML. | — | Aucun front-end JavaScript, mobile ou partenaire ne peut l'utiliser. |
| L9 | **Aucun test automatisé.** | — | Toute modification risque une régression non détectée. |
| L10 | **Fonctionnalités manquantes** : pas de consultation de commande, colonne `statut` jamais exploitée, un nouveau client est créé à chaque commande, pas de pages d'erreur. | — | Données dupliquées, cycle de vie absent, pile d'erreur Tomcat visible. |

## 3. Architecture cible (couches)

```
                 ┌──────────────────────────┐   ┌───────────────────────────────┐
  Navigateur ──► │ web.view (Servlets MVC)  │   │ web.api (API REST JSON)       │ ◄── Front JS / Postman / mobile
   (HTML)        │ + JSP + fragments        │   │ AbstractApiServlet, Mapper    │
                 └────────────┬─────────────┘   └───────────────┬───────────────┘
                              │   web.filter : EncodingFilter, CorsFilter
                              ▼                                 ▼
                 ┌─────────────────────────────────────────────────────────────┐
                 │ service  : ProduitService, CommandeService                   │  règles métier,
                 │            (validation, stock, total, statut, transaction)   │  une seule fois
                 └────────────┬──────────────────────────────┬─────────────────┘
                              ▼  interfaces                  ▼
                 ┌─────────────────────────────┐   ┌──────────────────────────┐
                 │ repository (contrats)       │   │ TransactionManager       │
                 └────────────┬────────────────┘   └────────────┬─────────────┘
                              ▼  implémentations                ▼
                 ┌─────────────────────────────────────────────────────────────┐
                 │ repository.jdbc : JdbcProduit/Client/CommandeRepository,      │
                 │                   JdbcTransactionManager (connexion par thread)│
                 └────────────┬────────────────────────────────────────────────┘
                              ▼
                        MySQL (prod)  /  H2 (tests)

  config : DatabaseConfig, ConnectionFactory, AppContext (assemblage), AppContextListener
  model  : Produit, Client, Commande, LigneCommande, StatutCommande
  dto    : ProduitRequest, CommandeRequest, ClientRequest, LigneRequest, StatutRequest, ApiError
  exception : ValidationException(400) · ResourceNotFoundException(404) · BusinessRuleException(409)
              · StockInsuffisantException(409) · DataAccessException(500)
```

Règle de dépendance : chaque couche ne connaît que la couche du dessous **à travers des
interfaces**. Les deux présentations (JSP et API) appellent exactement les mêmes services.

## 4. Opérations de refactoring réalisées

| Avant | Après | Limite traitée |
|-------|-------|----------------|
| `CommandeDAO.enregistrer(…)` (SQL + règles + transaction) | `CommandeService.passerCommande()` (règles) + `JdbcCommandeRepository.save()` (SQL) + `JdbcTransactionManager` (transaction) | L1, L3 |
| Validation e-mail dans `CommandeServlet` | `CommandeService` + classe `Validation` qui renvoie **toutes** les erreurs par champ | L1 |
| `new ProduitDAO()` dans chaque Servlet | Interfaces `ProduitRepository`, `ClientRepository`, `CommandeRepository` + injection par constructeur, assemblage unique dans `AppContext` | L2 |
| `ProduitDAO` / `CommandeDAO` | `JdbcProduitRepository`, `JdbcClientRepository`, `JdbcCommandeRepository` (uniquement du SQL) | L3 |
| Commande = 4 paramètres primitifs, 1 produit | Modèle `Commande` / `LigneCommande` / `Client` / `StatutCommande` ; commandes **multi-produits** | L4 |
| `throw new SQLException("Stock insuffisant")` | Hiérarchie d'exceptions métier non vérifiées, traduites en codes HTTP par `ApiExceptionMapper` | L5 |
| Try/catch et parsing répétés | `AbstractViewServlet`, `AbstractApiServlet`, `ApiRequest` ; JSP factorisées par `entete.jspf`, `pied.jspf`, `listeProduits.jspf` ; `EncodingFilter` | L6 |
| `DBUtil` statique | `DatabaseConfig` (propriété JVM > variable d'environnement > fichier) + `ConnectionFactory` | L7 |
| HTML uniquement | API REST JSON (`/api/produits`, `/api/categories`, `/api/commandes`, `/api/health`) + client JS de démonstration | L8 |
| 0 test | 50 tests JUnit 5 (unitaires, intégration JDBC sur H2, bout en bout HTTP sur Tomcat embarqué) + collection Postman + script curl | L9 |
| — | Réutilisation du client par e-mail, cycle de vie des statuts avec restitution du stock à l'annulation, pages d'erreur (`erreur.jsp`), échappement des jokers `LIKE` | L10 |

### Choix techniques notables

- **Transaction pilotée par le service** : `TransactionManager.executeInTransaction()` ouvre
  une connexion liée au thread (`ThreadLocal`) ; tous les repositories appelés dans le bloc
  l'utilisent ; commit à la fin, rollback sur toute exception. Le service décide *où* commence
  la transaction, la couche JDBC décide *comment*.
- **Commande atomique et sans interblocage** : toutes les lignes sont contrôlées (verrou
  `FOR UPDATE`) **avant** toute écriture, dans l'ordre croissant des identifiants (`TreeMap`)
  pour éviter les deadlocks entre deux commandes concurrentes. Le `UPDATE … WHERE stock >= ?`
  reste en place comme seconde barrière.
- **Lecture des commandes sans N+1** : les lignes de toutes les commandes listées sont chargées
  en une seule requête `IN (…)`.
- **Sans framework** : l'injection de dépendances est faite à la main dans `AppContext`, et le
  routage REST par un petit socle (`AbstractApiServlet`). Le projet reste fidèle à l'esprit
  « Servlets / JSP / JDBC sans Spring » du cours, tout en appliquant les mêmes principes.

### Principes appliqués

- **S**RP : une classe = une responsabilité (SQL, règle, routage HTTP, sérialisation).
- **O**CP : nouvelle ressource REST = nouvelle sous-classe de `AbstractApiServlet`.
- **D**IP : les services dépendent d'interfaces (`ProduitRepository`, `TransactionManager`),
  ce qui permet les implémentations en mémoire utilisées dans les tests unitaires.
- **DRY** : une seule implémentation des règles pour les deux présentations.

## 5. Correspondance des fichiers

| v1 | v2 |
|----|----|
| `util/DBUtil` | `config/DatabaseConfig`, `config/DriverManagerConnectionFactory`, `repository/jdbc/JdbcTransactionManager` |
| `dao/ProduitDAO` | `repository/ProduitRepository` + `repository/jdbc/JdbcProduitRepository` |
| `dao/CommandeDAO` | `service/CommandeService` + `repository/jdbc/JdbcCommandeRepository` + `JdbcClientRepository` |
| `web/*Servlet` | `web/view/*Servlet` (allégées, héritent de `AbstractViewServlet`) |
| — | `web/api/*` (API REST), `web/filter/*`, `dto/*`, `exception/*`, `model/Commande…` |
| JSP (en-tête dupliqué ×5) | JSP + `views/fragments/*.jspf`, `erreur.jsp`, `web.xml` |

## 6. Pistes d'évolution

Pool de connexions (HikariCP, en remplaçant seulement `ConnectionFactory`), authentification
et rôles pour les opérations d'écriture de l'API (création de produits, changement de statut),
pagination des listes, jeton CSRF sur le formulaire JSP, documentation interactive Swagger UI
à partir de `docs/openapi.yaml`.
