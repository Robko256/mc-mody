# Elite – Argos (prerábka zakladateľa, 26. 12.)

Zakladateľ sa volá **Argos**. Poradie programovania určil 26. 12. 17:41: opravy, on sám, amoky, akumovia, dom a rezidencia. Po každej časti ju skúša.

## Dohodnuté
- Bez premeny nemá palicu ani vejár. B otvorí Elitu, nie všeobecné menu. Názvy sú **akuma** a **amok**, nie mora.
- Amok sa vloží do predmetu, ktorý drží v ruke; ovláda ho ten, kto má predmet v inventári (nemusí ho držať).
- Chov je zrušený: mory sa rodia samy, pierok má neobmedzene. Závesy v rezidencii čierne so zlatým motívom, portál domu prekresliť. Bez trezoru.

## 1. časť: opravy (hotové)
| Čo | Ako |
|---|---|
| Hlavné menu | `HubPages.home("elite")`: kto časť vidí, tomu sa menu otvorí na nej |
| Palica a vejár | `EliteService.gear`: prídu s premenou a v Astráli, inak zmiznú aj z batohu; zahodené sa rozplynú |
| Vejár | v pokoji zložený, pri obrane sa rozvinie; `client/voxel/Fan` ho kreslí priamo v dlani |
| Brána na ulicu | `ManorService.street`: zakladateľovi sa do 7 blokov otvorí, od 10 blokov zavrie |
| Portál v dome | výplň sa otáča s domom; staré domy sa opravia samy |
| Pokoj a strach v meste | opačný vplyv nahradí starý; vnútený pokoj ani strach neznižujú ochotu prijať akumu (`Offer`); pokoj nesie amok a mora sa naň neminie |
| Prsteň | `ReignService.fade`: po skončenej službe zmizne; obyčajný predmet ostane, len z neho odíde pierko |
| Sedenie | na tróne a kresle vidno celú postavu, chrbtom k operadlu |
| Zelený lampáš | v rezidencii obyčajné lampáše (sídlo verzia 4, staré svety sa opravia samy) |
