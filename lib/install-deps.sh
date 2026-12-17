#!/bin/bash
# Installa le dipendenze in lib/: decodifica i jar base64 committati nel repo
# (jars/<nome>.jar.b64 oppure jars/parts/<nome>.jar.b64.part-*) e verifica
# l'integrita' con jars/SHA256SUMS. Fallback: scarico da Maven Central.
cd "$(dirname "$0")"
shopt -s nullglob

names=$( (ls jars/*.jar.b64 2>/dev/null | xargs -n1 basename | sed 's/\.jar\.b64$//';
           ls jars/parts/*.jar.b64.part-* 2>/dev/null | xargs -n1 basename | sed 's/\.jar\.b64\.part-.*//') | sort -u )

for name in $names; do
  jar="$name.jar"
  if [ -f "$jar" ]; then continue; fi
  if [ -f "jars/$name.jar.b64" ]; then
    base64 -d "jars/$name.jar.b64" > "$jar" || { echo "Decodifica fallita: $name"; exit 1; }
  else
    cat jars/parts/"$name.jar.b64.part-"* | base64 -d > "$jar" || { echo "Decodifica fallita: $name"; exit 1; }
  fi
  echo "Decodificato $jar"
done

# verifica integrita' (se i jar erano gia' presenti o appena decodificati)
if [ -f jars/SHA256SUMS ] && sha256sum -c jars/SHA256SUMS >/dev/null 2>&1; then
  echo "Integrita' jar verificata (sha256)"
elif [ -f jars/SHA256SUMS ]; then
  echo "ATTENZIONE: checksum non corrispondono, riscarico da Maven Central"
  rm -f *.jar
  bash download-deps.sh || exit 1
fi

ls *.jar >/dev/null 2>&1 && echo "Dipendenze pronte in lib/" || { echo "Nessun jar trovato"; exit 1; }
