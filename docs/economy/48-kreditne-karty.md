# 48 Kreditné karty a prvý deň bánk (24. 12. 2026)

Bod 13 z testovania: „zlatá a platinová karta majú byť kreditné, nielen farba“.

## Dohodnuté (zadanie zakladateľa)
- Zlatá a platinová karta sú kreditné. Ostatné farby ostávajú len vzhľad.

## Návrh (rozhodol Claude, zakladateľ nepotvrdil)
- **Rámec**: zlatá pätina úveru nového klienta bez zástavy (2 000 € × cenová hladina), platinová celý (10 000 € × cenová hladina). `CreditBook.cardLimit`.
- **Kto ju dostane**: zlatú každý okrem známky E, platinovú len známka A alebo B v úverovom registri. Nový hráč má C, platinovú si teda zaslúži splácaním (napríklad zlatej).
- **Poplatok za vydanie**: 5× bežná karta pri zlatej, 20× pri platinovej (`CreditBook.CARD_FEE_TIMES`). Farbu v rámci toho istého druhu mení banka zadarmo, prechod medzi bežnou a kreditnou kartou je nová karta za poplatok.
- **Čerpanie**: tlačidlom Čerpať na záložke Karta pri prepážke, alebo samo pri platbe na termináli, keď na účte chýba.
- **Dlh**: jeden úver na kartu (`Loan.card`), čerpaním rastie. Úrok je 1,5-násobok bežného úveru banky podľa známky. Raz za 7 dní si banka sama strhne desatinu dlhu z posledného čerpania a úrok. Keď na účte nie je dosť, platia rovnaké upomienky, známka a vymáhanie ako pri úvere. Kým je niečo po splatnosti, čerpať sa nedá.
- Dlh na karte sa počíta do limitu úverov bez zástavy a je vidno aj v okne Úvery.
- Peniaze idú cez účtovnú knihu z úverového účtu banky, rovnako ako úver.

## Nález z hrania: banky prvý deň nepožičali
V úplne novom svete dostali banky, firmy a domácnosti mesta počiatočné peniaze až pri prvej dennej dávke (o 20 minút). Dovtedy banka odmietla každý úver („nemá toľko voľných peňazí“) a ľudia nemali za čo nakupovať. Oprava: `NpcEconomy.seedNow`, volá sa hneď po vzniku sveta z `NpcService.tick`.

## Overenie
- JUnit `FinanceTest.creditCardDrawsWithinLimitAndIsCollectedWeekly`, GameTest `bank_credit_card` (vydanie, čerpanie, platba terminálom nad zostatok, splátka, odmietnutá platinová).
- Hranie skriptom: `REVIEW_SCENE=karta tools/review/capture.sh economy sk_sk`.
- Neoverené hraním: týždenné strhnutie splátky v hre (len JUnit), kreditná karta v banke hráča, upomienky pri nezaplatení.
