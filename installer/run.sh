#!/bin/bash
# Compila (se serve) ed esegue l'installer sul progetto radice della repo.
# Uso: bash installer/run.sh [--dest DIR] [--main-class CLASSE] [--skip-compile] [--project DIR]
cd "$(dirname "$0")"
if [ ! -f out/installer/Main.class ]; then
  bash build.sh || exit 1
fi
PROJECT="$(cd .. && pwd)"
exec java -cp out installer.Main --project "$PROJECT" "$@"
