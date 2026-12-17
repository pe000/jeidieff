#!/bin/bash
# Compila ed esegue il test end-to-end dell'installer (headless):
# installa il progetto radice in una directory temporanea e verifica il risultato.
# Uso: bash installer/test.sh
cd "$(dirname "$0")"
if [ ! -f out/installer/Main.class ]; then
  bash build.sh || exit 1
fi
mkdir -p out-test
javac -encoding UTF-8 -cp out -d out-test $(find test -name "*.java") || exit 1
java -Djava.awt.headless=true -cp "out-test:out" installer.InstallerTest "$(cd .. && pwd)" || exit 1

# smoke test: impacchetta l'installer e verifica che installi davvero il programma
bash package.sh >/dev/null
PKG="$(cd .. && pwd)/dist/pdf-installer"
SMOKE="$(mktemp -d)/lettore-pdf"
bash "$PKG/install.sh" "$SMOKE" >/dev/null
if [ -f "$SMOKE/classes/pdfreader/Main.class" ] && [ -f "$SMOKE/run.sh" ]; then
  echo "OK: installer impacchettato installa il programma in $SMOKE"
else
  echo "FALLITO: il pacchetto dell'installer non installa il programma"
  exit 1
fi
