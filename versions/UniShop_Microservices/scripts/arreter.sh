#!/usr/bin/env bash
# Arrête un service (./scripts/arreter.sh service-notification) ou tous les services.
cd "$(dirname "$0")/.."
cibles=${1:-"passerelle-api service-notification service-commande service-client service-catalogue bus-evenements"}
for s in $cibles; do
  if [ -f ".pids/$s" ]; then kill "$(cat .pids/$s)" 2>/dev/null && echo "• $s arrêté"; rm -f ".pids/$s"; fi
done
