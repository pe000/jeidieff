#!/bin/bash
# Compila ed esegue il test headless del modello PDF
cd "$(dirname "$0")"
[ -f lib/pdfbox-3.0.3.jar ] || ./lib/install-deps.sh
[ -d out ] || ./build.sh
mkdir -p out-test
javac -encoding UTF-8 -cp "lib/*:out" -d out-test $(find test -name "*.java") || exit 1
java -Djava.awt.headless=true -cp "out-test:out:lib/*" pdfreader.ModelTest || exit 1
java -Djava.awt.headless=true -cp "out-test:out:lib/*" pdfreader.FeatureLoaderTest || exit 1
java -Djava.awt.headless=true -cp "out-test:out:lib/*" pdfreader.SettingsTest || exit 1
bash installer/test.sh
