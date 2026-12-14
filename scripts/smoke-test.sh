#!/usr/bin/env bash
# End-to-end smoke test of crossfit through its public entry point (Nginx), using curl + jq.
#
#   scripts/smoke-test.sh                          # BASE_URL=http://localhost:8080
#   BASE_URL=http://localhost:5173 scripts/smoke-test.sh   # Vite dev server (same routing as Nginx)
#   MAILPIT_URL=http://localhost:8025 scripts/smoke-test.sh # confirms the e-mail with the link it gets in Mailpit
#
# Administrator credentials come from ADMIN_EMAIL / ADMIN_PASSWORD (environment or .env). Everything the test
# creates is removed at the end, also when a step fails (the welcome e-mail stays in Mailpit).
set -euo pipefail

ROOT_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
ENV_FILE="$ROOT_DIR/.env"

# Reads KEY=value from .env without sourcing it (values may contain spaces or shell characters).
env_value() {
  [[ -f "$ENV_FILE" ]] || return 0
  grep -E "^$1=" "$ENV_FILE" | tail -n 1 | cut -d= -f2- | tr -d '\r'
}

BASE_URL=${BASE_URL:-http://localhost:8080}
BASE_URL=${BASE_URL%/}
API="$BASE_URL/api"
MAILPIT_URL=${MAILPIT_URL:-}
MAILPIT_URL=${MAILPIT_URL%/}
ADMIN_EMAIL=${ADMIN_EMAIL:-$(env_value ADMIN_EMAIL)}
ADMIN_PASSWORD=${ADMIN_PASSWORD:-$(env_value ADMIN_PASSWORD)}
APP_TIMEZONE=${APP_TIMEZONE:-$(env_value APP_TIMEZONE)}
TODAY=$(TZ="${APP_TIMEZONE:-Europe/Madrid}" date +%F)
STAMP=$(date +%s)

TMP_DIR=$(mktemp -d)
ADMIN_TOKEN=""
CREATED_WODS=()
STATUS=""
RESPONSE=""

ok() { printf '  \342\234\224 %s\n' "$1"; }
fail() {
  printf '  \342\234\230 %s\n' "$1" >&2
  exit 1
}

cleanup() {
  if [[ -n "$ADMIN_TOKEN" ]]; then
    for wod_id in "${CREATED_WODS[@]}"; do
      curl -s -o /dev/null -X DELETE -H "Authorization: Bearer $ADMIN_TOKEN" -H "Origin: $BASE_URL" \
        "$API/wods/$wod_id" || true
    done
  fi
  rm -rf "$TMP_DIR"
}
trap cleanup EXIT

for tool in curl jq; do
  command -v "$tool" > /dev/null || fail "Falta la herramienta '$tool'"
done
[[ -n "$ADMIN_EMAIL" && -n "$ADMIN_PASSWORD" ]] || fail "Define ADMIN_EMAIL y ADMIN_PASSWORD (entorno o .env)"

# call METHOD PATH EXPECTED_STATUS [TOKEN] [JSON_BODY]  -> sets STATUS and RESPONSE
# Writes carry Origin, as a browser sends it, so a proxy that breaks the same-origin check is caught here too.
call() {
  local method=$1 path=$2 expected=$3 token=${4:-} body=${5:-}
  local args=(-sS -o "$TMP_DIR/body" -w '%{http_code}' -X "$method" -H 'Accept: application/json')
  [[ "$method" != GET ]] && args+=(-H "Origin: $BASE_URL")
  [[ -n "$token" ]] && args+=(-H "Authorization: Bearer $token")
  [[ -n "$body" ]] && args+=(-H 'Content-Type: application/json' --data "$body")
  STATUS=$(curl "${args[@]}" "$API$path") || fail "No se puede conectar con $API$path"
  RESPONSE=$(cat "$TMP_DIR/body")
  [[ "$STATUS" == "$expected" ]] || fail "$method $path devolvió $STATUS (se esperaba $expected): $RESPONSE"
}

# Value of a jq filter over the last response.
json() {
  jq -r "$1" <<< "$RESPONSE" | tr -d '\r'
}

expect_equal() {
  [[ "$1" == "$2" ]] || fail "$3: se esperaba '$2' y se obtuvo '$1'"
}

echo "Smoke test de crossfit contra $BASE_URL (hoy: $TODAY)"

status=$(curl -s -o /dev/null -w '%{http_code}' "$BASE_URL/") || fail "No se puede conectar con $BASE_URL"
expect_equal "$status" "200" "La SPA no responde"
ok "La SPA responde en $BASE_URL/"

call DELETE /internal/users/1/data 404
ok "La API interna no es accesible desde fuera (404)"

call POST /auth/login 200 "" "$(jq -nc --arg e "$ADMIN_EMAIL" --arg p "$ADMIN_PASSWORD" '{email: $e, password: $p}')"
ADMIN_TOKEN=$(json .accessToken)
expect_equal "$(json .user.role)" "ADMIN" "Rol del administrador"
ok "Login del administrador ($ADMIN_EMAIL)"

call POST /wods 201 "$ADMIN_TOKEN" "$(jq -nc --arg name "Smoke WOD $STAMP" --arg date "$TODAY" \
  '{name: $name, description: "21-15-9\nThrusters\nPull-ups", type: "FOR_TIME", date: $date, approved: true}')"
WOD_ID=$(json .id)
CREATED_WODS+=("$WOD_ID")
ok "WOD de hoy creado (id $WOD_ID)"

USER_EMAIL="smoke-$STAMP@example.com"
USER_PASSWORD="Smoke-$STAMP"
call POST /auth/register 201 "" "$(jq -nc --arg e "$USER_EMAIL" --arg p "$USER_PASSWORD" \
  '{email: $e, password: $p, name: "Atleta Smoke", weight: 70, height: 175}')"
USER_ID=$(json .id)
expect_equal "$(json .role)" "USER" "Rol del nuevo usuario"
expect_equal "$(json .emailVerified)" "false" "Email del nuevo usuario"
ok "Usuario registrado, pendiente de confirmar el email (id $USER_ID, $USER_EMAIL)"

call POST /auth/login 403 "" "$(jq -nc --arg e "$USER_EMAIL" --arg p "$USER_PASSWORD" '{email: $e, password: $p}')"
expect_equal "$(json .code)" "EMAIL_NOT_VERIFIED" "Login sin confirmar el email"
ok "Sin confirmar el email no puede iniciar sesión (403)"

# The e-mail with the link is sent asynchronously after the sign-up commits: wait a few seconds for it.
if [[ -n "$MAILPIT_URL" ]]; then
  message_id=""
  for _ in {1..20}; do
    message_id=$(curl -sSf "$MAILPIT_URL/api/v1/messages?limit=200" | jq -r --arg e "$USER_EMAIL" \
      'first(.messages[]? | select(any(.To[]?; .Address == $e)) | .ID) // empty' | tr -d '\r') ||
      fail "No se puede consultar Mailpit en $MAILPIT_URL"
    [[ -n "$message_id" ]] && break
    sleep 0.5
  done
  [[ -n "$message_id" ]] || fail "No ha llegado a Mailpit el email de confirmación de $USER_EMAIL"
  curl -sSf "$MAILPIT_URL/api/v1/message/$message_id" -o "$TMP_DIR/mail" || fail "No se puede leer el email en Mailpit"
  expect_equal "$(jq -r .Subject "$TMP_DIR/mail" | tr -d '\r')" "¡Bienvenido/a a crossfit! Confirma tu email" \
    "Asunto del email de confirmación"
  VERIFY_TOKEN=$(jq -r .Text "$TMP_DIR/mail" | grep -oE 'verify-email\?token=[A-Za-z0-9_-]+' | head -n 1 | cut -d= -f2)
  [[ -n "$VERIFY_TOKEN" ]] || fail "El email de confirmación no trae el enlace"
  ok "Email de confirmación con el enlace recibido en Mailpit"

  call POST /auth/verify-email 204 "" "$(jq -nc --arg t "$VERIFY_TOKEN" '{token: $t}')"
  call POST /auth/verify-email 400 "" "$(jq -nc --arg t "$VERIFY_TOKEN" '{token: $t}')"
  expect_equal "$(json .code)" "INVALID_VERIFICATION_LINK" "Enlace ya usado"
  ok "Email confirmado con el enlace, que no se puede volver a usar"
else
  echo "  - Email de confirmación sin comprobar (define MAILPIT_URL para comprobarlo en Mailpit):" \
    "el administrador crea en su lugar una cuenta, que no necesita confirmación"
  call DELETE "/admin/users/$USER_ID" 204 "$ADMIN_TOKEN"
  call POST /admin/users 201 "$ADMIN_TOKEN" "$(jq -nc --arg e "$USER_EMAIL" --arg p "$USER_PASSWORD" \
    '{email: $e, password: $p, name: "Atleta Smoke", role: "USER", weight: 70, height: 175}')"
  USER_ID=$(json .id)
  expect_equal "$(json .emailVerified)" "true" "Email de una cuenta creada por el administrador"
fi

call POST /auth/login 200 "" "$(jq -nc --arg e "$USER_EMAIL" --arg p "$USER_PASSWORD" '{email: $e, password: $p}')"
USER_TOKEN=$(json .accessToken)
ok "Login del usuario"

call GET /wods/today 200 "$USER_TOKEN"
expect_equal "$(json "map(select(.id == $WOD_ID)) | length")" "1" "El WOD creado no aparece en /wods/today"
ok "El WOD aparece en /api/wods/today"

call POST "/wods/$WOD_ID/results" 201 "$USER_TOKEN" '{"result": "4:05 @ 40kg"}'
expect_equal "$(json .result)" "04:05 @ 40kg" "Resultado normalizado"
ok "Resultado registrado (04:05 @ 40kg)"

call POST /personal-records 201 "$USER_TOKEN" '{"exercise": "BACK_SQUAT", "weight": 100}'
ok "Récord personal registrado (sentadilla trasera, 100 kg)"

call POST /proposals 201 "$USER_TOKEN" "$(jq -nc --arg name "Smoke propuesta $STAMP" \
  '{name: $name, description: "AMRAP 12 min: 10 burpees, 15 air squats", type: "AMRAP"}')"
PROPOSAL_ID=$(json .id)
expect_equal "$(json .status)" "PENDING" "Estado de la propuesta"
ok "WOD propuesto (id $PROPOSAL_ID, PENDING)"

call POST "/admin/proposals/$PROPOSAL_ID/approve" 403 "$USER_TOKEN" '{}'
ok "Un atleta no puede aprobar propuestas (403)"

call POST "/admin/proposals/$PROPOSAL_ID/approve" 200 "$ADMIN_TOKEN" "$(jq -nc --arg d "$TODAY" '{date: $d}')"
expect_equal "$(json .proposal.status)" "APPROVED" "Estado tras aprobar"
APPROVED_WOD_ID=$(json .wod.id)
CREATED_WODS+=("$APPROVED_WOD_ID")
ok "Propuesta aprobada"

call GET "/wods/$APPROVED_WOD_ID" 200 "$USER_TOKEN"
expect_equal "$(json .name)" "Smoke propuesta $STAMP" "Nombre del WOD creado"
expect_equal "$(json .type)" "AMRAP" "Tipo del WOD creado"
expect_equal "$(json .approved)" "true" "El WOD creado debe estar aprobado"
ok "El WOD de la propuesta existe y está publicado (id $APPROVED_WOD_ID)"

call DELETE "/admin/users/$USER_ID" 204 "$ADMIN_TOKEN"
ok "Usuario eliminado por el administrador"

# The token of the deleted user is still valid until it expires: use it to prove that its data is gone.
call GET /results/me 200 "$USER_TOKEN"
expect_equal "$(json .totalElements)" "0" "Resultados del usuario eliminado"
call GET /personal-records/me 200 "$USER_TOKEN"
expect_equal "$(json length)" "0" "Récords del usuario eliminado"
call GET /proposals/me 200 "$USER_TOKEN"
expect_equal "$(json length)" "0" "Propuestas del usuario eliminado"
call GET /users/me 404 "$USER_TOKEN"
call POST /auth/login 401 "" "$(jq -nc --arg e "$USER_EMAIL" --arg p "$USER_PASSWORD" '{email: $e, password: $p}')"
ok "Sus resultados, récords, propuestas y su cuenta han desaparecido"

echo "Smoke test superado"
