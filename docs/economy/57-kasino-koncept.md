# Kasíno (koncept)

Obrázkový koncept, zakladateľ ho 26. 12. **schválil**; čo je v hre, je v `59-kasino-v-hre.md`. Zdroje: `art/economy/kasino` (`kasino.cjs` = rendery, `obrazovky.py` = okná, `stranka.html` = stránka, `oko.py` = výhoda domu).

## Dohodnuté (zakladateľ)
- 25. 12.: kasíno je nový podnik v Economy; podporuje ho amok Dare.
- 26. 12.: budova je **Chrám Fortúny**, jediná. Zakladateľ **nenávidí zelenú**: v kasíne nesmie byť nikde (sála vínová, čierna, krémová a zlatá, plátno stolov tmavé slivkové, nula v rulete zlatá).
- Kasíno je špeciálny podnik, ktorý môže mať **len zakladateľ**. Sám si nastaví možnosti podnikania a hlavne výhry.
- Hry: **automaty, ruleta, blackjack, poker**. Kocky nie.
- 26. 12., 14:08: **žiadna hra o majetok.** Majetok sa mení za žetóny priamo **na recepcii** a tak oň ľudia môžu prísť.
- **Dare** má zvýšiť stávky a najmä zarobiť kasínu. Šanca na výhru stúpne len trochu, nie drasticky. Prehra ľuďom počas Dare neprekáža; bez neho platí, že keď nikto nevyhráva, ľudia prestanú chodiť.
- Majú byť **VIP sekcie**, kde sa delia bohatí a chudobní, a **sekcia, ktorá sa sprístupní až po príchode Dare**.
- 26. 12., 14:37: pri percentách má **hra pomáhať**: napísať, čo číslo približne znamená v realite, a dať prirovnanie. Okná sa tomu prispôsobia.
- Keď má hráč **šťastie alebo smolu** (účinky Luck a Unluck), logicky mu to mení šance.

## Návrh (schválený 26. 12.)
- **Bežné nastavenie:** ruleta s jednou nulou (dom 2,7 %), blackjack (dom 2,4 % pri najlepšej hre, krupiér ťahá do 17, 21 z dvoch kariet platí 150 % stávky; počíta `oko.py`), automaty na hodinový stroj (dom 8 %), poker proti ľuďom a magnátom (dom berie 5 % z banku, blafujú podľa povahy). Žiadna elektronika.
- **Percento ľudskou rečou:** pod každým percentom, o ktorom sa rozhoduje, je veta v eurách alebo v počte hier zo 100, prirovnanie a reakcia ľudí; mení sa hneď s jazdcom. Stupnica automatov má značky lotéria (asi 60 %), Las Vegas (skutočné automaty v Nevade vrátili v roku 2025 92,85 %, zdroj UNLV Center for Gaming Research) a 100 %, kde kasíno prestane zarábať. Nad 100 % hra varuje, ale dovolí to.
- **Šťastie a smola:** každý stupeň posunie návratnosť hry o 2 percentuálne body, teda červenú v rulete z 48,65 % na 49,65 % alebo 47,65 % (`oko.py`). Od Šťastia II kasíno na hráčovi prerába. Stôl účinok ukáže a zakladateľ ho vidí v zozname hostí. V základnom Minecrafte sa tieto účinky v prežití získať nedajú; Šťastie na deň už dáva dodržaná prísaha Sudcu, Smolu môže dať porušená (návrh).
- **Okno Výhry:** návratnosť každej hry a hlavná výhra: 5 % zo stávok automatov, 50 000 € sa nazbiera asi za 54 dní (herný rok má 56), dostane ju náhoda alebo určený človek. Keď nikto nevyhráva, ľudia prestanú chodiť; iný trest nie je.
- **Okno Podnikanie:** pôžičky hosťom (úrok, strop, exekútor alebo prevzatie majetku), zámena majetku, bar, členstvo VIP, izby, tajomstvá namiesto dlhu.
- **Peniaze:** skutočné peniaze domácností, magnátov a hráčov; žetón je zápis v účtovnej knihe. Stôl neprijme stávku, ktorú kasa nevie vyplatiť.
- **Recepcia:** za dom, akcie, pozemok alebo firmu dá žetóny za 80 % hodnoty (podiel určuje zakladateľ). Do 7 dní sa dá vykúpiť za rovnakú sumu, potom patrí zakladateľovi.
- **Sekcie:** spoločná sála (voľný vstup, 1–50 €), VIP galéria (majetok od 20 000 € alebo členstvo 500 € na 7 dní, 100–5 000 €), súkromný salón (len pozvaní, 1 000–50 000 €), ALL IN (len s Dare, obrie koleso v podlahe, chudobní aj bohatí spolu).
- **Návyk** lieči klinika tri dni. Deti dnu nesmú; otvorené od večera do rána.
- **Čísla Dare:** stávky 8-krát vyššie, hosťom sa vráti 96,4 % namiesto 96 %, zisk za večer asi 11 160 € namiesto 1 520 €. Oboje nastavuje zakladateľ.
