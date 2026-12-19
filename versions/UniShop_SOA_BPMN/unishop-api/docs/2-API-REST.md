# UniShop — Documentation de l'API REST

URL de base (Tomcat local) : `http://localhost:8080/UniShop/api`
Format : JSON UTF-8 (`Content-Type: application/json`) en entrée et en sortie.
Spécification OpenAPI 3 : [`openapi.yaml`](openapi.yaml) (importable dans Swagger Editor ou Postman).

## Vue d'ensemble

| Méthode | Ressource | Description | Codes |
|---------|-----------|-------------|-------|
| GET | `/api` | Index des ressources | 200 |
| GET | `/api/health` | État de l'application et de la base | 200, 503 |
| GET | `/api/produits` | Liste (filtres `?q=` nom/catégorie, `?categorie=`) | 200 |
| POST | `/api/produits` | Créer un produit | 201, 400, 415 |
| GET | `/api/produits/{id}` | Détail | 200, 400, 404 |
| PUT | `/api/produits/{id}` | Modifier (remplacement complet) | 200, 400, 404 |
| DELETE | `/api/produits/{id}` | Supprimer | 204, 404, 409 |
| GET | `/api/categories` | Catégories distinctes | 200 |
| GET | `/api/categories/{nom}/produits` | Produits d'une catégorie | 200 |
| GET | `/api/commandes` | Liste (filtre `?email=`) | 200 |
| POST | `/api/commandes` | Passer une commande (multi-produits) | 201, 400, 404, 409 |
| GET | `/api/commandes/{id}` | Détail avec lignes | 200, 404 |
| PATCH | `/api/commandes/{id}` | Changer le statut | 200, 400, 404, 409 |
| POST | `/api/commandes/{id}/annulation` | Annuler et restituer le stock | 200, 404, 409 |

Toutes les réponses portent les en-têtes CORS (`Access-Control-Allow-Origin: *`) ; les
requêtes `OPTIONS` de pré-vérification reçoivent `204`. Une méthode non prévue renvoie `405`
avec l'en-tête `Allow`.

## Codes et format des erreurs

| Code | Cause |
|------|-------|
| 400 | Données invalides (détail par champ), JSON mal formé, champ inconnu, identifiant non numérique |
| 404 | Ressource ou route inexistante |
| 405 | Méthode HTTP non supportée sur la ressource |
| 409 | Règle métier : stock insuffisant, produit déjà commandé, transition de statut interdite |
| 415 | Corps envoyé sans `Content-Type: application/json` |
| 500 | Erreur interne (message générique ; le détail est seulement dans les journaux serveur) |

```json
{
  "timestamp" : "2026-12-18T10:15:02.418Z",
  "status" : 400,
  "error" : "Bad Request",
  "message" : "Les données envoyées sont invalides.",
  "path" : "/UniShop/api/commandes",
  "details" : {
    "client.email" : "L'adresse e-mail est invalide.",
    "lignes[0].quantite" : "La quantité doit être comprise entre 1 et 1000."
  }
}
```

## Produits

### Objet `Produit`
```json
{ "id": 2, "nom": "Souris sans fil", "description": "Souris sans fil avec récepteur USB.",
  "prix": 49.90, "categorie": "Accessoires", "stock": 40 }
```

### Créer — `POST /api/produits`
```json
{ "nom": "Clé USB 64 Go", "description": "Clé USB 3.2", "prix": 35.5, "categorie": "Stockage", "stock": 10 }
```
Règles : `nom` (≤ 120) et `categorie` (≤ 80) obligatoires, `prix` obligatoire et ≥ 0
(arrondi à 2 décimales), `stock` ≥ 0 (0 par défaut), `description` ≤ 2000.
Réponse `201 Created` + en-tête `Location: …/api/produits/5` + le produit créé.

### Supprimer — `DELETE /api/produits/{id}`
`204` si supprimé ; `409` si le produit apparaît dans une commande (l'historique est
conservé : on met plutôt son stock à 0).

## Commandes

### Passer une commande — `POST /api/commandes`
```json
{
  "client": { "nom": "Amira Ben Salah", "email": "amira@exemple.tn" },
  "lignes": [
    { "produitId": 2, "quantite": 3 },
    { "produitId": 3, "quantite": 1 }
  ]
}
```
Traitement (une seule transaction) : validation → verrouillage et contrôle du stock de
chaque produit → décrément du stock → client retrouvé par e-mail ou créé → commande et
lignes enregistrées. **Si une seule ligne échoue, rien n'est enregistré.**
Deux lignes sur le même produit sont fusionnées.

Réponse `201 Created` :
```json
{
  "id" : 1,
  "client" : { "id" : 1, "nom" : "Amira Ben Salah", "email" : "amira@exemple.tn" },
  "dateCommande" : "2026-12-18T10:20:31",
  "statut" : "EN_ATTENTE",
  "montantTotal" : 218.70,
  "lignes" : [
    { "produitId" : 3, "produitNom" : "Clavier USB", "quantite" : 1, "prixUnitaire" : 69.00, "sousTotal" : 69.00 },
    { "produitId" : 2, "produitNom" : "Souris sans fil", "quantite" : 3, "prixUnitaire" : 49.90, "sousTotal" : 149.70 }
  ]
}
```

Erreurs : `400` données invalides, `404` produit inexistant, `409` stock insuffisant :
```json
{ "status": 409, "error": "Conflict",
  "message": "Stock insuffisant pour « Casque audio » : 18 disponible(s), 500 demandé(s).", … }
```

### Changer le statut — `PATCH /api/commandes/{id}`
```json
{ "statut": "VALIDEE" }
```
Cycle de vie autorisé :
```
EN_ATTENTE ──► VALIDEE ──► EXPEDIEE ──► LIVREE
     │             │
     └─────────────┴──► ANNULEE   (stock restitué)
```
Transition interdite → `409` ; statut inconnu → `400`.

### Annuler — `POST /api/commandes/{id}/annulation`
Raccourci de `PATCH {"statut":"ANNULEE"}`. Les quantités sont remises en stock.

## Exemples curl

```bash
API=http://localhost:8080/UniShop/api
curl -s $API/produits?q=souris
curl -s -X POST $API/commandes -H 'Content-Type: application/json' \
     -d '{"client":{"nom":"Amira","email":"amira@exemple.tn"},"lignes":[{"produitId":2,"quantite":1}]}'
curl -s -X PATCH $API/commandes/1 -H 'Content-Type: application/json' -d '{"statut":"VALIDEE"}'
curl -s -X POST $API/commandes/1/annulation
```
