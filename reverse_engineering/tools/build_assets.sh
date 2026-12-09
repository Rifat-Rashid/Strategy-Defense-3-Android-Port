#!/usr/bin/env bash
# =====================================================================================================
#  Strategy Defense 3 — native Android port: asset pipeline
#
#  Regenerates EVERY game asset the app needs from your own copy of the original Flash file:
#    ActionScript  -> game data JSON (units, towers, specials, maps, AI tables)
#    vector art    -> pre-rendered frames with Flash registration points -> lossless WebP texture atlas
#    menu frames   -> widened full-screen backgrounds + separate button sprites
#    sounds/fonts  -> app/src/main/assets/audio, fonts
#    shield emblem -> adaptive launcher icon
#
#  No original art, audio, code or data is stored in this repository.
#
#  Requirements: JDK 17+, Python 3.9+ with Pillow and numpy, JPEXS Free Flash Decompiler 26.x
#  (https://github.com/jindrapetrik/jpexs-decompiler), libGDX gdx + gdx-tools jars (TexturePacker).
#
#  Usage (Linux / macOS / Git Bash on Windows):
#    SWF=/path/to/strategy-defense-3.swf \
#    FFDEC_HOME=/path/to/ffdec \
#    GDX_JARS="/path/to/gdx-1.14.2.jar,/path/to/gdx-tools-1.14.2.jar" \
#    reverse_engineering/tools/build_assets.sh
#  Optional: JAVA (default: java), PYTHON (default: python3, then python)
# =====================================================================================================
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
RE="$ROOT/reverse_engineering"
APP_ASSETS="$ROOT/app/src/main/assets"
RES="$ROOT/app/src/main/res"
WORK="$ROOT/build/asset_work"
EXPECTED_SHA256="ba33840e24e498688b50eedef8af670d43fc779a7ce3c6135d181be00c317e8a"

: "${SWF:?Set SWF to your copy of strategy-defense-3.swf}"
: "${FFDEC_HOME:?Set FFDEC_HOME to the JPEXS install folder (contains ffdec.jar and lib/)}"
: "${GDX_JARS:?Set GDX_JARS to the gdx and gdx-tools jars, comma separated}"
JAVA="${JAVA:-java}"
PYTHON="${PYTHON:-$(command -v python3 >/dev/null 2>&1 && echo python3 || echo python)}"

# Windows (Git Bash / MSYS) java needs Windows paths and ';' classpath separators
case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=';'; wp() { cygpath -w "$1"; } ;; *) SEP=':'; wp() { echo "$1"; } ;; esac
step() { printf '\n\033[1;36m==> %s\033[0m\n' "$*"; }

FFDEC_JAR="$(wp "$FFDEC_HOME/ffdec.jar")"
FFDEC_CP="$(wp "$FFDEC_HOME/lib")/*"
TOOLS_CP="$(wp "$RE/tools/out")$SEP$FFDEC_CP"
GDX_CP=""; IFS=',' read -ra J <<< "$GDX_JARS"; for j in "${J[@]}"; do GDX_CP="${GDX_CP:+$GDX_CP$SEP}$(wp "$j")"; done
ffdec() { "$JAVA" -jar "$FFDEC_JAR" "$@"; }

step "1/11  Checking the SWF"
mkdir -p "$RE/original" "$RE/reports" "$WORK"
SUM="$("$PYTHON" -c "import hashlib,sys; print(hashlib.sha256(open(sys.argv[1],'rb').read()).hexdigest())" "$SWF")"
if [ "$SUM" != "$EXPECTED_SHA256" ]; then
  echo "WARNING: SHA-256 $SUM differs from the version this port was built against ($EXPECTED_SHA256)."
  echo "         Data extraction validates itself and will stop if the code differs."
fi
cp "$SWF" "$RE/original/strategy-defense-3.swf"
SWF_LOCAL="$(wp "$RE/original/strategy-defense-3.swf")"

