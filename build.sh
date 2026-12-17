#!/bin/bash
# Compila il lettore PDF in out/ (installa le dipendenze se mancanti)
cd "$(dirname "$0")"
[ -f lib/pdfbox-3.0.3.jar ] || ./lib/install-deps.sh
mkdir -p out
javac -encoding UTF-8 -cp "lib/*" -d out $(find src -name "*.java") && echo "BUILD OK -> out/"
