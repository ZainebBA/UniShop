#!/usr/bin/env bash
# =============================================================================
# Démonstration de l'orchestration BPMN UniShop — 5 scénarios via la façade REST
# Prérequis : UniShop (8080), services partenaires (8082) et orchestrateur (8081)
# démarrés ; curl et python3 installés.
#   ./scripts/demo.sh            (tous les scénarios)
#   ./scripts/demo.sh A          (un seul scénario : A B C D ou E)
# =============================================================================
set -u
ORCH="${ORCH:-http://localhost:8081/api/processus}"
UNISHOP="${UNISHOP:-http://localhost:8080/UniShop/api}"
PART="${PART:-http://localhost:8082}"
QUOI="${1:-ABCDE}"

champ() { python3 -c "import json,sys; d=json.load(sys.stdin); print(eval('d'+sys.argv[1]))" "$1" 2>/dev/null; }

demarrer() { # $1 lignes JSON  $2 moyen de paiement
  curl -s -X POST "$ORCH/commandes" -H 'Content-Type: application/json' -d "{
    \"client\": {\"nom\": \"Amira Ben Salah\", \"email\": \"amira@exemple.tn\"},
    \"lignes\": $1, \"adresseLivraison\": \"12 rue de Marseille, Tunis\",
    \"moyenPaiement\": \"$2\", \"delaiLivraison\": \"PT5M\" }" | champ "['processInstanceId']"
}

etat() { # résumé lisible de l'instance
  curl -s "$ORCH/commandes/$1" | python3 -c "
import json,sys; d=json.load(sys.stdin); v=d['variables']
print('   état       :', d['etat'], '| en attente sur :', ', '.join(d['enCours']) or '—')
print('   commande   : #%s  statut UniShop=%s  montant=%s  paiement=%s  suivi=%s' % (v.get('commandeId','—'), v.get('statutCommande','—'), v.get('montantTotal','—'), v.get('transactionId','—'), v.get('numeroSuivi','—')))
print('   parcours   :', ' → '.join(e['nom'] for e in d['etapes'] if e['type'] in ('serviceTask','userTask','startEvent','noneEndEvent','intermediateMessageCatch','intermediateTimer','intermediateCompensationThrowEvent','boundaryError')))
if d['incidents']: print('   INCIDENTS  :', d['incidents'])"
}

attendre() { sleep "${1:-4}"; } # laisse le job executor traiter les étapes asynchrones

titre() { echo; echo "════ $1"; }

if [[ $QUOI == *A* ]]; then
  titre "A. Chemin nominal (2 souris = 99,80 TND < seuil) → livraison confirmée par le transporteur"
  PI=$(demarrer '[{"produitId":2,"quantite":2}]' CARTE_OK); echo "   instance $PI"; attendre
  etat "$PI"
  echo "   … le service Livraison rappellera l'orchestrateur (30 s par défaut) ; on peut forcer :"
  NUM=$(curl -s "$ORCH/commandes/$PI" | champ "['variables']['numeroSuivi']")
  [ -n "$NUM" ] && curl -s -o /dev/null -X POST "$PART/livraisons/$NUM/confirmation" && attendre && etat "$PI"
fi

if [[ $QUOI == *B* ]]; then
  titre "B. Montant > 500 TND → tâche humaine « Valider la commande » → approuvée"
  PI=$(demarrer '[{"produitId":1,"quantite":1}]' CARTE_OK); echo "   instance $PI"; attendre; etat "$PI"
  TID=$(curl -s "$ORCH/taches" | python3 -c "import json,sys; print(next(t['taskId'] for t in json.load(sys.stdin) if t['processInstanceId']=='$PI'))")
  echo "   décision du gestionnaire sur la tâche $TID : APPROUVÉE"
  curl -s -o /dev/null -X POST "$ORCH/taches/$TID/decision" -H 'Content-Type: application/json' -d '{"approuve":true,"commentaire":"Client fidèle"}'
  attendre; etat "$PI"
fi

if [[ $QUOI == *C* ]]; then
  titre "C. Montant > 500 TND → REFUSÉE par le gestionnaire → compensation (remboursement + annulation)"
  PI=$(demarrer '[{"produitId":1,"quantite":1}]' CARTE_OK); echo "   instance $PI"; attendre
  TID=$(curl -s "$ORCH/taches" | python3 -c "import json,sys; print(next(t['taskId'] for t in json.load(sys.stdin) if t['processInstanceId']=='$PI'))")
  curl -s -o /dev/null -X POST "$ORCH/taches/$TID/decision" -H 'Content-Type: application/json' -d '{"approuve":false,"commentaire":"Adresse de livraison suspecte"}'
  attendre 2; etat "$PI"
fi

if [[ $QUOI == *D* ]]; then
  titre "D. Paiement refusé (CARTE_REFUSEE) → erreur BPMN → compensation : annulation de la commande"
  PI=$(demarrer '[{"produitId":3,"quantite":1}]' CARTE_REFUSEE); echo "   instance $PI"; attendre; etat "$PI"
fi

if [[ $QUOI == *E* ]]; then
  titre "E. Rupture de stock (500 casques) → refus immédiat, aucune commande créée"
  PI=$(demarrer '[{"produitId":4,"quantite":500}]' CARTE_OK); echo "   instance $PI"; attendre; etat "$PI"
fi

titre "Vue des services orchestrés"
echo "── UniShop : 5 dernières commandes"
curl -s "$UNISHOP/commandes" | python3 -c "import json,sys; [print('   #%s %-10s %8s TND  %s' % (c['id'], c['statut'], c['montantTotal'], c['client']['email'])) for c in json.load(sys.stdin)[:5]]"
echo "── Paiements"
curl -s "$PART/paiements" | python3 -c "import json,sys; [print('   %s %-7s %-9s %s' % (p['transactionId'], p['reference'], p['statut'], p.get('motif') or '')) for p in json.load(sys.stdin)]"
echo "── Notifications envoyées"
curl -s "$PART/notifications" | python3 -c "import json,sys; [print('   ✉ %-20s %s' % (n['sujet'], n['message'][:95])) for n in json.load(sys.stdin)[-8:]]"
echo; echo "Cockpit : http://localhost:8081/camunda (demo / demo)"
