#!/bin/bash
# Compila ed esegue il test end-to-end dell'installer (headless):
# installa il progetto radice in una directory temporanea e verifica il risultato.
cd "$(dirname "$0")"
[ -d out ] || ./build.sh
mkdir -p out-test
javac -encoding UTF-8 -cp out -d out-test $(find test -name "*.java") || exit 1
java -Djava.awt.headless=true -cp "out-test:out" installer.InstallerTest "$(cd .. && pwd)"
