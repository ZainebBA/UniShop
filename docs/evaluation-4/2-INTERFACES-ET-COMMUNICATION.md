# 2. Interfaces de communication et justification des échanges

## 2.1 Deux modes de communication, choisis au cas par cas

![Séquence](images/sequence-commande.png)

| Échange | Mode | Pourquoi ce mode |
|---------|------|------------------|
| Client web → services | **REST synchrone** via la passerelle | requête/réponse attendue par un utilisateur |
| Commande → Client : identifier le client | **REST synchrone** | l'identifiant client est **nécessaire** pour enregistrer la commande |
| Commande → Catalogue : réserver le stock | **REST synchrone** | le client doit savoir **tout de suite** si sa commande est acceptée (sinon 409), et les prix figés sont nécessaires pour calculer le total |
| Commande → Catalogue : libérer (compensation de la saga) | **REST synchrone** | annulation immédiate d'une étape de la saga en échec |
| Commande → *(tous)* : commande créée / statut modifié / annulée | **événement asynchrone** | le producteur n'a pas besoin de réponse ; les abonnés réagissent à leur rythme ; on peut ajouter un abonné sans modifier le producteur |
| Annulation → restitution du stock | **événement asynchrone** | ne doit pas échouer si le catalogue est momentanément arrêté : l'événement attend dans le bus. La cohérence est rétablie **à terme** (quelques millisecondes en temps normal) |
| Catalogue → administrateur : stock faible | **événement asynchrone** | information, pas une commande |

**Règle appliquée.** On utilise le synchrone seulement quand la réponse conditionne ce que
l'appelant fait **immédiatement**. Tout le reste passe par événements, ce qui réduit le
couplage temporel : un service arrêté ne bloque pas les autres.

## 2.2 Contrats REST

Toutes les erreurs suivent le même format, **`application/problem+json` (RFC 7807)**, quel
que soit le service :
```json
{ "type": "https://unishop.tn/erreurs/regle-metier", "title": "Conflict", "status": 409,
  "detail": "Stock insuffisant.", "service": "service-catalogue", "correlationId": "4b1f…",
  "details": { "5": "Écran 24 pouces : 6 disponible(s), 50 demandé(s)" } }
```

### API publiques (exposées par la passerelle :8080)

