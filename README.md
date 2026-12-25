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
- Poznámky sú v telefóne (`files/notes/*.json`) a voliteľne na Google Disku.

## Google Disk
Kód je v `sync/`. `SyncEngine` a `DriveCloud` nemajú nič z Androidu, aby sa dali použiť aj v Mac apke.
Priečinok `FoldNotes` má podpriečinky `Poznámky` (jeden JSON na poznámku) a `Obrázky a zvuk`. Právo je len `drive.file`.
Natrvalo vymazaná poznámka ostáva na Disku ako malý súbor s `appProperties.deleted=1`; chýbajúci súbor sa nikdy neberie ako vymazanie.

Raz treba v Google Cloud: projekt, zapnuté Google Drive API, súhlasová obrazovka (External, In production) a OAuth klient typu Android:
balík `com.foldnotes.app`, SHA-1 `B4:88:19:26:0E:B0:8A:6D:7E:2B:4E:33:17:5D:3F:E0:DC:F3:46:D6`.
Mac apka potrebuje klienta v tom istom projekte, inak súbory neuvidí.

Build: GitHub Actions → release `latest` → `FoldNotes.apk`.
Písma: Google Fonts, SIL Open Font License (`licenses/`).

Kontrola: push do vetvy `v*` spustí apku v emulátore (`tools/smoke.py`) a uloží snímky do vetvy `shots`.

## Mac
Priečinok `mac/` (Compose Desktop, čip Apple). Obrazovky, model aj synchronizácia sa berú priamo z `app/src/main/kotlin`; čo je na Macu inak, je v `mac/changes.txt`
a náhrady tried Androidu sú v `mac/src/main/kotlin/android` a `androidx`. Keď zmena v telefónnej apke nesedí s `changes.txt`, build Macu to ohlási.
Push do `main` postaví release `mac-latest`. Inštalácia aj aktualizácia v Termináli:

    curl -fsSL https://raw.githubusercontent.com/freerado-dev/foldnotes/main/mac/install.sh | bash
