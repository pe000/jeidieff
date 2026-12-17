#!/bin/bash
# Compila il lettore PDF in out/ (installa le dipendenze se mancanti).
# Non richiede il bit di eseguibilita': lancialo con "bash build.sh".
cd "$(dirname "$0")"
if [ ! -f lib/pdfbox-3.0.3.jar ]; then
  bash lib/install-deps.sh || { echo "ERRORE: impossibile preparare le dipendenze in lib/"; exit 1; }
fi
command -v javac >/dev/null 2>&1 || { echo "ERRORE: serve un JDK (javac non trovato nel PATH)"; exit 1; }
mkdir -p out
javac -encoding UTF-8 -cp "lib/*" -d out $(find src -name "*.java") || { echo "ERRORE: compilazione fallita"; exit 1; }
[ -d src/META-INF ] && cp -r src/META-INF out/
echo "BUILD OK -> out/"
