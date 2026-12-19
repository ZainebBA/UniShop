# Évaluation 3 — Évolution de UniShop vers une architecture SOA orchestrée par BPMN

## 1. Ce qui a été réalisé

| Livrable | Emplacement |
|----------|-------------|
| Processus BPMN 2.0 **exécutable** (Camunda 7) | `orchestrateur-bpmn/src/main/resources/bpmn/processus-commande.bpmn` (s'ouvre dans Camunda Modeler) |
| Moteur d'orchestration + façade REST + consommateurs des services | `orchestrateur-bpmn/` (Spring Boot 3.3, Camunda 7.22, port 8081) |
| Service Web UniShop (API REST de l'évaluation 2, inchangée) | `unishop-api/` (Tomcat, port 8080) |
| Services Web partenaires : Paiement, Livraison, Notification | `services-partenaires/` (port 8082) |
| Tests du processus sur un vrai moteur BPMN (9 scénarios) | `orchestrateur-bpmn/src/test/…/ProcessusCommandeTest.java` |
| Démonstration de bout en bout | `scripts/demo.sh`, `scripts/Orchestrateur.postman_collection.json`, `scripts/orchestrateur.http` |
| Diagrammes | `docs/images/processus-commande.png`, `docs/images/architecture.png` |

## 2. Architecture orientée services

![Architecture](images/architecture.png)

Quatre **fournisseurs de services**, chacun autonome, avec son propre processus, sa
propre base ou mémoire et son propre contrat HTTP/JSON :

| Service | Fournisseur | Opérations utilisées par le processus |
|---------|-------------|----------------------------------------|
| Catalogue et commandes | UniShop (Servlets/JDBC/MySQL, Tomcat) | `GET /api/produits/{id}`, `POST /api/commandes`, `PATCH /api/commandes/{id}`, `POST /api/commandes/{id}/annulation` |
| Paiement | services partenaires (serveur HTTP du JDK) | `POST /paiements` (201 autorisé / 402 refusé), `POST /paiements/{id}/remboursement` |
| Livraison | services partenaires | `POST /livraisons` avec `callbackUrl`, puis **rappel asynchrone** de l'appelant |
| Notification | services partenaires | `POST /notifications` |

Un **orchestrateur** (Camunda 7) en est à la fois :
- le **consommateur** : chaque tâche de service BPMN appelle un service Web par un
  délégué Java (`delegate/`) qui passe par une interface de contrat (`UniShopApi`,
  `PartenairesApi`) et un client HTTP générique (`JsonHttpClient`) ;
- le **fournisseur d'un service composite** « traiter une commande », exposé par sa
  façade REST (`/api/processus/...`) et par l'API REST standard du moteur (`/engine-rest`).

Le client final n'appelle donc plus cinq services dans le bon ordre : il dépose une
demande (`POST /api/processus/commandes` → `202 Accepted`) et suit son avancement.

### Exposer et consommer les fonctionnalités UniShop

- **Exposition** : l'API REST de l'évaluation 2 est réutilisée **sans modification**.
  C'est le critère d'un bon service : il a été conçu sans connaître l'orchestrateur et il
  est pourtant réutilisé tel quel dans un nouveau processus.
- **Consommation** : `HttpUniShopApi` traduit le contrat REST en opérations métier
  (`produit`, `creerCommande`, `changerStatut`, `annulerCommande`) et les codes HTTP en
  signaux exploitables : `404` → produit absent, `409` → règle métier violée, `5xx` ou
  injoignable → panne technique.

## 3. Le processus BPMN « Traitement d'une commande »

![Processus BPMN](images/processus-commande.png)

Le diagramme est une **collaboration** BPMN :
- au centre, le participant **exécutable**, c'est-à-dire l'orchestrateur ;
- en haut et en bas, deux participants **repliés** (boîtes noires), qui représentent les
  fournisseurs de services ;
- chaque appel de service est un **flux de message** (tirets). On voit d'un coup d'œil
  que seul l'orchestrateur parle aux services et que les services ne se parlent jamais
  entre eux.

### Déroulement

| # | Élément BPMN | Type | Service appelé | Résultat / décision |
|---|--------------|------|----------------|---------------------|
| 1 | Commande reçue | événement de début (formulaire) | — | variables `clientNom`, `clientEmail`, `lignesJson`, `adresseLivraison`, `moyenPaiement` |
| 2 | Vérifier la disponibilité | tâche de service, **async** | UniShop `GET /api/produits/{id}` | `disponible`, `montantEstime`, `motifRefus` |
| 3 | Produits disponibles ? | passerelle exclusive | — | `${disponible}` ; sinon on informe le client et le processus se termine |
| 4 | Créer la commande | tâche de service | UniShop `POST /api/commandes` | `commandeId`, `montantTotal` ; **erreur BPMN** `STOCK_INSUFFISANT` en bordure si UniShop répond 409 |
| 5 | Débiter le paiement | tâche de service, **async** | Paiement `POST /paiements` | `transactionId` ; **erreur BPMN** `PAIEMENT_REFUSE` si 402 |
| 6 | Montant > seuil ? | passerelle exclusive | — | `${montantTotal > seuilValidation}` (500 TND) |
| 7 | Valider la commande | **tâche humaine**, groupe `gestionnaires` | — | `approuve`, `commentaireValidation` (Tasklist ou façade REST) |
| 8 | Approuvée ? | passerelle exclusive | — | si refus : événement de **compensation** |
| 9 | Confirmer la commande | tâche de service | UniShop `PATCH … VALIDEE` | |
| 10 | Planifier la livraison | tâche de service, **async** | Livraison `POST /livraisons` + URL de rappel | `numeroSuivi`, `transporteur` |
| 11 | Marquer expédiée | tâche de service, **async** | UniShop `PATCH … EXPEDIEE` | |
| 12 | Informer le client (expédition) | tâche de service | Notification `POST /notifications` | |
| 13 | Attendre la livraison | **passerelle basée sur les événements** | — | premier arrivé : message ou minuterie |
| 14a | Livraison confirmée | événement intermédiaire **message** `LivraisonConfirmee` | rappel du service Livraison | corrélation sur `commandeId` |
| 15a | Marquer livrée · Informer (livraison) | tâches de service | UniShop `PATCH … LIVREE`, Notification | fin : *Commande livrée* |
| 14b | Délai dépassé | événement intermédiaire **minuterie** `${delaiLivraison}` (P7D) | — | on signale le retard au client ; fin : *Livraison en retard* |

Gestionnaires de **compensation** (fond rosé, reliés par association) :

| Activité terminée | Action qui l'annule | Service |
|-------------------|---------------------|---------|
| Créer la commande | Annuler la commande (le stock est restitué) | UniShop `POST /api/commandes/{id}/annulation` |
| Débiter le paiement | Rembourser le paiement | Paiement `POST /paiements/{id}/remboursement` |

### Ce qui rend le modèle exécutable

| Attribut dans le `.bpmn` | Rôle |
|--------------------------|------|
| `isExecutable="true"`, `camunda:historyTimeToLive="P30D"` | le moteur déploie et conserve l'historique 30 jours |
| `camunda:delegateExpression="${creerCommandeDelegate}"` | relie la tâche au composant Java qui consomme le service |
| `camunda:inputParameter name="statutCible"`, `"typeNotification"` | paramètre une même implémentation : un seul délégué `changerStatutCommande` sert à trois tâches, et un seul délégué de notification à six |
| `conditionExpression ${…}` | décisions prises sur les données renvoyées par les services |
| `camunda:asyncBefore="true"` + `failedJobRetryTimeCycle R3/PT10S` | point de reprise transactionnel, 3 tentatives puis incident |
| `errorEventDefinition errorRef`, `compensateEventDefinition`, `isForCompensation`, `messageRef`, `timeDuration` | gestion des erreurs métier, de la compensation, des messages et des délais |
| `camunda:candidateGroups="gestionnaires"`, `camunda:formData` | tâche humaine avec formulaire généré dans Tasklist |

## 4. La logique d'orchestration : le rôle de l'orchestrateur

L'orchestrateur est le **seul** composant qui connaît l'enchaînement. Chaque service ne
sait faire qu'une chose ; c'est le processus qui leur donne un sens métier commun. Ses
responsabilités se lisent directement sur le diagramme.

**1. Séquencer.** L'ordre « vérifier → créer → payer → confirmer → livrer » est dans le
modèle, pas dans le code. Changer l'ordre (par exemple payer avant de créer la commande)
revient à modifier le diagramme et à le redéployer, sans toucher aux services.

**2. Décider à partir des réponses des services.** Les délégués ne choisissent jamais le
chemin. Ils renvoient des **variables** (`disponible`, `montantTotal`, `approuve`), et ce
sont les **passerelles** du modèle qui décident. Le seuil de validation est lui-même une
variable de configuration.

**3. Faire intervenir l'humain.** La tâche « Valider la commande » met le processus en
pause, durablement et sans bloquer de thread. Elle apparaît dans Tasklist pour le groupe
`gestionnaires`, et le processus reprend quand la décision est prise. Un appel de service
classique ne permet pas cela.

**4. Distinguer erreurs métier et pannes techniques.**
- **Erreur métier** : le service répond, mais refuse (paiement 402, stock 409). Le
  délégué lève une `BpmnError`, interceptée par un **événement d'erreur en bordure**. Le
  chemin alternatif est **visible** dans le modèle.
- **Panne technique** : le service est injoignable ou répond 5xx. Le délégué laisse
  remonter une exception. Le moteur **annule la transaction**, **retente** le job
  (3 fois, toutes les 10 s), puis crée un **incident** visible dans Cockpit, où un
  opérateur peut relancer après la réparation. Le processus ne se perd jamais dans un
  état intermédiaire.

**5. Garantir la cohérence sans transaction distribuée (saga).** Chaque service a sa
propre transaction locale : MySQL côté UniShop, mémoire côté paiement. Une transaction
qui engloberait tous les services n'existe pas. L'orchestrateur applique donc le patron
**saga** : chaque étape qui modifie un service a une **action de compensation** déclarée
dans le modèle. Quand un refus survient, l'**événement de compensation** déclenche les
actions des activités déjà terminées. Les deux scénarios :
- **paiement refusé** : la commande est annulée. Il n'y a rien à rembourser, car la tâche
  de paiement n'est pas allée au bout ;
- **refus du gestionnaire** : le paiement est remboursé **et** la commande annulée,
  avant que le client ne soit prévenu.

**6. Gérer l'asynchronisme et l'attente longue.** La livraison prend des jours.
L'orchestrateur transmet son **URL de rappel** au service Livraison (le service ne
connaît pas l'orchestrateur), puis le processus attend sur une **passerelle basée sur les
événements**.
- Si le rappel HTTP arrive, la façade le transforme en **message BPMN** corrélé par
  `commandeId`.
- Si rien n'arrive dans le délai, la **minuterie** l'emporte et le retard est signalé.

Si le rappel arrive trop tôt, l'orchestrateur répond `409` et le service Livraison
retente (3 fois).

**7. Mémoriser l'état et tracer.** Chaque instance est persistée. Après un redémarrage,
les commandes en attente de validation ou de livraison reprennent où elles en étaient.
L'historique (étapes, variables, durées, incidents) est consultable dans Cockpit et via
`GET /api/processus/commandes/{id}`.

**8. Absorber la défaillance d'un service non critique.** Si le service Notification est
en panne, l'échec est journalisé (`notificationEchouee`) et la commande continue. Un
e-mail perdu ne doit pas bloquer une vente. Ce choix est explicite et testé.

### Points de reprise asynchrones : pourquoi à ces endroits

| `asyncBefore` sur | Raison |
|-------------------|--------|
| Vérifier la disponibilité | `POST /api/processus/commandes` répond immédiatement (202) ; le travail est fait par le job executor |
| Débiter le paiement | valide (commit) d'abord la création de la commande : si le paiement échoue techniquement, la commande n'est pas recréée au moment de la nouvelle tentative |
| Planifier la livraison, Marquer expédiée | isole les appels non idempotents : une nouvelle tentative ne replanifie pas une livraison déjà créée |
| Marquer livrée | le rappel du transporteur reçoit sa réponse tout de suite ; l'appel à UniShop se fait ensuite, avec ses propres tentatives |

Les appels rejoués sont rendus **idempotents** côté services :
- la référence de paiement `CMD-{id}` renvoie la transaction existante au lieu de débiter
  une deuxième fois ;
- un remboursement déjà fait est ignoré ;
- une annulation déjà faite (réponse 409) est ignorée.

### Orchestration ou chorégraphie ?

| | Orchestration (choisie) | Chorégraphie |
|--|------------------------|--------------|
| Où est la logique ? | dans un modèle BPMN unique, lisible par le métier | répartie dans chaque service, qui réagit aux événements des autres |
| Couplage entre services | aucun : ils ne se connaissent pas | chaque service connaît les événements des autres |
| Compensation, délais, tâche humaine | déclarés dans le modèle | à coder dans plusieurs services |
| Suivi d'une commande | une instance, un historique | reconstitution à partir des journaux de chaque service |
| Inconvénient | composant central à superviser, qui peut devenir un goulot d'étranglement | — |

## 5. Principes SOA mis en œuvre

| Principe | Mise en œuvre dans le projet |
|----------|------------------------------|
| **Contrat de service standardisé** | HTTP + JSON, codes HTTP normalisés (201, 202, 400, 402, 404, 409) ; contrat UniShop décrit en OpenAPI (`unishop-api/docs/openapi.yaml`) ; interfaces `UniShopApi` / `PartenairesApi` côté consommateur |
| **Couplage faible** | les services ne se connaissent pas ; adresses en configuration (`orchestrateur.*`, variables d'environnement) ; le service Livraison reçoit l'URL de rappel au lieu de la connaître ; l'orchestrateur ne dépend que des contrats, pas des modèles internes (ses propres classes `Modeles.*`) |
| **Abstraction** | chaque fournisseur est une boîte noire (participant replié dans le BPMN) ; le client voit un seul service composite « traiter une commande » |
| **Réutilisabilité** | l'API UniShop de l'évaluation 2 est réutilisée sans modification ; un délégué paramétré sert à plusieurs tâches |
| **Autonomie** | chaque service a son processus, son port, ses données et ses règles (stock et transitions de statut dans UniShop, plafond dans le Paiement) |
| **Absence d'état conversationnel** | chaque appel REST porte toutes les données nécessaires ; l'état long (attente, décision) est tenu par l'orchestrateur, pas par les services |
| **Découvrabilité** | `GET /api`, `/health`, OpenAPI, API REST standard `/engine-rest` |
| **Composabilité** | le processus BPMN compose quatre services en un service de plus haut niveau, lui-même appelable par d'autres |
| **Interopérabilité** | trois technologies différentes (Servlets/Tomcat, serveur HTTP du JDK, Spring Boot/Camunda) dialoguent par le seul contrat HTTP/JSON |
| **Fiabilité** | idempotence, nouvelles tentatives, incidents, compensation, minuterie de garde, dégradation maîtrisée |

## 6. Tests réalisés

| Niveau | Contenu | Résultat |
|--------|---------|----------|
| **Processus BPMN sur moteur Camunda réel** (`ProcessusCommandeTest`, 9 tests) | doublures de services qui **journalisent** les appels, pour vérifier l'ordre exact de coordination : chemin nominal + message ; tâche humaine approuvée ; refus avec compensation ; paiement refusé ; rupture de stock ; 409 en création ; minuterie de retard ; panne technique (retry) ; notification en panne | à lancer avec `mvn test` (voir § 8) |
| **Services partenaires** (8 tests) | règles de paiement, idempotence, remboursement ; tests HTTP réels dont le **rappel asynchrone** de livraison | ✅ 8/8 exécutés |
| **Appels de services réels** (exécution des délégués sur HTTP) | les vrais délégués et clients HTTP enchaînés selon les 6 chemins du BPMN, contre l'API UniShop et les services partenaires lancés en local | ✅ 6/6 : commande livrée ; annulée après refus de paiement ; remboursée puis annulée après refus du gestionnaire (compensation rejouée sans effet) ; rupture détectée ; 409 traduit en erreur BPMN ; panne traduite en exception technique |
| **Cohérence modèle ↔ code** (script de vérification) | références BPMN, rendu graphique (DI) de chaque élément, conditions des passerelles, associations de compensation, délégués et codes d'erreur présents dans le code | ✅ aucune incohérence |
| **Démonstration complète** | `scripts/demo.sh` (5 scénarios) ou collection Postman de l'orchestrateur | à exécuter sur votre poste |

L'environnement de préparation n'avait pas accès au dépôt Maven Central. Le code de
l'orchestrateur a été **compilé** sans erreur contre les signatures des API Spring et
Camunda, mais le moteur Camunda lui-même n'a pas pu être lancé. Lancez `mvn test` dans
`orchestrateur-bpmn/` et joignez le résultat.

## 7. Démonstration conseillée (soutenance)

1. Lancer les trois services (voir `README.md`), puis ouvrir
   http://localhost:8081/camunda (`demo` / `demo`).
2. `./scripts/demo.sh A` : dans Cockpit, l'instance s'arrête sur *Attendre la
   livraison* ; 30 s plus tard, le transporteur rappelle et le jeton va jusqu'à
   *Commande livrée*.
3. `./scripts/demo.sh C`, ou une commande de l'ordinateur portable (1 899 TND) validée
   **depuis Tasklist** : refuser montre la compensation (paiement `REMBOURSE` et commande
   UniShop `ANNULEE`).
4. Arrêter Tomcat, puis lancer une commande : Cockpit affiche un **incident** après
   3 tentatives. Redémarrer Tomcat, puis *Retry* dans Cockpit : le processus reprend.
5. Ouvrir le `.bpmn` dans Camunda Modeler : changer le seuil ou l'ordre des étapes,
   redéployer, et montrer que les services ne changent pas.

## 8. Commandes utiles

```bash
cd orchestrateur-bpmn && mvn test          # 9 tests du processus (moteur en mémoire)
cd services-partenaires && mvn test        # 8 tests
cd unishop-api && mvn test                 # 50 tests de l'évaluation 2
```

## 9. Limites et pistes

- Sécurité absente (pédagogique) : jeton OAuth2 entre l'orchestrateur et les services,
  authentification sur la façade.
- Les services partenaires gardent leurs données en mémoire : un redémarrage les vide.
- Camunda 7 Community a atteint sa fin de vie en octobre 2025 (dernière version 7.24 ; le projet utilise 7.22,
  dont la compatibilité avec Spring Boot 3.3 est établie). La même modélisation se porte
  sur Camunda 8 (Zeebe) avec des *job workers* à la place des délégués Java, ou sur
  Operaton, une reprise open source de Camunda 7.
- Mise en production : base PostgreSQL pour le moteur, plusieurs nœuds d'orchestrateur
  derrière un répartiteur de charge, métriques des processus.
