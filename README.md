# FoldNotes

Zápisník na poznámky pre **Samsung Galaxy Z Fold 8** v štýle TypeDraw – píšeš klávesnicou kamkoľvek na stranu
alebo kreslíš prstom (Fold 8 nepodporuje S Pen; kapacitné perá fungujú).

- **Zložený** (vonkajší displej 10:16): jedna strana zápisníka.
- **Rozložený** (vnútorný displej 4:3 na šírku): dvojstrana ako otvorená kniha, strany sa otáčajú cez chrbát.
- Obálka s gumičkou a menom, „Pri otvorení knihy…“ (pokračovať / posledná / najbližšia / všetky / nová).
- **Rukopis → text**: píšeš prstom a po krátkej pauze sa slovo prevedie na text vo zvolenom písme
  (Google ML Kit, slovenský model sa stiahne raz, potom funguje offline).
- Realistické listovanie: najprv sa zdvihne spodný roh, list sa ohne pozdĺž pohyblivého záhybu;
  roh sa dá chytiť a ťahať prstom.
- Strany bez okrajov cez celý displej. Dva prsty od seba = celá obrazovka, znova = zoom;
  dva prsty k sebe = späť / ponuka.
- Perá: plniace pero, ceruzka, linker, fixka, zvýrazňovač, pastelka, guma; 16 atramentov, hrúbka, späť/znova.
- 12 ručne písaných fontov so slovenskou diakritikou + **vlastné písmo**: obkreslíš a–z, A–Z, číslice a diakritické
  znamienka a apka z nich vygeneruje skutočný TTF font (á, ľ, č, ô… poskladá sama).
- Papier: linajky, štvorčeky, bodky, čistý; farba strany; veľkosť a farba písma.
- Všetko je uložené len v telefóne (`files/notes/*.json`).

Build: GitHub Actions → release `latest` → `FoldNotes.apk`.
Písma: Google Fonts, SIL Open Font License (`licenses/`).
