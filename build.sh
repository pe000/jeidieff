#!/bin/bash
# Compila il lettore PDF in out/ (scarica le dipendenze se mancanti)
cd "$(dirname "$0")"
[ -f lib/pdfbox-3.0.3.jar ] || ./lib/download-deps.sh
mkdir -p out
javac -encoding UTF-8 -cp "lib/*" -d out $(find src -name "*.java") && echo "BUILD OK -> out/"
