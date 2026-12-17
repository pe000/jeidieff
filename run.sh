#!/bin/bash
# Avvia il lettore PDF (accetta opzionalmente un file PDF come argomento)
cd "$(dirname "$0")"
[ -f lib/pdfbox-3.0.3.jar ] || ./lib/download-deps.sh
[ -d out ] || ./build.sh
java -cp "out:lib/*" pdfreader.Main "$@"
