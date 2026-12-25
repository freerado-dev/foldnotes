#!/bin/bash
# Clicks through the app on a virtual screen and takes pictures (Linux). Coordinates are for a 1240x860 window.
set -x; mkdir -p shots; export FOLDNOTES_HOME=$PWD/home
APP=$(ls -d build/compose/binaries/main/app/FoldNotes/bin/FoldNotes)
$APP > shots/app.txt 2>&1 & sleep 12
W=$(xdotool search --name '^FoldNotes$' | tail -1); xdotool windowsize $W 1240 860; xdotool windowmove $W 0 0; xdotool windowfocus $W; sleep 2
n=0; shot() { n=$((n+1)); sleep 1; import -window root shots/$(printf %02d $n)-$1.png; }
click() { xdotool mousemove $1 $2 click ${3:-1}; sleep 1; }
draw() { xdotool mousemove $1 $2 mousedown 1; shift 2; while [ $# -gt 0 ]; do xdotool mousemove $1 $2; sleep 0.03; shift 2; done; xdotool mouseup 1; sleep 0.8; }
key() { xdotool key "$@"; sleep 1; }
shot cover; xdotool key ctrl+l; click 560 430; sleep 2; shot book
click 300 640; xdotool type 'Ahoj z Macu 12*3='; shot typed; click 578 848; shot format; key ctrl+z; key ctrl+z; shot undo; key ctrl+shift+z; key Escape; shot esc-typing
key ctrl+2; draw 700 500 740 480 780 460 820 480 860 520 900 560 940 540 980 500; shot stroke; draw 700 620 760 620 820 620 900 620 960 620; key ctrl+z; shot stroke-undo
key ctrl+3; draw 680 440 850 420 1020 440 1030 600 850 610 670 590 670 460 680 440; shot lasso; key ctrl+1
key ctrl+equal; key ctrl+equal; shot zoom; key ctrl+0; key ctrl+k; shot more; key Escape; shot more-closed; key ctrl+p; shot pages; key Escape; shot pages-closed
key ctrl+n; sleep 2; shot newpage; click 300 300; xdotool type 'Nova strana'; key Escape; key Left; sleep 2; shot left; key Right; sleep 2; xdotool mousemove 500 500; for i in 1 2 3; do xdotool click 6; done; sleep 3; shot swipe
draw 900 400 850 402 800 404 700 406 600 408 500 410 400 410; sleep 2; shot mouse-turn
key ctrl+l; sleep 1; shot list; click 260 330 3; shot rightclick; key Escape; shot menu-closed; key ctrl+f; xdotool type 'Ahoj'; shot search; key Escape
click 166 829; shot settings; click 300 190; shot drive; click 300 560; shot sound; key Escape; key Escape; shot back; xdotool windowsize $W 520 860; sleep 2; shot narrow; key ctrl+n; sleep 1; shot narrow-new
cat home/notes/*.json | head -c 2500 > shots/notes.txt; key ctrl+l; pkill -f FoldNotes; true
