#!/bin/bash
# Compila (se serve) ed esegue l'installer sul progetto radice della repo.
# Uso: installer/run.sh [--dest DIR] [--main-class CLASSE] [--skip-compile] [--project DIR]
cd "$(dirname "$0")"
[ -d out ] || ./build.sh
PROJECT="$(cd .. && pwd)"
java -cp out installer.Main --project "$PROJECT" "$@"
