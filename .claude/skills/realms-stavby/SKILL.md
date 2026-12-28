---
name: realms-stavby
description: Stavebná sada REALMS – ako navrhnúť, zariadiť, skontrolovať a odfotiť budovu v ktoromkoľvek mode. Použi pred každou novou alebo upravovanou stavbou, interiérom, kryptou, sídlom či nábytkom v stavbe.
---
# Stavebná sada REALMS

Budova je plán z nástroja v `tools/art`, nikdy nie blok po bloku písaný v Jave. Plán v zdrojoch modu ručne neupravuj, zmeň nástroj a spusti ho znova.

## Z čoho skladať
| Čo | Kde |
|---|---|
| Kvádre, stĺpy, oblúky, kupoly, strechy | `tools/art/cb/kit.py`, `tools/art/podniky/{lib,bloky,moderne}.py` |
| Bloky podnikov `biz_*` a ich nábytok | `podniky/sada.py`, `podniky/nabytok.py` |
| Bloky miest `city_*` (šesť zameraní) a štýl Hlavné mesto | `civ/bloky_mod.py`, `civ/zamerania.py`, `civ/palac.py` |
| Nábytok osady (36 kusov) | `civ/bloky_nabytok.py`, blok `content/Furniture` |
| Miestnosti, schodiská, svetlo | `podniky/interier.py` |
| Mestské domy a verejné budovy (bloky `town_*`: stĺpy, oblúky, okná, hodiny, levy, kupola) | `civ/bloky_mesto.py`, `civ/mesto.py`, `civ/verejne.py`, `civ/osada.py` |
| Zeleň a drobnosti pri múre | `civ/okolie.py`, `civ/detaily.py` |
| Dvere: skutočné, posuvné, trezorové | `podniky/dvere.py`, `tools/art/posuvne.py`, `tools/art/vault.py` |

## Kto stavia v hre
- Podnik hráča: `economy/world/VenuePlan` + `VenueSite`. Iný mod sa pripojí cez `VenueSponsor` (vzor `governance/world/StateHouse`, plán `podniky/stat.py`).
- Osada: plány `stavby/*.txt` v Civilization, stavajú stavitelia. Nahradený plán patrí do `stavby/stare.txt`.
- Krypta: `religion` `CryptPlan`; pri zmene zvýš verziu plánu.

## Postup
1. Pozri hotovú stavbu rovnakého účelu a jej snímky. Rozhodni, čo tam ľudia robia; miestnosť bez účelu nestavaj.
2. Uprav nástroj, vygeneruj plán, zariaď (`civ/zariadenie.py` ako posledný krok pri osade).
3. Skontroluj: osada `civ/kontrola.py`, podnik GameTest `venue_audit` (prejde budovu ako hráč).
4. Odfoť zvonka, z ulice a každú miestnosť z výšky očí. Pozri si snímky, až potom ukazuj.

## Čo sa už pokazilo
- **Úlomky menšie než blok** (steny, rímsy, okná z `biz_own`, `biz_window`): hráč zničí kúsok namiesto bloku. Stavia sa len z celých tvarov hry a blokov `town_*`/`city_*`; stráži to `venue_plans` (docs/economy/61).
- Tabuľa s menom cez okno, vlajky alebo druhý nápis. Jedna tabuľa na budovu, pred ňou nič.
- Centrálna banka nie je budova, nikdy ju nestavaj.
- Stolička zo schodov a stôl z plota nie sú nábytok; použi skutočné kusy.
- Vonkajší kontrolór svetla vie pridať výťah či fakľu na posteľ; po ňom skontroluj, že kusy z plánu ostali.
- Oranžový koberec vyzerá ako láva.
- Luster musí visieť zo stropu, nie vo vzduchu pod kupolou.
- Nábytok nesmie stáť pri schodoch ani zúžiť prechod pod 1 blok; nad schodmi ostanú 2 voľné bloky.
- Skriňa ani obraz nesmú zakryť okno; prepážka sa nesmie prekrývať s tabuľou.
- Prevzatý nápis (RADNICA) na budove s iným účelom prepíš alebo odstráň.
- Blok cudzieho modu v pláne je len nepovinný: bez modu sa číta ako vzduch, preto tam musí ostať náš kus (`world/GuestFurniture`).
