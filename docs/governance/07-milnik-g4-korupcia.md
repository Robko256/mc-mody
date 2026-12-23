# Míľnik G4 – korupcia, lobing a vyšetrovanie
23. 12. 2026. Nadväzuje na [06](06-milnik-g3-dane-a-sud.md). Čísla sú návrh na testovanie.

## Čo sa dá v hre
1. **Zákulisie** – štvrté okno štátu (tmavá kancelária): Lobing, Úplatky, Zákazky, Vyšetrovanie. Otvorí ho nový blok **Spisová skriňa** alebo tlačidlo v ostatných oknách.
2. **Lobing (legálny):** zaplatíš kampaň za čakajúci návrh alebo proti nemu, okno hneď ukáže nový odhad súhlasu. Ďalšie peniaze pomáhajú stále menej, najviac 18 %.
3. **Úplatky (nelegálne):** kúpené hlasy v rade alebo vo vláde sú isté. Cena rastie s poctivosťou človeka, od poctivosti 85 % neberie nikto. Referendum sa kúpiť nedá. Vo vlastnom spore sa dá podplatiť sudca; poctivý sudca úplatok ohlási.
4. **Predražená zákazka:** kto rozhoduje o rozpočte, zadá prácu vlastnej firme s prirážkou 0, 25, 50 alebo 100 %.
5. **Peniaze z pokladnice:** hlava štátu a kancelár si vedia vziať najviac 20 % naraz. Nepoctiví kancelári NPC to robia tiež.
6. **Dôkazy** pribúdajú každý deň. Od 40 % píšu noviny, pri 100 % ide vec na súd (záložka Súd vo Financiách).
7. **Rozsudok:** vrátiť 150 % zisku, zákaz úradu na 28 dní, kúpení ľudia prídu o kreslo, vláda padne, sudca sa vymení. Hlave štátu klesne podpora a podľa pravidiel ju čakajú predčasné voľby; v suverénnom režime ostáva. NPC ide do väzenia, hráč nikdy.
8. **Obrana:** zahladiť stopy (20 % zisku, najviac 3×, potom rastú rýchlejšie) alebo sa priznať (vrátiť zisk + 20 %, bez súdu).
9. **Vyšetrovateľ:** občan za 600 € pridá dôkazy ku všetkým cudzím obchodom, raz za 7 dní.
10. **Dva zákony:** Vyšetrovanie (nezávislé, pod vládou, žiadne) a Lobing (voľný, verejný register, zakázaný). Hlasuje sa o nich ako o ostatných.

## Predpoklady (návrh)
- Rýchlosť dôkazov závisí od druhu podvodu, výšky zisku, zákona o vyšetrovaní, slobody tlače a výdavkov na stráže. Bežné vzatie 10 % pokladnice príde na súd pri nezávislom vyšetrovaní za 41 dní, pri vyšetrovaní pod vládou alebo bez neho za 143 dní.
- Peniaze nezanikajú: lobing a vyšetrovateľ platia strednej triede, úplatky bohatým, 90 % ceny práce zo zákazky ide ľuďom.
- Ceny platia pri základnej mzde 240 € a menia sa s cenovou hladinou.
- Cudzie obchody hráč vidí až od chvíle, keď o nich píšu noviny; sumy až pri súde. Server tajné obchody, kúpené hlasy ani kúpeného sudcu klientovi neposiela.

## Čo ešte nič nerobí
Tajná služba, vydieranie a zločinecké skupiny (G6).

## Technika
`core/Graft` (pravidlá), `core/Deal`, `State.scandal`, `Motion.lobby*` a `bought`, `Suit.lean`; okno `client/ShadowScreen`, vzhľad `Skin.SHADOW` v Economy. Dlhy a spory teraz bežia vo všetkých štátoch, dane len v štáte s mestom (`Fiscal.Env.city`). Testy `GraftTest`, GameTesty `gov_shadow_money`, `gov_shadow_cheats`.
