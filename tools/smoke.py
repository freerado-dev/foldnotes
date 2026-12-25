"""Drives the app over adb and takes screenshots. Every step is best effort; crashes end up in crash.txt."""
import html, os, re, subprocess, sys, time, traceback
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
    return [(html.unescape(m[0] or m[1]), [int(v) for v in re.findall(r"\d+", m[2])]) for m in re.findall(r'text="([^"]*)"[^>]*?content-desc="([^"]*)"[^>]*?bounds="([^"]*)"', x)]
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
def single():
    open_book()
    # One page: hold the leaf half way.
    sh('shell "input motionevent DOWN 800 900"'); [sh(f"shell input motionevent MOVE {x} 900") for x in range(760, 380, -40)]; shot("leaf-single"); sh("shell input motionevent UP 400 900"); time.sleep(2); shot("leaf-single-done"); open_book()
def edge(label, hold=False):
    l = [b for t, b in nodes() if t == label]; log.write(f"tab {label} {l}\n")
    if l: y = (l[0][1] + l[0][3]) // 2; swipe(30, y, 30, y, 900 if hold else 60); time.sleep(2)
def marks():
    open_book(); shot("mark-none"); tap("Pridať záložku"); shot("mark-on"); time.sleep(3)
    l = [b for t, b in nodes() if t == "Záložka strany"]
    if l: x = (l[0][0] + l[0][2]) // 2; y = (l[0][1] + l[0][3]) // 2; swipe(x, y, x, y, 900); time.sleep(1); shot("mark-dialog")
    sh("shell input text Praca"); time.sleep(1); shot("mark-name"); tap("Uložiť"); shot("mark-named")
    tap("Predošlá strana"); time.sleep(2); tap("Pridať záložku"); time.sleep(3); shot("mark-two"); edge("Záložka Praca"); shot("mark-jump")
    edge("Záložka Praca", True); shot("mark-names"); tap("Vitaj vo FoldNotes!", True); time.sleep(2); shot("mark-names-jump")
    tap("Pridať a ďalšie možnosti"); tap("Záložka"); shot("mark-from-plus"); back()
    tap("Všetky poznámky"); time.sleep(1); shot("mark-list"); tap("Záložky"); shot("mark-shelf"); tap("Všetky"); xy(700, 700); time.sleep(1); tap("Všetky poznámky")
def tray():
    open_book(); tap("Kresliť"); shot("tray-open"); tap("Kresliť"); shot("tray-tapped"); tap("Kresliť"); shot("tray-again")
    path([(300, 900), (420, 800), (560, 900), (700, 800)]); shot("tray-drawn"); path([(40, 120), (40, 300), (300, 330)]); shot("tray-ribbon")
    path([(25, 500), (25, 900), (250, 1000)]); path([(300, 1600), (500, 1500), (700, 1600)]); shot("tray-bottom")
    tap("Kresliť"); tap("Schovať perá"); shot("tray-handle"); [tap("Späť") for _ in range(4)]; shot("tray-undone"); tap("Písať klávesnicou"); back()
def templates():
    tap("Nová zo šablóny"); shot("templates"); tap("Plánovanie"); shot("templates-plan"); tap("Denný plán"); shot("daily")
def drawing():
    tap("Kresliť"); shot("tray"); W = 1080
    path([(200, 500), (300, 505), (420, 498), (560, 503), (700, 500)], 1.2)
    r = [(200, 620), (330, 615), (470, 622), (480, 700), (476, 800), (350, 806), (205, 800), (200, 700), (203, 628)]
    path(r, 1.2); shot("shapes")
    tap("Pridať a ďalšie možnosti"); shot("more"); back()
def tools():
    open_book()
    tap("Pridať a ďalšie možnosti"); tap("Lístok"); time.sleep(1); shot("sticky")
    tap("Pridať a ďalšie možnosti"); tap("Nálepka"); shot("stickers"); tap("🔥"); shot("sticker-placed"); xy(560, 1290); shot("sticker-picked")
    tap("Pridať a ďalšie možnosti"); tap("Nahrať zvuk"); time.sleep(2); tap("Kresliť"); path([(200, 950), (300, 900), (400, 960), (500, 900)]); shot("recording"); tap("Zastaviť nahrávanie"); time.sleep(1)
    tap("Pridať a ďalšie možnosti"); tap("Prehrať zvuk"); shot("player"); tap("Zavrieť prehrávač")
def typing():
    open_book(); back(); tap(" Nová"); time.sleep(1); xy(300, 400); time.sleep(1)
    sh("shell input text '[]'"); sh("shell input text '%s'"); sh("shell input text 'mlieko'"); sh("shell input keyevent 66"); sh("shell input text 'chlieb'"); sh("shell input keyevent 66"); time.sleep(1); sh("shell input keyevent 66"); time.sleep(1); sh("shell input text '12.5*3='"); sh("shell input keyevent 66"); sh("shell input text '**tucne**%sa%s==zvyraznene=='"); shot("typing"); back(); shot("typed")
    tap("Aa"); shot("aa"); back()
