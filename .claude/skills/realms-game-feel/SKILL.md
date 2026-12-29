---
name: realms-game-feel
description: Pocit z ovládania v REALMS – odozva na vstup, úder, dopad, kamera, zvuk, tempo. Použi pri každej moci, zbrani, pohybe postavy, zásahu a interakcii s blokom alebo človekom.
---

# REALMS – pocit z hrania

Rieši **kedy a ako silno** hra odpovie. Ako sa telo hýbe: `realms-animation-direction`. Technika gest a efektov: `realms-pohyb`.

## Časovanie (1 tik = 50 ms; východiskové hodnoty, dolaď hraním)
| Udalosť | Cieľ |
|---|---|
| Stlačenie → prvá odozva na klientovi (póza, zvuk, HUD) | do 2 tikov, nečaká na server |
| Ľahký úder: stlačenie → zásah | 3–5 tikov |
| Ťažký úder alebo veľká moc | 8–14 tikov, príprava viditeľná aj pre cieľ |
| Zásah: obraz, zvuk, odhodenie | v tom istom tiku |
| Návrat k ovládaniu po údere | ľahký do 6, ťažký do 14 tikov |
| Vstup tesne pred koncom úkonu | zapamätať 3–4 tiky a vykonať |

Server rozhoduje o výsledku; klient hneď ukáže len začiatok gesta. Keď server moc odmietne, gesto sa preruší a hráč dostane dôvod.

## Štyri vrstvy každého zásahu
1. **Útočník:** príprava, švih, dotiahnutie.
2. **Cieľ:** trhnutie alebo odhodenie v smere rany, nie len červené bliknutie.
3. **Svet:** stopa, prach alebo rozbitie primerané sile. V Elite cez `Arcana`/`Act` a `Ruins.smash`, nie častice.
4. **Zmysly:** zvuk s jasným nábehom, pri ťažkých úderoch krátky pohyb kamery (najviac 2–3°, do 6 tikov, vypínateľný).

Sila sa stupňuje: bežný úder nesmie mať odozvu veľkej moci, inak veľká nič neznamená.

## Pohyb postavy
- Rozbeh a zastavenie majú krivku, ale zmena smeru poslúchne do 2 tikov.
- Moc nesmie zobrať ovládanie dlhšie než 14 tikov, okrem premeny. Hráč sa má vedieť hýbať alebo úkon zrušiť.
- Kláves robí v rovnakom stave vždy to isté. Držanie a krátke stlačenie sa líšia viditeľne už počas držania.

## Kontrola
`tools/review/play.sh film 2 <meno> -- mine 0.1` a prehľad snímok. Časy over v kóde (počet tikov), nie podľa oka: cloud vykresľuje pomaly.
- [ ] Dá sa z jednej snímky určiť, či rana zasiahla?
- [ ] Je rozdiel medzi zásahom, minutím a odmietnutím vidno aj počuť?
- [ ] Ostane úkon príjemný pri desiatom opakovaní (dĺžka, hlasitosť, blikanie)?
- [ ] Funguje v prvej aj tretej osobe a na obyčajnom tvorovi?
