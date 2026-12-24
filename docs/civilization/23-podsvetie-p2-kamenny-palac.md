# Podsvetie P2: kamenný palác, tajomstvá a tanec

Vetva `claude/project-thread-xzdv5o`, 24. 12. 2026. Základ: schválený koncept [14](14-podsvetie.md) (§3 až §5) a pokyn zakladateľa dorobiť rozrobené mody. Čísla a podrobnosti nižšie zvolil Claude (predpoklady).

## Ako to funguje
- **Kamenný palác** je jedna budova (pozemok 25 × 28 blokov, dve podlažia, mansarda a pivnica), rovnaká pre všetky zamerania, najviac jedna v osade. Sála s pódiom, bar, salóniky so závesmi, galéria, šatňa, izby, kancelária; dole vínna pivnica, tajný salón za falošnou stenou, skrýša a zadný východ. Patrí osade alebo firme typu **Nevestinec** (živnosť až a.s.).
- **Večer:** dom otvára lampáš, beží od podvečera do polnoci. Hostia platia vstup, nápoje zo skladu osady, stôl v salóniku a prepitné. Prídu obyvatelia osady a hostia z mesta, ktorí na to naozaj majú. Počet závisí od povesti a cien. Večer sa počíta naraz, aj keď hráč nie je v sále.
- **Len dospelí:** v dome nepracuje ani nie je hosťom nikto pod 18 rokov. Kontroluje to server pri prijatí, každé ráno aj pri každom večere.
- **Ľudia:** tanec, spoločnosť, bar, hudba, dvere, kniha. Zručnosti tanec, reč, mlčanlivosť, oddanosť. Kto je v dome pre dlh, má kartu s príbehom. Majiteľ nechá dlh rásť, zastaví ho, nechá odpracovať zo mzdy alebo zmluvu spáli. Vykúpiť človeka smie ktorýkoľvek hráč. Trápenie kazí náladu, ľudia utekajú a svedčia.
- **Tajomstvá** vznikajú len zo skutočných záznamov hry (nesplácaný úver, hroziaci krach, úplatok, dohoda o cene, druhá kasa, ľudia bez mzdy). Stupne klebeta, overené, dôkaz. Dajú sa overiť, predať, použiť na nátlak, dať stráži alebo spáliť. Obeť zaplatí, zjednáva, prizná sa, udá alebo hľadá niečo na teba. Skutočnému hráčovi sa nič nestiahne: dostane list a rozhodne sa sám.
- **Pivnica:** raz za pár dní schôdzka, ak na ňu v hre je dôvod: úplatok, dražba, dohoda o cene, druhá kniha, odkúpenie zmlúv.
- **Zákon** sa prepína v radnici (Prehľad → Mesto → Zákon): povolené, zdanené 20 % z priznanej tržby, zakázané. Pri zákaze alebo útlaku rastie pozornosť; od 85 môže stráž dom na 3 dni zavrieť, dať pokutu a ľudí oslobodiť.
- **Nastavenie servera:** podsvetie plné, bez látok, vypnuté; vydieranie hráčov sa dá vypnúť zvlášť.

## Tanec
Štyri sólové tance, dva párové, úklon, oddych, hudobníci, obsluha a šesť reakcií publika. Pohyby sú vlastné, na doby pesničky (120 za minútu), s ohybnými lakťami, kolenami, pásom a krkom, vlasy a sukňa idú s oneskorením. Prehráva ich GeckoLib 5.5.3 (MIT, pribalený v JAR). Kreslí sa len to, čo má hráč v dohľade.

## Zmeny oproti konceptu
Jedna úroveň paláca namiesto troch. Namiesto „využiť sám“ je „overiť“: obchod na základe tajomstva robí hráč sám. Rokovanie gangov, krádež truhlice, noví NPC majitelia domov, pitie na dlh a pranie peňazí prídu s P3.

## Technika
`core/House`, `core/Secret`, `core/Act`, `world/HouseService`, `net/DenSnapshot`, `client/DenPages`, `client/DancerRenderer`. Tanec: `tools/art/civ/tanec.py` (model, pohyby, rekvizity; `--nahlad` kreslí náhľady). Plán: `tools/art/civ/palac.py`. Snímky: `REVIEW_SCENE=palac` (katalóg), `REVIEW_SCENE=vecer` (sála, tanec, obrazovky), video `tools/review/video.sh`.

## Overené
JUnit, GameTesty Civilization 126 (7 nových `civ_den_*`), Economy 62, Governance 83, 15 snímok a 3 videá z hry. Testy pokrývajú vek (aj podvrhnuté záznamy a záporné pokusy cez sieť), súčet knihy po večeroch, výplatách, výkupe, vydieraní a všetkých rozhodnutiach v pivnici, cudzieho hráča bez prístupu k tajomstvám, zákaz, uloženie. Päť domov a 1000 obyvateľov: celý herný deň asi 15 ms, z toho večery 1,4 ms (cloud).

## Neoverené
FPS s plnou sálou na MacBooku, viac hráčov naraz, ručné hranie, vyváženie príjmov. V plochom svete je pod trávou málo miesta a pivnica sa tam nepostaví celá.
