#!/bin/sh
set -eu

# Render supplies a postgres:// or postgresql:// URL. The PostgreSQL JDBC driver
# needs jdbc:postgresql://, and credentials are passed separately by the Blueprint.
if [ -n "${DATABASE_URL:-}" ] && [ -z "${RRQ_DB_URL:-}" ]; then
  database_address="${DATABASE_URL#*://}"
  case "$database_address" in
    *@*) database_address="${database_address#*@}" ;;
  esac
  export RRQ_DB_URL="jdbc:postgresql://${database_address}"
fi

exec java -jar /app/app.jar --server.port="${PORT:-8080}"
