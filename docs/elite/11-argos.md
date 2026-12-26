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

## 2. časť: Argos sám (hotové)
**Premena (V)** a **Metamorphosis** majú jeden morfing (`reign/client/Morphs`): `Flesh` zachytí každú snímku živé, animované telo (hra, GeckoLib aj podoby z drobných kociek) ako kvádre, od nôh ho zaleje tmavá koža so žilami, kvádre sa pretiahnu na miesta nového tela a koža sa stiahne. Trvá 34 tikov (`EliteService.CHANGE_TICKS`), podoba sa mení v 17. Gesto `argos_premena` ide cez Player Animation Library. Technika je z modu Morph (iChun, LGPL-3.0), kód je vlastný; Morph nemá verziu pre 26.1.2 a ReMorphed s Woodwalkers telo len vymenia, bez premeny.

| Moc | krátko R | podrž R |
|---|---|---|
| Genesis | sentimonštrum do veci | Vendetta: zastavené sentimonštrá vstanú a idú po vinníkovi |
| Hollow | vytiahne cit | Relic: cit zatvorí do veci, kto ju nosí, cíti ho |
| Argus | pozerá sa očami služobníkov, klik = ďalší | Possession: vedie telo |
| Metamorphosis | je tým, čo vidí | Nameless: aj s menom |
| Nocturne | uloží spiacu moru | Black Whisper: našepká cit |
| Eclipse | zhasne moc jedného | White Requiem: všetkých okolo |
| Mothfall | zobudí spiacich | Curtain Call: uloží ich späť |
| Akuma | letí ako akuma, telo stojí | Ultrakuma: premena bez súhlasu |

- **Ovládanie**: R v zakrádaní = koleso, jeho stred = pávie koleso (kto ho vidí, pokľakne). C = lusknutie: sentimonštrum pred ním použije moc, podržané dovedie údel do konca, inak zobudí spiacich; v zakrádaní všetko odvolá; pohľad do neba = tvár nad mestom a jeho slová počujú všetci.
- **Plášť**: druhý medzerník vo vzduchu ho roztvorí a kĺže (`reign/Flight`, `client/Wings`); pohľad dole zrýchli, pád nebolí.
- **Vejár**: pierka vyletia a stojí kupola (`client/voxel/Dome`).
- **Prerobené po hraní (26. 12., 19:05)**: hlava nad mestom je zložená z jednotlivých môr (`reign/client/Visage`) a hýbe ústami, keď hovorí. Moc sa volá **Possession**: posadnutému len svietia oči. Rozhovor so služobníkom aj s človekom je **Intrusion** (`astral/Meeting`): svet zmizne, ostane čierna podlaha, fialová žiara a oni dvaja; V vráti Argosa tam, odkiaľ sa rozprával. Kĺže sa vodorovne s rukami ako krídlami a dlhým pávím chvostom za sebou, palica a vejár vtedy zmiznú. Akuma má kameru s odstupom, bez lišty a sŕdc, a ľudia so silným citom svietia.
- **Pravidlá**: moci `reign/Mights`, oči `reign/Eyes`, let a kĺzanie `reign/Flight`, cudzia podoba `reign/Shape`, čo vidno `reign/client/Visions`. Pravdu má `core/Flock` (spiaci, vytiahnutý cit, videné podoby).
- **Pohyby**: `argos_*` a `astral_*` v `tools/art/motion/elita.py`. Textúry kože, tváre a žiary `tools/art/elite/svetlo.py`.
- **Kontrola**: GameTesty `reign_mights`, `reign_shape`, `reign_flight`, `reign_drive`; snímky a videá `REVIEW_SCENE=argos` alebo `argos_premena`, `argos_plast`, `argos_moci`, `argos_okna`.
- **Predpoklady**: pierok má neobmedzene už teraz, virárium odíde s 1. časťou; lusknutia Red Moona a Rippera prídu s amokmi.
