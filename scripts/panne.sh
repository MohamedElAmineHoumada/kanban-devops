#!/bin/bash
# Simule une panne : arrête une API, attend, puis la redémarre.
# Usage : ./scripts/panne.sh [v1|v2]     (défaut : v2)
V=${1:-v2}
case "$V" in
  v1|v2) ;;
  *) echo "Usage : panne.sh v1|v2"; exit 1 ;;
esac
C="kanban-$V-api-1"

restart() { echo; echo ">>> Redémarrage de $C"; docker start "$C" >/dev/null; echo "API relancée : Nagios repasse au vert d'ici 1 à 2 minutes."; exit 0; }
trap restart INT TERM

echo ">>> Arrêt de $C : Nagios doit passer en CRITICAL (1 à 3 minutes)"
docker stop "$C" >/dev/null
read -r -p "Appuie sur Entrée quand l'alerte rouge est visible (ou Ctrl+C) pour redémarrer... "
restart
