---
name: realms-rozhrania
description: Tvorba intuitívnych herných rozhraní REALMS (obrazovky, karty, grafy, HUD). Použi pri každom Screen/Menu, výpise, konfigurátore, cenníku alebo evidencii.
---

# REALMS – herné rozhrania

## Princípy
- Nie Excel: karta = 3–5 čísel, malý graf, jedna veta vysvetlenia („Prečo?“). Detail až na požiadanie (rozbaliť, druhá záložka).
- Hráč nič neúčtuje – hra počíta a vysvetľuje (edukácia). Každé číslo má popis a trend (▲▼).
- Stredoveký/renesančný vzhľad: pergamen, drevené rámy, pečate, mosadzné tlačidlá; ikony namiesto textu, kde je to jasné. Jednotný rámec a 9-slice textúry pre všetky moduly.
- Čitateľnosť: vanilla font, kontrast, min. 2 px okraj, žiadne prekrývanie pri GUI scale 2–4 a 16:10 (MacBook).
- Akcia = jasné tlačidlo so slovesom („Vložiť 50 zl.“), potvrdenie pri nevratnej akcii, chyby vysvetlené vetou.

## Technika
- `AbstractContainerMenu` + `Screen` na klientovi; dáta zo servera cez payloady/`DataSlot`, klient nič nepočíta autoritatívne.
- Texty cez `Component.translatable`, preklady `sk_sk` a `en_us` vždy oba.
- Grafy kresli jednoduchými čiarami/stĺpcami v `GuiGraphics`, max ~30 bodov.
- Overenie: screenshot z klienta robí zakladateľ pri teste; v cloude nie je displej (len dedicated/GameTest server).
