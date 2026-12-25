#!/bin/bash
# Clicks through the app on a virtual screen and takes pictures (Linux). Coordinates are for a 1240x860 window.
set -x; mkdir -p shots; export FOLDNOTES_HOME=$PWD/home
APP=$(ls -d build/compose/binaries/main/app/FoldNotes/bin/FoldNotes)
$APP > shots/app.txt 2>&1 & sleep 12
W=$(xdotool search --name '^FoldNotes$' | tail -1); xdotool windowsize $W 1240 860; xdotool windowmove $W 0 0; xdotool windowfocus $W; sleep 2
n=0; shot() { n=$((n+1)); sleep 1; import -window root shots/$(printf %02d $n)-$1.png; }
click() { xdotool mousemove $1 $2 click ${3:-1}; sleep 1; }
draw() { xdotool mousemove $1 $2 mousedown; shift 2; while [ $# -gt 0 ]; do xdotool mousemove $1 $2; sleep 0.04; shift 2; done; xdotool mouseup; sleep 0.8; }
shot cover; click 560 430; sleep 2; shot book
click 300 640; xdotool type 'Ahoj z Macu 12*3='; shot typed; xdotool key ctrl+z; shot undo; xdotool key ctrl+shift+z
xdotool key ctrl+2; shot draw; draw 700 500 740 480 780 460 820 480 860 520 900 560 940 540 980 500; shot stroke
xdotool key ctrl+equal ctrl+equal; shot zoom; xdotool key ctrl+0; xdotool key ctrl+k; shot more; xdotool key Escape; xdotool key ctrl+p; shot pages; xdotool key Escape
xdotool key ctrl+1; xdotool key ctrl+n; sleep 2; shot newpage; click 300 300; xdotool type 'Nova strana'; click 1000 700; xdotool key Escape; sleep 1; shot after; xdotool key ctrl+l; sleep 2; shot list
click 260 330 3; shot rightclick; xdotool key Escape; xdotool key ctrl+f; sleep 1; xdotool type 'Ahoj'; shot search
click 60 815; sleep 1; shot settings; click 300 190; shot drive; click 300 500; shot group
xdotool key Escape; sleep 1; shot back; xdotool windowsize $W 520 860; sleep 2; shot narrow
cat home/notes/*.json | head -c 1500 > shots/notes.txt; pkill -f FoldNotes; true
