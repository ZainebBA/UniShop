#!/usr/bin/env bash
# Démarre l'architecture UniShop en local (sans Docker), dans l'ordre :
# bus d'événements → microservices métier → passerelle. Journaux dans logs/, PID dans .pids/
# Prérequis : les jars construits (mvn -DskipTests package à la racine).
set -u
cd "$(dirname "$0")/.."
mkdir -p logs .pids

lancer() { # $1 dossier  $2 port HTTP
  local jar="$1/target/$1.jar"
  [ -f "$jar" ] || { echo "✗ $jar introuvable : lancez d'abord « mvn -DskipTests package »"; exit 1; }
  if [ -f ".pids/$1" ] && kill -0 "$(cat .pids/$1)" 2>/dev/null; then echo "• $1 déjà démarré"; return; fi
  (cd "$1" && nohup java ${JAVA_OPTS:-} -jar "target/$1.jar" > "../logs/$1.log" 2>&1 & echo $! > "../.pids/$1")
  printf "• %-22s démarrage (port %s) " "$1" "$2"
  for i in $(seq 1 60); do
    if curl -fs "http://localhost:$2/actuator/health" >/dev/null 2>&1 \
       || curl -s "http://localhost:$2/actuator/health" 2>/dev/null | grep -q '"status"'; then echo "✓"; return; fi
    sleep 1; printf "."
  done
  echo " ✗ (voir logs/$1.log)"
}

lancer bus-evenements       8090
lancer service-catalogue    8101
lancer service-client       8102
lancer service-commande     8103
lancer service-notification 8104
lancer passerelle-api       8080

echo
echo "Interface web : http://localhost:8080"
echo "Santé globale : http://localhost:8080/passerelle/sante"
echo "Arrêt        : ./scripts/arreter.sh   |  Tests de bout en bout : ./scripts/tests-e2e.sh"
