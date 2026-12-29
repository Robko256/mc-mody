---
name: realms-ux
description: Návrh, tvorba a kontrola herných rozhraní REALMS (obrazovky, karty, grafy, HUD, koleso, nápovedy). Použi pri každom Screen/Menu, výpise, konfigurátore, cenníku, evidencii a pri každom „je to neprehľadné“.
---

# REALMS – rozhrania a UX

Vzhľad je pevný: **Čistá tma**, `docs/economy/28-ui-system.md`. Tento skill hovorí, čo na obrazovku patrí a ako ju overiť.

## Pred kreslením
1. Patrí to vôbec do okna? Poradie: vec alebo človek vo svete → krátky nápis na obrazovke → karta → okno. Okno je posledná možnosť.
2. Napíš jednu otázku hráča, na ktorú okno odpovedá („Zarábam?“), a jednu hlavnú akciu. Dve otázky = dve stránky.
3. Určité poradie: odpoveď (veľké číslo alebo veta) → prečo → akcia → detail na požiadanie.

## Obsah
- Nie Excel: karta = 3–5 čísel, malý graf, jedna veta „Prečo?“. Hráč nič neúčtuje, hra počíta a vysvetľuje. Číslo má popis a smer (▲▼).
- Akcia = sloveso a následok („Vložiť 50 €“). Nedostupná akcia ostáva viditeľná a povie, čo chýba.
- Nevratné potvrď, vratné nepotvrdzuj, radšej ponúkni späť. Chyba = veta s riešením.
- Bežný úkon do 3 klikov od klávesu B alebo od bloku. Voľby viditeľné naraz, žiadne šípky ◀ ▶.
- Percentá, nie zlomky. Ľudské slová, nie názvy z kódu ani finančný žargón bez vysvetlenia.
- Farba nie je jediný nosič významu. Zelenú zakladateľ nechce.
- Odozva na klik hneď (stlačenie, zvuk); kým odpovie server, je vidno, že sa čaká. Po akcii ostane hráč na mieste a vidí, čo sa zmenilo.

## Technika
- Dedí z rámca `economy/.../client/ui/` (`FramedScreen`, `Ui`, `UiButton`, `Skin`); koleso z `ui/Wheel`. Žiadne vlastné pozadie, tlačidlo ani písmo. Chýbajúci prvok pridaj do rámca, nie do obrazovky; cudzia knižnica ho nenahrádza (`docs/dev/kniznice.md`).
- Dáta zo servera cez payloady alebo `DataSlot`, klient nič nerozhoduje. Preklady `sk_sk` a `en_us` vždy oba.
- Grafy najviac asi 30 bodov, jednoduché čiary alebo stĺpce.
- Rozmery z `width` a `height`: pri 1280 × 720 a mierke 3 má obrazovka len 427 × 240 bodov.
- Nová stránka = dlaždica v hlavnom menu (`HubPages`) a krok v sprievodcovi.

## Overenie
1. `REVIEW_SCENE=… tools/review/capture.sh` v mierke 2 a 3 a `REVIEW_SIZE=1152x720`; v logu grep „skrátený text“.
2. Snímku pozri 3 sekundy: vieš povedať odpoveď a hlavnú akciu? Ak nie, uber prvky, nezmenšuj písmo.
3. Prejdi úkon myšou cez `tools/review/play.sh` a spočítaj kliky. Skús prázdny stav, veľké čísla (1 250 000 €), dlhé mená a Escape uprostred.
