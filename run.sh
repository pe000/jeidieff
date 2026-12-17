#!/bin/bash
# Avvia il lettore PDF (accetta opzionalmente un file PDF come argomento).
# Non richiede il bit di eseguibilita': lancialo con "bash run.sh".
cd "$(dirname "$0")"
if [ ! -f out/pdfreader/Main.class ]; then
  bash build.sh || exit 1
fi
exec java -Xmx256m -cp "out:lib/*" pdfreader.Main "$@"
