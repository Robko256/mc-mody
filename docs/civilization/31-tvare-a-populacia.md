# Tváre a rozmanitá populácia (25. 12. 2026)

## Dohodnuté
- Šimon (25. 12., 23:30): „tie nosy zmeň aj v Civilization a urob rozmanitejší svet a populáciu hlavne. Teploši a také veci.“

## Čo je v hre
- **Tvár bez nosa z kocky**: z tváre nič netrčí, nos je jemný tieň. Platí pre každého človeka REALMS (obyvatelia, úradníci, návštevníci, mešťania pri krypte, tanečníci).
- **Rôzni ľudia**: 3 nosy, 4 tvary úst, 3 obočia, pehy, jazvy, okuliare (starí ľudia častejšie), vitiligo, vlastný odtieň vlasov a dva nové účesy (husté kučery s objemom; zviazané dozadu u mužov, na krátko u žien). Štvrtina žien nosí nohavice.
- **Mená z ďalekých krajov**: 24 krstných mien a 12 priezvisk navyše; tieto priezviská majú jeden tvar pre mužov aj ženy.
- **Láska**: koho má človek rád, je dané jemu, nie nastavením (80 % opačné pohlavie, 12 % rovnaké, 8 % obe). Páry rovnakého pohlavia majú svadbu, spoločné meno, domov a prijmú deti ako každá iná rodina. Do osady prichádzajú aj hotové rodiny. Na karte človeka v časti Rodina je riadok „Srdce patrí“.
- **Večerná prechádzka**: každý druhý pár si po práci stane k lavičke alebo lampe, pozerá na seba a občas sa zjaví srdce.
- Vzhľad ani láska nemajú vplyv na prácu, spokojnosť ani čísla.

## Technika
- Tvár sa odvodzuje zo vzhľadu (`Look.nose/mouth/brow/freckles/glasses`), nič sa neukladá: staré svety majú tých istých ľudí s novou tvárou.
- Vrstvy kreslí `tools/art/civ/postavy.py`, model `PersonModel`, tanečníka `tools/art/civ/tanec.py`.
- Snímky `REVIEW_SCENE=tvare`.

## Predpoklady (moje)
- Bez vlajok, bez zvláštneho odevu a bez stereotypov: sú to bežní susedia.
- Podiely 80/12/8 sú moje a dajú sa zmeniť na jednom mieste (`People.likes`).
