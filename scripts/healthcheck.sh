#!/bin/bash
# Renvoie 0 (OK) ou 2 (CRITICAL) : mêmes codes que les plugins Nagios.
URL=${1:-http://localhost:8080/api/version}
CODE=$(curl -s -o /dev/null -w "%{http_code}" --max-time 3 "$URL")
if [ "$CODE" = "200" ]; then
  echo "OK - $URL répond 200"; exit 0
else
  echo "CRITICAL - $URL répond $CODE"; exit 2
fi
