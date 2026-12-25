#!/bin/bash
# Starts the real Mac app once: does it open, is it signed, does the way back from Google's sign-in reach it.
set -x; mkdir -p shots; A=build/compose/binaries/main/app/FoldNotes.app
codesign -dv $A 2>&1 | tail -8; codesign --verify --deep --strict $A && echo SIGN-OK; plutil -p $A/Contents/Info.plist
ls $A/Contents/app/resources; $A/Contents/app/resources/unlock test & sleep 3; kill $! ; wait $!; echo "unlock $?"
ditto $A /Applications/FoldNotes.app; open --stdout $PWD/shots/app.txt /Applications/FoldNotes.app; sleep 15; screencapture -x shots/90-mac.png; pgrep -fl FoldNotes
brew install -q cliclick >/dev/null 2>&1; cliclick kp:return; sleep 4; cliclick kd:cmd t:l ku:cmd w:1500; screencapture -x shots/90a-return.png; cliclick c:120,300 w:2500 c:200,640 w:800 t:'Ahoj z Macu' w:500; screencapture -x shots/90b-typed.png; cliclick kd:cmd t:z ku:cmd w:900; screencapture -x shots/90c-undo.png; cliclick kd:cmd t:2 ku:cmd w:900 dd:600,480 dm:640,440 dm:700,500 dm:760,440 dm:820,500 du:820,500 w:900; screencapture -x shots/91-mac-click.png
open 'com.googleusercontent.apps.527770607956-k6idenn0i3lphim29umm98pn3vlanv5g:/oauth2redirect?state=x&code=y'; sleep 3; screencapture -x shots/92-mac-url.png
ls -R ~/Library/Application\ Support/FoldNotes; security -i <<< 'add-generic-password -U -s "FoldNotes test" -a "a@b.sk" -w "1//ab-c_D"'; security find-generic-password -s "FoldNotes test" -a a@b.sk -w
osascript -e 'quit app "FoldNotes"'; sleep 5; pgrep -fl FoldNotes || echo QUIT-OK; cat shots/app.txt
# Recording format round trip
python3 - <<'P'
import wave,math,struct
w=wave.open('t.wav','wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(44100); w.writeframes(b''.join(struct.pack('<h',int(9000*math.sin(i/20))) for i in range(88200))); w.close()
P
afconvert -f m4af -d aac -b 64000 t.wav t.m4a && afconvert -f WAVE -d LEI16@44100 -c 1 t.m4a u.wav && ls -l t.wav t.m4a u.wav
log show --last 3m --predicate 'process == "FoldNotes"' --style compact 2>/dev/null | grep -iE "error|exception|fault" | head -20
