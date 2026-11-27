#!/bin/bash
# Génère des requêtes en continu (démo : bascule sans erreur visible).
URL=${1:-http://localhost:8080/api/version}
while true; do
  curl -s -o /dev/null -w "$(date +%T)  %{http_code}  %{time_total}s\n" --max-time 3 "$URL"
  sleep 0.5
done
