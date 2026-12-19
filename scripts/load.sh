#!/bin/bash
# Génère des requêtes en continu et compte les erreurs (démo : bascule sans erreur).
# Usage : ./scripts/load.sh [URL]
#   URL complète (http://localhost:8081/api/version) ou base (http://localhost:30080)
URL=${1:-http://localhost:8080/api/version}
case "$URL" in
  */api/version) ;;
  *) URL="${URL%/}/api/version" ;;
esac

ok=0; ko=0
trap 'echo; echo "Bilan : $ok OK, $ko erreurs"; exit 0' INT TERM

while true; do
  RES=$(curl -s -o /dev/null -w "%{http_code}  %{time_total}s" --max-time 3 "$URL")
  CODE=${RES%% *}
  if [ "$CODE" = "200" ]; then ok=$((ok+1)); else ko=$((ko+1)); fi
  echo "$(date +%T)  $RES"
  sleep 0.2
done
