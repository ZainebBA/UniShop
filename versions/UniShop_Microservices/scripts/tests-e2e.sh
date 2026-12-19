#!/usr/bin/env bash
# =============================================================================
# Tests de bout en bout de l'architecture déployée, uniquement via la passerelle.
#   ./scripts/tests-e2e.sh           scénarios fonctionnels
#   ./scripts/tests-e2e.sh --pannes  + scénarios de panne (arrête puis relance des services)
# Prérequis : architecture démarrée (./scripts/demarrer.sh), curl, python3.
# =============================================================================
set -u
cd "$(dirname "$0")/.."
GW="${GW:-http://localhost:8080}"
OK=0; KO=0; TMP=$(mktemp); trap 'rm -f "$TMP"' EXIT

appel() { # METHODE CHEMIN [JSON] → code HTTP ; corps dans $TMP ; en-têtes dans $TMP.h
  local args=(-s -o "$TMP" -D "$TMP.h" -w '%{http_code}' -X "$1" -H 'Accept: application/json')
  [ $# -ge 3 ] && args+=(-H 'Content-Type: application/json' --data "$3")
  curl "${args[@]}" "$GW$2"
}
json() { python3 -c "import json,sys; d=json.load(open('$TMP')); print(eval(sys.argv[1]))" "$1" 2>/dev/null; }
entete() { grep -i "^$1:" "$TMP.h" | tail -1 | cut -d' ' -f2- | tr -d '\r'; }
verifier() { # condition-shell libellé
  if eval "$1"; then OK=$((OK+1)); echo "  ✔ $2"; else KO=$((KO+1)); echo "  ✘ $2"; head -c 300 "$TMP"; echo; fi
}
attendre() { # condition-shell libellé (cohérence à terme : jusqu'à 15 s)
  for i in $(seq 1 30); do eval "$1" && { OK=$((OK+1)); echo "  ✔ $2 (après ~$((i/2)) s)"; return; }; sleep 0.5; done
  KO=$((KO+1)); echo "  ✘ $2 (délai dépassé)"
}
stock() { appel GET "/api/produits/$1" >/dev/null; json "d['stock']"; }
stats() { appel GET "/api/clients?email=$1" >/dev/null; json "d[0]['nombreCommandes']"; }
notifs() { appel GET "/api/notifications?destinataire=$1" >/dev/null; json "len(d)"; }

EMAIL="e2e.$(date +%s)@exemple.tn"
echo "== Architecture"
c=$(appel GET /passerelle/sante); verifier '[ "$(json "d[\"statut\"]")" = UP ]' "les 5 services et le bus répondent (passerelle/sante)"

echo "== Routage par la passerelle"
c=$(appel GET /api/produits); verifier '[ $c = 200 ] && [ "$(entete X-Servi-Par)" = service-catalogue ]' "GET /api/produits servi par service-catalogue"
c=$(appel GET /api/categories); verifier '[ $c = 200 ]' "GET /api/categories"
c=$(appel POST /api/stock/reservations '{}'); verifier '[ $c = 404 ]' "API interne de stock NON exposée (404)"
c=$(appel POST /api/clients/identification '{}'); verifier '[ $c = 404 ]' "API interne d'identification NON exposée (404)"
S2=$(stock 2); S3=$(stock 3)

echo "== Commande (REST synchrone : client + catalogue)"
c=$(appel POST /api/commandes "{\"client\":{\"nom\":\"Test E2E\",\"email\":\"$EMAIL\"},\"lignes\":[{\"produitId\":2,\"quantite\":3},{\"produitId\":3,\"quantite\":1}]}")
verifier '[ $c = 201 ] && [ "$(entete X-Servi-Par)" = service-commande ]' "POST /api/commandes → 201"
ID=$(json "d['id']"); NUM=$(json "d['numero']"); LOC=$(entete Location)
verifier '[[ "$LOC" == "$GW/api/commandes/$ID" ]]' "Location pointe vers la passerelle ($LOC)"
verifier '[ "$(json "d[\"montantTotal\"]")" = 218.7 ]' "total calculé avec les prix du catalogue (218.70)"
verifier '[ "$(stock 2)" = $((S2-3)) ] && [ "$(stock 3)" = $((S3-1)) ]' "stock réservé immédiatement dans le catalogue"

echo "== Événements (asynchrone : CommandeCreee)"
attendre '[ "$(stats $EMAIL)" = 1 ]' "service-client : nombreCommandes = 1"
attendre '[ "$(notifs $EMAIL)" = 1 ]' "service-notification : message « commande enregistrée »"

echo "== Cycle de vie"
c=$(appel PATCH /api/commandes/$ID '{"statut":"VALIDEE"}'); verifier '[ $c = 200 ]' "PATCH → VALIDEE"
c=$(appel PATCH /api/commandes/$ID '{"statut":"LIVREE"}'); verifier '[ $c = 409 ]' "VALIDEE → LIVREE refusé (409)"
attendre '[ "$(notifs $EMAIL)" = 2 ]' "notification « validée »"
c=$(appel POST /api/commandes/$ID/annulation); verifier '[ $c = 200 ]' "annulation → 200"
attendre '[ "$(stock 2)" = $S2 ] && [ "$(stock 3)" = $S3 ]' "service-catalogue : stock restitué par l'événement CommandeAnnulee"
attendre '[ "$(stats $EMAIL)" = 0 ]' "service-client : statistiques décrémentées"
attendre '[ "$(notifs $EMAIL)" = 3 ]' "notification « annulée »"

echo "== Erreurs"
S5=$(stock 5)
c=$(appel POST /api/commandes "{\"client\":{\"nom\":\"Test\",\"email\":\"$EMAIL\"},\"lignes\":[{\"produitId\":1,\"quantite\":1},{\"produitId\":5,\"quantite\":999}]}")
verifier '[ $c = 409 ]' "stock insuffisant → 409 (problem+json du catalogue relayé)"
verifier '[ "$(stock 5)" = $S5 ]' "aucune réservation partielle"
c=$(appel POST /api/commandes '{"client":{"nom":"","email":"x"},"lignes":[]}'); verifier '[ $c = 400 ]' "données invalides → 400"
c=$(appel GET /api/commandes/999999); verifier '[ $c = 404 ]' "commande inconnue → 404"

if [ "${1:-}" = "--pannes" ]; then
  echo "== Panne du service Notification : les commandes continuent, les messages arrivent au redémarrage"
  ./scripts/arreter.sh service-notification >/dev/null; sleep 2
  c=$(appel POST /api/commandes "{\"client\":{\"nom\":\"Test\",\"email\":\"$EMAIL\"},\"lignes\":[{\"produitId\":2,\"quantite\":1}]}")
  verifier '[ $c = 201 ]' "commande acceptée pendant la panne (couplage faible)"
  c=$(appel GET /api/notifications); verifier '[ $c = 503 ]' "la passerelle signale service-notification indisponible (503)"
  ./scripts/demarrer.sh >/dev/null
  # (la base H2 du service est en mémoire : elle repart vide, seul l'événement en attente y arrive)
  attendre '[ "$(notifs $EMAIL)" -ge 1 ]' "au redémarrage, l'événement conservé par le bus (abonnement durable) est traité"

  echo "== Panne du service Catalogue : la commande est refusée proprement"
  ./scripts/arreter.sh service-catalogue >/dev/null; sleep 2
  c=$(appel POST /api/commandes "{\"client\":{\"nom\":\"Test\",\"email\":\"$EMAIL\"},\"lignes\":[{\"produitId\":2,\"quantite\":1}]}")
  verifier '[ $c = 503 ]' "service-commande répond 503 (dépendance synchrone indisponible)"
  ./scripts/demarrer.sh >/dev/null
fi

echo
echo "Résultat : $OK réussi(s), $KO échoué(s)"
[ "$KO" -eq 0 ]
