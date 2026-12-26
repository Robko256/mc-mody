# Kasíno (koncept)

Obrázkový koncept, **v hre nič nie je**. Neprogramovať bez pokynu zakladateľa. Zdroje: `art/economy/kasino` (`kasino.cjs` = rendery, `obrazovky.py` = okná, `stranka.html` = stránka, `oko.py` = výhoda domu).

## Dohodnuté (zakladateľ)
- 25. 12.: kasíno je nový podnik v Economy; podporuje ho amok Dare.
- 26. 12.: budova je **Chrám Fortúny**, jediná. Zakladateľ **nenávidí zelenú**: v kasíne nesmie byť nikde (sála vínová, čierna, krémová a zlatá, plátno stolov tmavé slivkové, nula v rulete zlatá).
- Kasíno je špeciálny podnik, ktorý môže mať **len zakladateľ**. Sám si nastaví možnosti podnikania a hlavne výhry.
- Hry: **automaty, ruleta, blackjack, poker**. Kocky nie.

## Návrh (čaká na názor)
- **Bežné nastavenie:** ruleta s jednou nulou (dom 2,7 %), blackjack (dom 2,4 % pri najlepšej hre, krupiér ťahá do 17, 21 z dvoch kariet platí 150 % stávky; počíta `oko.py`), automaty na hodinový stroj (dom 8 %), poker proti ľuďom a magnátom (dom berie 5 % z banku, blafujú podľa povahy). Žiadna elektronika.
- **Okno Výhry:** návratnosť každej hry, stropy stávok, hlavná výhra a kto ju dostane (náhoda alebo určený človek). Keď nikto nevyhráva, ľudia prestanú chodiť; iný trest nie je.
- **Okno Podnikanie:** pôžičky hosťom (úrok, strop, exekútor alebo prevzatie majetku), salón, bar, členstvo pre bohatých, izby, tajomstvá namiesto dlhu.
- **Peniaze:** skutočné peniaze domácností, magnátov a hráčov; žetón je zápis v účtovnej knihe. Stôl neprijme stávku, ktorú kasa nevie vyplatiť.
- **Salón:** hra o majetok (akcie, domy, pozemky, firmy). Oba vklady sa podpíšu vopred, dom berie len poplatok.
- **Návyk** lieči klinika tri dni. Deti dnu nesmú; otvorené od večera do rána.
- **Dare:** ľudia stavia úspory, domy a firmy; rastie zisk aj riziko pre kasu. Koniec: niekto vyhrá všetko a dobrovoľne odíde od stola.
