#!/bin/bash
# Compila l'installer (autocontenuto: nessun classpath esterno) in installer/out/
cd "$(dirname "$0")"
mkdir -p out
javac -encoding UTF-8 -d out $(find src -name "*.java") || exit 1
[ -d src/META-INF ] && cp -r src/META-INF out/
echo "INSTALLER BUILD OK -> installer/out/"
