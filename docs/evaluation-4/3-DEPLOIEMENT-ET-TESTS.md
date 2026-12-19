# 3. Déploiement et tests

## 3.1 Déploiement local (sans Docker)

Prérequis : **JDK 17+** et **Maven 3.9+** ; pour les scripts, `curl` et `python3`.

```bash
mvn -DskipTests package        # construit les 6 jars (ou « mvn package » pour lancer aussi les tests)
./scripts/demarrer.sh          # Windows : .\scripts\demarrer.ps1
```
Ordre de démarrage : bus → services métier → passerelle. Le script attend que chaque
service réponde sur `/actuator/health`.

| Processus | URL | Console de la base |
|-----------|-----|--------------------|
| passerelle-api | http://localhost:8080 (interface web) · `/passerelle/sante` | — |
| service-catalogue | http://localhost:8101/api/produits | http://localhost:8101/h2-console — `jdbc:h2:mem:catalogue` |
| service-client | http://localhost:8102/api/clients | http://localhost:8102/h2-console — `jdbc:h2:mem:clients` |
| service-commande | http://localhost:8103/api/commandes | http://localhost:8103/h2-console — `jdbc:h2:mem:commandes` |
| service-notification | http://localhost:8104/api/notifications | http://localhost:8104/h2-console — `jdbc:h2:mem:notifications` |
| bus-evenements | tcp://localhost:61616 · http://localhost:8090/actuator/health | (journal Artemis dans `bus-evenements/data/`) |

Identifiants H2 : `sa`, mot de passe vide. Les journaux sont dans `logs/`. Pour arrêter :
`./scripts/arreter.sh`, ou `./scripts/arreter.sh service-notification` pour un seul
service.

Lancement d'un service seul (sans les scripts) :
`cd service-catalogue && mvn spring-boot:run`.
Variables utiles : `BUS_URL`, `CATALOGUE_URL`, `CLIENT_URL`, `COMMANDE_URL`,
`NOTIFICATION_URL`.

## 3.2 Stratégie de test

| Niveau | Ce qui est testé | Outil | Où |
|--------|------------------|-------|-----|
| **Service isolé** | contrat REST, règles, base du service ; les **autres services sont simulés** (doublures Mockito) | `@SpringBootTest` + MockMvc + H2 | `src/test` de chaque service (20 tests) |
| **Passerelle** | table de routage, masquage des API internes | JUnit | `passerelle-api/src/test` |
| **Bout en bout** | l'architecture déployée, uniquement via la passerelle : routage, saga, événements, cohérence à terme, erreurs | `scripts/tests-e2e.sh` (curl) | 22 vérifications |
| **Résilience** | panne de Notification (commande acceptée, message livré au redémarrage), panne du Catalogue (503) | `scripts/tests-e2e.sh --pannes` | 4 vérifications de plus |

Tests par service :
- **Catalogue** (6) : catalogue public et 404 en problem+json ; réservation tout ou rien,
  prix figés, rejeu idempotent ; stock insuffisant → 409 détaillé sans réservation
  partielle ; produit inconnu → 404 ; validation → 400 ; libération idempotente ;
  événement d'annulation appliqué une seule fois ; suppression interdite d'un produit
  réservé.
- **Client** (3) : identification idempotente, insensible à la casse ; inscription
  201 / 409 / 400 ; statistiques par événements, redélivrance ignorée.
- **Commande** (7) : saga nominale (client, réservation, commande et événement dans
  l'outbox) ; 409 du catalogue propagé, sans commande ni événement ; catalogue injoignable
  → 503 et libération préventive ; validation sans appel distant ; annulation par
  événement (aucun appel synchrone au catalogue) ; transitions ; relais de l'outbox vers
  le topic.
- **Notification** (2) : message créé une seule fois ; alerte de stock faible ; type
  inconnu ignoré.
- **Passerelle** (2) : routage par préfixe, routes internes masquées.

## 3.3 Résultats

L'environnement de préparation n'avait pas accès au dépôt Maven Central : les jars Spring
n'ont donc pas pu être téléchargés, ni `mvn test` lancé. Les vérifications suivantes ont
été faites à la place.

| Vérification | Résultat |
|--------------|----------|
| Compilation des 6 applications (`javac -Xlint:all`) contre les signatures des API Spring Boot, JPA, JMS et Servlet | ✅ 0 erreur |
| **Simulation en un seul processus** : le vrai code métier, les vrais écouteurs et le vrai format JSON des événements, branchés sur des dépôts en mémoire et un bus simulé (topics et sélecteurs) | ✅ 23/23 — voir le détail ci-dessous |
| **Passerelle** en HTTP réel : relais vers un service factice, propagation de `X-Correlation-Id`, réécriture de `Location`, filtrage des en-têtes, API internes masquées, 404, 503 quand un service est arrêté | ✅ 11/11 |
| `mvn test` (20 tests JUnit), `scripts/tests-e2e.sh` (22 vérifications, 26 avec `--pannes`) | ⏳ à exécuter sur votre poste |

Détail de la simulation :
- commande multi-produits : total figé, stock réservé, événement en attente dans
  l'outbox puis publié ; statistiques client et notifications mises à jour ;
  `StockFaible` publié ;
- annulation : **le stock n'est pas restitué tout de suite**, puis il l'est après
  l'événement (cohérence à terme) ;
- redélivrance d'un même événement ignorée par les 3 abonnés ;
- stock insuffisant : 409 sans aucun effet ;
- panne de la base commandes après la réservation : **compensation** effectuée ;
- catalogue arrêté : 503 ;
- **bus arrêté** : commande acceptée, événement conservé dans l'outbox puis livré au
  retour du bus.

Résultat attendu sur votre poste :
```
$ mvn package           → BUILD SUCCESS, 20 tests répartis sur 5 modules, Failures: 0
$ ./scripts/tests-e2e.sh --pannes
...
Résultat : 26 réussi(s), 0 échoué(s)
```
Joindre ici ces sorties et une capture de l'interface (http://localhost:8080).

## 3.4 Scénario de démonstration (soutenance)

1. Ouvrir http://localhost:8080 : les pastilles en haut montrent les 6 processus actifs.
2. Ajouter 2 souris et 1 écran au panier, puis commander. Le stock baisse **aussitôt**
   (appel synchrone). La notification et les statistiques du client apparaissent **une
   seconde plus tard** (événements).
3. Annuler la commande : le statut change tout de suite ; le stock revient **après**
   (événement `CommandeAnnulee` traité par le catalogue).
4. `./scripts/arreter.sh service-notification` : les commandes restent possibles et la
   pastille passe au rouge. `./scripts/demarrer.sh` : les messages en attente arrivent.
5. `./scripts/arreter.sh bus-evenements` : les commandes restent possibles et les
   événements s'accumulent (`GET /api/commandes/evenements`, `datePublication` vide).
   Relancer le bus : ils partent.
6. `./scripts/arreter.sh service-catalogue` : la commande échoue proprement (503 qui
   nomme le service), le reste du site fonctionne.
7. Dans `logs/`, rechercher un `X-Correlation-Id` : la même requête est visible dans la
   passerelle, la commande, le client, le catalogue et la notification.
