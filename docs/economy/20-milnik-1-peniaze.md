# Economy – míľnik 1: peniaze a finančný základ (implementácia)

Stav k 2026-12-20. Implementované vo vetve `claude/project-thread-4krjzk`. Čísla sú ilustračné a konfigurovateľné (`serverconfig/realms_economy-server.toml` vo svete).

## Dohodnuté (zo schválenej koncepcie, len implementované)
- Jedna mena. Mince razí len fiktívna centrálna banka (CB); hráč si ich nevyrobí ([03](03-zaklad-ekonomiky.md), [04](04-centralna-banka.md)).
- Väčšina peňazí je zostatok na účte; mince sú hotovosť.
- Nové peniaze: výkup diamantov a smaragdov s limitom za 7 herných dní a klesajúcou cenou; železo a zlato CB nevykupuje. Úvery CB bankám (peniaze vznikajú pri požičaní, zanikajú pri splatení istiny, úrok ide do pokladnice sveta) – zatiaľ len API, banky prídu v ďalšom míľniku.
- Rytmus: denné spracovanie raz za herný deň, sadzba a súhrn výkupu raz za 7 herných dní, pri vypnutej hre nič.

- **Lapis sa nevykupuje** (rozhodnutie zakladateľa 20.12.2026, mení bod 1 v [04](04-centralna-banka.md)). CB vykupuje len diamanty a smaragdy.
- Ostatné body nižšie zakladateľ 20.12.2026 schválil („inak som spokojný“), platia ako dohodnuté.

## Návrh Claude (schválený 20.12.2026 okrem lapisu)
1. **Názov meny:** zlatý (skratka zl.), celé čísla bez drobných.
2. **Mince:** medená 1 zl., strieborná 10 zl., zlatá 100 zl. Nedajú sa vyrobiť, nie sú v kreatívnej záložke.
3. **Pokladňa centrálnej banky** (craftovateľný blok: 3× železné mreže, kniha, zlatý ingot, kniha, 3× dosky): dočasný prístup k účtu (zostatok, výpis, vklad a výber mincí) a výkup surovín, kým nevzniknú pobočky, bankomaty a NPC banky. Potom sa výber hotovosti presunie do bánk podľa [03](03-zaklad-ekonomiky.md) a pokladňa ostane len výkupným miestom CB (alebo zanikne) – rozhodne zakladateľ.
4. **Účet hráča** sa otvorí automaticky pri prvom použití pokladne. Zatiaľ ho vedie účtovná kniha bez komerčnej banky; po vzniku bánk sa priradí banke.
5. **Ilustračné hodnoty výkupu:** diamant 40 zl. (dno 10, limit 32 ks / 7 dní, pokles 3 % za kus), smaragd 25 zl. (dno 6, limit 32, 3 %). Limit je na hráča. Kotva: mzda robotníka 10 zl./deň ([10](10-otvorene-uzavrete.md)).
6. **Ekonomický deň** = odohraný čas sveta / 24 000 tickov. Spánok ani `/time` ho neposúvajú, takže sa nedá obísť 7-dňový limit.
7. **Sadzba CB:** počiatočná 3,00 % (nastaviteľná). Kým neexistuje trh a košík cien, sadzba sa len oznamuje raz za 7 dní; úprava podľa inflácie príde s trhom.
8. **Ochrana proti falošným/duplikovaným minciam:** vložiť sa dá najviac toľko mincí, koľko CB vydala (hotovosť v obehu). Pokus nad túto hranicu sa odmietne a zaeviduje.

## Návrh Claude – angličtina (20.12.2026, platí, ak zakladateľ nenamietne)
- Mena v angličtine „florin“, skratka „fl.“ (historický anglický ekvivalent zlatého); percentá s desatinnou bodkou. Všetky texty majú SK aj EN verziu, overené na screenshotoch z hry.

## Technický základ pre ďalšie míľniky
- `core/Ledger` – jedna podvojná účtovná kniha: atomické transakcie s viacerými nohami (poplatky terminálov), ID požiadavky proti dvojitému zápisu, história transakcií, invariant súčet = 0.
- Druhy účtov: hráč, domácnosť, firma, banka, systém (CB). Na ne sa napoja bankomaty, terminály, banky, trhovisko, firmy, burza.
- `core/EventJournal` + `api/EconomicEventPosted` (NeoForge event bus): každá relevantná udalosť je fakt s dátumom (verejná/súkromná). Šablóny textov `realms_economy.event.*` pre nástenku a noviny. Vydavateľstvo sa neimplementovalo.
