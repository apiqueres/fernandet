#!/usr/bin/env bash
#
# Coleccion de ejemplo de la API de la carta de postres.
#
# Uso:
#   ./docs/api.sh                    # ejecuta el flujo completo de humo
#   ./docs/api.sh login              # solo login, imprime el token
#   BASE_URL=https://api.dominio.com ./docs/api.sh
#
# Requiere: curl y jq.

set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
USERNAME="${ADMIN_USERNAME:-admin}"
PASSWORD="${ADMIN_PASSWORD:-admin1234}"

azul() { printf '\n\033[1;34m== %s\033[0m\n' "$1"; }

# ---------------------------------------------------------------------------
# 1. LOGIN -> devuelve el JWT que usan el resto de endpoints protegidos
# ---------------------------------------------------------------------------
login() {
  curl -sS -X POST "$BASE_URL/api/auth/login" \
    -H 'Content-Type: application/json' \
    -d "{\"username\":\"$USERNAME\",\"password\":\"$PASSWORD\"}"
}

obtener_token() {
  login | jq -r '.token'
}

# ---------------------------------------------------------------------------
# Flujo completo
# ---------------------------------------------------------------------------
flujo_completo() {
  azul "1. Login  (POST /api/auth/login)"
  local respuesta token
  respuesta=$(login)
  echo "$respuesta" | jq '{tipo, expiraEnSegundos, username, nombre, token: (.token[0:25] + "...")}'
  token=$(echo "$respuesta" | jq -r '.token')

  if [[ "$token" == "null" || -z "$token" ]]; then
    echo "Login fallido. Revise ADMIN_USERNAME / ADMIN_PASSWORD." >&2
    exit 1
  fi
  local AUTH="Authorization: Bearer $token"

  azul "2. Login con password incorrecta  (debe decir solo 'Credenciales incorrectas')"
  curl -sS -X POST "$BASE_URL/api/auth/login" \
    -H 'Content-Type: application/json' \
    -d "{\"username\":\"$USERNAME\",\"password\":\"password-equivocada\"}" | jq

  azul "3. Login con usuario inexistente  (mismo mensaje: no revela cual fallo)"
  curl -sS -X POST "$BASE_URL/api/auth/login" \
    -H 'Content-Type: application/json' \
    -d '{"username":"no-existe","password":"password-equivocada"}' | jq

  azul "4. Admin sin token  (401)"
  curl -sS "$BASE_URL/api/admin/postres" | jq

  azul "5. Crear postre  (POST /api/admin/postres)"
  local id
  id=$(curl -sS -X POST "$BASE_URL/api/admin/postres" \
    -H "$AUTH" -H 'Content-Type: application/json' \
    -d '{
          "nombre": "Tarta de queso",
          "descripcion": "Al horno, con base de galleta y coulis de frutos rojos",
          "precio": 6.50,
          "alergenos": "gluten, lacteos, huevo"
        }' | tee /dev/stderr | jq -r '.id')

  azul "6. Crear un segundo postre"
  local id2
  id2=$(curl -sS -X POST "$BASE_URL/api/admin/postres" \
    -H "$AUTH" -H 'Content-Type: application/json' \
    -d '{
          "nombre": "Coulant de chocolate",
          "descripcion": "Con helado de vainilla",
          "precio": 7.00,
          "alergenos": "gluten, lacteos, huevo, frutos secos"
        }' | jq -r '.id')
  echo "Creados los postres $id y $id2"

  azul "7. Validacion: precio negativo  (400 con detalle por campo)"
  curl -sS -X POST "$BASE_URL/api/admin/postres" \
    -H "$AUTH" -H 'Content-Type: application/json' \
    -d '{"nombre":"Invalido","precio":-1}' | jq

  azul "8. Validacion: nombre vacio  (400)"
  curl -sS -X POST "$BASE_URL/api/admin/postres" \
    -H "$AUTH" -H 'Content-Type: application/json' \
    -d '{"nombre":"   ","precio":5}' | jq

  azul "9. Actualizar postre  (PUT /api/admin/postres/{id})"
  curl -sS -X PUT "$BASE_URL/api/admin/postres/$id" \
    -H "$AUTH" -H 'Content-Type: application/json' \
    -d '{
          "nombre": "Tarta de queso de la casa",
          "descripcion": "Al horno, receta propia",
          "precio": 6.90,
          "alergenos": "gluten, lacteos, huevo"
        }' | jq '{id, nombre, precio}'

  azul "10. Subir imagen  (POST /api/admin/postres/{id}/imagen)"
  local png=/tmp/carta-demo.png
  # PNG 1x1 valido, solo para la demo.
  printf '\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR\x00\x00\x00\x01\x00\x00\x00\x01\x08\x06\x00\x00\x00\x1f\x15\xc4\x89\x00\x00\x00\nIDATx\x9cc\x00\x01\x00\x00\x05\x00\x01\r\n-\xb4\x00\x00\x00\x00IEND\xaeB`\x82' > "$png"
  curl -sS -X POST "$BASE_URL/api/admin/postres/$id/imagen" \
    -H "$AUTH" -F "fichero=@$png;type=image/png" | jq '{id, nombre, imagenUrl}'

  azul "11. Rechazo de tipo no permitido  (400)"
  echo "esto no es una imagen" > /tmp/carta-demo.txt
  curl -sS -X POST "$BASE_URL/api/admin/postres/$id/imagen" \
    -H "$AUTH" -F "fichero=@/tmp/carta-demo.txt;type=text/plain" | jq

  azul "12. Reordenar  (PUT /api/admin/postres/reordenar)"
  curl -sS -X PUT "$BASE_URL/api/admin/postres/reordenar" \
    -H "$AUTH" -H 'Content-Type: application/json' \
    -d "{\"ids\": [$id2, $id]}" | jq 'map({id, nombre, orden})'

  azul "13. Carta publica, sin token  (GET /api/postres)"
  curl -sS "$BASE_URL/api/postres" | jq 'map({id, nombre, precio, orden})'

  azul "14. Borrado definitivo  (DELETE /api/admin/postres/{id})"
  curl -sS -o /dev/null -w 'HTTP %{http_code}\n' \
    -X DELETE "$BASE_URL/api/admin/postres/$id2" -H "$AUTH"

  azul "15. La carta publica ya no lo muestra..."
  curl -sS "$BASE_URL/api/postres" | jq 'map({id, nombre})'

  azul "16. ...y el admin tampoco: el registro ya no existe"
  curl -sS "$BASE_URL/api/admin/postres" -H "$AUTH" | jq 'map({id, nombre, activo})'

  azul "17. Postre inexistente  (404)"
  curl -sS "$BASE_URL/api/admin/postres/999999" -H "$AUTH" | jq

  azul "18. Cambiar password con la actual incorrecta  (401)"
  curl -sS -X PUT "$BASE_URL/api/auth/cambiar-password" \
    -H "$AUTH" -H 'Content-Type: application/json' \
    -d '{"passwordActual":"equivocada","passwordNueva":"otraPassword123"}' | jq

  azul "Flujo completado."
  echo "Nota: los postres de prueba siguen en la base de datos."
}

case "${1:-todo}" in
  login) obtener_token ;;
  todo)  flujo_completo ;;
  *)     echo "Uso: $0 [login|todo]" >&2; exit 1 ;;
esac
