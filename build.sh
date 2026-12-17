#!/bin/bash
# Compila il lettore PDF in out/ (installa le dipendenze se mancanti)
cd "$(dirname "$0")"
[ -f lib/pdfbox-3.0.3.jar ] || ./lib/install-deps.sh
mkdir -p out
javac -encoding UTF-8 -cp "lib/*" -d out $(find src -name "*.java") || exit 1
# copia le risorse (META-INF/services per il ServiceLoader delle feature)
[ -d src/META-INF ] && cp -r src/META-INF out/
echo "BUILD OK -> out/"
