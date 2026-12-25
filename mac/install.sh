#!/bin/bash
# Nainštaluje alebo aktualizuje FoldNotes na Macu s čipom Apple. Poznámky ostanú, sú uložené inde.
set -euo pipefail
[ "$(uname -m)" = arm64 ] || { echo "✗ Táto verzia je len pre Mac s čipom Apple (M1 a novší)."; exit 1; }
WORK="$(mktemp -d)"; trap 'rm -rf "$WORK"' EXIT
echo "▸ Sťahujem FoldNotes…"
curl -fL --progress-bar https://github.com/freerado-dev/foldnotes/releases/download/mac-latest/FoldNotes-mac.zip -o "$WORK/app.zip"
ditto -x -k "$WORK/app.zip" "$WORK"
codesign --verify --deep "$WORK/FoldNotes.app" || { echo "✗ Stiahnutý súbor je poškodený, skús to znova."; exit 1; }
if pgrep -f "/Applications/FoldNotes.app/Contents/MacOS/" >/dev/null; then
    echo "▸ Zatváram bežiaci FoldNotes…"
    osascript -e 'quit app "FoldNotes"' >/dev/null 2>&1 || true
    for _ in $(seq 1 60); do pgrep -f "/Applications/FoldNotes.app/Contents/MacOS/" >/dev/null || break; sleep 1; done
    if pgrep -f "/Applications/FoldNotes.app/Contents/MacOS/" >/dev/null; then echo "✗ FoldNotes sa nezavrel. Ukonči ho cez ⌘Q a spusti príkaz znova."; exit 1; fi
fi
rm -rf /Applications/FoldNotes.app
ditto "$WORK/FoldNotes.app" /Applications/FoldNotes.app
echo "✓ Hotovo, spúšťam FoldNotes."
open /Applications/FoldNotes.app
