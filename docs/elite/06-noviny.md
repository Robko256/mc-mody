# Elite – noviny EliNews

**Stav 25. 12. 2026: 1. časť v kóde** (noviny zakladateľa, štyri pocity, tajná strana). Pôvodný obrázkový koncept sa volal „Siedma strana“, zakladateľ názov zmenil.

## Dohodnuté (zakladateľ, 25. 12. 07:41)
- Noviny sa volajú **EliNews** (25. 12. 07:59). Vychádzajú pod týmto menom, nech sa firma volá hocijako (`Prestige.Source.pressName`). Okno sa s prerábkou UI zmení, jeho vzhľad zakladateľ zatiaľ neposudzoval.
- Médiá Elity ostatné noviny úplne porazia: najviac správ, stále čitatelia, dôveryhodnosť.
- Dobre financujú Elitu.
- Manipulácia na úrovni a nič nestojí: žiadny minutý hmyz, žiadna strata dôvery, žiadne oslabenie.
- Žiadna stopa. Drobná mora na titulke ani fáma nie sú.

## Ako to funguje
- EliNews je obyčajné vydavateľstvo, ktoré vlastní zakladateľ (môže sa volať hocijako). Treba firmu a lis, stánky nie.
- Prevahu drží Economy cez `api/Prestige.press` (Economy nevie, kto Elita je):

| | EliNews | Bežné noviny |
|---|---|---|
| Vydanie | každý deň | každé 2 dni |
| Správy | o deň skôr, bez licencie a holubníka, 12 v čísle | v deň udalosti, 6 v čísle |
| Čitatelia | 85 % z tých, čo čítajú (asi 81 % mesta) | delia sa o zvyšok |
| Dôvera | neklesne pod 95 % | podľa redakcie, nepravda ju zráža |
| Inzeráty | 6, za najvyššiu cenu, akú firmy dajú | 3 |
| Zisk v teste | asi 2 600 € denne | mierna strata (−60 až −85 € na vydanie) |

- Peniaze platia čitatelia a inzerenti, z ničoho nevznikajú. V teste to mestské firmy vydržali 3 herné roky.
- Cenu možno zdvihnúť na trojnásobok mestských novín, nad ňou čitatelia odchádzajú.
- **Pocit** (okno Elita, záložka EliNews): strach, hnev, pokoj, nadšenie alebo bez zásahu. Ostáva zvolený, kým ho zakladateľ nezmení. Pocit dostane toľko % ľudí, koľko noviny číta, vo všetkých osadách, štátoch aj v meste. Kto je čitateľ, je dané jeho ID, nie náhodou.
- Pocit otočí aj účinok titulky (`Paper.tint`): strach a hnev uškodia tomu, o kom píše (banka, firma, tovar), pokoj a nadšenie pomôžu. Text správ ostáva pravdivý.
- Miesto, na ktoré zakladateľ pustil hmyz na záložke Svet, si nechá svoj vplyv.
- **Tajná strana**: šiesta záložka v novinách EliNews. Server ju posiela len členom Elity; správy o burze vopred len zakladateľovi.
- Výhody má len zakladateľ (rovnako ako ostatné financie). Po uvoľnení pozície sú z EliNews obyčajné noviny.

## Prienik s kultom (zakladateľ, 25. 12. 07:54: „noviny a kult majú silný prienik“)
Noviny vlastnia pocit, dosah a dôveru, kult (mod Religion) pápeža, členov a prípravu ľudí. Kult sa pripája cez `elite/api/EliteApi`: `addPage` (najviac 3 riadky na tajnú stranu), `addPrinted` (vyšlo číslo s pocitom a zoznam ľudí, ktorí ho cítia) a `ink` (zmena pocitu na príkaz zakladateľa).

Kód: `economy/power/PressBook` (`lead`), `economy/api/Prestige`, `economy/client/PaperScreen.Secret`, `elite/world/Press`, `elite/world/Influence.read`, `elite/client/MidnightPage`, `EliteScreen` (záložka EliNews). Testy `PowerTest.leadingPaperCrushesTheRest`, `tintTurnsTheHeadlineAround`, GameTest `elite_press`, snímky `REVIEW_SCENE=polnoc`.

## Návrh, zatiaľ nie v kóde
Atramenty ostatných členov, keď bude ich člen hrateľný a zakladateľ ich potvrdí. Tiež bez ceny a bez stopy.

| Člen | Atrament | Účinok |
|---|---|---|
| Sudca | Obvinenie | zverejní, kto porušil zmluvu, ľudia s ním prestanú obchodovať |
| Dimenzionista | Všade naraz | číslo vyjde naraz vo všetkých mestách |
| Prízrak | Lož | jedna vymyslená správa |
| Nekromant | Parte | 2 dni nikto nezačne bitku ani vzburu |
| Architekt mysle | Myšlienka | čitatelia o nej snívajú a prijmú ju za svoju |
| Vládca svorky | Výstraha | ľudia sa vyhnú vybranému lesu |

Obrázky pôvodného konceptu: `docs/elite/img/siedma-strana.jpg`, scény `art/elite/koncepty/noviny/` (starý názov a zrušené pravidlá).
