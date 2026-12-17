#!/bin/bash
# Compila l'installer e lo "installa" in un pacchetto distribuibile:
#   dist/pdf-installer/      cartella con jar eseguibile + payload del progetto + install.sh
#   dist/pdf-installer.zip  (se il comando zip e' disponibile)
# Il pacchetto e' autocontenuto: copiato ovunque, install.sh usa l'installer
# per installare il programma in una directory a scelta.
set -e
cd "$(dirname "$0")"
ROOT="$(cd .. && pwd)"

bash build.sh   # compila l'installer in installer/out/

PKG="$ROOT/dist/pdf-installer"
rm -rf "$ROOT/dist"
mkdir -p "$PKG"

# 1) jar eseguibile dell'installer (include META-INF/services degli step)
jar --create --file "$PKG/pdf-installer.jar" --main-class installer.Main -C out .

# 2) payload del progetto da installare (sorgenti, dipendenze, script, doc)
cd "$ROOT"
cp -r src lib test "$PKG/"
cp build.sh run.sh test.sh README.md "$PKG/"
cp .gitignore "$PKG/" 2>/dev/null || true

# 3) wrapper che usa l'installer per installare il programma
cat > "$PKG/install.sh" <<'EOS'
#!/bin/bash
# Installa il programma usando l'installer incluso in questo pacchetto.
# Uso: ./install.sh [DIR_DESTINAZIONE] [--main-class CLASSE] [--skip-compile]
HERE="$(cd "$(dirname "$0")" && pwd)"
DEST="${1:-$HERE/lettore-pdf}"
[ $# -gt 0 ] && shift
exec java -jar "$HERE/pdf-installer.jar" --project "$HERE" --dest "$DEST" "$@"
EOS
chmod +x "$PKG/install.sh"

cat > "$PKG/README.txt" <<'EOS'
Pacchetto installer del Lettore PDF.

Uso:
  ./install.sh [DIR_DESTINAZIONE]        # default: ./lettore-pdf
  java -jar pdf-installer.jar --project . --dest /percorso/out [--skip-compile]

Il primo comando compila il programma ed estrae tutte le cartelle nella
destinazione; poi avvia il programma con <dest>/run.sh [file.pdf]
EOS

# 4) zip opzionale per la distribuzione
if command -v zip >/dev/null 2>&1; then
  (cd "$ROOT/dist" && zip -qr pdf-installer.zip pdf-installer)
  echo "Creato $ROOT/dist/pdf-installer.zip"
fi

echo "Pacchetto installer pronto in $PKG"
ls "$PKG"
