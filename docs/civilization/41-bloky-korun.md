# Vlastné bloky mesta (sada korun)

Zadanie zakladateľa 29. 12.: mesto prestavať z vlastných blokov, „nie pixely“, krajšie. **Dohodnuté:** len celé bloky s vlastnými textúrami, žiadne prekrývanie. **Schválené 29. 12. (17:40 UTC):** prestavať celé mesto aj s interiérmi. Hotové, vidno ho v novom svete.

- 107 blokov `korun_*`: vápenec, tehla, dlažba, päť omietok, hrazdenie, škridla s hladkým sklonom, okná, výklady, dvere, markízy, okenice, vývesné štíty, erb a vežové hodiny (3 × 3).
- Zdroj všetkého je `tools/art/civ/bloky_korun.py` (textúry, modely, preklady, značky, zoznam `data/realms_civilization/bloky/korun.txt`). Registruje ich spoločná trieda `content/Masonry`; ďalšia sada = ďalší zoznam.
- Sady: `korun_*` ľudské mesto, `oxford_*` a `noc_*` školy a zakuklení. Bridlicu a sivý kameň si mesto berie z `oxford_*`.
- Ukážka: `tools/art/civ/ulica.py <plan.txt>`, fotenie v bežiacom klientovi `tools/review/ziva.sh` (`start`, potom `do "príkazy"`), príkazy sú v `client/review/Live`.
- **Plány mesta:** `tools/art/civ/korunov.py [druh …]` vyrobí všetky stavby zamerania Obchod (`trade_*_k`, domy `ka` až `kd`) aj so zariadením; pôdorysy a pracoviská berie z `osada.py` a `verejne.py`, mení plášť, strechy, okná, hodiny a erby. Staré plány sú v `stavby/stare.txt`. Cintorín a aréna ostali z blokov `town_*`.
- **Podniky:** `tools/art/podniky/remesla.py` robí 21 budov z plánov `_k`; plány z 28. 12. sú v `podniky/stare/mesto/` a už postavené budovy ich používajú ďalej (`VenuePlan.retired`). Bez Civilization ich zastúpia bloky hry z `nahrady.txt` (zapisuje sa sám).
- **Ulice a hradby:** cesta `korun_setts`, chodník a námestie `korun_flags` (`RoadService`), hradby `korun_stone` s podmurovkou `korun_rubble`, veže majú škridlovú strechu (`WallService.cap`, len hradby zadané po prestavbe: `Wall.roofs`).
- Z každého domu vedie rebrík na povalu. Poradie v generátore: `bloky_korun.py`, `korunov.py`, `remesla.py`, `prve_mesto.py`, obrázky `obrazky.py`.
