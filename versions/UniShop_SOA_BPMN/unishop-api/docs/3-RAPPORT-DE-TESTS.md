# UniShop — Stratégie et rapport de tests

## 1. Stratégie : trois niveaux + recette manuelle

```
            ▲  Recette sur l'application déployée (Tomcat + MySQL)
            │    tests-api/test-api.sh (28 appels curl) · Postman (27 requêtes) · api-tests.http
            │
            │  Bout en bout HTTP — ApiEndToEndTest (19 tests)
            │    Tomcat embarqué + vraies Servlets + services + JDBC sur H2
            │
            │  Intégration JDBC — JdbcRepositoryTest (9 tests)
            │    SQL réel sur H2 en mode MySQL, commit / rollback
            │
            │  Unitaires — 22 tests
            │    modèle + services avec dépôts en mémoire (aucune base, < 1 s)
```

Chaque niveau vérifie un échange différent entre composants :

| Échange vérifié | Test |
|-----------------|------|
| Service ↔ règles du modèle (stock, total, statuts) | `CommandeServiceTest`, `ProduitServiceTest`, `StatutCommandeTest`, `CommandeTest` |
| Service ↔ Repository (contrat d'interface) | tests unitaires avec `InMemory*Repository` |
| Repository ↔ base (SQL, clés générées, contraintes) | `JdbcRepositoryTest` |
| Service ↔ TransactionManager (commit / rollback) | `JdbcRepositoryTest.rollback`, `commandeAtomique` |
| Client HTTP ↔ Filtre ↔ Servlet ↔ Service ↔ Base | `ApiEndToEndTest` |
| Front-end JavaScript ↔ API | `api-client.html` (manuel) |

## 2. Lancer les tests

```bash
mvn test                          # 50 tests JUnit (aucun MySQL ni Tomcat requis)
mvn clean package                 # tests + construction de target/UniShop.war
```
Après déploiement sur Tomcat + MySQL :
```bash
./tests-api/test-api.sh           # ou BASE=http://hote:8080/UniShop/api ./tests-api/test-api.sh
```
Postman : *Import* → `tests-api/UniShop.postman_collection.json` → *Run collection*.

## 3. Cas de test

### 3.1 Unitaires (22)

| Classe | Cas vérifiés |
|--------|--------------|
| `StatutCommandeTest` (3) | transitions depuis EN_ATTENTE ; EXPEDIEE non annulable ; LIVREE/ANNULEE terminaux |
| `CommandeTest` (3) | total = Σ sous-totaux en `BigDecimal` exact ; total vide = 0 ; disponibilité selon stock |
| `ProduitServiceTest` (8) | recherche vide = catalogue ; recherche nom/catégorie insensible à la casse ; 404 ; création avec nettoyage des espaces ; **toutes** les erreurs de validation renvoyées ; modification / 404 ; suppression interdite si commandé ; catégories |
| `CommandeServiceTest` (8) | commande multi-lignes (total 218,70, stock décrémenté, 1 transaction) ; fusion de lignes ; **stock insuffisant ⇒ aucune écriture** ; produit inexistant ; validation (e-mail, quantité, lignes vides, requête nulle, pas de transaction ouverte) ; client réutilisé par e-mail ; annulation qui restitue le stock + double annulation refusée ; transitions de statut |

### 3.2 Intégration JDBC sur H2 (9)

`findAll` trié ; `search` + neutralisation des jokers `%` et `_` ; catégories ; CRUD complet ;
`decrementerStock` refusant le stock négatif ; enregistrement/relecture d'une commande avec
client, lignes, date et statut ; **rollback** après exception ; commande atomique via le
service sur JDBC (2ᵉ ligne en échec ⇒ 0 commande, 0 ligne, 0 client, stocks intacts) ;
commande puis annulation restituant le stock en base.

### 3.3 Bout en bout HTTP (19)

| Ressource | Cas |
|-----------|-----|
| `/api/health`, `/api` | 200 UP ; index ; route inconnue → 404 JSON |
| `/api/produits` | liste (JSON UTF-8, accents, tri, CORS) ; filtres `q` / `categorie` ; détail 200 / 404 / 400 ; POST 201 + `Location` réutilisable ; POST invalide 400 + détails ; 415 / JSON mal formé / champ inconnu ; PUT 200 / 404 ; DELETE 204 → 404, 409 si commandé ; 405 + `Allow` |
| `/api/categories` | liste triée ; produits d'une catégorie |
| `/api/commandes` | POST multi-lignes 201 (total, stock en base) ; **409 + rollback vérifié en base** ; 404 / 400 détaillé / type invalide ; liste + filtre e-mail ; PATCH 200 / 409 / 400 ; annulation 200 + stock restitué, puis 409 |
| CORS | pré-vérification `OPTIONS` → 204 + en-têtes |

## 4. Résultats

### 4.1 Exécutés lors de la préparation du livrable

L'environnement de préparation n'avait pas accès au dépôt Maven Central : `mvn test` n'a
donc pas pu y être lancé. Les vérifications suivantes ont été faites à la place :

| Vérification | Résultat |
|--------------|----------|
| Compilation de tout le code (main + tests) avec `javac -Xlint:all` | ✅ 0 erreur, 0 avertissement |
| 22 tests unitaires (modèle + services) exécutés | ✅ 22 / 22 réussis |
| Servlets REST appelées directement (36 scénarios : routage, codes HTTP, JSON, erreurs, CORS, HEAD) | ✅ 36 / 36 |
| `test-api.sh` contre l'API exposée en HTTP (services sur dépôts en mémoire) | ✅ 27 / 28 — le seul écart (`DELETE` d'un produit commandé) vient du dépôt en mémoire, qui ne suit pas les références de commandes ; ce cas est couvert en base par `JdbcRepositoryTest` et `ApiEndToEndTest` |

### 4.2 À exécuter sur votre poste (`mvn test`)

Résultat attendu :
```
[INFO] Tests run: 50, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```
Joindre ici la capture de la console Maven, du *Runner* Postman et de `test-api.sh`
exécutés sur votre installation (Tomcat 11 + MySQL 8).

## 5. Anomalies de la v1 mises en évidence par les tests

| Scénario | v1 | v2 |
|----------|----|----|
| Commande de 2 produits différents | impossible | 201, une commande avec 2 lignes |
| Deux commandes avec le même e-mail | 2 lignes `Client` dupliquées | client réutilisé |
| Recherche `%` | renvoie tout le catalogue | recherche littérale, 0 résultat |
| Erreur SQL pendant la commande | message SQL affiché à l'utilisateur | message générique, détail dans les logs |
| Consultation / annulation d'une commande | impossible | `GET` / `PATCH` / `annulation` avec restitution du stock |
