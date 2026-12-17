#!/bin/bash
# Installa le dipendenze in lib/: decodifica i jar da lib/jars/*.jar.b64
# (committati nel repository) e ne verifica l'integrita' con SHA256SUMS.
# Se un .b64 manca, scarica il jar da Maven Central come fallback.
cd "$(dirname "$0")"

ok=1
for b64 in jars/*.jar.b64; do
  [ -e "$b64" ] || { echo "Nessun .b64 in jars/"; ok=0; continue; }
  jar="$(basename "$b64" .b64)"
  if [ ! -f "$jar" ]; then
    base64 -d "$b64" > "$jar" || { echo "Decodifica fallita: $b64"; ok=0; continue; }
    echo "Decodificato $jar"
  fi
done

# verifica integrita' contro SHA256SUMS (se presente)
if [ -f jars/SHA256SUMS ]; then
  if sha256sum -c jars/SHA256SUMS >/dev/null 2>&1; then
    echo "Integrita' jar verificata (sha256)"
  else
    echo "ATTENZIONE: checksum non corrispondono, riscarico da Maven Central"
    rm -f *.jar
    ok=0
  fi
fi

# fallback: scarico dalle sorgenti se qualche jar manca ancora
if [ "$ok" -ne 1 ] || ! ls *.jar >/dev/null 2>&1; then
  ./download-deps.sh || exit 1
fi
ls *.jar >/dev/null 2>&1 && echo "Dipendenze pronte in lib/"
