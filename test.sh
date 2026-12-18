#!/bin/bash
# Compila ed esegue tutti i test headless (modello, feature, settings, installer).
# Non richiede il bit di eseguibilita': lancialo con "bash test.sh".
cd "$(dirname "$0")"
bash build.sh || exit 1
mkdir -p out-test
javac -encoding UTF-8 -cp "lib/*:out" -d out-test $(find test -name "*.java") || exit 1
java -Djava.awt.headless=true -cp "out-test:out:lib/*" pdfreader.ModelTest || exit 1
java -Djava.awt.headless=true -cp "out-test:out:lib/*" pdfreader.FeatureLoaderTest || exit 1
java -Djava.awt.headless=true -cp "out-test:out:lib/*" pdfreader.SettingsTest || exit 1
java -Djava.awt.headless=true -cp "out-test:out:lib/*" pdfreader.PerformanceTest || exit 1
java -Djava.awt.headless=true -cp "out-test:out:lib/*" pdfreader.ReliabilityTest || exit 1
java -Djava.awt.headless=true -cp "out-test:out:lib/*" pdfreader.ScrollBehaviorTest || exit 1
java -Djava.awt.headless=true -cp "out-test:out:lib/*" pdfreader.SettingsApplyTest || exit 1
bash installer/test.sh
