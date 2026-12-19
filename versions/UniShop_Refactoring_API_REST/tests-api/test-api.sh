#!/usr/bin/env bash
# =============================================================================
# Tests de recette de l'API REST UniShop avec curl, sur l'application DÉPLOYÉE
# (Tomcat + MySQL). Chaque appel vérifie le code HTTP attendu.
#
#   ./test-api.sh                                   # http://localhost:8080/UniShop/api
#   BASE=http://serveur:8080/UniShop/api ./test-api.sh
#
# Attention : le script crée un produit et des commandes (il les annule/supprime
# ensuite quand c'est possible). À lancer sur une base de démonstration.
# Prérequis : bash, curl ; jq est utilisé s'il est installé (sinon grep/sed).
# =============================================================================
set -u
BASE="${BASE:-http://localhost:8080/UniShop/api}"
OK=0; KO=0
CORPS=$(mktemp); trap 'rm -f "$CORPS"' EXIT

# appel METHODE CHEMIN CODE_ATTENDU [JSON]
appel() {
  local methode=$1 chemin=$2 attendu=$3 json=${4:-}
  local args=(-s -o "$CORPS" -w '%{http_code}' -X "$methode" -H 'Accept: application/json')
  [ -n "$json" ] && args+=(-H 'Content-Type: application/json' --data "$json")
  local code; code=$(curl "${args[@]}" "$BASE$chemin")
  if [ "$code" = "$attendu" ]; then
    OK=$((OK+1)); printf '  \033[32mOK\033[0m  %-7s %-40s → %s\n' "$methode" "$chemin" "$code"
  else
    KO=$((KO+1)); printf '  \033[31mKO\033[0m  %-7s %-40s → %s (attendu %s)\n' "$methode" "$chemin" "$code" "$attendu"
    head -c 400 "$CORPS"; echo
  fi
}

# Lit le champ "id" de la dernière réponse
dernier_id() {
  if command -v jq >/dev/null; then jq -r '.id' "$CORPS"
  else grep -o '"id" *: *[0-9]*' "$CORPS" | head -1 | sed 's/[^0-9]//g'; fi
}

echo "== API : $BASE"
echo "-- Santé et index"
appel GET  /health 200
appel GET  "" 200
appel GET  /route-inconnue 404

echo "-- Produits (lecture)"
appel GET  /produits 200
appel GET  "/produits?q=souris" 200
appel GET  "/produits?categorie=Accessoires" 200
appel GET  /produits/1 200
appel GET  /produits/999999 404
appel GET  /produits/abc 400
appel GET  /categories 200
appel GET  /categories/Audio/produits 200

echo "-- Produits (écriture)"
appel POST /produits 201 '{"nom":"Clé USB 64 Go","description":"Produit de test","prix":35.5,"categorie":"Stockage","stock":10}'
PID=$(dernier_id)
appel PUT  "/produits/$PID" 200 '{"nom":"Clé USB 128 Go","description":"Produit de test","prix":49.9,"categorie":"Stockage","stock":8}'
appel POST /produits 400 '{"nom":"","prix":-1,"categorie":""}'
appel POST /produits 400 '{"nom": '
appel DELETE /produits 405

echo "-- Commandes"
appel POST /commandes 201 "{\"client\":{\"nom\":\"Test Curl\",\"email\":\"curl@unishop.tn\"},\"lignes\":[{\"produitId\":$PID,\"quantite\":2}]}"
CID=$(dernier_id)
appel GET  "/commandes/$CID" 200
appel GET  "/commandes?email=curl@unishop.tn" 200
appel POST /commandes 409 "{\"client\":{\"nom\":\"Test Curl\",\"email\":\"curl@unishop.tn\"},\"lignes\":[{\"produitId\":$PID,\"quantite\":999}]}"
appel POST /commandes 404 '{"client":{"nom":"Test","email":"t@unishop.tn"},"lignes":[{"produitId":999999,"quantite":1}]}'
appel POST /commandes 400 '{"client":{"nom":"","email":"invalide"},"lignes":[]}'
appel PATCH "/commandes/$CID" 200 '{"statut":"VALIDEE"}'
appel PATCH "/commandes/$CID" 409 '{"statut":"LIVREE"}'
appel PATCH "/commandes/$CID" 400 '{"statut":"INCONNU"}'
appel POST "/commandes/$CID/annulation" 200
appel POST "/commandes/$CID/annulation" 409
appel DELETE "/produits/$PID" 409   # le produit figure dans une commande

echo
echo "Résultat : $OK réussi(s), $KO échoué(s)"
[ "$KO" -eq 0 ]
