# Supreme v hre a úvodná scéna (29. 12. 2026)

Návrh je v `02-supreme.md`. Tu je, čo z neho je v kóde a čo zakladateľ 29. 12. zmenil. Kde sa líšia, platí tento dokument.

## Dohodnuté (zakladateľ, 29. 12.)
- Hra sa začne **úvodnou scénou, v ktorej sa z hráča stane Argos** (13:06).
- **Moc dostane celú hneď v prvý deň** a nič sa mu neberie (13:08).
- Supreme je vo svete **prítomný od začiatku, len si ho nevšíma**, kým majetok nedosiahne 10 000 000 € (13:08).
- Majetok počíta Economy (`WealthApi`, docs/economy/62). Elite číslo len číta (`supreme/Worth`).

## Ako to funguje
- **Scéna** (`supreme/Prologue`, asi 52 sekúnd, medzerník ju preskočí): nový svet, majiteľ sveta alebo operátor, ešte bez zakladateľa. Tma, Dvor, Supreme príde, mora, premena, „Kým nebudeš mať 10 000 000 €, nezaujímaš ma“, návrat na to isté miesto ako Argos. Koniec je na jednom mieste (`finish`), pokračovanie príbehu sa pripojí cez `Prologue.after`. Zopakovať: `/elita uvod`. Pri testoch a snímkach sa sama nespustí.
- **Pred hranicou**: čierne slnko visí odvrátené v diaľke nad Dvorom. Mora ho nezaujme, nedáva rady, ciele, tresty ani dlh za smrť. V menu pod Supreme je vidno, koľko majetku chýba.
- **Zvolanie**: stred zlatej hviezdy pred bránou, palica, pravý klik. Bez hmyzu v palici priletí mora z Dvora, aby sa dal zavolať vždy.
- **Ciele** (`core/Supreme`, `Deed` 28 činov, `Term` 15 podmienok, `Twist` 15 zvratov): rytmus, dôvera, spánok schopností a návrat presne podľa 02. Čísla sveta číta `supreme/Omens`, štáty `compat/StateOmens` (len s Governance).
- **Hlas**: najbližší človek, inak hocijaký tvor, dostane biele oči a povie jednu vetu. Keď nikto nablízku nie je, ostane len hlas.
- **Spiace schopnosti**: brána je `SupremeService.blocks` (klávesy) a `blocked` (okno G, vplyv, premena). Nová moc musí ísť cez jednu z nich.
- **Podoba**: `supreme/client/Eclipse`, len 3D kvádre, žiadne častice. Hýbe sa, pri zvolaní zhasne svetlo Dvora.
- Rytmus a hranica sú v `serverconfig/realms_elite-supreme.toml`.

## Predpoklady (rozhodol Claude, ľahko sa zmenia)
- Pred hranicou nedáva ani rady (02 ich dovoľovalo); vychádza z „ignorovať ma bude“.
- Prvý cieľ po prebudení je skúška bez trestu. Kto na pozvanie nepríde 7 dní, tomu cieľ začne sám.
- Dni pretočené `/pretoc` sa lehote počítajú ako jeden, čakaniu na majetok všetky.
- Moc uspatá pre sklamanie sa týka zakladateľa; keď skúša iného člena, moci člena nespia.

## Skúšanie
`/elita supreme zobud | ciel [1 = veľký] | splnene | zlyhaj | zvrat <0–14> | dovera <n> | dni <n> | ticho`. Zábery `REVIEW_SCENE=supreme`, `uvod`. GameTesty `realms_elite:supreme_*`, JUnit `SupremeTest`.

## Čo chýba
Príbehy ľudí, ktorí za moci zaplatili, robí samostatné vlákno a pripojí sa cez `Prologue.after`. Vzdor proti Supreme je len návrh. Vyváženie čísel cieľov je neoverené hraním.
