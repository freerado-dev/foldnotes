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
  dva prsty k sebe = späť / prehľad strán.
- Perá: plniace pero, ceruzka, linker, štetec, fixka, zvýrazňovač, pastelka, guma; 16 atramentov, hrúbka, späť/znova.
- 12 ručne písaných fontov so slovenskou diakritikou + **vlastné písmo**: obkreslíš a–z, A–Z, číslice a diakritické
  znamienka a apka z nich vygeneruje skutočný TTF font (á, ľ, č, ô… poskladá sama).
- Podržanie prsta na kresbe, obrázku alebo texte ho chytí a dá sa presunúť.
- List sa pri potiahnutí do strany drží prsta a dá sa pustiť späť (pri kreslení od okraja), dva prsty k sebe otvoria prehľad strán.
- Laso priamo na bočnej lište; dva prsty doľava = krok späť, doprava = krok dopredu.
- „+“ otvára všetko: novú stranu, vkladanie, možnosti strany a zdieľanie; nastavenia sú navrchu lišty.
- Záložky: stužka v okraji strany, farebné prúžky na skok a zoznam v prehľade strán.
- 48 šablón strán v 6 skupinách (plánovače s dátumom, Cornell, rozvrh, rozpočet, noty…), farby strán vrátane tmavých.
- Laso, páska na zakrývanie, laser, pravítko, štetec, presná guma, vyrovnanie tvarov podržaním, obľúbené perá.
- Fotky, lístky, nálepky, diktovanie, otvorenie a písanie do PDF, poslanie ako PDF / obrázok / text.
- Nahrávanie zvuku; pri prehrávaní sa kresba objavuje tak, ako vznikala.
- Priečinky, štítky, obľúbené, hľadanie aj v kresbe, kôš, pripomienky, zámok, kartičky, záloha do ZIP.
- Nastavenia v 10 podzložkách, tmavý režim.
- Všetko je uložené len v telefóne (`files/notes/*.json`).

Build: GitHub Actions → release `latest` → `FoldNotes.apk`.
Písma: Google Fonts, SIL Open Font License (`licenses/`).

Kontrola: push do vetvy `v*` spustí apku v emulátore (`tools/smoke.py`) a uloží snímky do vetvy `shots`.
