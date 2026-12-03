#!/bin/sh
# Carga 4 eventos de HOY en el calendario mock (mockapi.com) y borra los que hubiera.
# io la hize(ae)
#
# Por qué existe: en el plan gratis de MockAPI los datos se reinician cada día y se
# rellenan con un evento al azar. Antes de una prueba o de la defensa, correr:
#
#   sh docs/cargar_eventos_mock.sh
#
# Lee la llave MOCKAPI_KEY de local.properties (no se sube a git).
# Requiere curl y python3.

set -e
cd "$(dirname "$0")/.."

KEY=$(grep '^MOCKAPI_KEY=' local.properties | cut -d= -f2)
if [ -z "$KEY" ]; then
    echo "Falta MOCKAPI_KEY en local.properties" >&2
    exit 1
fi
URL=https://api.mockapi.com/eventos
HOY=$(date +%F)          # p. ej. 2026-12-02
ZONA=$(date +%:z)        # p. ej. -06:00

# 1) Ids de los eventos que hay ahora (se borran al final, no al principio:
#    si la colección queda vacía, MockAPI vuelve a generar datos al azar).
VIEJOS=$(curl -s -H "x-api-key: $KEY" "$URL" |
    python3 -I -c 'import json,sys; print(" ".join(e["id"] for e in json.load(sys.stdin)["data"]))')

# 2) Eventos nuevos con fecha de hoy.
crear() { # titulo inicio fin ubicacion codigo aireLibre
    curl -s -o /dev/null -w "POST %{http_code}  $1\n" -X POST "$URL" \
        -H "x-api-key: $KEY" -H "Content-Type: application/json" \
        -d "{\"titulo\":\"$1\",\"inicio\":\"${HOY}T$2:00$ZONA\",\"fin\":\"${HOY}T$3:00$ZONA\",\"ubicacion\":\"$4\",\"codigo\":\"$5\",\"aireLibre\":$6}"
}
crear "Clase de Aplicaciones Moviles" 08:00 10:00 "Facultad de Computacion BUAP" CASUAL false
crear "Junta de equipo"               12:00 13:00 "Oficina centro"               SMART  false
crear "Partido de futbol"             17:00 18:30 "Parque Ecologico"             DEPORTE true
crear "Presentacion final"            20:00 22:00 "Salon de eventos"             FORMAL false

# 3) Borrar los anteriores.
for ID in $VIEJOS; do
    curl -s -o /dev/null -w "DELETE %{http_code}  $ID\n" -X DELETE "$URL/$ID" -H "x-api-key: $KEY"
done

echo "Listo. Eventos actuales:"
curl -s -H "x-api-key: $KEY" "$URL" | python3 -I -m json.tool
