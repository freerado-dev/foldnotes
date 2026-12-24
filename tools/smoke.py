"""Drives the app over adb and takes screenshots. Every step is best effort; crashes end up in crash.txt."""
import os, re, subprocess, time, traceback
os.makedirs("shots", exist_ok=True)
log = open("shots/log.txt", "w")
def sh(c, t=60):
    try: return subprocess.run("adb " + c, shell=True, capture_output=True, text=True, timeout=t).stdout
    except subprocess.TimeoutExpired: return ""
n = 0
def shot(name):
    global n; n += 1; time.sleep(0.8)
    subprocess.run(f"adb exec-out screencap -p > shots/{n:02d}-{name}.png", shell=True)
def nodes():
    sh("shell uiautomator dump /sdcard/u.xml"); x = sh("shell cat /sdcard/u.xml")
    return [(m[0] or m[1], [int(v) for v in re.findall(r"\d+", m[2])]) for m in re.findall(r'text="([^"]*)"[^>]*?content-desc="([^"]*)"[^>]*?bounds="([^"]*)"', x)]
def tap(what, last=False):
    for _ in range(3):
        l = [b for t, b in nodes() if t == what or (what.endswith("*") and t.startswith(what[:-1]))]
        if l:
            b = l[-1 if last else 0]; sh(f"shell input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}"); time.sleep(1.2); return True
        time.sleep(1)
    log.write(f"NOT FOUND {what}: {[t for t, _ in nodes() if t]}\n"); log.flush(); return False
def xy(x, y): sh(f"shell input tap {x} {y}"); time.sleep(1)
def swipe(a, b, c, d, ms=400): sh(f"shell input swipe {a} {b} {c} {d} {ms}"); time.sleep(0.6)
def path(pts, hold=0):
    # Real fingers send many events; fill in the gaps.
    d = [pts[0]]
    for (a, b), (c, e) in zip(pts, pts[1:]):
        k = max(1, int(((c-a)**2 + (e-b)**2) ** .5 // 35)); d += [(a+(c-a)*i//k, b+(e-b)*i//k) for i in range(1, k+1)]
    pts = d
    cmd = f"input motionevent DOWN {pts[0][0]} {pts[0][1]};" + "".join(f"input motionevent MOVE {x} {y};" for x, y in pts[1:])
    if hold: cmd += f"sleep {hold};"
    sh(f'shell "{cmd} input motionevent UP {pts[-1][0]} {pts[-1][1]}"', 90); time.sleep(0.8)
def back(): sh("shell input keyevent 4"); time.sleep(1.2)
def step(f):
    try: f()
    except Exception: log.write(traceback.format_exc()); log.flush()

APP = "com.foldnotes.app"
sh("install -r app/build/outputs/apk/release/app-release.apk", 180)
for p in ("RECORD_AUDIO", "POST_NOTIFICATIONS"): sh(f"shell pm grant {APP} android.permission.{p}")
sh("shell settings put secure show_ime_with_hard_keyboard 1")
def start(): sh(f"shell am start -W -n {APP}/.MainActivity"); time.sleep(3)

def cover_size():
    sh("shell wm size 1080x1728"); sh("shell wm density 420"); time.sleep(2); start(); shot("cover")
    xy(500, 700); time.sleep(1.5); shot("book"); back(); shot("list")
def templates():
    tap("Nová zo šablóny"); shot("templates"); tap("Plánovanie"); shot("templates-plan"); tap("Denný plán"); shot("daily")
def drawing():
    tap("Kresliť"); shot("tray"); W = 1080
    path([(200, 500), (300, 505), (420, 498), (560, 503), (700, 500)], 1.2)
    r = [(200, 620), (330, 615), (470, 622), (480, 700), (476, 800), (350, 806), (205, 800), (200, 700), (203, 628)]
    path(r, 1.2); shot("shapes")
    tap("Viac možností"); shot("more"); back()
def tools():
    open_book()
    tap("Viac možností"); tap("Lístok"); time.sleep(1); shot("sticky")
    tap("Viac možností"); tap("Nálepka"); shot("stickers"); tap("🔥"); shot("sticker-placed")
    tap("Viac možností"); tap("Nahrať zvuk"); time.sleep(2); tap("Kresliť"); path([(200, 950), (300, 900), (400, 960), (500, 900)]); shot("recording"); tap("Zastaviť nahrávanie"); time.sleep(1)
    tap("Viac možností"); tap("Prehrať zvuk"); shot("player"); tap("Zavrieť prehrávač")
def typing():
    open_book(); back(); tap(" Nová"); time.sleep(1); xy(300, 400); time.sleep(1)
    sh("shell input text '[]%smlieko'"); sh("shell input keyevent 66"); sh("shell input text 'chlieb'"); sh("shell input keyevent 66"); sh("shell input keyevent 66"); sh("shell input text '12.5*3='"); sh("shell input keyevent 66"); sh("shell input text '**tucne**%sa%s==zvyraznene=='"); shot("typing"); back(); shot("typed")
    tap("Aa"); shot("aa"); back()
def settings():
    open_book(); back(); time.sleep(1); shot("list2"); tap("Nastavenia"); shot("settings")
    for g in ("Vzhľad", "Nové poznámky", "Perá a guma", "Písanie a rukopis", "Súkromie a zámok", "Záloha a kôš", "Pomoc a o aplikácii"): tap(g); shot("set-" + str(n)); back()
def wide():
    open_book(); back(); tap("Nastavenia")
    sh("shell wm size 2184x1968"); sh("shell wm density 380"); sh("shell settings put system accelerometer_rotation 0"); time.sleep(3); shot("wide-settings"); tap("Tmavá"); shot("wide-dark")
    back(); shot("wide-list")
    l = [b for t, b in nodes() if t == "Denný plán"]
    if l: xy((l[0][0] + l[0][2]) // 2, l[0][1] - 100)
    time.sleep(1); shot("wide-book"); tap("Kresliť"); shot("wide-tray"); tap("Pravítko"); shot("wide-ruler")
    tap("Viac možností"); shot("wide-more"); back()
    back(); tap("Nastavenia"); tap("Vzhľad"); tap("Svetlá"); shot("wide-light"); back()
def lasso():
    open_book(); tap("Kresliť")
    sh("shell uiautomator dump /sdcard/u.xml")
    swipe(900, 1470, 200, 1470); shot("tools-scrolled")
    y = 1478
    xy(700, y); shot("tool-a"); path([(150, 580), (560, 580), (560, 860), (150, 860), (150, 590)]); shot("lasso")
    xy(790, y); shot("tool-b"); path([(200, 400), (600, 400)]); shot("tape")
def open_book():
    sh(f"shell am force-stop {APP}"); start(); xy(500, 700); time.sleep(2)
for f in (cover_size, templates, drawing, lasso, tools, typing, settings, wide): log.write(f.__name__ + "\n"); step(f)
open("shots/crash.txt", "w").write(sh("logcat -d -b crash")[-20000:])
