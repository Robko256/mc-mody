# Elite – Dvor Siedmich, Astrál a dom vo svete ľudí (25. 12.)

> **Zmena 26. 12.:** dom, sídlo, trezor a chov už neplatia, nahradil ich `16-dom-a-rezidencia.md`. Platí Astrál na stretnutie a pravidlá vstupu.

**Názvy (25. 12., 07:57):** *Dvor Siedmich* je spoločná dimenzia so sídlami, *Astrál* je len priestor, kde je zakladateľ sám so svojou obeťou a komunikujú. Časti nižšie, ktoré vznikli skôr, volajú Astrálom ešte Dvor; v kóde ostáva balík `elite/astral` a dimenzia `realms_elite:astral`.

## Druhá časť (25. 12.)
**Dohodnuté:** v Astráli sú len dvaja, Elita je tam nezraniteľná; žiadne nové bloky; prerobiť palác, osvetlenie, trezor, skleník a chov; dom vo svete ľudí; Maska a Hmla pôvodné, Tieň a Hvezdár vyvážené, kabát zrušený. Domy ostatných členov až po dokončení zakladateľa.

**V hre**
- **Astrál** (`Meeting`, okno `MeetingMenu`/`MeetingScreen`): premenený zakladateľ sa zakráda a klikne palicou na hráča alebo človeka. Hráč sa presunie, z človeka príde obraz (`EchoEntity`) a telo žije ďalej. Pri človeku vidí jeho city a jeden vnúti. Obaja sa vrátia presne na svoje miesto, aj po odpojení či páde servera. Správy v rozhovore počujú len oni dvaja.
- **Chov** (`core/Brood`, `Nursery`, `BroodEntity`): šesť hniezd v skleníku, vajíčko, húsenica (chce svoj kvet), kukla, dospelý kus. Potomok dedí silu a výdrž, ktorými sa riadi vplyv na miesta (`Order.power/days`).
- **Dom** (`ManorService`, `tools/art/elite/astral/home.py` → `manor.bin`): jeden na svet, stavia sa sám pred zakladateľom, pôvodný terén sa odloží a po zbúraní vráti. Od 25. 12. ráno v duchu sídla Gabriela Agresta (zadanie zakladateľa, vlastný návrh, len jestvujúce bloky): svetlé súmerné priečelie, sivomodrá mansarda, čestný dvor s fontánou, vysoký múr, hala so schodiskom a portrétom, ateliér, dlhý stôl, spálňa so sklenou stenou. Ateliér na prízemí → dvere pod zlatým portrétom → skrytá miestnosť → rebrík → komnata pod kupolou s okrúhlym oknom mory a bránou na Dvor. Už postavený starý dom sa sám neprestavia: treba ho zbúrať a postaviť znova. Cudzí hráč v ňom nič neotvorí ani nerozbije, výbuch ho nepoškodí.
- **Palác**: nové tapety, svetlá, koberce, trezor a skleník; staré svety sa upravia samy (`IslandUpgrade`), čo si zakladateľ prestaval, ostane.

**Návrh (môj):** spojenie najviac 10 minút, hráč sa môže po minúte vytrhnúť, znova do toho istého hráča po 5 minútach; emócia 90 % na 7 dní; chov 1 + 2 + 2 dni, 12 % iný druh, sila 80 až 95 %, výdrž 7 až 16 dní; dom je zadarmo.

**Skúšky:** JUnit `BroodTest`; GameTesty `elite_meeting`, `elite_meeting_person`, `elite_brood`, `elite_manor`; snímky `REVIEW_SCENE=dom|spojenie|sidlo|styl`.

---
## Prvá časť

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