| Service | Méthode et URL | Codes |
|---------|----------------|-------|
| Catalogue | `GET /api/produits?q=&categorie=` · `GET /api/produits/{id}` | 200, 404 |
| Catalogue | `POST /api/produits` · `PUT /api/produits/{id}` · `DELETE /api/produits/{id}` | 201, 200, 204, 400, 404, 409 |
| Catalogue | `GET /api/categories` · `GET /api/categories/{nom}/produits` | 200 |
| Client | `GET /api/clients[?email=]` · `GET /api/clients/{id}` · `POST /api/clients` | 200, 201, 400, 404, 409 |
| Commande | `POST /api/commandes` `{client:{nom,email}, lignes:[{produitId,quantite}]}` | 201, 400, 404, 409, **503** |
| Commande | `GET /api/commandes[?email=]` · `GET /api/commandes/{id}` | 200, 404 |
| Commande | `PATCH /api/commandes/{id}` `{statut}` · `POST /api/commandes/{id}/annulation` | 200, 400, 404, 409 |
| Commande | `GET /api/commandes/evenements` (outbox, pour l'observation) | 200 |
| Notification | `GET /api/notifications[?destinataire=]` | 200 |
| Passerelle | `GET /passerelle/sante` (santé agrégée) | 200 |

### API internes (entre services, **jamais routées** par la passerelle)

| Fournisseur | Méthode et URL | Consommateur | Contrat |
|-------------|----------------|--------------|---------|
| Catalogue | `POST /api/stock/reservations` `{reference, lignes:[{produitId, quantite}]}` | Commande | tout ou rien ; **idempotent par `reference`** ; renvoie `{reference, statut, montantTotal, lignes:[{produitId, produitNom, quantite, prixUnitaire}]}` ; 404 si produit inconnu, 409 si stock insuffisant (détail par produit) |
| Catalogue | `POST /api/stock/reservations/{reference}/liberation` | Commande | compensation, **idempotente** |
| Catalogue | `GET /api/stock/reservations/{reference}` | (exploitation) | |
| Client | `POST /api/clients/identification` `{nom, email}` | Commande | trouve le client par e-mail, sinon l'inscrit ; **idempotent** |

La passerelle répond 404 à `/api/stock/**` et à `/api/clients/identification` (clé
`passerelle.chemins-internes`) : un client externe ne peut pas réserver du stock
lui-même.

## 2.3 Contrats d'événements

Transport : broker **ActiveMQ Artemis** (JMS 2.0), message texte JSON. La propriété JMS
`type` porte le type de l'événement, ce qui permet aux abonnés de filtrer par
**sélecteur**.

Enveloppe commune :
```json
{ "id": "9f0c…", "type": "CommandeCreee", "date": "2026-12-18T10:20:31Z",
  "source": "service-commande", "correlationId": "4b1f…", "donnees": { … } }
```

| Topic | Type | Producteur | Données | Abonnés (nom d'abonnement durable) |
|-------|------|------------|---------|------------------------------------|
| `unishop.commandes` | `CommandeCreee` | Commande | `commandeId, numero, clientId, clientNom, clientEmail, statut, montantTotal, lignes[]` | Client (`service-client`), Notification (`service-notification.commandes`) |
| `unishop.commandes` | `CommandeStatutModifie` | Commande | idem + `ancienStatut, nouveauStatut` | Notification |
| `unishop.commandes` | `CommandeAnnulee` | Commande | idem + `ancienStatut` | **Catalogue** (`service-catalogue`, restitue le stock), Client, Notification |
| `unishop.catalogue` | `StockFaible` | Catalogue | `produitId, nom, stock, seuil` | Notification (`service-notification.catalogue`) |

Les événements sont des **faits passés** (« commande annulée »), pas des ordres
(« restitue le stock »). Le producteur ignore qui écoute. Le catalogue a décidé seul de
réagir à une annulation.

## 2.4 Mécanismes de fiabilité

| Problème propre aux microservices | Solution mise en œuvre | Où |
|-----------------------------------|------------------------|-----|
| Pas de transaction couvrant plusieurs bases | **Saga** : identification, réservation, enregistrement ; si l'enregistrement échoue → **compensation** (libération) | `CommandeService.passerCommande` |
| La commande est enregistrée mais l'événement est perdu (bus arrêté, plantage) | **Outbox transactionnelle** : l'événement est écrit dans la même transaction que la commande, puis envoyé par un relais planifié, dans l'ordre | `EvenementSortant`, `PublieurOutbox` |
| Un message reçu deux fois (relais rejoué, redélivrance) | **Abonnés idempotents** : table `EvenementTraite` ou contrainte unique `evenementId`, dans la même transaction que l'effet | Catalogue, Client, Notification |
| Un abonné est arrêté quand l'événement est publié | **Abonnement durable partagé** (JMS 2.0) et messages persistés par le broker : livrés au redémarrage ; s'il y a plusieurs instances, une seule traite chaque message | `ConfigurationJms` |
| Échec pendant le traitement d'un événement | session JMS transactionnelle : exception → le message est **redélivré** | écouteurs `@JmsListener` |
| Service appelé lent ou arrêté | délais (connexion 2 s, lecture 5 s) puis **503** explicite ; réservation incertaine (délai dépassé) → libération préventive idempotente | `ConfigurationClientsRest`, `ErreursDistantes` |
| Double réservation si le service Commande rejoue un appel | réservation **idempotente** par référence de commande | `StockService.reserver` |
| Concurrence sur le stock | verrou pessimiste, dans l'ordre des identifiants (pas d'interblocage), et `@Version` | `ProduitRepository.verrouiller` |
| Suivre une requête à travers 4 services | en-tête **`X-Correlation-Id`** créé par la passerelle, propagé aux appels REST et aux événements, et présent dans chaque ligne de journal `[service,cid]` | `CorrelationFilter` |
| Évolution des contrats | **lecteur tolérant** : champs inconnus ignorés, types d'événement inconnus ignorés ; ajout de champs sans rupture | DTO `record`, `NotificationService.rediger` |

## 2.5 Choix d'infrastructure (contrainte : Spring Boot seul, sans Docker)

| Besoin | Solution courante | Choix ici | Justification |
|--------|-------------------|-----------|---------------|
| Point d'entrée unique | Spring Cloud Gateway | **passerelle maison** en Spring Boot (relais HTTP générique) | même rôle : routage, masquage des API internes, corrélation, CORS, santé agrégée ; environ 150 lignes lisibles |
| Découverte de services | Eureka, Consul | **découverte statique** : URL en configuration (`services.*.url`, `passerelle.routes`), surchargeables par variables d'environnement | ports fixes en local ; Eureka n'apporterait rien sans mise à l'échelle dynamique |
| Bus de messages | RabbitMQ, Kafka (installés à part ou via Docker) | **Artemis embarqué** dans une application Spring Boot (`bus-evenements`) | vrai broker (persistance, abonnements durables, sélecteurs) lancé par `java -jar`, sans installation |
| Bases de données | PostgreSQL par service | **H2 en mémoire**, une instance par service | démarrage immédiat ; l'isolement des données est réel (processus séparés) ; console : `http://localhost:81xx/h2-console` |
| Bibliothèque commune | module partagé | **aucune** : quelques classes transverses (corrélation, erreurs) sont **dupliquées** | évite le couplage de version entre services ; les contrats sont documentés, pas partagés en Java |

Pour passer en production, il suffit de changer ces quatre briques (PostgreSQL,
découverte, broker managé, Spring Cloud Gateway) **par configuration**. Le code métier ne
change pas.
