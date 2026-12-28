# Elite 17 – ovládanie mocí (kláves R)

Zakladateľ 28. 12.: klávesy a R „strašne lacno“ vyzerajú, moci sú chaotické a ťažko sa vyberajú. Vzhľad z návrhu schválil v ten istý večer pre všetkých sedem.

## Dohodnuté
- Hladké koleso namiesto kruhov s pixelovým okrajom. Argos má vpravo páví vejár (kráľovská modrá), vľavo krídlo mory (fialová); každý člen svoj tvar: schody, zlomky priestoru, ostria Kosy, masky, tabule zákona, pazúry.
- Obrazovka je pri hre čistá: žiadne tabuľky klávesov.
- Ľudia z Civilization sa dajú zraniť aj zabiť.
- Nekromant koná aj bez Kosy.

## Ako sa vyberá
| Vstup | Argos | Členovia |
|---|---|---|
| krátke R | zopakuje poslednú moc | úder |
| podržané R | koleso | koleso |
| ukáž a pusti | moc sa hneď použije | moc sa hneď použije |
| potiahni za oblúk | hlbšia podoba moci | – |
| stred | len kliknutím (Autorita) | len kliknutím (okno člena) |

Pustenie v strede nič neurobí, takže sa dá vždy rozmyslieť. Mená mocí stoja okolo kolesa, dole je meno a jedna veta. Členovi koleso ukáže aj jeho štyri klávesy. Alt + 1 až 8 ostáva, hra ho nevypisuje.

Na obrazovke je pri výbave jeden znak: naposledy použitá moc, obruč sa plní, kým sa pripravuje. Pri zameriavači sa ukáže kláves len vtedy, keď má čo urobiť (Z zánik, C lusknutie alebo úder do konca, G dav od troch cieľov).

## Ubližovanie ľuďom
- Rana prejde, keď ju myslel človek: hráč, jeho vojsko, svorka, amok, akuma (`economy/mind/Harm`). Pád, oheň a zvery ľudí nezabijú, aby osada nevymierala sama.
- Zabitie je zločin so svedkami (`Law.Crime.MURDER`), blízki si ho pamätajú.
- Z zabije dospelého človeka aj bez Red Moona; Red Moon ho navyše vymaže z pamäti.
- Platí to aj pre hostí v podnikoch, predavačov (náhrada príde ráno) a konkurenta (vráti sa na druhý deň).
- Hollow vytiahne cit z každého človeka, aj keď nič silné necíti; Eclipse zoslabí aj obyčajného človeka.
- **Predpoklad**: deti a postavy kultu ostávajú nezraniteľné.
- Kontrola na obyvateľoch hotového mesta: `./gradlew :religion:runGameTestServer -PvsetkyMody -PgameTests=realms_religion:town_powers` (bez `-PvsetkyMody` test len prejde naprázdno).

## Nekromant bez Kosy
Duše, vojsko aj rozkazy fungujú s holou rukou, rana ňou je silnejšia než bežná. S Kosou bije ďalej najviac.

## V kóde
- Koleso `economy/client/ui/Wheel` (rozmery v bodoch návrhu 1920 × 1080), členovia `elite/arts/client/MemberWheel`, Argos `reign/client/PlumeWheel`. Nové koleso vždy cez `Wheel`.
- Dieliky a znaky kreslí `tools/art/elite/koleso/koleso.cjs`; po zmene tvaru drž rovnaké `box` a `RIM` v Jave. PNG neukladaj s paletou, robí pruhy.
- Obrazovka: `ArtsHud.hint` (kláves pri zameriavači), `ArtsHud.note` (poznámka pri znaku), `Wheel.medal` (znak s obručou).
- Snímky `REVIEW_SCENE=kolesa`, `argos_okna` (aj `REVIEW_SIZE=1152x720`); GameTesty `arts_necro_bare`, `civ_people_can_be_killed`. Nový GameTest potrebuje aj súbor v `test_instance`, inak sa potichu nespustí.
