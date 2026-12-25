---
name: realms-rozhrania
description: Tvorba intuitívnych herných rozhraní REALMS (obrazovky, karty, grafy, HUD). Použi pri každom Screen/Menu, výpise, konfigurátore, cenníku alebo evidencii.
---

# REALMS – herné rozhrania

## Princípy
- Nie Excel: karta = 3–5 čísel, malý graf, jedna veta vysvetlenia („Prečo?“). Detail až na požiadanie (rozbaliť, druhá záložka).
- Hráč nič neúčtuje – hra počíta a vysvetľuje (edukácia). Každé číslo má popis a trend (▲▼).
- Vzhľad **Čistá tma** (docs/economy/28-ui-system.md, povinný): bez rámov a ozdôb, stmavený svet za textom, jedna farba podľa miesta, jedno biele tlačidlo na okno. Spoločný rámec `economy/.../client/ui/` pre všetky moduly.
- Čitateľnosť: písmo Inter z `Ui`, kontrast, min. 2 px okraj, žiadne prekrývanie pri GUI scale 2–4 a 16:10 (MacBook).
- Akcia = jasné tlačidlo so slovesom („Vložiť 50 zl.“), potvrdenie pri nevratnej akcii, chyby vysvetlené vetou.

## Technika
- `AbstractContainerMenu` + `Screen` na klientovi; dáta zo servera cez payloady/`DataSlot`, klient nič nepočíta autoritatívne.
- Texty cez `Component.translatable`, preklady `sk_sk` a `en_us` vždy oba.
- Grafy kresli jednoduchými čiarami/stĺpcami v `GuiGraphics`, max ~30 bodov.
- Overenie: screenshot z klienta robí zakladateľ pri teste; v cloude nie je displej (len dedicated/GameTest server).
