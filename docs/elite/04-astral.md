# Elite – Astrál, svet zakladateľa (25. 12.)

Zadanie: „v dimenzii, vo fialovom, podľa môjho obrázka“, Sieň siedmich v dimenzii, trezor len pre neho, „astrálny svet nezabudni“.

## Dohodnuté
- Jedna spoločná dimenzia, fialová, palác na lietajúcom ostrove podľa jeho obrázkov (`dimenzia-palac-ostrov.png`, `sien-siedmich.png`). Ostatní členovia dostanú neskôr vlastné ostrovy v tej istej dimenzii.
- Stôl má sedem strán: trón a šesť kresiel. Trezor otvorí len zakladateľ.
- Supreme v sieni nesídli; dvor pred bránou má sedemcípu hviezdu a ostáva voľný.
- Smrť: zakladateľ sa preberie na tróne a nič nestratí. Dlh jedného cieľa sa pridá, až keď bude v hre Supreme.

## V hre
- **Vstup**: okno Elity, záložka Elita, „Vstúpiť do Astrálu“. Späť bránou alebo tým istým tlačidlom, presne na miesto, odkiaľ prišiel. Vojsť smie len člen s pozíciou.
- **Ostrov**: dvor s hviezdou, brána, cesta s bazénmi, levanduľové záhrady, altánok, skleník, vodopády, osem vzdialených ostrovčekov, vlastná obloha a more oblakov.
- **Palác**: sieň s vitrážou mory, trónom, stolom, kreslami a galériou; pod trónom trezor (54 miest, rebrík vľavo za trónom); vľavo súkromné krídlo s posteľou, knižnicou a kozubom; vpravo zbierka.
- **Skleník**: všetkých 12 druhov hmyzu, raz za herný deň sa doplnia chýbajúce.
- Na trón si sadne len zakladateľ, na kreslo ktorýkoľvek hráč v Astráli. Cudzí hráč tam nič nepostaví ani nerozbije. Pád z ostrova vráti k bráne.

- **Astrálne podoby** (podľa obrázkov `astral-1` až `astral-3`): Tieň, Hvezdár a Hmla. V Astráli ju má zakladateľ vždy, mimo neho nikdy; vyberá sa v okne na záložke Podoba, keď je v Astráli. Silu nemení, tú v Astráli zapína a vypína tlačidlo pod postavou.

## Technika
- Podoby: `vox/astral.mjs`, indexy `Order.SPIRIT`, ktorú podobu vidí okolie určuje `EliteService.shown`. Snímky `REVIEW_SCENE=astralne`.
- `tools/art/elite/astral/world.py` kreslí ostrov do `data/realms_elite/astral/island.bin`; `astral/AstralGenerator` ho len kladie po chunkoch, nič sa nepočíta. Zmena ostrova sa prejaví len v nových chunkoch.
- `tools/art/elite/astral/tex.py` robí bloky, oblohu, typ dimenzie a texty; `vox/hall.mjs` trón, kreslo a stôl (`client/HallRenderer`), obloha `client/AstralSky`.
- `astral/AstralService`: vstup, brána, smrť, sedenie, ochrana, skleník.
- GameTesty `elite_astral`, `elite_throne`, `elite_vault` (testovací server dimenzie z balíka nenačítava, test si svet založí sám). Snímky: `REVIEW_SCENE=astral`.

## Návrh (môj, dá sa zmeniť)
Mená podôb a to, že astrálna podoba platí len v Astráli. Rozloženie krídel, miesto trezoru, veľkosť trezoru, denné dopĺňanie skleníka. Vylievanie vedier a výbuchy cudzích hráčov ochrana zatiaľ nerieši (dnu smú len členovia).
