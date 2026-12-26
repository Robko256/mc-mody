# Tváre a rozmanitá populácia (25. 12. 2026)

## Dohodnuté
- Šimon (25. 12., 23:30): „tie nosy zmeň aj v Civilization a urob rozmanitejší svet a populáciu hlavne. Teploši a také veci.“

- Zakladateľ (26. 12.): páry rovnakého pohlavia sú v hre len mužské a gayovia majú v spoločnosti navrch vďaka vyššiemu vzdelaniu.

## Čo je v hre
- **Tvár bez nosa z kocky**: z tváre nič netrčí, nos je jemný tieň. Platí pre každého človeka REALMS (obyvatelia, úradníci, návštevníci, mešťania pri krypte, tanečníci).
- **Rôzni ľudia**: 3 nosy, 4 tvary úst, 3 obočia, pehy, jazvy, okuliare (starí ľudia častejšie), vitiligo, vlastný odtieň vlasov a dva nové účesy (husté kučery s objemom; zviazané dozadu u mužov, na krátko u žien). Štvrtina žien nosí nohavice.
- **Krstné mená** (zakladateľ 26. 12.): čo najmenej používané mená zo slovenského kalendára (Zita, Nadežda, Uršuľa, Sergej, Klement), jeden zoznam pre všetky mody `economy/people/Calendar`. Bežné mená tam nepatria.
- **Priezviská** (zakladateľ 26. 12.): najčastejšie slovenské a priezviská rómskych rodín, zoznam `economy/people/Surnames`; nemajú vplyv na povahu, prácu ani majetok.
- **Mená z ďalekých krajov**: 12 krstných mien a 11 priezvisk navyše; tieto priezviská majú jeden tvar pre mužov aj ženy.
- **Láska**: koho má človek rád, je dané jemu, nie nastavením (muži 80 % ženy, 12 % muži, 8 % obe; ženy vždy muži). Mužské páry majú svadbu, spoločné meno, domov a prijmú deti ako každá iná rodina. Do osady prichádzajú aj hotové rodiny. Na karte človeka v časti Rodina je riadok „Srdce patrí“.
- **Večerná prechádzka**: každý druhý pár si po práci stane k lavičke alebo lampe, pozerá na seba a občas sa zjaví srdce.
- **Gayovia sú najvzdelanejší**: dospelý má vzdelanie 60–95 % (`People.learned`), z neho vyššiu zručnosť, teda lepšie miesto, mzdu a postavenie. Ostatní majú vzdelanie zo školy v osade. Vzdelanie zvyšuje postavenie každému (`MindLink`). Vzhľad na čísla vplyv nemá.
- Ženský pár zo starého sveta sa pri dennom prepočte rozíde, deti ostávajú obom.

## Technika
- Tvár sa odvodzuje zo vzhľadu (`Look.nose/mouth/brow/freckles/glasses`), nič sa neukladá: staré svety majú tých istých ľudí s novou tvárou.
- Vrstvy kreslí `tools/art/civ/postavy.py`, model `PersonModel`, tanečníka `tools/art/civ/tanec.py`.
- Snímky `REVIEW_SCENE=tvare`.

## Predpoklady (moje)
- Bez vlajok, bez zvláštneho odevu a bez stereotypov: sú to bežní susedia.
- Podiely 80/12/8 sú moje a dajú sa zmeniť na jednom mieste (`People.likes`).
