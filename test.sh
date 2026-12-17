#!/bin/bash
# Compila ed esegue il test headless del modello PDF
cd "$(dirname "$0")"
[ -f lib/pdfbox-3.0.3.jar ] || ./lib/download-deps.sh
[ -d out ] || ./build.sh
mkdir -p out-test
javac -encoding UTF-8 -cp "lib/*:out" -d out-test $(find test -name "*.java") \
  && java -Djava.awt.headless=true -cp "out-test:out:lib/*" pdfreader.ModelTest
