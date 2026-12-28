# 61 – Budovy z celých blokov, centrálna banka len ako appka

Zadanie zakladateľa z 28. 12. 2026 po hraní v hotovom meste.

## Dohodnuté
- Budova sa skladá z **celých tvarov hry** (blok, schody, polblok, sklo, dvere, plot). Zničený blok zmizne celý, nikdy nie jeho úlomok. Platí pre každý mod a každú novú stavbu.
- **Nič sa neprekrýva**: jedna tabuľa s menom na budovu, pred ňou nič nevisí a neleží cez okno.
- **Centrálna banka nie je budova.** Je to appka (`/centralna_banka`, kláves B). Žiadny mod ju nestavia.

## Ako je to urobené
- Úlomky `biz_own_N` a `biz_window` v nových plánoch nie sú, stráži to GameTest `venue_plans`. Bloky ostávajú zaregistrované len kvôli starým svetom.
- **21 obchodov a dielní** (`tools/art/podniky/remesla.py`): mestské stavby Civilization s pultom a tabuľou. Bez Civilization ich bloky zastúpi `podniky/nahrady.txt`.
- **Banky, investičné domy, burza, štátny dom a Hlavné mesto** (`tools/art/podniky/cele.py`): starý plán sa prevedie na celé tvary, zubaté nárožia na rovné piliere, tenké stĺpy portikov na celé kremenné stĺpy, atika na múrik so stĺpikmi, zelená a tyrkysová na meď, bridlicu a tmavé drevo. Vzhľad finančného mesta potom dorobí `mesto.py`. Budovy Hlavného mesta majú príponu `_b`, nahradené plány sú v `stavby/stare.txt`.
- **Nábytok z viacerých buniek** (stôl, prepážka, luster) sa rozbije naraz a má jeden obrys, `content/Pieces`. Z dlhej steny regálov sa berie jeden stĺpec.
- **Staré svety**: budova postavená pred touto zmenou si drží svoj plán z `podniky/stare/` (`VenueData.Site`, verzia plánov), aby sa dala opraviť a zbúrať. Nový vzhľad dostane po zbúraní a novom postavení.
- **Budova centrálnej banky v starom svete** sa pri návšteve sama rozoberie, pozemok sa zarovná a zatrávni, obsah schránok dostanú hráči do inventára (`CentralBankSite.raze`, GameTest `central_gone`).
- Strechy finančného mesta (`city_finance_tile`) sú medené, nie zelené.
- Po zbúraní stavby s pivnicou (kasíno) sa vykopaný priestor zasype.
- Budovy vyradenej poisťovne sa už neponúkajú.

## Návrh (môj predpoklad)
- Kamenárstvo, statok, sklad a trhovisko majú otvorenú bránu bez krídel.
- Zelené časti nábytku (lampy, knihy, lavice) sú vínové a tmavomodré, rastliny ostali zelené.

## Skúšanie
`REVIEW_SCENE=budovy tools/review/capture.sh civilization sk_sk` odfotí každú budovu zvonka, z ulice a zvnútra (`REVIEW_VENUES=pekaren1,banka1` len vybrané, `REVIEW_CITY=1` aj finančný vzhľad). Obrázky do ponuky: `tools/art/podniky/obrazky.py`. Hlavné mesto: `REVIEW_SCENE=hlavne`, finančné: `financne`; do katalógu ich dá `tools/art/civ/katalog.py`.
