# 29 – Banka hráča (Fáza 1, bod 4)

> Zmenené 22. 12. 2026, platí [36](36-uzavretie-economy.md): pri presune účtu prejde len povinná rezerva 10 %, nie celý zostatok.

Posledný míľnik Fázy 1 Economy. Vetva `claude/project-thread-l6olt0`, obsahuje PR 7 (NPC ekonomika) a PR 12 (UI Kniha).

## Dohodnuté (zadanie zakladateľa, 21.12.2026)
- Banka hráča = firma typu BANK, a.s., plná licencia (cez register firiem, `CompanyApi`).
- Konfigurátor produktov: bežný účet, sporiaci účet, úver, sadzby, poplatky, limity.
- Automatické schvaľovanie úverov; vlastné terminály, bankomaty a pobočky.
- Povinné rezervy v CB; úvery z vkladov s rovnakým modelom rezerv, runov a krachu ako NPC banky (PR 7).
- Sumy v celých eurách.

## Návrh (rozhodnuté vláknom, čaká na schválenie náhľadu)
- **Založenie:** v registri firiem typ Banka, forma a.s., plná licencia: 500 000 € imanie + 50 000 € licencia + 150 € register. Banka sa hneď zaradí medzi banky mesta (`PlayerBankService.wire`).
- **Rezervy = účet firmy** `company:<id>`; úverový účet `bank:p<id>:credit`. Povinné rezervy 10 % vkladov (`reserveRatioBps`) + 12 000 € minimum. Vlastník vyberie len nad max(500 000 €, povinné rezervy + minimum).
- **Klienti:** NPC domácnosti (podiel vkladov podľa úroku, reputácie a siete), NPC firmy (úvery; 1 firma na banku týždenne prejde k lacnejšiemu úveru – refinancovanie) a hráči (presun účtu na pobočke, zadarmo, peniaze idú medzibankovým prevodom `INTERBANK`).
- **Produkty (8 nastavení, 3 šablóny Lacná / Vyvážená / Prémiová):** poplatok za účet (za 7 dní), úrok sporenia (za 7 dní), najmenší vklad sporenia, sankcia za predčasný výber, úrok úveru (za 7 dní), dĺžka úveru (týždne), automat schváli úver do X €, najvyššia splátka z týždenných tržieb firmy. Úroky a poplatky sa účtujú raz za 7 dní.
- **Úvery:** žiadosť pod limitom a so splátkou pod hranicou schváli automat; väčšie čakajú na vlastníka (záložka Úvery, max 9 dní). Banka bez siete (0 pobočiek a bankomatov) nezíska vkladateľov.
- **Sieť:** pobočka (bordová prepážka) a bankomat (dvojblok) banky hráča; postaviť ich môže len vlastník banky. Sieť = pobočky × 2 + bankomaty. Karta platí len v sieti svojej banky; mestský bankomat kartu banky hráča neprijme a naopak.
- **Dohľad CB:** raz za 7 dní kontrola rezerv; pod povinnou hranicou upozornenie, pri 3 upozorneniach pokuta 1 % rezerv do štátnej pokladnice. Banka hráča nie je systémová – pri rune nedostane núdzový úver CB a môže skrachovať; účty hráčov prejdú k nástupcovi (Mestská banka).
- **Terminály firiem** ostávajú v Mestskej banke (zjednodušenie Fázy 1).

## Obrazovka pobočky (rámec Kniha)
Vlastník: Prehľad · Produkty · Úvery · Peniaze · Klienti. Ostatní hráči: Cenník · Môj účet (presun účtu, služby prepážky). Bankomat banky hráča = obrazovka bankomatu s menom banky.

## Testy
JUnit `PlayerBankTest` (10), GameTest `player_bank_network`, snímky `REVIEW_SCENE=pbank tools/review/capture.sh economy "sk_sk en_us"`.
