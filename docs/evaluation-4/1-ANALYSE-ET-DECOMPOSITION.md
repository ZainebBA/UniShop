# 1. Analyse de UniShop et décomposition en microservices

## 1.1 Point de départ : le monolithe

L'application de l'évaluation 2 est un **monolithe modulaire** :
- un seul WAR et une seule base MySQL (`unishop_db`) ;
- des couches propres (modèle, dépôts, services, présentation JSP et API REST).

| Fonctionnalité métier | Classes du monolithe | Données utilisées |
|-----------------------|----------------------|-------------------|
| Consulter le catalogue, rechercher, filtrer par catégorie | `ProduitService`, `JdbcProduitRepository` | `Produit` |
| Administrer les produits (créer, modifier, supprimer) | `ProduitService` | `Produit` (+ lecture de `LigneCommande` pour interdire la suppression) |
| Passer une commande multi-produits | `CommandeService.passerCommande` | `Produit` (verrou, stock), `Client`, `Commande`, `LigneCommande` |
| Suivre le cycle de vie (validée, expédiée, livrée, annulée) | `CommandeService.changerStatut`, `StatutCommande` | `Commande`, `Produit` (stock restitué à l'annulation) |
| Identifier le client (par e-mail) | `JdbcClientRepository` | `Client` |
| Informer le client | — (absent ; ajouté par des services partenaires dans l'évaluation 3) | — |

### Ce qui couple les fonctionnalités dans le monolithe

1. **Une transaction couvre plusieurs domaines.** `passerCommande` verrouille `Produit`,
   écrit `Client`, `Commande` et `LigneCommande` dans la même transaction JDBC.
2. **Des clés étrangères traversent les domaines** : `Commande.client_id → Client`,
   `LigneCommande.produit_id → Produit`.
3. **Les jointures traversent les domaines** : la lecture d'une commande joint `Produit`
   pour afficher le nom de chaque article.
4. **Tout est déployé ensemble.** Faire évoluer le catalogue oblige à redéployer les
   commandes ; un pic de consultation du catalogue oblige à dimensionner toute
   l'application.

Ces couplages indiquent les frontières à découper et ce qu'il faudra remplacer :
- la transaction commune → une **saga** ;
- les clés étrangères → des **identifiants et des copies** ;
- les jointures → des **données recopiées**.

## 1.2 Identification des services candidats

Démarche de type **conception pilotée par le domaine** (DDD). On regroupe ce qui change
ensemble et qui partage le même vocabulaire, afin d'obtenir des **contextes bornés**. On
évalue ensuite chaque candidat sur six critères.

| Candidat | Cohésion métier | Données qu'il possède | Rythme d'évolution | Charge | Autonomie possible | Décision |
|----------|-----------------|-----------------------|-------------------|--------|-------------------|----------|
| **Catalogue et stock** | forte (produit, prix, catégorie, stock) | `Produit`, `Reservation` | fréquent (offre, prix) | **très lue** (navigation) | oui | ✅ **extrait** |
| **Clients** | forte (identité, historique d'achat) | `Client` | faible | faible | oui | ✅ **extrait** |
| **Commandes** | forte (panier validé, lignes, cycle de vie) | `Commande`, `LigneCommande` | moyen | pics (soldes) | oui, à condition de dépendre du catalogue par contrat | ✅ **extrait** |
| **Notifications** | forte (messages clients) | `Notification` | indépendant (canaux, gabarits) | variable | totale (réactif) | ✅ **extrait** (nouveau) |
| Recherche | fait partie du catalogue (mêmes données, même équipe) | — | lié au catalogue | — | — | ❌ reste dans Catalogue |
| Stock séparé du catalogue | possible (contexte « Inventaire ») | `Stock` | — | — | — | ❌ reporté (voir 1.4) |
| Paiement, Livraison | hors du périmètre du monolithe (traités dans l'évaluation 3) | — | — | — | — | ❌ hors périmètre |

## 1.3 Décomposition retenue

![Architecture](images/architecture-microservices.png)

| Microservice | Port | Responsabilité | Base | Rôle dans les échanges |
|--------------|------|----------------|------|------------------------|
| `service-catalogue` | 8101 | produits, catégories, recherche, **réservation et libération du stock** | H2 `catalogue` | fournisseur REST (public et interne), publie `StockFaible`, consomme `CommandeAnnulee` |
| `service-client` | 8102 | clients, identification par e-mail, statistiques d'achat | H2 `clients` | fournisseur REST, consomme `CommandeCreee` et `CommandeAnnulee` |
| `service-commande` | 8103 | commandes, lignes, cycle de vie, **coordination de la saga de création** | H2 `commandes` (+ outbox) | consommateur REST (client, catalogue), publie les événements de commande |
| `service-notification` | 8104 | messages envoyés aux clients et à l'administrateur | H2 `notifications` | consommateur d'événements uniquement |
| `passerelle-api` | 8080 | point d'entrée unique, routage, interface web | — | relais HTTP |
| `bus-evenements` | 8090 / 61616 | transport des événements (broker Artemis) | journal sur disque | infrastructure |

### Une base par service : comment les données du monolithe sont réparties

| Table du monolithe | Nouveau propriétaire | Ce qui remplace les liens entre tables |
|--------------------|----------------------|----------------------------------------|
| `Produit` | Catalogue | — |
| *(nouvelle)* `Reservation`, `LigneReservation` | Catalogue | la réservation porte la **référence de commande** (`CMD-…`), qui sert de clé d'idempotence |
| `Client` | Client | `Commande.clientId` est un **identifiant** du service Client, sans clé étrangère ; `clientNom` et `clientEmail` sont **recopiés** dans la commande |
| `Commande`, `LigneCommande` | Commande | `LigneCommande.produitId` est un identifiant ; `produitNom` et `prixUnitaire` sont **figés** au moment de l'achat (renvoyés par la réservation) |
| *(nouvelle)* `EvenementSortant` | Commande | outbox transactionnelle |
| *(nouvelles)* `EvenementTraite` | Catalogue, Client | mémoire d'idempotence des abonnés |
| *(nouvelle)* `Notification` | Notification | `evenementId` unique |
| *(nouvelle)* statistiques dans `Client` | Client | **donnée dérivée** alimentée par événements, au lieu d'une jointure entre services |

**Conséquence.** La lecture d'une commande n'appelle aucun autre service : nom et prix des
articles sont dans sa propre base. Elle fonctionne même si le catalogue est arrêté.

## 1.4 Justification des choix de décomposition

**Pourquoi le stock reste dans le catalogue.** La réservation doit vérifier puis
décrémenter le stock **atomiquement**, avec le prix courant du produit. Séparer stock et
produit imposerait une coordination de plus à chaque commande, sans bénéfice à cette
échelle. La frontière reste nette : le stock ne se modifie que par l'API de réservation.
Il pourra devenir un service « Inventaire » le jour où des entrepôts multiples le
justifieront.

**Pourquoi les clients forment un service à part.** Leur cycle de vie (inscription, données
personnelles) est indépendant des commandes. Cela isole les données personnelles (RGPD)
dans un seul service, et permet d'y ajouter plus tard authentification et fidélité sans
toucher aux commandes.

**Pourquoi un service de notification.** C'est le cas typique du microservice réactif. Il
ne bloque jamais une vente, il peut tomber en panne sans conséquence immédiate, et il
évolue seul (nouveau canal SMS, nouveaux gabarits). Il illustre l'intérêt des événements :
aucun producteur ne le connaît.

**Pourquoi le service Commande coordonne la création.** La création est un processus court
en trois étapes (client, stock, enregistrement) qui exige une réponse immédiate au client.
Une saga **orchestrée** dans le service propriétaire du résultat (la commande) est plus
simple à suivre et à compenser qu'une chorégraphie à quatre acteurs. Les réactions
secondaires (statistiques, notifications, restitution du stock) sont, elles,
**chorégraphiées** par événements.

**Granularité.** Quatre services métier correspondent à quatre contextes bornés réels.
Découper plus finement (un service « Recherche », un service « Prix »...) multiplierait les
appels réseau et les déploiements sans autonomie supplémentaire : on éviterait ainsi un
« monolithe distribué ».

## 1.5 Migration depuis le monolithe (Strangler Fig)

1. Placer la passerelle devant le monolithe : toutes les routes y pointent.
2. Extraire `service-notification`. Il est sans risque : purement additif et réactif.
3. Extraire `service-catalogue`, recopier `Produit`, puis basculer `/api/produits` et
   `/api/categories`.
4. Extraire `service-client`, puis `service-commande`, en remplaçant la transaction unique
   par la saga.
5. Le monolithe ne reçoit plus de trafic : on le retire.

Les **URL et les corps de requête publics sont identiques** à ceux de l'évaluation 2
(`POST /api/commandes {client, lignes}`, `PATCH /api/commandes/{id} {statut}`,
`GET /api/produits?q=`, …). Une seule différence dans les réponses : le client d'une
commande est renvoyé à plat (`clientId`, `clientNom`, `clientEmail`), et un numéro métier
`numero` apparaît. Un client de l'API existante n'a donc qu'un détail d'affichage à
adapter.
