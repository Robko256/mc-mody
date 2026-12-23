# Míľnik C4: ľudia a rodiny

Vetva `claude/project-thread-xzdv5o`, 23. 12. 2026. Základ: poradie míľnikov v [13](13-koncept-celeho-modu.md) a pokyn zakladateľa z 23. 12. dorobiť rozrobené mody bez čakania na schválenie. Čísla nižšie zvolil Claude (predpoklady), nie sú schválené.

## Ako to funguje
- **Čas:** jeden herný deň je pre ľudí pol roka. Dieťa narodené dnes je dospelé po 32 dňoch.
- **Rodiny:** dospelí tvoria páry, majú svadbu a najviac 4 deti. Rodina býva spolu, ak je dosť postelí. Siroty si adoptujú páry, najprv tie s najmenej deťmi. Zakladatelia osady sú manželia. Pár môže byť z ľubovoľných dvoch dospelých.
- **Deti:** od 6 do 16 rokov chodia do školy. Dospelý si odnesie časť remesla rodiča a zručnosť zo školy.
- **Staroba:** od 62 rokov už radnica nenasadí človeka do práce; starší pracujú na 70 % a sedávajú na lavičkách. Od 60 rokov môžu zomrieť, polovica pri bežnom zdraví sa dožije asi 74 rokov (výpočet zo vzorca). Úmrtia sa dajú vypnúť v nastaveniach (`death`).
- **Spokojnosť v %:** jedlo, bývanie, práca, rodina, smútok, škola, cintorín, osvetlené ulice, námestie. Každý dôvod je v obrazovke Rodina a nálada. Spokojný pracuje o 10 % viac, nespokojný o 10 % menej. Pod 25 % päť dní za sebou odíde.
- **Zdravie:** chorý nepracuje. V ošetrovni sa uzdraví rýchlejšie.
- **Udalosti:** svadba na námestí, rozlúčka na dvore cintorína, zoznam udalostí na radnici, mená zosnulých na pamätnej stene.

## Budovy
Škola (jeden učiteľ na 14 žiakov), ošetrovňa (jeden liečiteľ na 6 ľudí) a cintorín, každá v 7 štýloch miest, spolu 91 plánov. Pre Hlavné mesto vlastné návrhy, ostatné sú upravené plány MineColonies (GPL-3.0, pozri `tools/art/civ/README.md`). Námorné mesto má cintorín z iného balíka, lebo pôvodný bol loď.

## Vzhľad ľudí
Pleť, tvár, vlasy, brada, šedivenie a odev podľa práce sa skladajú z vrstiev (`core/Look`, `tools/art/civ/postavy.py`). Vzhľad nemá vplyv na schopnosti. Deti sú menšie a rastú.

## Technika
- `core/People` je čistý denný výpočet bez sveta, `world/FamilyService` ho spúšťa v dennej dávke a riadi zhromaždenia. Staré svety sa načítajú, chýbajúce údaje dostanú predvolené hodnoty.
- `palac.py` pridal 1 714 tvarov na koniec stavebnej sady Economy.

## Overené
JUnit vrátane simulácie 80 rokov na 12 seedoch (osada nevymrela ani nepretiekla: 20 až 119 ľudí), GameTesty Civilization 99/99, snímky z hry. Záťaž v cloude, 1000 obyvateľov: sekunda osady priemer 0,13 až 0,25 ms, denná dávka 8,5 ms, prehľad 2,4 ms a 159 kB.

## Neoverené
FPS a pamäť na MacBooku, viac hráčov, obyčajný svet s kopcami, ručné hranie.

## Neskôr
Univerzita a vyššie vzdelanie, dedičstvo a peniaze rodín (C6), zákony a kriminalita (C7).
