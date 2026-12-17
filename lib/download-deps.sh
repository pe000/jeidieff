#!/bin/bash
# Scarica le dipendenze (Apache PDFBox 3.0.3 + fontbox + pdfbox-io + commons-logging) in questa cartella.
cd "$(dirname "$0")"
for u in \
"https://repo1.maven.org/maven2/org/apache/pdfbox/pdfbox/3.0.3/pdfbox-3.0.3.jar" \
"https://repo1.maven.org/maven2/org/apache/pdfbox/fontbox/3.0.3/fontbox-3.0.3.jar" \
"https://repo1.maven.org/maven2/org/apache/pdfbox/pdfbox-io/3.0.3/pdfbox-io-3.0.3.jar" \
"https://repo1.maven.org/maven2/commons-logging/commons-logging/1.3.4/commons-logging-1.3.4.jar" ; do
  curl -fsSLO "$u" || { echo "Download fallito: $u"; exit 1; }
done
echo "Dipendenze scaricate in lib/"