def settings():
    open_book(); back(); time.sleep(1); shot("list2"); tap("Nastavenia"); shot("settings")
    for g in ("Google Disk", "Obálka a otvorenie", "Gestá", "Zvuk", "Súkromie a zámok"): tap(g); shot("set-" + str(n)); back()
    swipe(500, 1300, 500, 300); tap("Pomoc a o aplikácii"); shot("help"); back()
def drive():
    sh("shell wm size 1080x1728"); sh("shell wm density 420"); time.sleep(2); open_book(); back(); tap("Nastavenia"); tap("Google Disk"); shot("drive"); tap("Pripojiť Google Disk"); time.sleep(4); shot("drive-account"); back(); time.sleep(1); shot("drive-cancelled")
def wide():
    open_book(); back(); tap("Nastavenia")
    sh("shell wm size 2184x1968"); sh("shell wm density 380"); sh("shell settings put system accelerometer_rotation 0"); time.sleep(3); shot("wide-settings"); tap("Tmavá"); shot("wide-dark")
    back(); shot("wide-list")
    l = [b for t, b in nodes() if t == "Denný plán"]
    if l: xy((l[0][0] + l[0][2]) // 2, l[0][1] - 100)
    time.sleep(1); shot("wide-book"); tap("Kresliť"); shot("wide-tray"); tap("Pravítko"); shot("wide-ruler")
    tap("Pridať a ďalšie možnosti"); shot("wide-more"); back()
    back(); tap("Nastavenia"); tap("Vzhľad"); tap("Svetlá"); shot("wide-light"); back()
def lasso():
    open_book(); tap("Kresliť"); swipe(900, 1470, 200, 1470); y = 1478
    xy(795, y); path([(150, 580), (560, 580), (560, 860), (150, 860), (150, 590)]); shot("lasso")
    swipe(330, 700, 330, 1000); shot("lasso-moved"); tap("Duplikovať"); shot("lasso-dup")
    xy(893, y); path([(200, 420), (600, 425)]); shot("tape"); tap("Písať klávesnicou"); xy(400, 422); shot("tape-open")
def hold():
    sh("shell settings put system font_scale 1.3"); time.sleep(3); open_book(); shot("big-font"); tap("Kresliť")
    path([(200, 850), (420, 850), (420, 1000), (200, 1000), (200, 855)], 1.2); shot("hold-before")
    sh('shell "input motionevent DOWN 300 850; sleep 0.8; ' + "".join(f"input motionevent MOVE {300+20*i} {850+4*i}; " for i in range(1, 9)) + 'input motionevent UP 460 882"'); shot("hold-pen")
    tap("Písať klávesnicou"); sh('shell "input motionevent DOWN 460 900; sleep 0.8; ' + "".join(f"input motionevent MOVE {460-15*i} {900-20*i}; " for i in range(1, 9)) + 'input motionevent UP 340 740"'); shot("hold-text")
def hand():
    open_book(); back(); tap(" Nová"); tap("Písať rukou (prevedie sa na text)"); time.sleep(25); shot("hand-ready")
    def l(x, y): path([(x, y), (x, y + 130)])
    def o(x, y): path([(x + 40, y), (x, y + 30), (x + 10, y + 70), (x + 50, y + 80), (x + 75, y + 40), (x + 40, y)])
    l(150, 500); o(200, 545); time.sleep(3.5); shot("hand-1"); l(330, 520); time.sleep(3.5); shot("hand-2"); o(380, 580); time.sleep(3.5); shot("hand-3")
    l(150, 760); time.sleep(3.5); shot("hand-4"); xy(700, 1200); time.sleep(3); shot("hand-dot"); sh("shell settings put system font_scale 1.0"); time.sleep(2)
def two(dx, pinch=False):
    """Real two-finger swipe through the touch driver; coordinates are 0..32767."""
    dev, d = None, None
    for l in sh("shell getevent -pl").splitlines():
        if "/dev/input" in l: dev = l.split()[-1]
        if '"virtio_input_multi_touch_1"' in l: d = dev
    log.write(f"touch device {d}\n")
    e = []
    def ev(t, c, v): e.append(f"sendevent {d} {t} {c} {v}")
    x = 16000 - dx // 2
    for i in (0, 1): ev(3, 47, i); ev(3, 57, 50 + i); ev(3, 53, 8000 + 16000 * i if pinch else x); ev(3, 54, 16400 if pinch else 9000 + 5000 * i); ev(3, 58, 60)
    ev(1, 330, 1); ev(0, 0, 0)
    for q in range(1, 13):
        for i in (0, 1): ev(3, 47, i); ev(3, 53, x + dx * q // 12) if not pinch else ev(3, 53, 8000 + 16000 * i + (1 - 2 * i) * 6000 * q // 12)
        ev(0, 0, 0)
    for i in (0, 1): ev(3, 47, i); ev(3, 57, 4294967295)
    ev(1, 330, 0); ev(0, 0, 0)
    open("/tmp/g.sh", "w").write("\n".join(e)); sh("push /tmp/g.sh /data/local/tmp/g.sh"); log.write(sh("shell 'sh /data/local/tmp/g.sh 2>&1 | head -3'")); time.sleep(0.3)
def undo():
    log.write(sh("root")); time.sleep(3); open_book(); back(); tap(" Nová"); tap("Kresliť")
    path([(200, 400), (500, 400)], 1.2); path([(200, 550), (420, 550), (420, 700), (200, 700), (200, 555)], 1.2); path([(550, 550), (750, 650)], 1.2); shot("undo-3")
    two(-12000); shot("undo-2"); two(-12000); shot("undo-1"); two(12000); shot("redo-2")
    tap("Písať klávesnicou"); shot("side-redo"); tap("Dopredu"); shot("redo-3")
    xy(300, 1050); sh("shell input text 'ahoj'"); back(); tap("Vybrať zakrúžkovaním"); shot("lasso-hint")
    path([(130, 330), (800, 330), (800, 1130), (130, 1130), (130, 340)]); shot("lasso-many"); swipe(300, 620, 420, 560); shot("lasso-many-moved")
def leaf():
    sh("root"); time.sleep(3); sh("shell wm size 1600x1200"); sh("shell wm density 280"); time.sleep(3); open_book(); xy(1100, 700); time.sleep(1)
    if not any(t == "Vybrať zakrúžkovaním" for t, _ in nodes()): open_book()
    back(); 
    if not any(t == "Vybrať zakrúžkovaním" for t, _ in nodes()): open_book()
    xy(230, 145); sh("shell input text abc"); shot("wide-type-left"); back(); xy(1000, 150); sh("shell input text xyz"); shot("wide-type-right"); back()
    tap("Pridať a ďalšie možnosti"); tap("Nová strana", True); time.sleep(1.5)
    shot("wide-leaf-0"); swipe(300, 260, 600, 270, 200); time.sleep(1.5); shot("wide-leaf-back"); swipe(500, 230, 200, 235, 200); time.sleep(1.5); shot("wide-leaf-fwd")
    tap("Kresliť"); swipe(20, 400, 320, 410, 200); time.sleep(1.5); shot("wide-leaf-pen"); tap("Vybrať zakrúžkovaním"); time.sleep(3); shot("wide-lasso-clean")
    swipe(1570, 300, 1250, 300, 200); time.sleep(1.5); shot("wide-leaf-lasso")
    two(0, True); time.sleep(2); shot("wide-pages"); tap("1.  Vitaj*"); shot("wide-picked")
def follow():
    sh("shell settings put global hide_error_dialogs 1"); sh("shell am force-stop com.google.android.apps.nexuslauncher"); time.sleep(60); start(); time.sleep(6); shot("wide-start"); xy(1200, 700); time.sleep(8); shot("wide-open")
    def m(k, x): sh(f"shell input motionevent {k} {int(x*1.6)} 900")
    def go(a, b):
        d = 1 if b > a else -1
        for x in range(a, b + d, d * 60): m("MOVE", x)
    def where(): time.sleep(5); return [t.replace("\n", " ") for t, _ in nodes() if "/" in t]
    tap("Pridať záložku"); tap("Pridať záložku"); time.sleep(4); shot("wide-marks")
    edge("Záložka Sobota doma", True); shot("wide-mark-names"); xy(1200, 700); time.sleep(3)
    tap("Kresliť"); shot("wide-tray-open"); path([(400, 900), (600, 800), (800, 900)]); time.sleep(2); shot("wide-tray-drawn"); tap("Späť"); tap("Písať klávesnicou")
    tap("Nastavenia"); shot("wide-set"); back(); shot("wide-set-back"); tap("Pridať a ďalšie možnosti"); shot("wide-plus"); back()
    m("DOWN", 1200); last = 1180
    for x in (1000, 800, 600, 450, 380, 320, 260, 200): go(last, x); last = x; time.sleep(3); shot(f"wide-at-{x}"); log.write(f"{x} {sh('get-state').strip()}\n"); log.flush()
    m("UP", 200); time.sleep(6); log.write("released " + sh("get-state")); shot("wide-released")
    m("DOWN", 1200); go(1180, 300); time.sleep(1); m("UP", 300); time.sleep(1.5); log.write("after turn " + str([t for t, _ in nodes() if "/" in t]) + "\n"); shot("wide-turned")
    m("DOWN", 300); go(320, 800); shot("wide-prev-mid"); go(800, 1400); time.sleep(1); m("UP", 1400); time.sleep(6); shot("wide-prev-done")
    swipe(1900, 900, 1400, 900, 120); time.sleep(6); shot("wide-flick"); swipe(500, 900, 1000, 900, 120); swipe(500, 900, 1000, 900, 120); time.sleep(6); shot("wide-flick-back")
    m("DOWN", 1200); go(1180, 700); shot("wide-hold-mid"); time.sleep(3); shot("wide-hold-still"); go(700, 1100); shot("wide-hold-back"); m("UP", 1100); time.sleep(6); shot("wide-back-original"); log.write(f"let back: {where()}\n")
def overview():
    sh("root"); time.sleep(3); open_book(); two(0, True); time.sleep(2); shot("mark-overview"); back()
def pdf():
    objs = [b"<</Type/Catalog/Pages 2 0 R>>", b"<</Type/Pages/Kids[3 0 R 5 0 R]/Count 2>>"]
    for i in (1, 2):
        c = b"BT /F1 40 Tf 80 700 Td (PDF strana %d) Tj ET" % i
        objs += [b"<</Type/Page/Parent 2 0 R/MediaBox[0 0 595 842]/Contents %d 0 R/Resources<</Font<</F1<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>>>>>>>" % (2 * i + 2), b"<</Length %d>>stream\n" % len(c) + c + b"\nendstream"]
    out = b"%PDF-1.4\n"; off = []
    for i, o in enumerate(objs): off.append(len(out)); out += b"%d 0 obj" % (i + 1) + o + b"endobj\n"
    x = len(out); out += b"xref\n0 %d\n0000000000 65535 f \n" % (len(objs) + 1) + b"".join(b"%010d 00000 n \n" % o for o in off) + b"trailer<</Size %d/Root 1 0 R>>startxref\n%d\n%%%%EOF" % (len(objs) + 1, x)
    open("/tmp/skuska.pdf", "wb").write(out)
    sh("push /tmp/skuska.pdf /sdcard/Download/skuska.pdf"); sh("shell content call --method scan_volume --uri content://media --arg external_primary"); time.sleep(3)
    q = sh("shell content query --uri content://media/external/file --projection _id:_display_name"); m = [l for l in q.splitlines() if "skuska.pdf" in l]
    log.write(f"pdf row {m}\n"); i = re.search(r"_id=(\d+)", m[0])[1]
    log.write(sh(f"shell am start -a android.intent.action.VIEW -d content://media/external/file/{i} -t application/pdf --grant-read-uri-permission -n {APP}/.MainActivity")); time.sleep(4); shot("pdf-open")
    tap("Kresliť"); path([(200, 300), (600, 320)]); back(); shot("pdf-list")
def share():
    open_book(); tap("Pridať a ďalšie možnosti"); sh("shell input swipe 500 1400 500 500 300"); time.sleep(1); tap("Poslať PDF"); time.sleep(3); shot("share-pdf"); back(); back()
    open_book(); back(); tap("Nastavenia"); swipe(500, 1300, 500, 300); tap("Záloha a kôš"); tap("Zálohovať"); time.sleep(2); shot("backup"); tap("SAVE") or tap("Save"); time.sleep(3); shot("backup-done")
def spread():
    sh("shell wm size 2400x1800"); sh("shell wm density 420"); sh("shell settings put system user_rotation 0"); time.sleep(3)
    open_book(); xy(700, 700); time.sleep(1); shot("wide-spread"); tap("Predošlá strana"); time.sleep(2); shot("wide-spread-prev"); tap("Kresliť"); shot("wide-spread-tray")
def open_book():
    sh(f"shell am force-stop {APP}"); start(); xy(500, 700); time.sleep(2)
def spread_lasso():
    tap("Vybrať zakrúžkovaním"); path([(1290, 170), (1980, 170), (1980, 860), (1290, 860), (1290, 185)]); shot("wide-lasso"); swipe(1500, 700, 1600, 1000); shot("wide-lasso-moved")
PHONE = (drive, cover_size, marks, tray, templates, drawing, hold, tools, hand, typing, single, overview, settings, pdf, share, wide, spread, spread_lasso, undo, leaf)
for f in ((follow,) if sys.argv[1:] == ["tablet"] else PHONE): log.write(f.__name__ + "\n"); step(f)
log.write("devices: " + sh("devices") + sh("shell dumpsys activity processes | grep -i -m3 foldnotes"))
open("shots/crash.txt", "w").write(sh("logcat -d -b crash")[-20000:])
