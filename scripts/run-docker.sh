#!/usr/bin/env bash

set -Eeuo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_DIR"

cleanup() {
  trap - EXIT
  printf '\nRetail konteynerləri dayandırılır...\n'
  docker compose down
}

if ! docker info >/dev/null 2>&1; then
  printf 'Docker işləmir. Docker Desktop-u açın və yenidən Run edin.\n' >&2
  exit 1
fi

if [[ ! -f .env ]]; then
  printf '.env tapılmadı, .env.example-dan yaradılır...\n'
  sed "s|^JWT_SECRET=.*|JWT_SECRET=$(openssl rand -base64 32 | tr -d '\n')|" .env.example > .env
fi

trap cleanup EXIT
trap 'exit 130' INT TERM

printf 'Retail layihəsi build və start edilir...\n'
docker compose up --build --detach --remove-orphans

printf 'Tətbiqin hazır olması gözlənilir...\n'
for attempt in $(seq 1 60); do
  if curl --silent --fail http://localhost:3000/ >/dev/null; then
    printf 'Hazırdır: http://localhost:3000\n'
    if command -v open >/dev/null 2>&1; then
      open http://localhost:3000
    elif command -v xdg-open >/dev/null 2>&1; then
      xdg-open http://localhost:3000 >/dev/null 2>&1 || true
    fi
    docker compose logs --follow
    exit 0
  fi
  sleep 2
done

printf 'Tətbiq 120 saniyə ərzində hazır olmadı. Son loglar:\n' >&2
docker compose logs --tail=150 >&2
exit 1