step "2/11  Compiling the JPEXS-based tools (SwfRender, RootDump, SwfInventory, DeepFrames)"
mkdir -p "$RE/tools/out"
javac -nowarn -cp "$FFDEC_CP" -d "$(wp "$RE/tools/out")" $(for f in "$RE"/tools/*.java; do wp "$f"; done)

step "3/11  Decompiling ActionScript 2 (deobfuscated)"
rm -rf "$RE/actionscript_deobf"
ffdec -config autoDeobfuscate=true,simplifyExpressions=true,deobfuscateAs12RemoveInvalidNamesAssignments=true,autoRenameIdentifiers=true \
      -export script "$(wp "$RE/actionscript_deobf")" "$SWF_LOCAL" > "$WORK/export_script.log"

step "4/11  Dumping SWF structure and root timeline"
ffdec -swf2xml "$SWF_LOCAL" "$(wp "$RE/reports/structure.xml")" > "$WORK/swf2xml.log"
"$JAVA" -cp "$TOOLS_CP" RootDump "$SWF_LOCAL" 89-101 > "$RE/reports/root_frames_dump.txt"

step "5/11  Extracting game data from the ActionScript (and validating it independently)"
"$PYTHON" -I "$RE/tools/data_extract.py"
"$PYTHON" -I "$RE/tools/validate_data.py"

step "6/11  Exporting sounds and the HUD font"
rm -rf "$WORK/sound" "$WORK/font"
ffdec -format sound:mp3 -export sound "$(wp "$WORK/sound")" "$SWF_LOCAL" > "$WORK/sound.log"
ffdec -format font:ttf -selectid 893 -export font "$(wp "$WORK/font")" "$SWF_LOCAL" > "$WORK/font.log"
"$PYTHON" -I "$RE/tools/copy_audio_fonts.py" "$WORK" "$RE/reports/audio_manifest.json" "$APP_ASSETS"

step "7/11  Rendering sprites, effects, HUD and menus at their target resolutions"
R="$RE/assets/rendered"; mkdir -p "$R"
for pair in all:rendered_manifest fix:rendered_fix bars:rendered_bars menu2:rendered_menu2 menu3:rendered_menu3 dialog:rendered_dialog; do
  jobs="${pair%%:*}"; man="${pair##*:}"
  echo "  jobs_$jobs.txt"
  "$JAVA" -Xmx3g -cp "$TOOLS_CP" SwfRender "$SWF_LOCAL" "$(wp "$RE/tools/jobs_$jobs.txt")" "$(wp "$R")" "$(wp "$RE/assets/$man.txt")" 2>&1 | grep -v WARN | tail -1
done

step "8/11  Widening menu backgrounds for phone aspect ratios; one-line HIGH SCORES label"
( cd "$R" && "$PYTHON" -I "$RE/tools/extend_menus.py" menu_91_0.png menu_92_0.png menu_94_0.png menu_95_0.png \
    menu_96_0.png menu_98_0.png menu_99_0.png menu_100_0.png menu_101_0.png )
"$PYTHON" -I "$RE/tools/one_line_label.py" "$RE/assets/rendered_menu2.txt" btn_2345 "$R"

step "9/11  Packing the texture atlas (TexturePacker) and converting pages to lossless WebP"
"$PYTHON" -I "$RE/tools/pack_assets.py"
rm -rf "$APP_ASSETS/atlas"
"$JAVA" -cp "$GDX_CP" com.badlogic.gdx.tools.texturepacker.TexturePacker \
      "$(wp "$RE/assets/pack_stage")" "$(wp "$APP_ASSETS/atlas")" game 2>&1 | tail -1
"$PYTHON" -I "$RE/tools/webp_atlas.py" "$APP_ASSETS/atlas"

step "10/11 Launcher icon from the shield emblem"
rm -rf "$WORK/icon"; mkdir -p "$WORK/icon"
"$JAVA" -cp "$TOOLS_CP" SwfRender "$SWF_LOCAL" "$(wp "$RE/tools/jobs_icon.txt")" "$(wp "$WORK/icon")" "$(wp "$WORK/icon/m.txt")" 2>&1 | grep -v WARN | tail -1
"$PYTHON" -I "$RE/tools/make_icon.py" "$WORK/icon/icon_shield_0.png" "$RES" "$ROOT/build/play_store_icon_512.png"

step "11/11 Done"
du -sh "$APP_ASSETS"/* 2>/dev/null || true
echo "Now build the app:  ./gradlew assembleDebug"
