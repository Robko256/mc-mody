# Stav vývoja (zápis na konci každej session)

## 2026-12-29 – Civilization: Korunov prestavaný z vlastných blokov
- 107 celých blokov `korun_*`, 32 nových plánov osady (domy, verejné budovy, dielne), 21 budov podnikov, ulice, stánky a hradby so strechami veží. Popis docs/civilization/41. Vidno len v novom svete; staré svety si nechajú svoje budovy.
- Testy: JUnit economy a civilization, GameTesty civilization s economy, kontrola prekrytia modelov, prehliadka mesta v skutočnom klientovi (cez deň aj večer). Neoverené: dlhšie hranie rukou, vlastný server.
- Ďalší krok: dojmy zakladateľa; cintorín a aréna ostali zo starších blokov.

## 2026-12-29 – Religion: vnútorný poriadok kultu zakladateľa
- Kukly, vysviacky kardinálov, menovanie biskupa, päť stupňov, boj o človeka s cirkvou, súd nad zradcom, nálada mesta a proroctvo; stránky Kukly a Obrad. Popis docs/religion/07.
- Testy: JUnit religion/elite/economy, GameTesty religion, snímky kukly. Neoverené: dlhé hranie rukou, boj s cirkvou v bežiacom meste. Ďalej: zakuklení si berú symbionta cez `EliteApi.hatch`.

## 2026-12-29 – Religion: cirkev, 5. a 6. časť (majetok, politika, sviatky, sedem zrniek)
- Pokladnica, sviatky a synoda, voľby, zmluva so štátom, kasíno, vylúčenie, sedem zrniek (Supreme už neuspí). Popis a čo chýba: docs/religion/06.
- Testy: build, GameTesty religion, church (-PvsetkyMody), snímky cirkev. Hranie rukou neoverené.

## 2026-12-29 – Religion: cirkev, 4. časť (škandály, noviny, pomocníci)
- Škandály biskupov, povesť cirkvi, Posol Úsvitu s ťahmi zakladateľa, štyria pomocníci pápeža. Popis docs/religion/06.
- Testy: build, GameTesty religion a church (-PvsetkyMody), snímky cirkev. `cult_mark` raz padol v celej sade, sám aj pri opakovaní prešiel. Ďalej: majetok, politika, sviatky.

## 2026-12-29 – Religion: cirkev, 3. časť (rehole a exorcista)
- Štyri rehole a exorcista, záložka Rehole, útočisko pred Autoritou v Elite. Popis docs/religion/06.
- Testy: build, GameTesty religion, church (-PvsetkyMody) a elite reign_*, snímky cirkev. Neoverené: hranie rukou. Ďalej: škandály, noviny, majetok, politika.

## 2026-12-29 – Audit všetkých okien a modelov
- **Stav**: `REVIEW_SCENE=audit` (religion, `AuditScene`) sám preklikne každú dlaždicu, záložku a tlačidlo hlavného menu so všetkými piatimi modmi a hlási mŕtve tlačidlá, chýbajúce preklady, skrátené texty, text cez text a prázdne strany. `tools/art/prekrytie.py`, `prekrytie_tvory.py` a `ludia/prekrytie.py` nájdu (a `--oprav` opraví) plochy, ktoré by v hre preblikávali; spusti ich po každom generátore modelov.
- **Opravené**: dlhé texty sa najprv zmenšia (`Ui.text`), strany osady otvorené z dlaždice majú svoje meno, okná kultu, večer, firmy, obchod, krízy, vyradená poisťovňa z textov Elity, zlomky „1/9“ na „1 z 9“, šikmé šípky sprievodcu, klobúky a vlasy ľudí, asi 1 200 modelov blokov a 53 tvorov bez preblikávania. `play.sh start religion` spúšťa naozaj všetkých päť modov.
- **Overené**: hranie v novom svete s mestom (úvodná scéna, stánok, predaj, otvorenie pekárne, prvý predaj, mapa mesta).
- **Neoverené**: zvuk, plynulosť na cieľovom stroji, viac hráčov.
- **Ďalší krok**: dojmy zakladateľa.

## 2026-12-29 – Religion: cirkev, 2. časť (obrady)
- Omša s lavicami a zbierkou, sobáš s hostinou, krst s krstnými rodičmi, pohreb s farárom, spoveď; viera tlmí vnútené emócie. Popis docs/religion/06.
- Testy: build, GameTesty religion a church (-PvsetkyMody), snímky cirkev. Ďalej: rehole a exorcista.

## 2026-12-29 – Religion: cirkev, 1. časť po schválenom koncepte
- Úrady (seminarista až pápež, 12 kardinálov, arcibiskup na štát), dar Úsvitu, konkláve v troch kolách, nátlak kultu od 3. úrovne; kúpa biskupa zrušená. Popis docs/religion/06.
- Testy: ChurchTest, GameTest church (-PvsetkyMody), snímky cirkev. Ďalej: obrady (omša, krst, sobáš, pohreb, spoveď).

## 2026-12-29 – Religion: katolícka cirkev
- **Stav**: `docs/religion/06-katolicka-cirkev.md`. Farár, biskup, kardinál a pápež v kostoloch Civilization, dary, kázne, hlasy v štáte, spoveď, ovládnutie kultom od 5. úrovne.
- **Testy**: JUnit `ChurchTest`, GameTest `realms_religion:church` (s `-PvsetkyMody`), snímky `cirkev`.
- **Neoverené**: hranie rukou, viac hráčov, výkon.
- **Ďalší krok**: dojmy zakladateľa; potom úrovne kultu 6 a 7.

## 2026-12-29 – Vývojové prostredie: hranie v cloude, skilly, pravidlo hotovosti
- **Stav**: Blockbench MCP 1.11.0 (export animácií overený na skúšobnom modeli). `tools/review/play.sh` ovláda skutočného klienta v cloude: klávesy, myš, príkazy, snímky, video s prehľadom snímok. Skilly `realms-playtesting`, `realms-game-feel`, `realms-game-design`, `realms-animation-direction`; `realms-rozhrania` sa zmenil na `realms-ux`. V `CLAUDE.md` časť „Kedy je mechanika hotová“, hook `quality-gate.sh` pri commite pripomenie chýbajúcu snímku. Zákaz čítania už nezahŕňa `build/review-captures`.
- **desktop-mcp** (pocharlies-org, commit e2915b4, MIT): vyskúšaný proti bežiacemu klientovi, nepridaný. Snímka ide, ale nevie podržať kláves ani tlačidlo (chôdza, ťaženie), okno bez správcu okien nenájde a jeho `app open` spustí ľubovoľný príkaz. Hranie preto robí priamo xdotool, ktorý používa aj on.
- **Všade**: vlákna projektu nenačítajú `.mcp.json` ani hooky z repozitára, preto `tools/mcp/blockbench.sh call` a `quality-gate.sh --check`; `CLAUDE.md` a skilly sa načítajú. Všetkých päť modov beží cez `play.sh start religion`.
- **Overené**: klient Economy, založenie sveta, chôdza, otočenie, menu B, video; hook na štyroch prípadoch.
- **Neoverené**: čítanie snímok pod novým zákazom v session, ktorá ho načíta, zvuk, plynulosť a presný boj (softvérové vykresľovanie). `bbmodel_render` v cloude nedobehne.
- **Ďalší krok**: prvú mechaniku prejsť podľa `realms-playtesting`.

## 2026-12-29 – Supreme a úvodná scéna
- **Stav**: `docs/elite/18-supreme-v-hre.md`. Nový svet začne scénou, z hráča je Argos s celou mocou; Supreme je na Dvore od začiatku, ciele dáva až od majetku 10 000 000 €.
- **Testy**: JUnit `SupremeTest`, GameTesty `supreme_world`, `supreme_call`, `supreme_sleep`, `supreme_prologue`, zábery `REVIEW_SCENE=supreme`, `uvod`.
- **Neoverené**: hranie rukou, vyváženie cieľov, ciele štátov v dlhej hre.
- **Ďalší krok**: dojmy zakladateľa, potom vyváženie cieľov.

## 2026-12-29 – Majetok hráča a ocenenie firiem
- **Stav**: `docs/economy/62-majetok-a-ocenenie.md`. Jeden výpočet `power/Valuation`, okno Majetok v hlavnom menu, rozhranie `api/WealthApi` pre Elite (Supreme, hranica 10 000 000 €).
- **Testy**: JUnit `PowerTest` (ocenenie, dlhy raz, akcie raz, história), GameTest `power_wealth`, snímky `REVIEW_SCENE=majetok` aj v 1152x720.
- **Neoverené**: hranie rukou, angličtina na obrazovke, kasíno medzi firmami na snímke.
- **Ďalší krok**: Supreme si číslo prevezme v module Elite.

## 2026-12-28 – Menšie mesto namiesto ulice
- **Stav**: `docs/civilization/39-prve-mesto.md`. Prvé mesto má námestie, sieť ulíc, štvrte a hradby so štyrmi bránami: 29 stavieb osady, 6 podnikov, vyše 50 ľudí. Pôdorys kreslí `tools/art/civ/prve_mesto.py`.
- **Testy**: `civ_first_town`, skúšky mocí na obyvateľoch mesta v Religion, snímky `prve_mesto` a `prve_mesto_flat`.
- **Neoverené**: hranie rukou, výkon na cieľovom stroji. Už postavené mestá ostávajú, aké sú; nové vznikne len v novom svete.
- **Ďalší krok**: dojmy zakladateľa.

## 2026-12-28 – Vlastné životy ľudí a viditeľná práca
- **Stav**: `docs/civilization/40-vlastne-zivoty.md`. Ciele, dvojice pri obede a večer, klebety, povesť, návraty, tajomstvá, okno „Ľudia a ty“ a práca, pri ktorej sa ľudia naozaj hýbu (pole, pastvina, les, dielne).
- **Testy**: JUnit, GameTesty Civilization (nové `civ_lives_*`), snímky a videá `robota`, `zivoty`.
- **Neoverené**: hranie rukou, viac hráčov, výkon na cieľovom stroji.
- **Kult a štát**: členstvo v kulte je tajomstvo obyvateľa, politik sa vráti do skutočnej rady štátu.
- **Elita a EliNews**: obyvatelia po Elite pátrajú, dajú sa zasvätiť alebo odplašiť, tajná strana novín ich menuje.
- **Ďalší krok**: dojmy zakladateľa.

## 2026-12-28 – Budovy z celých blokov, centrálna banka bez budovy
- **Stav**: `docs/economy/61-cele-bloky.md`. 21 obchodov, 19 finančných budov, burza, štátny dom a 28 stavieb Hlavného mesta bez úlomkov, jedna tabuľa na budovu, nábytok sa rozbije naraz, budova centrálnej banky sa v starom svete sama rozoberie, zelená je z budov preč.
- **Testy**: JUnit, GameTesty (nové `central_gone`, `venue_piece`, `venue_plans` zakazuje úlomky), snímky `budovy`, `hlavne`, `financne`, `prve_mesto_flat`.
- **Neoverené**: hranie rukou, starý svet zakladateľa. Domy postavené skôr si nechávajú starý vzhľad, nový vidno v novom svete.
- **Ďalší krok**: dojmy zakladateľa.

## 2026-12-28 – Zatvorenie podniku a začiatok bez podniku
- **Stav**: `docs/economy/60` bod 2 a `docs/civilization/39`. Zatvorenie blokoval tovar na pulte, teraz ide vždy okrem dlhu bez peňazí. V prvom meste je namiesto hráčovej pekárne voľná budova.
- **Testy**: GameTesty `commerce_close`, `venue_vacant`, `civ_first_town`, JUnit banky `ownerClosesBankAndNobodyLosesDeposit`, snímky `REVIEW_SCENE=prve_mesto_flat`.
- **Neoverené**: hranie rukou, viac hráčov. Mestá založené pred touto zmenou majú hráčovu pekáreň ďalej, dá sa zatvoriť.
- **Ďalší krok**: dojmy zakladateľa.

## 2026-12-28 – Elite: nové ovládanie mocí, ubližovanie ľuďom
- **Stav**: `docs/elite/17-ovladanie.md`. Hladké koleso pre všetkých sedem, čistá obrazovka, krátke R opakuje moc, ľudia z Civilization a návštevníci podnikov sa dajú zraniť a zabiť (zločin so svedkami), Nekromant koná bez Kosy.
- **Testy**: JUnit, GameTesty všetkých modov (nové `arts_necro_bare`, `civ_people_can_be_killed`), snímky `kolesa`, `argos_okna` aj na 1152 × 720.
- **Neoverené**: hranie rukou, viac hráčov, výkon na cieľovom stroji.
- **Ďalší krok**: dojmy zakladateľa.

## 2026-12-26 – Prvé mesto a skutočný konkurent
- **Stav**: `docs/civilization/39-prve-mesto.md`. Nový svet (plochý aj obyčajný) začína s hotovým mestom, hráč má pekáreň a oproti nej konkurenta, ktorý zlacňuje pod jeho ceny. Cenové tabule, nakupovanie ľudí po ulici, `/mesto` pre staré svety, kapitola v sprievodcovi.
- **Testy**: JUnit, 77 GameTestov Economy, 204 spolu s Civilization (nový `civ_first_town`), snímky `prve_mesto` a `prve_mesto_flat`. Testy `civ_law_*` a `panel_blocks_drop_once` už čakajú na úplne načítaný svet.
- **Neoverené**: hranie rukou, viac hráčov a vlastný server, mesto spolu s Elitou a Religion vo svete, dĺžka načítania na cieľovom stroji (v cloude 33 s obyčajný svet, 2 s plochý).
- **Ďalší krok**: dojmy zakladateľa, potom prípadne silnejší alebo ďalší konkurenti.
## 2026-12-27 – Elite: opravy Argosa z hrania
- **Stav**: `docs/elite/14-bez-ludi.md`, časť o pripomienkach: Red Moon bez lúčov a s červenou hmotou, vypustenie všetkých, Behemoth narastie podržaným lusknutím. Hru zhodila mora, ktorú obor zašliapol: hmyz ani drak nemajú telo, ktoré by morfing vedel zachytiť. Kto telo zachytáva, pýta sa najprv `Morphs.fleshy` (Argos, šesť členov, tváre Prízraka).
- **Testy**: pád zopakovaný v hre bez opravy, s opravou nie (`REVIEW_SCENE=mory`), snímky `mesiac`, JUnit a GameTesty Elity.
- **Ďalší krok**: ďalšie pripomienky zakladateľa z hrania.

## 2026-12-26 – Elite: dom a rezidencia (5. z 5 častí prerábky Argosa)
- **Stav**: `docs/elite/16-dom-a-rezidencia.md`. Dom vo svete ľudí a rezidencia na Dvore Siedmich podľa schváleného konceptu, chov zrušený, efekty ako 3D modely v pohybe.
- **Testy**: JUnit, 183 GameTestov Elity (nové `elite_vault` = sochy, výťah, presun trezora), snímky a videá z hry `dom`, `sidlo`.
- **Neoverené**: hranie rukou, viac hráčov naraz, výkon na cieľovom stroji.
- **Ďalší krok**: pripomienky zakladateľa z hrania.

## 2026-12-26 – Elite: prerábka šiestich členov
- **Stav**: `docs/elite/15-clenovia.md`. Každý člen má úder, moc na dav, úder do konca a pohyb na spoločných klávesoch, nápovedu na obrazovke a premenu morfingom; všetky moci účinkujú na obyčajné tvory a bez častíc.
- **Testy**: JUnit, GameTesty Elity (nové `arts_*`), videá `REVIEW_SCENE=prerabka`.
- **Opravené popri tom**: pád hry, keď sa rana vrátila vybuchujúcemu creeperovi (aj Argosov štít).
- **Neoverené**: hranie rukou, dvaja hráči proti sebe, výkon na cieľovom stroji.
- **Ďalší krok**: dojmy zakladateľa.

## 2026-12-26 – Elite: Argos funguje aj bez ľudí
- **Stav**: `docs/elite/14-bez-ludi.md`. Všetky moci, 17 amokov a 28 akumov účinkujú na obyčajné tvory v prázdnom svete, Red Moon bez čakania, priame klávesy (Z zánik, Alt + 1 až 8 moci), nápis, čo klávesy práve robia, zánik morfingom, miesto „Okolo teba“ v okne Svet, väčší Argos na tróne.
- **Testy**: 183 GameTestov Elity a Economy (nové `reign_wild`, `reign_wild_akumas`, `reign_wild_mights`), snímky a videá `REVIEW_SCENE=argos_volne`.
- **Neoverené**: hranie rukou, viac hráčov naraz, výkon na cieľovom stroji.
- **Boj a pohyb**: útok vejára, odveta štítu, rýchlosť a super skok (`reign/Prowess`, GameTest `reign_prowess`, `REVIEW_SCENE=argos_boj`).
- **Ďalší krok**: pripomienky zakladateľa z hrania.

## 2026-12-26 – Elite: kyselina, veľký Doomsday a Theatre
- **Stav**: `docs/elite/12-amoky.md`, časť o kyseline. Vlastná tekutina v bruchu Devourera, Doomsday nad strechami, celé predstavenie Theatre s hercami a obecenstvom. Dom a rezidenciu zakladateľ odložil (26. 12., 21:32), nezačínať bez jeho slova.
- **Testy**: JUnit, GameTesty Elity (nové `reign_acid`, `reign_spectacle`), snímky a videá z hry.
- **Neoverené**: hranie rukou, viac hráčov naraz, výkon na cieľovom stroji.
- **Ďalší krok**: pripomienky zakladateľa z hrania.

## 2026-12-26 – Elite: 28 akumov (4. z 5 častí prerábky Argosa)
- **Stav**: `docs/elite/13-akumovia.md`. Dvadsaťosem akumov s vlastnou mocou, údelom a medicínou, okno výberu s popismi, Intrusion s vlastným svetom pre každého, jazda na nočnom pávovi. Starí agenti sú preč.
- **Testy**: JUnit, GameTesty (nové `reign_akumas`, `reign_medicine`), snímky a videá z hry.
- **Neoverené**: hranie rukou, viac hráčov naraz, výkon na cieľovom stroji.
- **Ďalší krok**: kyselina v bruchu Devourera, väčší Doomsday a dorobiť Theatre.

## 2026-12-26 – Elite: 17 amokov (3. z 5 častí prerábky Argosa)
- **Stav**: `docs/elite/12-amoky.md`. Sedemnásť amokov s vlastným pravidlom, údelom a slabinou, svety mesiac a brucho, velenie podľa predmetu v batohu, okno s ľuďmi v moci amoka, lusknutia.
- **Testy**: JUnit, GameTesty (nové `reign_amoks`, `reign_holder`, `reign_moon`, `reign_abyss`, `reign_money`), snímky a videá z hry.
- **Neoverené**: hranie rukou, viac hráčov naraz, výkon na cieľovom stroji.
- **Ďalší krok**: 4. časť (28 akumov), potom dom a rezidencia.
## 2026-12-26 – Nestabilné testy mesta a kultu
- **Mesto** (`civ_town_stewards`): keď správca stavieb v prvý deň ochorel, nikto nestaval, osada nemala sklad, ľudia nemali z čoho jesť a do pár dní odišli. Chorého správcu teraz zastúpi iný správca; test chorobu vynucuje.
- **Kult** (`cult_town`): pád „nikto sa nepohol“ sa nepodarilo zopakovať, príčina nie je známa. Test čaká dlhšie a pri páde vypíše stav postáv.

## 2026-12-26 – Elite: Argos sám (2. z 5 častí prerábky)
- **Stav**: `docs/elite/11-argos.md`. Morfing zo živých tiel, osem mocí v dvoch podobách, kĺzanie s pávím chvostom, kupola z vejára, let akumy (cíti ľudí so silným citom), Argus, Possession a rozhovor v Intrusion, pávie koleso, lusknutie, tvár nad mestom, meno Argos v hre, nové kroky sprievodcu.
- **Testy**: JUnit, GameTesty (nové `reign_mights`, `reign_shape`, `reign_flight`, `reign_intrusion`, prerobený `reign_drive`), videá `REVIEW_SCENE=argos`.
- **Neoverené**: hranie rukou, výkon na cieľovom stroji, viac hráčov naraz.
- **Ďalší krok**: 3. časť (17 amokov; do veci v ruke, ovláda ju ten, kto ju má v inventári).

## 2026-12-26 – Svedkovia a reakcie ľudí (živí ľudia, 1. míľnik)
- **Stav**: `docs/civilization/38`. Ľudia na ulici kývajú, cúvajú alebo hrozia; krádež a bitka majú svedkov, tí bežia za strážou, dajú sa uplatiť alebo zastrašiť; plagát a stráž vedia len to, čo svedkovia videli.
- **Testy**: JUnit (nový `LawTest`), GameTesty Economy a Civilization (nové `civ_law_*`), snímky `REVIEW_SCENE=svedkovia`.
- **Neoverené**: hranie rukou, viac hráčov, veľká osada s desiatkami svedkov.
- **Ďalší krok**: pripomienky zakladateľa, potom denný život a klebety.

## 2026-12-26 – Economy bez byrokracie
- **Stav**: schválený návrh 3 je v hre (`docs/economy/60`): 26 podnikov na jeden klik, živý predaj, banka a fondy na jednom okne, CB ako appka, impérium na jednej obrazovke, 64 mocí namiesto pečate, poisťovňa preč.
- **Testy**: JUnit všetkých modov (nové `MightTest`, `FirstPriceTest`), GameTesty všetkých piatich modov, snímky `REVIEW_SCENE=hrac` (hra od nuly) a `moci`.
- **Neoverené**: hranie rukou, viac hráčov, anglické obrazovky. Bankomat, prepážka, úverový register, burza a obchodná stanica majú ešte starší vzhľad okna.
- **Ďalší krok**: pripomienky zakladateľa.
## 2026-12-26 – Ostatné budovy osady v novom štýle (modernizácia, 19. časť)
- **Stav**: zvyšných 21 druhov budov (126 plánov pre šesť zameraní) je prekreslených (`tools/art/civ/osada.py`, `docs/civilization/37`). Staré plány ostávajú pre uložené svety. Obrázky v katalógu sú nové.
- **Testy**: GameTesty Civilization (`civ_build_every_plan` postaví a zbúra každý plán vo všetkých smeroch), JUnit, snímky `REVIEW_SCENE=nove`, `nove_trade`.
- **Neoverené**: hranie rukou, chôdza ľudí v nových budovách počas dlhej hry; interiéry boli odfotené len pre jedno zameranie.
- **Ďalší krok**: pripomienky zakladateľa k budovám.

## Kasíno, 3. časť (26. 12.)
Pokojnejší vzhľad (textúry 16 × 16, menej ozdôb, jednoduchší Dare, trón, bar, lustre), Dare reaguje na hráča, gestá hráča pri hrách, vlastné zvuky. V hre natočené: chôdza a tanec Dareho, cesta za zakladateľom, hra hráča na automate a pri kolese. Zvuky sú vypočítané, v cloude ich nepočuť. Neskúšané: viac hráčov, výkon na cieľovom stroji. Ďalší krok: pripomienky zakladateľa.

## 2026-12-26 – Elite: opravy z hrania zakladateľa (1. z 5 častí prerábky Argosa)
- **Stav**: `docs/elite/11-argos.md`. B otvorí menu na Elite, brána domu sa otvára a zatvára, portál sa otáča s domom, pokojné mesto nebráni akume, prsteň po službe zmizne, na tróne vidno celú postavu, vejár je v dlani a rozvíja sa, palica a vejár len po premene.
- **Testy**: JUnit, GameTesty (nové `elite_gear`, `elite_portal`; `elite_manor` kontroluje aj bránu), snímky `REVIEW_SCENE=opravy`.
- **Neoverené**: hranie rukou.
- **Ďalší krok**: 2. časť (moci zakladateľa), potom amoky, akumovia, dom a rezidencia.

## Kasíno, 2. časť (26. 12.)
Prerobený Chrám Fortúny a živý Dare (docs/economy/59). Budova z vlastnej sady blokov, ALL IN je vysoká sála s trónom, barom a obrím kolesom, 30 ovocných automatov v štyroch druhoch, Dare s 14 pohybmi, gestá krupiérov a hostí. Testy `CasinoTest`, `casino_house`, `venue_audit`. Neskúšané rukou: chôdza Dareho za zakladateľom, hra na automate myšou. Ďalší krok: pripomienky zakladateľa.

## 2026-12-26 – Kasíno: Chrám Fortúny
- **Stav**: kasíno zakladateľa je v hre (`docs/economy/59`): budova so šiestimi miestnosťami, ruleta, blackjack, poker, automaty, recepcia, večer hostí, Dare a sekcia ALL IN, okno zakladateľa v hlavnom menu. Hrá sa rovno z účtu.
- **Testy**: JUnit (nový `CasinoTest`), GameTesty Economy (nový `casino_house`, `venue_audit` s kasínom), snímky `REVIEW_SCENE=kasino`.
- **Neoverené**: hranie rukou, viac hráčov naraz, dlhá hra, výkon na cieľovom stroji.
- **Ďalší krok**: pripomienky zakladateľa; Dare ako postava, keď budú amoky v hre.

## 2026-12-26 – Nezvyčajné mená zo slovenského kalendára (modernizácia, 18. časť)
- **Stav**: krstné mená mešťanov, obyvateľov osady, politikov a Prízrakových tvárí idú z jedného zoznamu 301 zriedkavých mien `economy/people/Calendar`; magnáti a ľudia z podvodných ponúk majú tiež také mená (jazykové súbory). Ľudia už zapísaní v osade si meno nechajú, noví a narodení dostanú nové.
- **Priezviská**: jeden zoznam `economy/people/Surnames` (40 častých slovenských, 30 rómskych rodín); šľachtické rody a magnáti majú svoje.
- **Testy**: JUnit (nový `CalendarTest`).
- **Neoverené**: hranie rukou.
- **Ďalší krok**: pripomienky zakladateľa k menám.

## 2026-12-26 – Ľudia v jednoduchom štýle (modernizácia, 17. časť)
- **Stav**: zakladateľ podrobné modely ľudí zamietol. Všetkých 71 odevov, účesy, tváre a veci do rúk sú prekreslené v štýle Vládcu svorky (`tools/art/ludia/ludia.py`, `docs/civilization/33`); 6 042 plôch namiesto 23 426. Vek a kolobeh ostali.
- **Testy**: JUnit (nový `people_stay_simple`), snímky `REVIEW_SCENE=vek`, `odevy`.
- **Neoverené**: hranie rukou, výkon na cieľovom stroji.
- **Ďalší krok**: žiadny; postavy kultu v krypte ostávajú, ako sú (zakladateľ 26. 12.).

## 2026-12-26 – Vek ľudí a kolobeh života (modernizácia, 16. časť)
- **Stav**: telo každého človeka zodpovedá veku v okne, ľudia mesta aj osady postupne starnú, zomierajú a prichádzajú noví (`docs/civilization/36`). 12 odevov, 16 účesov a 3 brady navyše.
- **Testy**: JUnit všetkých modov (nový `LifeTest`, 200-ročná simulácia osady), GameTest `mind_body`, snímky `REVIEW_SCENE=vek`.
- **Neoverené**: hranie rukou, dlhá hra v skutočnom svete. Magnáti a politici nestarnú (nemajú telo).
- **Ďalší krok**: tržnica, kostol, škola a dielne v novom štýle; sídla členov Elity po dokončení zakladateľa.
## 2026-12-26 – Dlaždicové menu, peniaze na obrazovke a vlastný sprievodca
- **Stav**: hlavné menu (B) má vľavo časti a vpravo stránky na jeden klik, pripnuté stránky, pás hore s krokom a peniazmi, ručné odškrtnutie kroku a výber cieľa (`docs/economy/58`). Osada, Štát, Elita a Kult majú vlastné časti cez `HubPages`.
- **Testy**: JUnit a GameTesty všetkých piatich modov, snímky so skutočným klikaním `REVIEW_SCENE=menu` (religion) v 1920 × 1080 a 1280 × 720.
- **Neoverené**: hranie rukou, anglické obrazovky, viac hráčov, okná ostatných šiestich členov Elity otvorené z dlaždíc.
- **Ďalší krok**: pripomienky zakladateľa.


## 2026-12-26 – Verejné budovy, kúpele a hry v aréne (modernizácia, 15. časť)
- **Stav**: radnica s idúcimi hodinami, pokladnica, krčma, kúpele a aréna v novom štýle; kúpele a aréna sú nové druhy pracovísk (`docs/civilization/35`). Celý koncept mesta je v kóde.
- **Testy**: JUnit, GameTesty Civilization (nové `civ_leisure_*`, `civ_build_every_plan` stavia 234 plánov), snímky `REVIEW_SCENE=verejne`, `verejne_trade`, `hry`.
- **Neoverené**: hranie rukou, viac hráčov, výkon na cieľovom stroji (aréna má asi 3 000 blokov).
- **Ďalší krok**: tržnica, kostol, škola a dielne v tom istom štýle; sídla členov Elity po dokončení zakladateľa.
## 2026-12-26 – Elite: obnova zničeného mesta
- **Stav**: čo zborí beh sentimonštra, sa zapamätá aj s obsahom a po jeho odvolaní sa dá vrátiť (`reign/Ruins`, `docs/elite/08`). Tlačidlo Obnoviť v okne G, záložka Sentimonštrá; príkaz `/elita obnova`.
- **Testy**: GameTesty `reign_*` (nový `reign_ruins`), snímky `REVIEW_SCENE=skaza`.
- **Neoverené**: hranie rukou, skaza v meste s bankou a obchodmi, veľmi veľká skaza (strop 60 000 blokov).
- **Ďalší krok**: koncept hrdinov proti Elite (`docs/elite/10-hrdinovia.md`), bez kódu, čaká na zakladateľa.

## 2026-12-26 – Mestské domy a ulice (modernizácia, 14. časť)
- **Stav**: 48 nových domov osady v štyroch podobách, ktoré sa na ulici striedajú, 33 blokov `town_*`, svetlá dlažba, vlajočky nad hlavnou ulicou a výber podoby v katalógu (`docs/civilization/34`).
- **Testy**: JUnit a GameTesty Civilization (`civ_build_every_plan` stavia všetkých 220 plánov), snímky `REVIEW_SCENE=domy`, `domy_trade`, `ulica`.
- **Neoverené**: hranie rukou, viac hráčov, výkon na cieľovom stroji.
- **Ďalší krok**: verejné budovy (radnica, pokladnica, krčma, tržnica) v tom istom štýle.

## 2026-12-26 – Ľudia mesta: moderný stredovek a antika (modernizácia, 13. časť)
- **Stav**: zakladateľ schválil „Ľudia aj domy“. Ľudia vo všetkých modoch (obyvatelia, úradníci, návštevníci, cudzie tváre Prízraka, stvorené bytosti, kuriéri kultu) majú nové telá, 56 odevov, 23 účesov a veci v rukách (`docs/civilization/33`).
- **Testy**: JUnit všetkých modov (nový `WardrobeTest`), snímky `REVIEW_SCENE=odevy` (civilization) a `prizrak` (elite).
- **Neoverené**: hranie rukou, výkon na cieľovom stroji. Tanec v paláci má ešte starý vzhľad.
- **Ďalší krok**: domy a ulice osady v tom istom štýle.

## 2026-12-26 – Religion: ľudia kultu cez GeckoLib (modernizácia, 12. časť)
- **Stav**: všetkých 35 postáv kultu (7 hodností × 5 bohov) má nové hladké modely s kĺbmi, ohybným rúchom a plášťom a vlastné pohyby: pokoj, gesto hodnosti, chôdza, kľak, úklon, zrod (`elite/client/mesh`, `docs/religion/05` časť Kód). Nové podobenky v okne kultu. Len mužské páry a vzdelanejší gayovia sú v kóde (`docs/civilization/31`; 199 GameTestov Civilization prešlo). Koncept ľudí, ulice a desiatich domov (moderný stredovek a antika bez telefónov, `docs/civilization/33`) čaká na rozhodnutie zakladateľa, v kóde nie je.
- **Testy**: JUnit (nový `PeopleModelTest`), GameTesty Religion, snímky `REVIEW_SCENE=postavy` a `sudca`.
- **Neoverené**: hranie rukou, výkon na cieľovom stroji.
- **Ďalší krok**: kuriéri kultu a ďalšie zložité postavy okrem zakladateľa tou istou cestou; ľudia a domy mesta po odpovedi zakladateľa.

## 2026-12-26 – Governance: zbúranie Štátneho domu (modernizácia, 11. časť)
- **Stav**: hlava štátu zbúra Štátny dom v okne štátu na dva kliky (`StateHouse.raze`, `docs/governance/12`), peniaze sa nevracajú, udalosť je v kronike.
- **Testy**: GameTest `gov_state_house`, snímky `REVIEW_SCENE=dom`.
- **Neoverené**: hranie rukou, viac hráčov.
- **Ďalší krok**: sídla ostatných členov Elity po dokončení zakladateľa.

## 2026-12-26 – Okná všetkých modov na úzkej obrazovke (modernizácia, 10. časť)
- **Stav**: okná Economy, Civilization, Governance, Religion a kolesá Elity prezreté na obrazovke 16 : 10 (1152 × 720) po anglicky, časť Economy aj po slovensky. Opravených asi 30 orezaných textov, nečitateľná vybraná právna forma pri založení firmy, prekrytie rady a hlásenia pri emisiách, prázdne číslo terminálu. Holuby sa dopĺňajú až po načítaní okolia. Stavebná sada je spísaná v skille `realms-stavby`.
- **Nástroje**: `REVIEW_SIZE=1152x720` pre snímky, scéna `okna` (Economy bez blokov), ukážkové dáta scén `firmy` a `m5` opravené po prepočte cien.
- **Testy**: JUnit všetkých modov, GameTesty na GitHube.
- **Neoverené**: hranie rukou, viac hráčov, výkon na cieľovom stroji. Dlhé vlastné mená firiem sa v zozname pečate skrátia (celé sú v podrobnostiach).
- **Ďalší krok**: sídla ostatných členov Elity po dokončení zakladateľa, tlačidlo na zbúranie Štátneho domu.

## 2026-12-25 – Civilization: holuby a husi (modernizácia, 9. časť)
- **Stav**: na námestí osady prilietajú holuby, pri statku sú husi (`world/BirdService`, `world/BirdEntity`, `docs/civilization/32`), cez GeckoLib, s vlastnými zvukmi.
- **Testy**: JUnit a GameTesty Civilization (nový `civ_birds`), snímky `REVIEW_SCENE=vtaky`.
- **Neoverené**: ako znejú zvuky, hranie rukou, výkon na cieľovom stroji.
- **Ďalší krok**: okná všetkých modov na úzkej obrazovke.

## 2026-12-25 – Governance: Štátny dom (modernizácia, 8. časť)
- **Stav**: štát si dá postaviť Štátny dom so všetkými štátnymi blokmi, platí ho pokladnica (`governance/world/StateHouse`, `docs/governance/12`). Systém budov z Economy vie stavať aj pre iné mody (`economy/world/VenueSponsor`). Okno štátu má riadok na stavbu, sprievodca krok.
- **Testy**: JUnit Economy a Governance, 79 GameTestov Economy, 102 Governance (nový `gov_state_house`), snímky `REVIEW_SCENE=dom`.
- **Neoverené**: hranie rukou, dvaja hráči, tlačidlo na zbúranie domu chýba.
- **Ďalší krok**: tvory v Civilization, okná na úzkej obrazovke.

## 2026-12-25 – Religion: gestá kultu a zariadenie krypty (modernizácia, 7. časť)
- **Stav**: každá hodnosť kultu má vlastné gestá v pokoji (`CultistRenderer.gesture`), pivnica a cely majú skutočný nábytok (`CryptPlan`, verzia 4). Sála zakladateľa bez zmeny.
- **Testy**: JUnit a 162 GameTestov Religion, snímky `REVIEW_SCENE=sudca`.
- **Neoverené**: hranie rukou, krypty v starých svetoch.
- **Ďalší krok**: budova štátu v Governance, tvory v Civilization, okná.

## 2026-12-25 – Tváre a rozmanitá populácia (modernizácia, 6. časť)
- **Stav**: ľudia nemajú nos z kocky, viac tvárí a účesov, mená z ďalekých krajov, páry rovnakého pohlavia vidno na karte aj na večernej prechádzke (`docs/civilization/31`).
- **Testy**: JUnit (nové `peopleLoveWhomTheyLove`, `facesAreVaried`), GameTesty Civilization, snímky `REVIEW_SCENE=tvare`.
- **Neoverené**: hranie rukou, dlhší beh s hráčmi.
- **Ďalší krok**: tvory v Civilization, Religion, Governance, okná.

## 2026-12-25 – Civilization: nábytok a zariadenie stavieb (modernizácia, 5. časť)
- **Stav**: 36 nových kusov nábytku (`content/Furniture`), zariadených 131 stavieb osady (`tools/art/civ/zariadenie.py`, `docs/civilization/30`).
- **Testy**: JUnit a 196 GameTestov Civilization, snímky `REVIEW_SCENE=zariadenie`. `civ_family_days` náhodne padal na chorom človeku so smútkom, hranica je teraz skutočné minimum 44.
- **Neoverené**: hranie rukou, výkon na cieľovom stroji, prestavba starých svetov (stoja podľa starého plánu).
- **Ďalší krok**: tváre ľudí bez nosa z kocky, rozmanitejšia populácia, potom Religion, Governance a okná.

## 2026-12-25 – Opravy z hrania (večer)
- **Stav**: posuvné trojdielne dvere v Centrálnej banke, rozhovor s obyvateľmi osady na karte človeka, plagát predajne na tabuli, 21 budov pre ostatné typy firiem, zrozumiteľná rada o konkurencii, tvory po zásahu sčervenejú (`docs/economy/56`).
- **Testy**: JUnit všetkých modov; GameTesty Economy 79 (nový `sliding_door`, `venue_audit` prešiel aj cez 21 nových budov), Civilization 197, Governance 101, Elite 166, Religion 161. `civ_ring_thousand` (meranie rýchlosti) padol raz pri plne zaťaženom stroji, samostatne prešiel. Snímky `REVIEW_SCENE=opravy`, `prehliadka`, `cb`, `clovek`, `hmyz`.
- **Neoverené**: hranie rukou, viac skutočných hráčov, výkon na cieľovom stroji.
- **Ďalší krok**: pripomienky zakladateľa; chyby Elity rieši vlákno zakladateľa.

## 2026-12-25 – Elite: podoba skutočných členov (modernizácia, 4. časť)
- **Stav**: člena, ktorý nie je zakladateľ, vidia ostatní v podobe jeho pozície; kláves premeny ju prepína (`Trial.sync`, `Order.civil`). Zakladateľ bez zmeny.
- **Testy**: 17 GameTestov `elite_*` a nový `elite_member_look`.
- **Neoverené**: dvaja skutoční hráči na dvoch počítačoch.
- **Ďalší krok**: modernizácia všetkých modov: stavby a zariadenie osady, krypty, budov štátu, okná.

## 2026-12-25 – Okná a lístky mocí na úzkych obrazovkách (modernizácia, 3. časť)
- **Stav**: `FramedScreen.fit` (okno sa neoreže pri 16 : 10), `Ui.corner` (lístok moci neprekrýva výbavu), oprava pádu Sudcovho okna, keď pri ňom nikto nestojí, kratšie anglické texty.
- **Testy**: 6 GameTestov `judge_*`, 30 snímok okien šiestich členov po slovensky a po anglicky pri 1152 × 720 s automatickou mierkou.
- **Neoverené**: zakladateľov lístok (`PlumeHud`) má rovnaké prekrývanie, nezmenený, robí sa vo vlákne zakladateľa; skutočný MacBook.
- **Ďalší krok**: sídla ostatných členov podľa `docs/elite/04` až po dokončení zakladateľa; spoločná stavebná sada.

## 2026-12-25 – Nábytkové mody a kreslá v Centrálnej banke (modernizácia, 2. časť)
- **Stav**: stoličky a kreslá v budovách sa vymenia za kusy z Macaw's a Paladin's Furniture, keď sú nainštalované (`world/GuestFurniture`, `docs/economy/55`); v Centrálnej banke pribudlo sedenie pre zákazníkov. Architekt mysle má pri premene tyrkysové častice.
- **Testy**: JUnit a 78 GameTestov Economy (`central_walk` našiel kreslá v ceste ku schodom veže, presunuté do výklenku), snímky `REVIEW_SCENE=sedenie` s modmi aj bez nich.
- **Neoverené**: hranie rukou, odobratie modu zo sveta, výkon na cieľovom stroji.
- **Ďalší krok**: okná členov Elity pri rôznych mierkach, zariadenie sídiel členov.

## 2026-12-25 – Elite: pohyb, premeny, koleso a tvory (modernizácia, 1. časť)
- **Stav**: Player Animation Library a GeckoLib, 19 giest, premena šiestich členov (`Metamorph`), jedno koleso mocí (`Wheel`), štyri tvory Vládcu svorky s kĺbmi, vlastné zvuky premien, katalóg knižníc (`docs/dev/kniznice.md`). Zakladateľ bez zmeny. Zápis `docs/elite/09`.
- **Testy**: JUnit Economy a Elite (nové `MotionTest`, `MovesTest`), všetkých 165 GameTestov Elite, snímky a videá `REVIEW_SCENE=pohyb`, `kolesa`, `tvory`.
- **Neoverené**: zvuky nikto nepočul, dvaja skutoční hráči, výkon na cieľovom stroji, vyzeranie členov, ktorí nie sú zakladateľ (server ich podobu ešte neposiela).
- **Ďalší krok**: vybavenie budov podľa nábytkových modov pre 26.1.2 (vzorkovňa `REVIEW_SCENE=vzorkovna`), prvá banka; potom sídla členov.

## 2026-12-25 – Veriaci po meste
- **Stav**: `world/TownLife` + `content/Townsman` (hľadanie cesty, bez dedinčanského rozumu), odznak mory, miesta mesta cez `CityApi.places` (`Seat` má `center`).
- **Testy**: build, 158 Religion GameTestov 8× po sebe, snímky `mesto/veriaci`, `mesto/odznak`. Testy kultu medzi sebou čistia telá aj zážitky ľudí.
- **Neoverené**: chôdza v zložitom meste (ploty, schody), viac hráčov, výkon na cieľovom stroji.
## 2026-12-25 – Elite: páv a mora, moci zakladateľa
- **Stav**: palica s čepeľou, vejár, osem mocí na kolese (R), pätnásť sentimonštier s pravidlom, údelom a slabinou, pierko v predmete, virárium s dennou a nočnou polovicou (`docs/elite/08`). Stvorenie bytostí a starý chov sú preč.
- **Testy**: JUnit `FlockTest`, všetkých 165 GameTestov Elite, snímky `REVIEW_SCENE=pav`.
- **Neoverené**: hranie rukou, dvaja skutoční hráči, prestavba viraria v starom svete, výkon na cieľovom stroji.
- **Ďalší krok**: pripomienky zakladateľa; potom súhlas hráča s akumou a Dvojník skutočného hráča.

## 2026-12-25 – Kult zakladateľa podľa nového konceptu
- **Stav**: nové kostýmy, 1. úroveň za 2 000 €, zlatý salón a palácik, pápežov úrad, hlas na diaľku (K), denný život ľudí v krypte (`docs/religion/05`).
- **Testy**: build Religion, 157 GameTestov, snímky `tools/review/capture.sh religion sk_sk`. `cult_dark` raz spadol na cudzom predmete v susedstve testu, opakovane prešiel.
- **Neoverené**: hranie rukou, viac hráčov, staré svety s 1. úrovňou.
- **Ďalší krok**: pripomienky Šimona; potom obyvatelia kultu v meste.

## 2026-12-25 – Pripomienky z testovacieho PDF
- **Stav**: trezorové dvere, prepážky bánk, nový lev a textúry CB, spoločný obrys väčších predmetov, jeden kus z každého väčšieho bloku (`docs/economy/54`); vlastná banka a investičná bez stropov, so zápornými hodnotami, odhadom počtu ľudí a radami (`docs/economy/51`); ovplyvňovanie volieb, vojsko len na mapovom stole (`docs/governance/11`).
- **Testy**: JUnit Economy a Governance, GameTesty `vault_door`, `big_blocks_drop_once`, `gov_campaign_money`, snímky `trezor`, `cb`, `pbank`.
- **Neoverené**: hranie rukou, viac skutočných hráčov, výkon na cieľovom stroji.
- **Ďalší krok**: čo Šimon nájde pri hraní.

## 2026-12-25 – Elite: stredne podrobné podoby členov
- **Stav**: Prízrak, Architekt mysle a Sudca prekreslení v mierke Nekromanta (`tools/art/elite/vox/mid.mjs`), Dimenzionista vyladený. Schopnosti bez zmeny. Zápis `docs/magic/elite/phantom-1.md`.
- **Testy**: build Elite, snímky `REVIEW_SCENE=clenovia`.
- **Neoverené**: hranie rukou, výkon na cieľovom stroji.
- **Ďalší krok**: pripomienky zakladateľa k podobám.

## 2026-12-25 – Elite: Vládca svorky, 1. časť (svorka, Alfa, moci)
- **Stav**: svorka bez krotenia, osem mocí na klávese R s kolesom, okno Svorka (`Skin.PACK`), štyri vlastné tvory v prírode, jazda a let, štyri aspekty, stopy, hranica, brána, sprievodca a skúšanie členov. Všetkých sedem členov Elity je tým hrateľných (1. časti). Zápis `docs/magic/elite/beastlord-1.md`.
- **Testy**: JUnit `BeastlordTest`, GameTesty `beast_*` (10), snímky `REVIEW_SCENE=svorka` a `clenovia`.
- **Neoverené**: hranie rukou, dvaja skutoční hráči, výkon na cieľovom stroji.
- **Ďalší krok**: pripomienky zakladateľa; potom 2. časti (prastará svorka a sídlo Vládcu, súboj myslí, Podsvetie Nekromanta) a členstvo cez podniky.

## 2026-12-25 – Elite: Architekt mysle, 1. časť (hlavy, spomienky, sny)
- **Stav**: šesť mocí na klávese R s kolesom, Mesto mysle (`Skin.MIND`) s tromi vrstvami mysle, zamykanie a vkladanie spomienok, skladanie snov (19 200 kombinácií), mentálny zrak, kresby vo svete, sprievodca a zapojenie do skúšania členov. Zápis `docs/magic/elite/architect-1.md`.
- **Testy**: JUnit `ArchitectTest`, GameTesty `architect_*`, snímky `REVIEW_SCENE=architekt`.
- **Neoverené**: hranie rukou, dvaja skutoční hráči, výkon na cieľovom stroji.
- **Ďalší krok**: Vládca svorky (`docs/magic/elite/beastlord.md`); pre Architekta súboj myslí v bludisku.

## 2026-12-25 – Noviny ako skutočné noviny
- **Stav**: čítanie všetkých novín (EliNews, mestské, hráčove) je papierový list: názov v hlavičke, veľký titulok, stĺpce zarovnané na oba okraje, čiernobiela rytina, inzerát v rámiku, na titulke aj ceny z trhu. Tajná strana je na čiernom papieri. Zápis `docs/economy/28-ui-system.md`.
- **Testy**: snímky `m4` (economy) a `polnoc` (elite), GameTesty v CI.
- **Neoverené**: hranie rukou, Mac, anglické obrazovky.
- **Ďalší krok**: pripomienky Šimona.

## 2026-12-25 – Pečať a rady pre podnik
- **Stav**: cisárska pečať prerobená (môj podnik, rady, posuvník), rady aj v hlavnom menu, krok v sprievodcovi. Zápis `docs/economy/53`.
- **Testy**: JUnit `CommerceTest` (rady), GameTesty Economy, snímky `REVIEW_SCENE=pecat tools/review/capture.sh economy sk_sk`.
- **Neoverené**: hranie rukou, viac hráčov, presnosť odhadov zisku v dlhšej hre, Mac.
- **Ďalší krok**: rady pre banku, poisťovňu a ďalšie firmy bez predajne.

## 2026-12-25 – Religion: kult Prízraka
- **Hotové:** piaty boh so všetkými hodnosťami, divadlo, maskéreň, straka, herci (požičaná tvár, čakanie po strhnutí 60 až 10 s) a príkaz Škandál. Zápis `docs/religion/05-kult-v-hre.md`.
- **Overené:** JUnit, 155 GameTestov Religion (nový `cult_phantom`), 161 GameTestov Elite, snímky `REVIEW_SCENE=prizrak`.
- **Neoverené:** hranie rukou, viac hráčov, Mac, členitý terén.
- **Ďalší krok:** kult Architekta mysle, potom Vládcu svorky.

## 2026-12-25 – Religion: kult Dimenzionistu
- **Hotové:** štvrtý boh so všetkými hodnosťami, hvezdáreň, obchod s mapami, lastovička, strážcovia brán (sila siete 10 až 15, hlásenie cudzích prechodov) a príkaz Odlúčiť. Zápis `docs/religion/05-kult-v-hre.md`.
- **Overené:** JUnit, 154 GameTestov Religion (nový `cult_dimen`), 161 GameTestov Elite, snímky `REVIEW_SCENE=dimenzionista`.
- **Neoverené:** hranie rukou, viac hráčov, Mac, členitý terén.
- **Ďalší krok:** kult Prízraka, potom Architekta mysle a Vládcu svorky.

## 2026-12-25 – Religion: kult Sudcu
- **Hotové:** tretí boh so všetkými hodnosťami, súdna sieň, notárska kancelária, sova, prisažní svedkovia a príkaz Zmierenie napojené na Sudcovu knihu (`JudgeService.truce`). Zápis `docs/religion/05-kult-v-hre.md`.
- **Overené:** JUnit, 153 GameTestov Religion (nový `cult_judge`), 161 GameTestov Elite, snímky `REVIEW_SCENE=sudca`.
- **Neoverené:** hranie rukou, viac hráčov, Mac, členitý terén.
- **Ďalší krok:** kult Dimenzionistu, potom Prízraka, Architekta mysle a Vládcu svorky.

## 2026-12-25 – Religion: kult Nekromanta a kostra pre viac bohov
- **Hotové:** `core/God` a `core/Words` (viac kultov naraz, staré svety sa načítajú), kult Nekromanta so všetkými hodnosťami, kostnica, pohrebníctvo, havran, zasvätené duše napojené na `NecroService.offer`. Zápis `docs/religion/05-kult-v-hre.md`.
- **Overené:** JUnit, 152 GameTestov (nový `cult_necro`), snímky oboch kultov z hry.
- **Neoverené:** hranie rukou, viac hráčov, Mac, členitý terén.
- **Ďalší krok:** kult Sudcu, potom Dimenzionistu, Prízraka, Architekta mysle a Vládcu svorky podľa postupu v `05`.

## 2026-12-25 – Religion: jednohubky a 3. až 5. úroveň kultu
- **Stav**: zbierka, spoveď, mora na okne, úkryt; biskup, krycí obchod v meste, archív tajomstiev, tri príkazy naraz; kardinál s kabinetom a štyrmi mocami, arcikardinál so sieňou zasadnutí a príkazom na okolie cieľa. Kult zakladateľa má v hre všetky hodnosti. Zápis `docs/religion/05-kult-v-hre.md`.
- **Testy**: JUnit `CultTest`, GameTesty Religion (nové `cult_shop`, `cult_council`), snímky `tools/review/capture.sh religion sk_sk`. Pozemky testov kultu sa pred testom čistia, lebo si navzájom prekážali.
- **Neoverené**: hranie rukou, viac hráčov, Mac, obchod v členitom teréne.
- **Ďalší krok**: kulty ostatných členov podľa tejto kostry.

## 2026-12-25 – Čistá tma: nový vzhľad všetkých okien
- **Stav**: Šimon vybral smer B Čistá tma (`docs/economy/28-ui-system.md`). Prerobený spoločný základ (`client/ui/{Ui,Skin,UiButton,FramedScreen}`), tým aj všetky okná Economy, Civilization, Governance, Religion a Elite vrátane EliNews; skúšanie členov má nové rozloženie s veľkou postavou v strede. Písmo Inter namiesto Source Serif 4. V prehľade trhu sa mená firiem prekladajú (predtým ukazoval kľúče).
- **Testy**: `./gradlew build` (357 JUnit), GameTesty všetkých modov v CI, snímky z hry: economy (`m2` až `m5`, `burza`, `pbank`, `zapisnik`, `npc`), governance (90 okien), civilization (`osada`, `praca`, `peniaze`…), elite (`okno`, `clenovia`, `nekromant`, `dimenzionista`, `polnoc`).
- **Neoverené**: hranie rukou, Mac, anglické obrazovky.
- **Ďalší krok**: pripomienky Šimona; pečať (`SealScreen`) robí vlákno stavieb.

## 2026-12-25 – Elite: schopnosti zakladateľa (Autorita, Esencia)
- **Stav**: ponuka moci, 12 totožností, rozkazy, prevzatie tela, stvorené bytosti, ultrakuma a amok, presun, projekcia. Zápis `docs/elite/07-autorita-a-esencia.md`.
- **Testy**: JUnit `ReignTest`, 8 GameTestov `reign_*` (132 v module), snímky `REVIEW_SCENE=autorita|moci tools/review/capture.sh elite sk_sk`.
- **Neoverené**: hranie rukou, viac hráčov, výkon so 40 služobníkmi, Mac, rovnováha čísel.
- **Dom**: prerobený v duchu sídla Gabriela Agresta (`tools/art/elite/astral/home.py`), GameTest `elite_manor`, snímky `REVIEW_SCENE=dom`.
- **Ďalší krok**: zvyšné totožnosti a Supreme podľa slova zakladateľa.

## 2026-12-25 – Elite: Sudca, 1. časť (prísahy a zákon)
- **Stav**: šesť mocí na klávese R s kolesom, päť druhov prísah s kauciou a trestom, Súdna sieň (`Skin.OATH`), Moje prísahy pre obyčajného účastníka, kruhy zákona, reťaz so zvitkom, znak a ochrana vo svete, sprievodca a zapojenie do skúšania členov. Zápis `docs/magic/elite/judge-1.md`.
- **Testy**: JUnit `JudgeTest`, GameTesty `judge_*`, snímky `REVIEW_SCENE=sudca`. Testy `civ_ring_money` a `mind_folk` už nezávisia od náhody ani od iných testov.
- **Neoverené**: hranie rukou, dvaja skutoční hráči, prísaha o dani v živom štáte, výkon na cieľovom stroji.
- **Ďalší krok**: moci Architekta mysle.

## 2026-12-25 – Elite: Prízrak, 1. časť (tváre a klamy), podoby Architekta a Sudcu
- **Stav**: Prízrak má šesť klamov na klávese R s kolesom, Sieň zrkadiel (`Skin.MASK`), vymyslené aj ukradnuté tváre s vlastnou povesťou u ľudí, sprievodcu a zapojenie do skúšania členov. Podoba Prízraka je doladená (8 866 plôch namiesto 24 199), Architekt mysle a Sudca majú v hre podobu. Odevy ľudí sú spoločné v `economy/client/people/Outfits`. Zápis `docs/magic/elite/phantom-1.md`.
- **Testy**: JUnit `PhantomTest`, GameTesty `phantom_*` (125 zo 125 v module), snímky `REVIEW_SCENE=prizrak` a `REVIEW_SCENE=clenovia`.
- **Neoverené**: hranie rukou, viac hráčov (ako klam vidí skutočný druhý hráč), výkon na cieľovom stroji, Mac.
- **Ďalší krok**: moci Sudcu a Architekta mysle; pre Prízraka Maškaráda; pre Nekromanta Podsvetie.

## 2026-12-25 – Kontrola budov podnikov
- **Stav**: 28 budov podnikov a burza skontrolované a opravené (úzke dverné rámy, výťahy, chýbajúce dvere, zastavané schodiská, zamurované povaly). Zápis `docs/economy/52`.
- **Testy**: GameTesty Economy vrátane nového `venue_audit`, snímky `REVIEW_SCENE=prehliadka tools/review/capture.sh economy sk_sk`.
- **Neoverené**: hranie rukou, Mac. Opravy plánov sa prejavia len pri nových stavbách.
- **Ďalší krok**: ostatné stavby osady v štýle nových domov, keď zakladateľ potvrdí ich vzhľad.

## 2026-12-25 – Religion: Kult ožije, 2. časť
- **Stav**: pápež zrodený z podstaty boha, prácu robia ľudia pod ním; trón, oslovenie, zvuky, znak na dome, nočný sprievod, týždenný peňažný dar, listy po more, pozdrav, stena vyvolených, tajný východ. Zápis `docs/religion/05-kult-v-hre.md`.
- **Testy**: JUnit `CultTest`, GameTesty Religion (nové `cult_life`, `cult_mark`, `cult_small`), snímky `tools/review/capture.sh religion sk_sk`.
- **Predpoklady**: štyri dary zaplatia jednu dotáciu na udržanie, sviečky horia 28 dní.
- **Neoverené**: hranie rukou, zvuky sluchom, viac hráčov, Mac, krypta v kopcoch.
- **Ďalší krok**: pripomienky zakladateľa, potom kulty ostatných členov alebo vyššie úrovne.

## 2026-12-25 – Elite: dom zakladateľa, Astrál pre dvoch, chov, nový palác
- **Stav**: dom vo svete ľudí, súkromný Astrál s hráčom alebo človekom, chov v šiestich hniezdach, prerobené vnútro paláca na Dvore Siedmich, doladené podoby (kabát zrušený). Zápis `docs/elite/04-astral.md`.
- **Testy**: JUnit a GameTesty Elite, snímky `REVIEW_SCENE=dom|spojenie|sidlo|styl tools/review/capture.sh elite sk_sk`.
- **Neoverené**: hranie rukou, dvaja skutoční hráči v Astráli, dom v členitom teréne, Mac.
- **Ďalší krok**: pripomienky zakladateľa, potom ultrakuma a Esencia; domy ostatných členov až na jeho pokyn.

## 2026-12-25 – Religion: Kult Siedmich, 1. časť (kult zakladateľa)
- **Stav**: nový mod `realms_religion`. Výber pápeža, krypta v dvoch úrovniach, ľudia, dotácie, príkazy, príprava ľudí, obrad, prienik s EliNews, okno a sprievodca. Zápis `docs/religion/05-kult-v-hre.md`.
- **Testy**: JUnit `CultTest`, GameTesty `cult_found/crypt/subject/money/orders/secret`, snímky `tools/review/capture.sh religion sk_sk`.
- **Predpoklady**: všetky čísla sú návrh; kult má zatiaľ len zakladateľ.
- **Neoverené**: hranie rukou, viac hráčov, Mac, krypta v kopcoch.
- **Ďalší krok**: kulty ostatných členov a vyššie úrovne podľa zadania.

## 2026-12-25 – Elite: noviny EliNews, 1. časť
- **Stav**: noviny zakladateľa porazia ostatné (čitatelia, dôvera, denné vydanie, zisk), štyri pocity bez ceny a bez stopy, tajná strana. Zápis `docs/elite/06-noviny.md`.
- **Testy**: JUnit `PowerTest`, GameTest `elite_press`, snímky `REVIEW_SCENE=polnoc`.
- **Predpoklady**: výhoda len pre zakladateľa, správy ostávajú pravdivé (mení sa len pocit a účinok titulky).
- **Ďalší krok**: atramenty ostatných členov podľa zakladateľa.

## 2026-12-25 – Elite: Dimenzionista, 1. časť (moci, brány, kotva)
- **Stav**: osem vlastných mocí na klávese R s kolesom, trvalé brány medzi miestami aj svetmi s prístupom a mýtom, dočasné skladanie priestoru, priestorová kotva pre ostatných, Astroláb, okno vo vzhľade Medzipriestoru (`Skin.RIFT`), sprievodca, zapojenie do skúšania členov. Zápis `docs/magic/elite/dimensionist-1.md`.
- **Testy**: JUnit `DimenTest`, GameTesty `dimen_rules/gate/gate_guests/powers/anchor` (116 zo 116 v module), snímky `REVIEW_SCENE=dimenzionista tools/review/capture.sh elite sk_sk`.
- **Neoverené**: hranie rukou, viac hráčov a PvP, prechod medzi svetmi v teste (testuje sa v jednom svete), výkon viacerých brán na cieľovom stroji, Mac.
- **Ďalší krok**: Prízrak podľa `docs/magic/elite/phantom.md`; pre Dimenzionistu Doména, Hranica zóny a logistika.

## 2026-12-25 – Elite: skúšanie členov
- **Stav**: okno Členovia Elity (kláves N, hlavné menu, sprievodca). Zakladateľ sa kedykoľvek prepne na iného člena, kým pozícia nemá hráča. Hrateľný je Zakladateľ a Nekromant (3D podoba v karmínovej a tyrkysovej), Dimenzionista a Prízrak majú schválenú podobu, schopnosti ešte nie. Zápis `docs/elite/05-skusanie.md`.
- **Testy**: JUnit Elite, GameTesty Elite (z toho `elite_trial`, `elite_trial_yield`), snímky `REVIEW_SCENE=clenovia tools/review/capture.sh elite sk_sk`.
- **Neoverené**: hranie rukou, viac hráčov naraz, anglické obrazovky, výkon Prízraka (24 199 plôch) na Macu.
- **Ďalší krok**: schopnosti Dimenzionistu a Prízraka (vlákno Nekromanta), podoba Sudcu a Architekta mysle; ďalší člen sa pripojí cez `trial/Member`.

## 2026-12-25 – Elite: Nekromant, 1. časť (Kosa, duše, armáda)
- **Stav**: Kosa smrti (vlastný 3D model, 383 kvádrov, dve farby), duše po zabitých, klietka na tri vzácne duše, vojaci zo šiestich druhov nemŕtvych, koleso rozkazov, okno Nekromanta vo vzhľade krypty, sprievodca. Zápis `docs/magic/elite/necromancer-1.md`. Koncepty Dimenzionistu (2. verzia) a Prízraka zakladateľ schválil 25. 12. o 03:16.
- **Testy**: JUnit `NecroTest`, GameTesty `necro_army/gear/fall/scythe/limit` (všetkých 109 v module prešlo), snímky `REVIEW_SCENE=nekromant tools/review/capture.sh elite sk_sk`.
- **Neoverené**: hranie rukou, viac hráčov a PvP, výkon plnej armády na cieľovom stroji, Mac, sila Kosy v dlhšom boji.
- **Ďalší krok**: prepojenie so skúšaním členov (`sk.realms.elite.trial`), potom Dimenzionista podľa `docs/magic/elite/dimensionist.md`; pre Nekromanta Podsvetie so sochami a členstvo cez podniky (`docs/elite/03-clenstvo.md`).

## 2026-12-25 – Zakladateľ Elity nanovo (postava, palica, hmyz, okno)
- **Stav**: obe podoby a palica sú voxelové modely 3 až 4 kocky na bod (`tools/art/elite/vox`, vykresľuje `client/voxel`), 12 pôvodných druhov môr a motýľov (druh si pamätá hmyz aj palica), okno ako sieň siedmich: maľovaný rám, záložky s ikonami, portréty podôb, zbierka druhov, stôl siedmich. Titul „Boh emócií, premeny a stvorenia“. Zápis `docs/elite/02`, časť 9.
- **Testy**: build a JUnit Economy, Governance, Elite; GameTesty 104; snímky `tools/review/capture.sh elite sk_sk` (38, bez chýb; jednotlivo `REVIEW_SCENE=hmyz|podoba|premena|okno`). Vzhľad postavy a palice zakladateľ schválil 25. 12. na renderoch.
- **Neoverené**: hranie rukou, viac hráčov, Mac, výkon s viacerými zakladateľskými postavami naraz.
- **Ďalší krok**: astrálny svet (palác na lietajúcom ostrove, sieň siedmich).

## 2026-12-25 – Elite hýbe svetom (Economy, Civilization, Governance)
- **Stav**: výsadné meno zakladateľa vo financiách (`economy/api/Prestige`: banka povesť od 90, poisťovňa záujem 150 %, investičná spoločnosť dôvera od 90 %; len zakladateľ), lacnejší úver firmám členov. Záložky Svet a Meno v okne Elity: amok prinesie miestu pokoj, akuma strach (`elite/world/Influence` nad `Folk`/`Minds`), akuma pohne hlasovaním v štáte (`GovernanceApi.openMotions/sway`, `Motion.sway`). Zakladateľ vidí do ľudí. Háčik `elite/api/EliteApi` pre Religion. Zápis `docs/elite/03`.
- **Testy**: JUnit `PrestigeTest`, `GraftTest.foreignSwayMovesVotes`; GameTesty `elite_world`, `elite_name`; snímky `tools/review/capture.sh elite sk_sk`.
- **Neoverené**: vyváženie (či banka zakladateľa nevytlačí ostatné), hranie rukou, viac hráčov, Mac.
- **Ďalší krok**: ovládanie jedného človeka (okno emócií, ponuka moci, ultrakuma), prednosť pri zákazkách, emócie mešťanov do míňania.

## 2026-12-25 – Čísla bez stropu, vývoj trhu, ľudia REALMS a pečať (vetva `claude/project-thread-jyna91`)
**Stav:** prvá časť prerábky, zlučuje sa po zelenom CI. Zápisy: [docs/economy/50](../economy/50-ludia-realms-a-pecat.md) (ľudia, pečať, prevzaté z vetvy `wgexvm`) a [docs/economy/51](../economy/51-cisla-bez-stropu-a-vyvoj-trhu.md).
**Zmeny:** úroky, poplatky a ceny bez „rozumných“ stropov s varovaním, strana Trh v hlavnom menu, pečať (Moje, hľadanie, tlačidlá s %), spoločný človek REALMS v Economy (postavy, doplnky), ľudia namiesto dedinčanov v budovách Economy.
**Testy:** JUnit, GameTesty Economy 71/71, Civilization 187/187, Governance 92/92; snímky `zapisnik`, `pbank`, `m4`.
**Neoverené:** ručné hranie, vlastné % v nebankovke, fonde a trhovisku na obrázku (len kompilácia a testy servera), Mac.
**Ďalší krok:** stavby osady (hĺbka, detaily), výraznejšie siluety ľudí, vojaci, zoznam slabých modelov podľa `realms-vizualny-styl`, nový ZIP.

## 2026-12-25 – Spoločný človek (myseľ NPC) pre Elitu
- **Stav**: obyvatelia osád, mešťania, magnáti a politici sú jeden druh človeka so stálym ID, povahou, emóciami, pamäťou a vzťahmi (`sk.realms.economy.mind`). Emócie menia spokojnosť, výkon, hlasovanie a vzťahy magnátov. Karta človeka s rozhovorom, krok v sprievodcovi. Rozhranie pre Elitu: vnútenie a potlačenie emócií, ponuka moci s odpoveďou, puto, úprava pamäti, hľadanie na diaľku. Zápis `docs/economy/50`.
- **Testy**: GameTesty Economy a Governance 97 spolu (`mind_*`, `gov_people`), Civilization 193 aj s nimi (`civ_mind`), JUnit `MindTest`; plný JUnit v CI. Snímky `REVIEW_SCENE=clovek`.
- **Neoverené hraním**: dlhodobé vyváženie (koľko hádok a priateľstiev za rok), viac hráčov, Mac.
- **Ďalší krok**: ovládanie emócií a ponuka moci v okne zakladateľa (mod Elite), emócie mešťanov do ich míňania, hlasovanie ovládnutého politika na príkaz.

## 2026-12-25 – Elite: úroveň vzhľadu zakladateľa
- **Stav**: po pripomienke zakladateľa prerobená premena v kŕdli (3D hmyz, znak, záblesk, zvuk), skiny 256×256 so svietiacimi očami, 3D doplnky podôb (`RegaliaModel`), 3D palica, okno v novom vzhľade `Skin.ELITE`. Akumy fialové, amoky ružové. Zápis `docs/elite/02`.
- **Testy**: build Economy + Elite, GameTesty 76 (5 Elite), snímky `tools/review/capture.sh elite sk_sk` (26, bez chýb).
- **Neoverené**: hranie rukou, viac hráčov, Mac, zvuk (cloud nemá zvukové zariadenie), výkon premeny na cieľovom stroji.
- **Ďalší krok**: schválenie vizuálu zakladateľom; potom dimenzia so sieňou a hlbší chov.

## 2026-12-24 – Guvernér radí, vlastný plagát
- **Stav**: záložka Rada v knihe Centrálnej banky (odhad sadzby, najlepšie ponuky bánk, známka), vlastný plagát predajne na plagátovej tabuli (7 dní, dosah +25). Zápis `docs/economy/49`.
- **Testy**: build + JUnit, GameTesty Economy 71 (plagát v teste `shop`). Hranie `REVIEW_SCENE=karta` so snímkou rady guvernéra.
- **Neoverené hraním**: plagát v hre (len GameTest), účinok plagátu na tržbu.
- **Ďalší krok**: lev a stĺpy ako jeden model, vlastný obrázok plagátu, štrajk a odvody štátu v osade.

## 2026-12-24 – Osada, mesto a štát; zariadenie stavieb
- **Stav**: štát posiela osadám diel rozpočtu („Peniaze od štátu“), služby štátu dvíhajú náladu, vklad štátu zaplatí pokladnica osady, mesto Economy nesie meno najstaršej osady, zariadenie hotových stavieb funguje (truhlice a sudy = sklad, knihy = kniha sídla), pozemok CB povie, prečo blok nepoložil. Zápis `docs/civilization/27`.
- **Testy**: build + JUnit, GameTesty Economy, Civilization (187, `StateLinkTest`, `civ_seat` so sudom), Governance (`gov_found_money`). Hranie `REVIEW_SCENE=hranie`: štát založený z pokladnice osady s účtom hráča 0 €.
- **Neoverené hraním**: riadok „Peniaze od štátu“ (štát v týždni skriptu nič nemíňal, overené len testom), text mesta s menom osady na obrazovke.
- **Ďalší krok**: štrajk a odvody štátu v osade, jeden systém zákonov, mesto pre každý štát; guvernér, vlastné plagáty, lev a stĺpy ako jeden model.

## 2026-12-24 – Kreditné karty a prvý deň bánk
**Stav:** hotové, zlučuje sa po zelenom CI. Pravidlá a predpoklady: [docs/economy/48](../economy/48-kreditne-karty.md).
**Zmeny:** zlatá a platinová karta sú kreditné (rámec, čerpanie pri prepážke aj samo pri platbe terminálom, týždenná splátka desatiny dlhu s úrokom, platinová len so známkou A alebo B), tip v sprievodcovi, banky a ľudia mesta majú peniaze hneď po vzniku sveta (predtým až po prvom dni, dovtedy banka odmietla každý úver). PIN trezoru už v main je (živé budovy, `FittingService`).
**Odohrané skriptom:** `REVIEW_SCENE=karta` (ponuka zlatej, čerpanie 400 €, odmietnutá platinová).
**Testy:** JUnit, GameTesty Economy 71/71, Civilization 187/187, Governance 92/92.
**Ďalší krok:** osada, mesto Economy a štát ako jedno miesto.

## 2026-12-24 – Druhé kolo hrania: neoverené cesty
**Stav:** hotové, zlučuje sa po zelenom CI.
**Zmeny:** štítok vpravo hore v oknách štátu hovorí „Štát“ alebo „Účet“ (pri málo mieste ostane suma vo farbe), založenie štátu bez peňazí povie, koľko chýba a kde zarobiť, test lesníka má zónu ďalej od okraja (konáre mimo počítanej plochy dávali 66 proti 65), ukážkové svety scén si samy zdvihnú imanie firiem, nové scény `REVIEW_SCENE=ohen` (blesk do poisteného domu) a kontroly v `pbank` a `burza`.
**Odohrané skriptom:** poistený dom po blesku (16 blokov, oprava celá, 51 € uhradené), ceny služieb vlastnej banky (karta 45 €, limit 5 000 € sa použijú), spánok (čas ekonomiky +11 000 tickov), vstup na burzu 25 % (hráčovi ostalo 750 z 1000 akcií).
**Pozor:** ekonomický deň sa ráta z vlastného času, nie z dennej doby. Po `/time set` sa spánkom nemusí prekročiť hranica dňa; pri bežnej hre áno.
**Testy:** JUnit, GameTesty Economy 70/70, Civilization 186/186, Governance 91/91.
**Ďalší krok:** kreditné karty, PIN trezoru, mesto Economy ako osada hráča, prepojenie osady so štátom.

## 2026-12-24 – Opravy z hrania skriptom (vetva `claude/project-thread-wgexvm`)
**Stav:** hotové, zlučuje sa po zelenom CI. Nálezy, opravy a predpoklady: [docs/economy/47](../economy/47-opravy-z-hrania.md). Prehľad štátu „Čo treba riešiť“ a prvá daň ako vedený krok sú v main cez PR 56 a 57.
**Zmeny:** výstrahy firmy (prázdny pult, málo tovaru, mínus), zrozumiteľnejšie slová v Economy, radnica na pozemku Centrálnej banky, chýbajúci materiál stavby hlásený aj v noci s presným zoznamom, rady v prehľade osady, sedenie na schodoch v osade, seno zadarmo, pevnejšie testy výkonu a urny.
**Testy:** JUnit, GameTesty Economy 70/70, Civilization 186/186, Governance 91/91; hranie skriptom `kontrola` (Economy) a trikrát `hranie` (osada a štát, týždeň). Neoverené: ručné hranie, viac hráčov, Mac.
**Ďalší krok:** otvorené body v docs/economy/47, potom ľudské slová a menej okien v Civilization a Governance.

## 2026-12-24 – Ďalší krok a hlavné menu (vetva `claude/project-thread-wgexvm`)
**Stav:** hotové, zlučuje sa po zelenom CI. Opis a predpoklady: [docs/economy/46](../economy/46-dalsi-krok-a-hlavne-menu.md). Živé budovy (docs/economy/45) sú v main cez PR 54.
**Zmeny:** lístok s ďalším krokom na obrazovke, smer a značka vo svete, oslava splnenia, zápisník ako hlavné menu so stranou „Čo ďalej“ a oknami osady a štátu, postupné odomykanie ciest, scéna `REVIEW_SCENE=cesta`.
**Testy:** JUnit, GameTesty Economy 70/70 (nový `guide_path`), Civilization a Governance pozri CI; 6 snímok z hry. Neoverené: ručné hranie, lístok s Civilization a Governance naraz na obrázku (scéna beží len s Economy), viac hráčov, Mac.
**Ďalší krok:** ľudské slová a menej okien v Civilization a Governance, ukážky v 3D, stavby osady s funkčným nábytkom.

## 2026-12-24 – Živé budovy (vetva `claude/project-thread-wgexvm`)
**Stav:** hotové, zlučuje sa po zelenom CI. Opis a predpoklady: [docs/economy/45](../economy/45-zive-budovy.md).
**Zmeny:** funkčný nábytok vo všetkých 29 stavbách podnikov (sedenie, sklad, sejf, schránky, stoly, zvonček, lampy), otváracie hodiny, zamestnanci a návštevníci, správa budovy (prístup, PIN dverí, alarm, záznam), blok PIN zámok, PIN trezora centrálnej banky, scéna `REVIEW_SCENE=zive`.
**Testy:** JUnit prešiel, GameTesty Economy 69/69 (3 nové `venue_*`, rozšírený `central_box`), Civilization 183/183, Governance 90/90; 12 snímok z hry. Neoverené: ručné hranie, viac hráčov, Mac, výkon s mnohými budovami naraz.
**Ďalší krok:** zjednodušenie celej hry podľa kritéria zakladateľa (komplexné, ale ľahké na pochopenie): cesta nového hráča, jeden ďalší krok na obrazovke, jedno hlavné menu, postupné odomykanie. Potom stavby osady.

## 2026-12-24 – Kontrola hraním a sprievodca (vetva `claude/project-thread-u01tmv`)
**Stav:** hotové, zlučuje sa po zelenom CI. Čo sa zmenilo a predpoklady: [docs/economy/44](../economy/44-opravy-z-testovania.md).
**Zmeny:** Sprievodca REALMS v hre (kniha pri prvom prihlásení, `/sprievodca`, kapitoly Economy, osada, štát; `sk.realms.economy.guide`), opravy pripomienok z testovania (pečať, jedna karta, ceny služieb vlastnej banky a odhad klientov, výbava po založení firmy, strop zamestnancov, sklad predajne, vstup na burzu v %, zreteľný výber, cena podnikov s nevyplatenými mzdami), osada (zásoby na prvý dom pri ručnom založení, stav „čaká na materiál“, jasnejšie texty), scéna `REVIEW_SCENE=kontrola` (economy).
**Testy:** JUnit prešiel (3 nové `BankProductsServiceTest`), GameTesty Economy 66/66 (po zlúčení PR 52), Civilization 176/176 a Governance 83/83 (pred zlúčením PR 52, po ňom v CI). Hrané skriptom: Economy nový hráč pred a po opravách, týždeň Civilization a Governance, `/pretoc 7` (7 dní za 7 s), zápisník 400 blokov od predajne.
**Neoverené hraním:** spánok ako posun času, poistený dom po požiari, dvere budov (majú GameTesty z PR 52), nové polia vlastnej banky a vstup na burzu v % (len kompilácia a testy), kapitoly Osada a Štát v knihe vedľa seba so všetkými modmi, Mac, viac hráčov.
**Ďalší krok:** rozhodnutie zakladateľa: mesto Economy ako osada hráča a hlbšie prepojenie osady so štátom (docs/dev/kontrola-civ-gov.md body 1 a 2), kreditné karty, vlastné plagáty.

## 2026-12-24 – Opravy z prvého herného testu (vetva `claude/project-thread-f2n5vg`)
**Stav:** hotové, zlučuje sa po zelenom CI. Rozhodnutia a opis: [docs/economy/43](../economy/43-cas-a-zapisnik.md).
**Zmeny:** spoločné hodiny `EconomyClock` (spánok posúva Economy, Civilization aj Governance, príkaz `/pretoc`), podnikateľský zápisník na klávese B (`HubService`, `HubScreen`), oprava poisteného domu po druhom požiari, veľké bloky padajú raz, skutočné dvere v CB a štyroch stavbách.
**Testy:** GameTesty Economy 66/66 (4 nové), Civilization 180/180, Governance 87/87, JUnit; snímky `REVIEW_SCENE=zapisnik` a `dvere`. Neoverené: ručné hranie, viac hráčov.
**Ďalší krok:** ostatné pripomienky z testu rieši vetva `claude/project-thread-u01tmv`.

## 2026-12-24 – Kontrola Civilization a Governance (vetva `claude/project-thread-b10djl`)
**Stav:** hotové, zlučuje sa po zelenom CI. Nálezy a odporúčania: [kontrola-civ-gov.md](kontrola-civ-gov.md).
**Zmeny:** ruda v zemi už neblokuje stavbu, funkčné bloky REALMS prežijú výbuch, klik na obyvateľa otvorí jeho kartu, `TabFill` dopĺňa záložky tvorivého inventára (aj Cisárska pečať), scény `hranie`, `dane`, `miesta`.
**Testy:** JUnit prešiel, GameTesty Civilization 176/176 (3 nové), Governance 83/83, Economy 62/62; skript hrania 8 dní v obyčajnom svete bez chýb.
**Ďalší krok:** rozhodnutia zakladateľa k bodom 1 až 7 v kontrole (hlavne mesto Economy ako osada a hlbšie prepojenie so štátom).

## 2026-12-24 – Civilization C9: háčiky pre ďalšie mody (vetva `claude/project-thread-xzdv5o`)
**Stav:** hotové, zlučuje sa po zelenom CI. Popis a predpoklady: [docs/civilization/26](../civilization/26-milnik-c9-haciky.md). Tým sú míľniky C1 až C9 aj podsvetie podľa plánu hotové.
**Zmeny:** prístav, lodenica, kostol s kryptou, fakulta a úrad v 7 štýloch (184 plánov) so základnou prácou, lodná doprava medzi sídlami, rozhranie `sk.realms.civilization.api` (pravidlá inštitúcií, udalosti, nálada, doprava, dane, druhy bytostí, cudzie sídla), prepojenie s Governance (obyvatelia, nálada štátu, daň zo miezd); Governance je vo vývoji pri Civilization zapnutá, bez nej `-Pbez_governance`.
**Testy:** JUnit prešiel, GameTesty Civilization 173/173 (8 nových `civ_hook_*`), Economy 62/62, Governance 83/83, `civ_hook_*` prešli aj bez Governance, 50 snímok z hry. Neoverené: výkon na Macu, viac hráčov, ručné hranie, vyváženie.
**Ďalší krok:** ručné hranie a vyváženie; ďalší mod (Religion, Maritime, Magic, World) podľa zadania.

## 2026-12-24 – Civilization C8: viac sídiel (vetva `claude/project-thread-xzdv5o`)
**Stav:** v main (PR 49). Popis a predpoklady: [docs/civilization/25](../civilization/25-milnik-c8-viac-sidiel.md).
**Zmeny:** dedina, ťažobná osada, vysunutá stanica a obchodná základňa; osadníci s nákladom, spoločný trh práce a sťahovanie rodín, vozy a stále zásobovanie, dotácie z hlavného sídla, výpravy do Netheru; stránky Sídla, Vozy a Nether v Prehľade.
**Testy:** JUnit, GameTesty Civilization 144 (8 nových `civ_realm_*`), Economy 62, Governance 83, 12 snímok. Tri sídla s 500 ľuďmi: herný deň 12 ms. Neoverené: výkon na Macu, viac hráčov, ručné hranie, vyváženie.
**Ďalší krok:** C9 háčiky pre ďalšie mody (docs/civilization/13).

## 2026-12-24 – Civilization podsvetie P3: látky, návyk, gangy a zákon (vetva `claude/project-thread-xzdv5o`)
**Stav:** v main (PR 48). Popis, predpoklady a merania: [docs/civilization/24](../civilization/24-podsvetie-p3-latky-a-zakon.md).
**Zmeny:** bylinkáreň s dielňou v pivnici (149. plán), tri vymyslené látky, návyk obyvateľov aj hráča, odvykačka 3 dni, štvrte a tri gangy, razia s minútou na rozhodnutie, čierna kasa a pranie, dlžníci paláca, tri zákony v radnici.
**Testy:** JUnit, GameTesty Civilization 136 (10 nových `civ_ring_*`), Economy 62, Governance 83, 16 snímok. Neoverené: výkon na Macu, viac hráčov, ručné hranie, vyváženie.
**Ďalší krok:** C8 viac sídiel, C9 háčiky (docs/civilization/13).

## 2026-12-24 – Civilization podsvetie P2: kamenný palác, tajomstvá a tanec (vetva `claude/project-thread-xzdv5o`)
**Stav:** hotové, v main (PR 47). Popis, predpoklady a merania: [docs/civilization/23](../civilization/23-podsvetie-p2-kamenny-palac.md).
**Zmeny:** Kamenný palác (148. plán), večer v sále, ľudia domu a dlžné zmluvy, tajomstvá a vydieranie, schôdzky v pivnici, zákon v radnici, typ firmy Nevestinec, vzhľad `Skin.VELVET`, tance cez GeckoLib 5.5.3 (pribalený).
**Testy:** JUnit, GameTesty Civilization 126 (7 nových `civ_den_*`), Economy 62, Governance 83, 15 snímok a 3 videá. Neoverené: výkon na Macu, viac hráčov, ručné hranie, vyváženie.
**Ďalší krok:** podsvetie P3 (látky, návyk a odvykačka, razie, gangy; docs/civilization/14), potom C8 viac sídiel.

## 2026-12-24 – Civilization C7: mesto a správa (vetva `claude/project-thread-xzdv5o`)
**Stav:** v main (PR 46). Popis, predpoklady a merania: [docs/civilization/22](../civilization/22-milnik-c7-mesto-a-sprava.md).
**Zmeny:** rozširovanie územia, návrh štvrte na mape, hradby s bránami a vežami, chátranie a údržbári, opravy po výbuchu, strážnica v 7 štýloch (147 plánov), stráže a bezpečnosť, vlastná budova hráča, správcovia s denníkom; výber GameTestov cez `-Pgametests=`.
**Testy:** JUnit, GameTesty Civilization 119 (8 nových `civ_town_*`), Economy 62, Governance 83, 29 snímok z hry. Oprava v Governance: kandidáti do úradu majú vždy rôzne mená (rovnaké meno náhodne zhodilo test a odstránilo oboch). Neoverené: výkon na Macu, viac hráčov, ručné hranie, vyváženie.
**Ďalší krok:** podsvetie (docs/civilization/14), potom C8 viac sídiel (docs/civilization/13).

## 2026-12-24 – Governance G7: mapa, provincie, armáda a vojna (vetva `claude/project-thread-kqzkr6`)
**Stav:** hotové, zlučuje sa po zelenom CI. Popis, predpoklady a merania: [docs/governance/10](../governance/10-milnik-g7-mapa-a-vojna.md).
**Zmeny:** `core/Atlas`, `Warfare`, zákon SERVICE, okno `AtlasScreen`, blok Mapový stôl, vojaci vo svete (`Garrison`); v Economy `Skin.WAR` a šesť správ štátu.
**Testy:** JUnit a GameTesty 83/83, snímky z hry SK a EN. Ručne na Macu a s viacerými hráčmi neoverené.
**Ďalší krok:** G1 až G7 sú hotové; ručné hranie a vyváženie, prepojenie s Civilization (obyvatelia, rodiny).

## 2026-12-24 – Civilization C6: peniaze osady (vetva `claude/project-thread-xzdv5o`)
**Stav:** v main (PR 45). Popis, predpoklady a merania: [docs/civilization/21](../civilization/21-milnik-c6-peniaze-osady.md).
**Zmeny:** účet osady a ľudí v knihe Economy, mzdy, nájom, jedlo, podpora, rozpočet, tržnica a pokladnica v 7 štýloch (140 plánov), predaj domov a dedenie, parcely, pracoviská firiem, okradnutie v krčme; rámec obrazoviek v Economy zvláda šesť záložiek.
**Testy:** JUnit, GameTesty Civilization 111, Economy 62, Governance 80, 38 snímok z hry. Neoverené: výkon na Macu, viac hráčov, ručné hranie, vyváženie.
**Ďalší krok:** C7 mesto a správa (docs/civilization/13), podsvetie (docs/civilization/14).

## 2026-12-23 – Governance G6: krízy, prevraty, tajná služba, podsvetie a rody (vetva `claude/project-thread-kqzkr6`)
**Stav:** zlúčené do main (PR 43). Popis, predpoklady a merania: [docs/governance/09](../governance/09-milnik-g6-krizy-a-moc.md).
**Zmeny:** `core/Unrest`, `Agents`, `Mob`, `Nobles`, zákon NOBILITY, okno `UnrestScreen`, blok Poplašný zvon; v Economy štrajk znižuje výrobu (`NpcEconomy.setWorkStop`), pohyb RACKET, `Skin.UNREST`.
**Testy:** JUnit a GameTesty 80/80, snímky z hry SK a EN. Ručne na Macu a s viacerými hráčmi neoverené.
**Ďalší krok:** G7 (provincie, hranice, politická mapa, armáda a vojna).

## 2026-12-24 – Civilization C5: remeslá, kuriéri a priority (vetva `claude/project-thread-xzdv5o`)
**Stav:** hotové, zlučuje sa po zelenom CI. Popis, predpoklady a merania: [docs/civilization/20](../civilization/20-milnik-c5-remesla-a-kurieri.md).
**Zmeny:** píla, kováčňa, kamenárstvo, pekáreň a baňa v 7 štýloch (126 plánov), cieľové zásoby, denné hranice ťažby a štôlne, kuriéri, dôležitosť pracovísk, nástroje, obrazovky Výroba, Zásobovanie a výber práce; oprava povrchu rozostavaných ciest.
**Testy:** JUnit a GameTesty bez chýb, 57 snímok z hry. Neoverené: výkon na Macu, viac hráčov, ručné hranie, vyváženie.
**Ďalší krok:** C6 peniaze osady a napojenie na Economy (docs/civilization/13).

## 2026-12-23 – Governance G5: susedné krajiny a majetok štátu (vetva `claude/project-thread-kqzkr6`)
**Stav:** zlúčené do main (PR 41). Popis a predpoklady: [docs/governance/08](../governance/08-milnik-g5-svet.md).
**Zmeny:** `core/Diplomacy` (vzťahy, zmluvy, clá, spolky), `world/StateProperty` (akcie, znárodnenie, fond, dlhopisy), okno `WorldScreen`, blok Glóbus; v Economy clo na zásielkach (`TradeBook.Customs`), `BondBook.issueState`, `Skin.WORLD`. Prepínanie okien štátu má dva riadky. Oprava: súdne spory ukazujú mená firiem, nie ich kľúče.
**Testy:** JUnit a GameTesty, snímky z hry SK a EN. Ručne na Macu a s viacerými hráčmi neoverené.
**Ďalší krok:** G6 (krízy, štrajky, prevraty, tajná služba, zločin, šľachta).

## 2026-12-23 – Civilization C4: ľudia a rodiny (vetva `claude/project-thread-xzdv5o`)
**Stav:** hotové, zlučuje sa po zelenom CI. Popis, predpoklady a merania: [docs/civilization/19](../civilization/19-milnik-c4-ludia-a-rodiny.md).
**Zmeny:** vek, páry, deti, škola, choroby, nálada, svadby, pohreby, úmrtia; budovy škola, ošetrovňa a cintorín v 7 štýloch (91 plánov); nové postavy z vrstiev (`tools/art/civ/postavy.py`); obrazovky Rodina, Udalosti, Zosnulí.
**Testy:** JUnit (vrátane simulácie 80 rokov na 12 seedoch) a GameTesty bez chýb, 41 snímok z hry. Neoverené: výkon na Macu, viac hráčov, ručné hranie.
**Pozor:** `palac.py` pridal tvary na koniec stavebnej sady Economy (1 714), staré čísla ostali.
**Ďalší krok:** C5 remeslá, kuriéri a priority (docs/civilization/13).

## 2026-12-23 – Governance G4: korupcia, lobing a vyšetrovanie (vetva `claude/project-thread-kqzkr6`)
**Stav:** hotové, zlučuje sa po zelenom CI. Popis a predpoklady: [docs/governance/07](../governance/07-milnik-g4-korupcia.md).
**Zmeny:** `core/Graft`, `core/Deal`, zákony WATCH a LOBBY, okno `ShadowScreen`, blok Spisová skriňa; v Economy `Skin.SHADOW` a správy `state_rumour`, `state_charged`, `state_guilty`.
**Testy:** JUnit a GameTesty, snímky z hry SK a EN. Ručne na Macu a s dvoma hráčmi neoverené.
**Ďalší krok:** G5 (susedné štáty, zmluvy, organizácie, štátne firmy).

## 2026-12-23 – Civilization: infraštruktúra osady (vetva `claude/project-thread-xzdv5o`, PR 33)
**Stav:** hotové, zlúčiť po zelenom CI (podľa pokynu zakladateľa z 23. 12. sa na schválenie nečaká). Popis: [docs/civilization/18](../civilization/18-cesty-a-hlavne-mesto.md), časť Infraštruktúra.
**Zmeny:** lampy, hlavné ulice, námestie s fontánou, lavičky, stromy, smerovníky, zábradlia, obrazovka Infraštruktúra (`core/Fitting`, `core/Infra`, `build/InfraService`, `tools/art/civ/bloky_ulice.py`). Tri testy Economy, ktoré padali náhodne, opravené.
**Testy:** po spojení s Governance GameTesty Civilization 94/94, Economy 62/62, Governance 71/71, JUnit bez chýb, 14 snímok z hry. Neoverené: výkon na Macu, kopcovitý svet, viac hráčov, ručné hranie.
**Ďalší krok:** C4 ľudia a rodiny (docs/civilization/13).

## 2026-12-23 – Civilization: automatické cesty a štýl Hlavné mesto (vetva `claude/project-thread-xzdv5o`, PR 33, obsahuje C2 aj C3)
**Stav:** štýl aj C3 schválené, cesty doplnené o infraštruktúru (vyššie). Popis: [docs/civilization/18](../civilization/18-cesty-a-hlavne-mesto.md).
**Zmeny:** cesty od každej budovy k radnici (chodník, dlažba, schody, lávky), mapa ciest v Stavbách, zameranie `capital` s 10 budovami podľa pochválených stavieb Economy (`tools/art/civ/palac.py`), do stavebnej sady pribudli tvary na koniec.
**Testy:** JUnit, GameTesty 92/92 a 62/62, 26 snímok z hry bez chýb. Ručne v hre, FPS na Macu a obyčajný svet neoverené.
**Pozor:** po `podniky/plany.py` treba spustiť aj `mesto.py` a `civ/palac.py`.
**Ďalší krok:** pripomienky zakladateľa, zlúčenie PR 33, potom C4 ľudia a rodiny.

## 2026-12-23 – Civilization C3: práca a jedlo (vetva `claude/project-thread-gv1lct`, nad C2)
**Stav:** hotové, čaká na schválenie náhľadu; nezlučovať bez zakladateľa. Popis a predpoklady: [docs/civilization/17](../civilization/17-milnik-c3-praca-a-jedlo.md).
**Zmeny:** lesovňa, statok, kuchyňa, pivovar a krčma v 6 štýloch (30 plánov), pozemky na mape, práca aj bez hráča, zručnosť, hlad a odchod, hostia a tri režimy príchodu, nápoje a opitosť, najviac 60 postáv pri hráčovi. Oprava C2: stavba na starom chodníku.
**Testy:** JUnit a GameTesty 89/89 (oba mody, 11 nových `civ_work_*`), 59 snímok z hry bez chýb. Ručne v hre netestované.
**Záťaž (cloud, 1000 obyvateľov, 65 budov, bez hráča):** sekunda osady priemer 0,12 až 0,19 ms, denná dávka 5 až 12 ms, prehľad 1 ms a 98 kB. FPS a pamäť na Macu nezmerané.
**Ďalší krok:** pripomienky zakladateľa; C4 ľudia a rodiny.

## 2026-12-23 – Civilization C2: staviteľ a prvý dom zo skladu (vetva `claude/project-thread-xzdv5o`, obsahuje PR 13)
**Stav:** hotové, čaká na schválenie náhľadu; nezlučovať bez zakladateľa. Popis a predpoklady: [docs/civilization/16](../civilization/16-milnik-c2-stavitel.md).
**Zmeny:** sklad ako evidencia, 30 stavieb pre 6 zameraní, stavebný plán s náhľadom, čata staviteľov, zbúranie, obrazovky v spoločnom rámci, bloky rysovacia doska, regál, kniha domácnosti, tabuľa stavby. Economy: len farba blokov miest na mape.
**Testy:** JUnit a GameTesty 78/78 (oba mody; každá stavba v 4 natočeniach postavená a zbúraná bez straty a duplikácie), 59 snímok z hry bez chýb. Ručne v hre netestované.
**Pozor:** staré C1 sklady sa prevedú do evidencie pri prvom prehľadaní osady; Civilization odteraz vyžaduje Economy.
**Ďalší krok:** pripomienky zakladateľa; C3 práca a jedlo na ďalšej vetve.

## 2026-12-23 – Governance G3: dane, rozpočet, súd, Political Imperator (vetva `claude/project-thread-kqzkr6`)
**Stav:** zlúčené do main (PR 38). Popis, predpoklady a merania: [docs/governance/06](../governance/06-milnik-g3-dane-a-sud.md).
**Zmeny:** `core/Fiscal`, `Court`, `Imperator`, okno `FinanceScreen`, blok Štátna pokladnica; v Economy typy `TAX` a `STATE_SPENDING`, daň v cene, `api/BusinessBan`, správy `state_tax_*`.
**Testy:** JUnit a GameTesty 74/74, snímky z hry SK a EN. Ručne na Macu a s dvoma hráčmi neoverené.
**Ďalší krok:** G4 (korupcia, lobing, vyšetrovanie).

## 2026-12-23 – emisie dlhopisov a sporenie zo mzdy (vetva `claude/project-thread-1iz2qz`, nad PR 29)
**Stav:** naprogramované, PR 36, zlučuje sa po PR 29. Pravidlá a merania: `docs/economy/41-emisie-a-nove-poistenia.md` bod 2.5.

**Zmeny:** `capital/EmissionDesk` (emisie, provízia, meno), `capital/BondBook` (úrok každých 7 dní, peniaze z účtov fondov), `npc/BondPort`, `invest/Fund.lent` (účet fondu + požičané = majetok podielnikov), `invest/NpcInvestors` (sporenie zo mzdy), burza → Moje fondy → Emisie dlhopisov, scéna snímok `REVIEW_SCENE=emisie`.

**Doplnené (23.12. 22:55):** pobočky v cudzích mestách, vlastné peniaze spoločnosti vo fondoch (`invest/BranchBook`), dobre vedená spoločnosť prekročí 100 tis. € v 4. až 5. roku: `docs/economy/42-investicna-spolocnost-nad-100-tisic.md`.

**Testy:** JUnit 198, GameTesty 62.

**Pozor:** `config/realms_economy-*.toml` zo starších verzií treba zmazať, inak ostanú staré hodnoty.

**Ďalší krok:** pripomienky zakladateľa; potom prípadne docs/economy/41 body 2.3 (peniaze firiem, mesta a poisťovní vo fondoch) a 2.4 (PE a hedge v simulácii).

## 2026-12-23 – Governance G2: politika (vetva `claude/project-thread-kqzkr6`)
**Stav:** zlúčené do main (PR 37). Popis a predpoklady: [docs/governance/05](../governance/05-milnik-g2-politika.md).
**Zmeny:** `core/Politics`, `Law`, `Party`, `Election`, `Citizen`; okno `PoliticsScreen`, volebná urna, nové články ústavy; v Economy len správy `state_*` v novinách a na nástenke.
**Testy:** JUnit Governance 23/23, GameTesty 71/71, snímky z hry SK a EN. Ručne na Macu a s dvoma hráčmi neoverené.
**Ďalší krok:** G3.

## 2026-12-23 – prepočet čísel Economy (vetva `claude/project-thread-hrynar`, nad PR 23)
**Stav:** návrh, čaká na zakladateľa. Podrobnosti a tabuľka pred/po: `docs/economy/37-prepocet-cisel.md`.

**Testy:** JUnit 186 OK, GameTesty 53/53, `BalanceSimTest` (12 seedov × 2 roky, 3 seedy × 4 roky).

**Zmeny:** nový model ceny akcií (2 % zisku akcionárom, ročné pásmo −25/+40 %), fondy s ročnou sadzbou a poplatkom, kolobeh mesto/banky → domácnosti, kapacita a zručnosť predajní, nové hodnoty v configu.

**Druhé kolo (23.12. popoludní):** rešerš 45 ekonomík a nové nastavenie v `docs/economy/38-resers-ekonomik.md`: automatické reinvestovanie fondov, bane dodávajú aj stavbám, domácnosti míňajú úspory nad rezervu, veľkoobchod pre predajne, nájom z tržby. JUnit 186, GameTesty 53.

**Tretie kolo (23.12.):** zakladateľ potvrdil výsledky druhého kola. Herný rok = 56 dní (8 týždňov) ako jedna hodnota `rate_days`, simulácia finančných firiem hráča, súpis cien a intervalov: `docs/economy/39-bezny-zivot-a-kalendar.md`. JUnit 187, GameTesty 53.

**Štvrté kolo (23.12.):** imanie finančných firiem podľa úspor domácností mesta, ročný úrok na obrazovke mesta a úverov, poistné na štvrtinu. Návrh nového systému miezd a cien: `docs/economy/40-navrh-mzdy-a-ceny.md` (nenaprogramované). JUnit 188, GameTesty 53.

**Piate kolo (23.12.) – prerábka miezd a cien (docs/economy/40, bod 7):** zakladateľ schválil celý návrh. Vzdelanie (4 stupne) namiesto triedy, trh práce so základnou mzdou mesta 240 €, podpora, škola a univerzita, finančná gramotnosť, cenová hladina mesta (`core/PriceLevel`, všetky pevné sumy z configu × základná mzda / 80), NPC ekonomika ×4. Hlavné súbory: `npc/Education`, `npc/NpcEconomy` (`labor`, `laborWeek`), `npc/NpcRules`, `config/NpcConfig`, `core/company/CompanyRegistry`, `world/CompanyService`, `client/CompanyScreen` (výber stupňa), `client/CityScreen`, pravidlá `*.scaled(bps)`. Simulácie `audit/LaborSimTest`, `BalanceSimTest`, `InstitutionSimTest`. Snímky: `REVIEW_SCENE=mzdy`. JUnit 189, GameTesty 53.

**Pozor:** staré svety sa nenačítajú, `config/realms_economy-*.toml` treba zmazať. GameTesty sú písané na sumy pri hladine ×3.

**Ďalší krok:** pripomienky zakladateľa; otvorené veci v docs/economy/40 (banka hráča bez úverov firmám, sumy Fázy 2 v kóde, budovy školy a univerzity).

**Šieste kolo (23.12., finančný sektor):** úvery domácností, vyššie úroky, nižšie imanie finančných firiem, frikčná nezamestnanosť 3 %, sumy v kóde cez `PriceLevel.live` (docs/economy/40 bod 8). Banka hráča ~20 % ročne, poisťovňa 25–32 %, investičná 8 % (otvorené). JUnit 192, GameTesty 62. Snímky sa nerobili (obrazovky sa nemenili).

**Siedme kolo (23.12. večer):** poradie banka > investičná > poisťovňa (docs/economy/40 bod 9). Úvery domácností 160 %, viac majetku vo fondoch, poplatky fondov podľa typu, účet 30 €. Banka 45–55 tis. €/rok (27 %), investičná 6–8 tis. (17 %), poisťovňa 6–24 tis. (11–18 %). JUnit 192, GameTesty 62. `RestartTest` porovnáva nové NPC firmy podľa zostatku (náhodné čísla firiem).

**Ôsme kolo (23.12. večer):** úvery domácností 260 %, vo fondoch 40/70/90 %, podiel banky treťou mocninou (docs/economy/40 bod 10). Banka 80–90 tis. €/rok, s dvojnásobnou sieťou 135–165 tis.; investičná 14–22 tis.; poisťovňa 10–33 tis. JUnit 192; GameTesty 62 prešli pred poslednou drobnou opravou `FundBook` (overí CI).

**Deviate kolo (23.12. večer):** prevádzkový úver firiem NPC, rovnaký úrok bánk NPC, rast poisťovne a fondov s majetkom a menom (docs/economy/40 bod 11). Banka dobre riadená 265–290 tis. €/rok, predvolená 73–85 tis.; investičná 15–25 tis.; poisťovňa 11–36 tis. JUnit 192, GameTesty 62. Ďalší krok podľa zakladateľa: mesto, ktoré rastie (nový míľnik).

**Návrh ďalšieho míľnika (23.12. 22:10):** docs/economy/41 – emisie dlhopisov cez investičnú spoločnosť, sporenie zo mzdy (zakladateľ súhlasil), koncepty nových poistení (čaká na jeho výber). Nenaprogramované; patrí do novej session.

**Desiate kolo (23.12. 22:15, poisťovňa):** poistenie k úveru, poistenie firiem NPC, výnos z rezerv, páka 40 (docs/economy/41 bod 3.1). Poisťovňa rastie z ~10 na 145–180 tis. €/rok v šiestom roku. JUnit 192, GameTesty 62. Emisie dlhopisov rieši vlákno na vetve `claude/project-thread-1iz2qz`.

## 2026-12-23 – Governance G1: štát a ústava (vetva `claude/project-thread-kqzkr6`)
**Stav:** náhľad schválený 23. 12. 2026, zlúčené do main (PR 35). Popis a predpoklady: [docs/governance/04](../governance/04-milnik-g1-stat-a-ustava.md), pravidlá a míľniky G1–G7: [03](../governance/03-pravidla-a-milniky.md).
**Zmeny:** nový mod `governance/`; v Economy len vzhľady `Skin.STATE` a `Skin.COURT`, správy o štáte v novinách a na nástenke.
**Testy:** JUnit Governance 11/11, GameTesty 67/67 (5 nových `gov_*`), snímky z hry SK a EN. Ručne na Macu a s dvoma hráčmi neoverené.
**Ďalší krok:** G2 (občianstvo, strany, voľby, zákony).

## 2026-12-23 – Vzhľad „Finančné mesto“ pre stavby podnikov (vetva `claude/project-thread-wl2si9`)
**Stav:** hotové, čaká na schválenie vzhľadu. Popis: [docs/economy/37](../economy/37-stavby-podnikov.md).
**Zmeny:** `tools/art/podniky/mesto.py`, `podniky/*_finance.txt`, `VenuePlan.key/recolor`, voľba vzhľadu v `CompanyScreen`.
**Testy:** GameTesty 62/62 (`venue_plans` kontroluje oba vzhľady, `venue_site` stavia vzhľad mesta), snímky všetkých 28 budov z hry.
**Ďalší krok:** schválenie; pri zakladaní miest v Civilization predvoliť vzhľad podľa zamerania mesta.

## 2026-12-23 – Stavby podnikov v hre (vetva `claude/project-thread-wl2si9`, nad `claude/project-thread-jdca0i`)
**Stav:** zlúčené do main (PR 26), vzhľad schválený, herná časť hotová: výber budovy v registri firiem, stavebný plán s obrysom, samostavba, zbúranie. 28 stavieb v ponuke + hala pre burzu. Popis a predpoklady: [docs/economy/37](../economy/37-stavby-podnikov.md).
**Zmeny:** `world/Venue*`, `content/VenuePlanItem`, `VenueOrder`, `client/VenueOutline`, záložka Budova v `CompanyScreen`, `TxType.CONSTRUCTION`, `LiftBlock`, stavebná sada `biz_*` a ozdoby `biz_own_*`, plány `data/realms_economy/podniky/`, generátor `tools/art/podniky/`, scéna `REVIEW_SCENE=stavby`.
**Testy:** JUnit a GameTesty 62/62 (`venue_*`), snímky všetkých stavieb priamo z modu. FPS a pamäť na Macu a dvaja hráči neoverené.
**Pozor:** pregenerovanie stavieb posunie čísla tvarov, budovy v existujúcom svete by sa pokazili (docs/economy/37, Technika).
**Ďalší krok:** pripomienky z hrania; neskôr zladiť vzhľad s mestami Civilization.

## 2026-12-23 – Budova CB s funkčnými blokmi (vetva `claude/project-thread-jdca0i`, nad PR 23)
**Stav:** hotové, čaká na zakladateľa. PR stojí na vetve uzavretia Economy, zlúčiť až po nej. Funkcie, dekorácia a predpoklady: [docs/economy/23](../economy/23-budova-cb.md).
**Zmeny:** bloky `content/Central*`, svet `world/CentralBank*` (hľadanie miesta, postupná stavba, ochrana, služby, schránky), `config/CentralConfig`, obrazovky `CentralBookScreen`, `NotesScreen`, `DepositBoxScreen`, `CentralBankRenderer` (dvere trezoru, ručičky). Generátor `tools/art/cb/` zapisuje priamo do zdrojov modu. Scény `cb` a `cbworld`, `cbloop` zrušená.
**Testy:** JUnit 184/184, GameTesty 58/58 (5 nových `central_*`: stavba, cesta hráča ku každej službe, služby, schránka, ochrana). Samostavba overená v obyčajnom svete (džungľa). Ručne v hre netestované.
**Pozor:** neoverené: FPS na Macu, dvaja hráči. Budova sa doplní aj do existujúceho sveta.
**Ďalší krok:** pripomienky zakladateľa; zlúčenie po PR 23.

## 2026-12-23 (popoludnie) – Civilization: návrhy stavieb C2
- 9 návrhov (malý dom, rodinný dom, radnica × 3 štýly), snímky z hry v náhľade konceptu https://claude.ai/artifact/BWMiLwPYBEzYAm3hDmvK2d. Generátor `tools/art/civ/` = PR 27 (draft, nad PR 26).
- Náhľad má nové poradie míľnikov (rodiny C4, peniaze C6) a plán pre 1000 obyvateľov.
- Ďalší krok: zakladateľ vyberie štýly; potom sklad, stavebný úrad, úrovne rastu, doplnky ulice. Kód modu sa nemenil.

## 2026-12-23 – Civilization: kontrola C1/C2 a koncept celého modu (vetva `claude/project-thread-htyv1o`, PR 13)
**Stav:** C1 skontrolované a opravené, PR 13 nezlúčený (čaká na zakladateľa). Koncept celého modu čaká na schválenie: [docs/civilization/13](../civilization/13-koncept-celeho-modu.md), náhľad https://claude.ai/artifact/BWMiLwPYBEzYAm3hDmvK2d (zdroj `/mnt/project-files/civilization/koncept/`). Nové funkcie neprogramovať pred schválením a odpoveďami na 6 otázok (§9).
**Zmeny:** radnica sa kontroluje pred položením (predtým po položení zmizla), posledný známy stav skladu pre kroniku na diaľku, jedlo len pri načítaných skladoch, posteľ hráča mimo bývania, zákaz portálu a piestu, odomykanie receptov, zlúčený main.
**Testy:** build OK, JUnit OK, GameTesty 12/12 (nové: `civ_new_player_path`, `civ_player_bed`, `civ_stock_cache`), snímky z hry SK 25 bez chýb. EN snímky som po opravách nespúšťal (pribudol 1 text).
**Neoverené:** stovky obyvateľov, MacBook Air M4, viac hráčov, dlhé hranie, členitý terén.
**Ďalší krok:** po schválení konceptu C2 (staviteľ a prvý dom) podľa docs/civilization/13; z patchu `/mnt/project-files/civilization/c2-rozrobene/` prevziať len `BuildPlan` a účtovanie materiálu.

## 2026-12-21 – Civilization C1: Založenie osady (vetva `claude/project-thread-htyv1o`)
**Stav:** hotové a otestované automaticky, screenshoty SK aj EN (25 + 25, texty nepretekajú). Čaká na schválenie zakladateľa. Popis: [docs/civilization/12](../civilization/12-milnik-c1-osada.md).
**Zmeny:** nový mod `civilization/` (`realms_civilization`): radnica, sklad, kronika, obyvatelia (vlastný renderer, 12 vzhľadov), bývanie z postelí, jedlo, príchod obyvateľov, obrazovka radnice, `api/CivilizationApi`. Modely a textúry `tools/art/civ_assets.py`, scenár snímok v `client/review/ReviewCapture`, náhľad `tools/review/civ_artifact.py`. Economy nezmenené.
**Testy:** JUnit 11/11, GameTesty 8/8 (`./gradlew :civilization:runGameTestServer`), build OK.
**Ďalší krok:** po schválení C2 (staviteľ a prvý dom zo skladu).

## 2026-12-22 – Budova CB, návrh vzhľadu v3 (vetva `claude/project-thread-jdca0i`)
**Stav:** vzhľad schválený, zlúčené do main (PR #24). Popis: [docs/economy/23](../economy/23-budova-cb.md).
**Zmeny:** `tools/art/cb/` (nahrádza `cb_building.py`), scéna `cb`/`cbloop` v `ReviewCapture`. Do JAR-u nepribudli žiadne bloky.
**Testy:** 22 snímok z hry bez chýb; FPS nemerané, v hre ručne netestované.
**Ďalší krok:** po schválení vzhľadu vlastné bloky a automatické postavenie vo svete.

## 2026-12-22 – Uzavretie Economy pred prvým hraním (vetva `claude/project-thread-va8f9e`, nad `test/fable-audit`)
**Stav:** hotové, nezlúčené; zakladateľ najprv hrá a potom rozhodne o zlúčení. Pravidlá a predpoklady: [docs/economy/36](../economy/36-uzavretie-economy.md), návod na hranie: [docs/dev/hranie.md](hranie.md).
**Zmeny:** `InvestMarket` (peniaze zo vstupu firme, `marketRoom`), `CompanyRegistry` (točené peniaze, strop mzdy), `CreditBook` (spoločný limit), `MagnateBook.live`, `BankService.saveCash`, `world/PlayerEvents` (recepty, uloženie pri odchode), účtovník (`Employment.ACCOUNTANT`, `CompanyService.accountants`), scéna `REVIEW_SCENE=hrac` (celá cesta nového hráča, všetky recepty), `hracb` (skrátená). Záložka „dev“ je len vo vývojovom prostredí.
**Testy:** JUnit 184/184, GameTesty 53/53. V skutočnom klientovi prešla cesta nového hráča; hotový JAR sa načíta na čistom serveri NeoForge.
**Výkon:** denná dávka pri 1 000 firmách 67 → 21 ms, pri 3 000 firmách 659 → 126 ms (`MagnateBook.watch` a `CreditBook.onNewDay` hľadali firmy a úvery pre každého zvlášť; CI na tom zlyhalo).
**Pozor:** neoverené: Mac, dvaja prihlásení hráči, dlhé hranie. Držba všetkých NPC akcií vynáša +45 až +78 % ročne.
**Ďalší krok:** pripomienky z hrania, potom zlúčenie.

## 2026-12-22 – Tvrdý audit Economy (vetva `test/fable-audit`, nezlúčené)
**Stav:** audit hotový, čaká na rozhodnutie zakladateľa o návrhoch. Denník, čísla, návrhy a zoznam neovereného: [docs/dev/test-fable.md](test-fable.md).
**Zmeny:** testy `economy/src/test/.../audit/` (`AuditWorld`, `LedgerFuzzTest`, `ExploitTest`, `RestartTest`, `StrategySimTest`, `NpcLongRunTest`, `PerformanceTest`). Opravy: `CityMarket.payAt` (Z1), `CompanyRegistry.relatedPayer` + `InvestMarket.redeem` (Z2), `PlayerBankService.moveAccount` (Z3, mení pravidlo z docs/economy/29), `HoldingBook.attach` (H1), `CreditBook.sharePledgesOf` + `StandingBook.onNewDay` (výkon).
**Testy:** JUnit 180/180, GameTesty 52/52. Ručne v hre netestované.
**Pozor:** Z4 (falošné tržby s komplicom → vstup na burzu tlačí peniaze) je neopravená, potrebuje dizajnové rozhodnutie (návrh N1).
**Ďalší krok:** zakladateľ rozhodne o N1 – N6; potom oprava Z4 a zlúčenie vetvy.

## 2026-12-22 – Fáza 2, míľnik 5: veľké fondy a dlhy (vetva `claude/project-thread-0e7ie1`)
**Stav:** schválené zakladateľom 22. 12. a zlúčené do main (PR #22). Pravidlá a predpoklady: [docs/economy/35](../economy/35-faza-2-milnik-5.md).
**Zmeny:** jadro `capital/` (`FundBook`, `EquityBook`, `HedgeBook`, `InfraBook`, `BondBook`, `LenderBook`, `BailiffBook`, `AuditBook`, `TraceBook`), svet `world/CapitalService` + `CapitalSavedData`, `config/CapitalConfig` (`realms_economy-fondy.toml`), bloky `content/Capital*`, `SealBlock`, `net/Capital*`, obrazovky `client/CapitalScreen` → `Equity/Hedge/Infra/Lender/Bailiff/Audit/ServiceScreen`, `BondPages` v `ExchangeScreen`, mýto a cesta v `TradeScreen`, `CapitalRenderer`. Modely `tools/art/capital_models.py`, snímky `REVIEW_SCENE=m5` (`tools/review/m5_scene.py`).
**Testy:** JUnit 169 a GameTesty 52/52 (6 nových `capital_*`) prešli, snímky SK aj EN po 34 bez chýb a bez skrátených textov. Ručne v hre netestované.
**Pozor:** ceny sa neladili. Pre audit: hedge fond s nákladom väčším, než mesto za týždeň kúpi, ľahko prerobí.
**Ďalší krok:** audit čísel celej Economy podľa zadania zakladateľa.

## 2026-12-22 – Fáza 2, míľnik 4: noviny, magnáti, postavenie, cisárska pečať (vetva `claude/project-thread-0e7ie1`)
**Stav:** schválené zakladateľom 22. 12. a zlúčené do main (PR #21). Pravidlá a predpoklady: [docs/economy/34](../economy/34-faza-2-milnik-4.md).
**Zmeny:** jadro `power/` (`PressBook`, `NewsDesk`, `MagnateBook`, `StandingBook`, `SealBook`, `Numbers`, `Words`), svet `world/PowerService` + `PowerSavedData` + `MagnateVisits`, `config/PowerConfig` (`realms_economy-noviny.toml`), bloky a predmety `content/Power*`, `net/Power*`, obrazovky `client/PowerScreen` → `Press/Paper/Offer/Chess/SealScreen`, `Engraving`, `PressRenderer`, prevzatie v `ExchangeScreen`. Modely `tools/art/power_models.py`, snímky `REVIEW_SCENE=m4` (`tools/review/m4_scene.py`, spoločné pomôcky `scene_kit.py`).
**Testy:** JUnit 156 a GameTesty 46/46 prešli, snímky SK aj EN po 38 bez chýb a bez skrátených textov. Ručne v hre netestované.
**Pozor:** ceny sa neladili (neskorší audit). V ukážkovom svete Mestská banka po 35 dňoch prišla o rezervy; pre audit.
**Ďalší krok:** schválenie náhľadu a zlúčenie; míľnik 5 (veľké fondy a dlhy) len po schválení zakladateľom.

## 2026-12-22 – Fáza 2, míľnik 3: firmy a trh (vetva `claude/project-thread-0e7ie1`)
**Stav:** schválené zakladateľom 22. 12. a zlúčené do main (PR #20). Pravidlá a predpoklady: [docs/economy/33](../economy/33-faza-2-milnik-3.md), zadanie a návrhy míľnikov 4 a 5: [docs/economy/32](../economy/32-zvysok-economy-navrh.md), podvody pre všetky mody: [docs/02](../02-podvody-a-odhalenie.md).
**Zmeny:** jadro `commerce/` (`ShopBook`, `PlaceBook`, `MarketEvents`, `ForwardBook`, `DealBook`, `CommerceRules`), `npc/Appeal` (výber predajne podľa 6 vlastností), svet `world/CommerceService` + `CommerceSavedData`, bloky `content/CommerceContent`, `net/Commerce*`, obrazovky `Shop/Marketplace/Forward/DealScreen`, `ShopRenderer` (predavač, zákazníci), udalosti v `MarketStallRenderer`, výnosy fondov a strop 20 % v `InvestMarket`, pevné poradie dennej dávky `EconomyService.advance`. `Ui.wrap` netrhá číslo od jednotky. Modely `tools/art/commerce_models.py`, snímky `REVIEW_SCENE=m3` (scéna `tools/review/m3_scene.py`).
**Testy:** JUnit 138 a GameTesty (41/41, 6 nových `commerce_*`) prešli, snímky SK aj EN po 28 bez chýb a bez skrátených textov. Ručne v hre netestované.
**Pozor:** ceny sa neladili (neskorší audit).
**Ďalší krok:** schválenie náhľadu a zlúčenie, potom míľnik 4 (noviny, magnáti, postavenie na trhu), ak ho zakladateľ schváli.

## 2026-12-22 – Fáza 2, míľnik 2: poisťovňa, holding, úverový register, obchod medzi mestami (vetva `claude/project-thread-7zp3uq`)
**Stav:** návrhy schválené zakladateľom, celý míľnik naprogramovaný; prvý náhľad zakladateľ vrátil (neviditeľná obhliadka, mapa pre 150 domov, osekaná grafika), prerobené, druhý náhľad schválený 22. 12. 20:05, zlúčené do main (PR #19). Pravidlá a predpoklady: [docs/economy/31](../economy/31-faza-2-milnik-2.md).
**Zmeny:** jadro `finance/` (`InsuranceBook`, `HoldingBook`, `CreditBook`, `TradeBook`), svet `world/FinanceService` + `FinanceWorld` + `FinanceSavedData`, bloky `content/FinancePanel` a spol., `menu/FinanceMenu`, `net/FinanceRequest`/`FinanceSnapshot`, obrazovky `client/FinanceScreen` → `InsuranceScreen`, `HoldingScreen`, `RegisterScreen`, `LoanScreen`, `TradeScreen`, `FinanceSignRenderer`, `SurveyRenderer`, `ui/TownMap`, `ui/HousePicture`. `LongText` opravil stratu stavu pri JSON nad 65 535 bajtov (burza aj financie). Úvery sa otvárajú z prepážky banky. Modely `tools/art/finance_models.py`. Snímky `REVIEW_SCENE=m2` (scéna `tools/review/m2_scene.py`).
**Testy:** JUnit 118/118, GameTesty 35/35 (8 nových `finance_*`), build OK, snímky `REVIEW_SCENE=m2` SK aj EN po 36 bez chýb a bez skrátených textov. Ručne v hre netestované.
**Pozor:** ceny sa neladili (neskorší audit). Obsah zničenej truhlice poisťovňa nehradí.
**Ďalší krok:** zvyšok Fázy 2 podľa zadania.

## 2026-12-22 – NPC klienti investičných spoločností (vetva `claude/project-thread-e6nnt9`)
**Stav:** hotové a otestované automaticky, čaká na schválenie zakladateľa. PR #17 (burza, fondy, makléri) schválený a zlúčený do main. Pravidlá: [docs/economy/30](../economy/30-faza-2.md), odsek Domácnosti ako klienti.
**Zmeny:** `invest/NpcInvestors` (týždenná dávka), `InvestMarket` (počet klientov, zárobok za 7 dní, `npcOrder`), `InvestRules.npcInvestBps` + `funds.npc_invest_bps`, v záložke Moje fondy počet klientov a poplatky za 7 dní.
**Testy:** JUnit 100/100, GameTesty 27/27. Simulácia 168 dní: zamestnanosť 62,0 % (bez klientov 62,5 %), ceny rovnaké.
**Pozor:** mesto s 200 domácnosťami dá vo všetkých fondoch asi 57 000 až 85 000 €, spoločnosť na nich zarobí rádovo desiatky eur týždenne. Preto zakladateľ 22.12. znížil imanie investičnej spoločnosti na 50 000 € a licenciu na 5 000 €.
**Ďalší krok:** schválenie; návrhy míľnika 2 robí samostatné vlákno.

## 2026-12-22 – Fáza 2, míľnik 1: burza, fondy, zmena právnej formy (vetva `claude/project-thread-e6nnt9`)
**Stav:** schválené zakladateľom 22.12. a zlúčené do main (PR #17). Rozhodnutia, predpoklady a vynechané veci: [docs/economy/30](../economy/30-faza-2.md).
**Zmeny:** balík `invest/` (`InvestMarket` = burza a fondy v jednej dennej dávke po NPC), `world/InvestService` + `InvestSavedData` (JSON v `invest.dat`), `config/BurzaConfig`, kurzová tabuľa 5×3 `ExchangeBlock` (základ `PanelBlock` spoločný s nástenkou, údaje `ExchangeBlockEntity`, kreslí `ExchangeBoardRenderer`), maklérska kniha `BrokerBookItem` a pokyny `BrokerOrder`, `ExchangeContent`, `menu/ExchangeMenu`, `net/ExchangeRequest`/`ExchangeSnapshot`, `client/ExchangeScreen`, `Skin.EXCHANGE`; `CompanyRegistry.changeForm/raiseCapital/profits/setListed` a tlačidlá v registri (Údaje); `NpcEconomy.setDemandShock`; tretia záložka nástenky (správy z burzy). Nové TxType `SHARE_TRADE`, `FUND_*`, `LISTING_FEE`. Modely `tools/art/exchange_models.py`.
**Testy:** JUnit 97/97 (nový `InvestMarketTest` 13), GameTesty 27/27 (nové `exchange_trade`, `exchange_listing`, `exchange_save_reload`, `exchange_broker_book`), build OK, snímky `REVIEW_SCENE=burza` SK aj EN po 23 bez chýb a bez skrátených textov.
**Ďalší krok:** schválenie náhľadu a zlúčenie; potom míľnik 2 Fázy 2 (poisťovňa, holding, úverový register, obchod medzi mestami).

## 2026-12-21 – Fáza 1, bod 4: banka hráča (vetva `claude/project-thread-l6olt0`)
**Stav:** hotové a otestované automaticky, snímky SK aj EN. Čaká na schválenie zakladateľa. Rozhodnutia a návrhy: [docs/economy/29](../economy/29-banka-hraca.md). Vetva obsahuje PR 7 (NPC) a UI Kniha (vetva 6i1iq0).
**Zmeny:** `npc/BankProducts`, `LoanRequest`, rozšírené `NpcBank`/`NpcEconomy` (banka hráča, produkty, automat úverov, refinancovanie firiem, dohľad CB), `world/PlayerBankService` + `PlayerBankNet`, payloady `PlayerBankSnapshot`/`PlayerBankRequest`, bloky `PlayerBankBranchBlock`/`PlayerBankAtmBlock` + `BankLinkBlockEntity`, `client/PlayerBankScreen`, viac bánk v `EconomyState` (domovská banka hráča, schéma 5), TxType `INTERBANK`, `CompanyRegistry.setWithdrawFloor`. Drobné zásahy do `BankMenu`/`BankScreen` (banka siete bloku). Scéna snímok `REVIEW_SCENE=pbank`.
**Testy:** JUnit 85/85 (`PlayerBankTest` 10), GameTesty 23/23, snímky SK/EN 13+13 bez skrátených textov.
**Ďalší krok:** schválenie náhľadu; potom Fáza 1 Economy hotová – burza a fondy (docs/economy/22) podľa zadania.

## 2026-12-21 – UI Kniha na všetkých obrazovkách Economy (PR #12, vetva `claude/project-thread-6i1iq0`)
**Stav:** Šimon zvolil smer „Hlavná kniha“ a písmo Kniha 3 (Texturina, Vollkorn, Tiny5; OFL). Rámec `client/ui/` (FramedScreen, Ui, UiButton, `Ui.book`) a všetky obrazovky prenesené: bankomat, prepážka, terminál, register firiem, pokladňa CB, trhovisko (stužky Obchod / Moje objednávky, 13 tovarov naraz), nástenka (13 riadkov, graf vpravo), Ekonomika mesta. Polia bez tieňa. Pravidlá a popis: [docs/economy/28](../economy/28-ui-system.md). Čaká na schválenie náhľadu https://claude.ai/artifact/L6bp8ChVV99ciuEbFRBLfx.
**Testy:** build OK, GameTesty 22/22, snímky SK/EN (scény default 93, firmy 21, npc 4) bez chýb a bez skrátených textov.
**Potom (21.12. odpoludnia):** písmo zmenené na Source Serif 4 + štítky písmom Minecraftu (Kniha 3 bola v hre nečitateľná), každé miesto má vlastný `Skin` (banka, bankomat, terminál, nástenka, trhovisko, mesto, kniha), všetky grafy čiarové (`Ui.lineChart`). Šimon schválil 16:46, PR 12 zlúčený do main.
**Ďalší krok:** PR 15 (banka hráča) zlúčiť s main a dokončiť.

## 2026-12-21 – NPC ekonomika: napojenie na Firmy a cenník (PR #7)
**Stav:** main (PR 6 Firmy) zlúčený do vetvy; NPC firmy zapísané v registri cez `registerNpc` (a.s./s.r.o., `OwnerKind.NPC`), účty registra, zánik = `close`; spoločné TxType (WAGE, LOAN, LOAN_REPAYMENT, INTEREST, DIVIDEND, COMPANY_CAPITAL). Cenník v reálnych eurách schválený: mzdy 80/150/400 €, ceny NPC v celých eurách (`priceStepCenti`), NPC_SEED 575 000 € (s pokladnicou 25 000 € = dotácia 600 000 €). Banky pri nízkych rezervách zvyšujú úrok (oprava samovoľného krachu). Tabuľka firiem upravená pre väčšie čísla.
**Testy:** JUnit 62/62 (+ register NPC firiem), GameTesty 17/17, snímky SK/EN bez prekrytí. Lokálne configy `run*/config/realms_economy-npc.toml` treba zmazať, inak držia staré mzdy.
Po zlúčení main s PR 9 snímky ukazujú €. Návrh: mzdy týždenne (`NpcRules.wagePeriodDays = 7`, záväzok `NpcFirm.wagesOwed`, rozpočet domácnosti do výplaty). JUnit 63/63, GameTesty 17/17.
**Ďalší krok:** schválenie PR 7 a intervalu miezd zakladateľom.

## 2026-12-21 – NPC ekonomika, 2. kolo (PR #7)
**Stav:** zapracované 4 rozhodnutia zakladateľa (docs/economy/26): postupný krach firiem aj zakladajúcich (stupne 1–3, udalosti), dividendy podľa podielov vlastníkov, úvery z vkladov s povinnými rezervami (úverový účet `bank:<id>:credit`, `Ledger.openCreditAccount`), panika/run, núdzový úver CB, krach banky s prevzatím. Dotácia mesta čaká na cenník (vlákno trhu). UI redizajn rieši samostatné vlákno.
**Testy:** JUnit 50/50 (NpcEconomyTest 11: + úver tvorí peniaze, run a krach Kupeckej banky / záchrana Mestskej, dividendy vlastníkom, stupne krachu), GameTesty 14/14, build OK. Simulácia 720 dní bez zásahu: stabilná, žiadny krach.
**Ďalší krok:** napojiť mzdy a ceny NPC na cenník cez `MarketPort`; po PR 6 registerNpc a spoločné TxType.

## 2026-12-21 – Fáza 1: NPC ekonomika (vetva `claude/project-thread-e5yn90`)
**Stav:** hotové a otestované automaticky, screenshoty SK aj EN. Čaká na schválenie zakladateľa. Rozhodnutia a návrhy: [docs/economy/26](../economy/26-milnik-npc-ekonomika.md).
**Zmeny:** balík `npc/` (12 skupín domácností, Kupecká banka, 8 NPC firiem z konceptu burzy, denná a 7-dňová dávka, rozhrania `MarketPort`, `BankOffer`, dočasné `FirmRecord`), `world/NpcSavedData` + `NpcCodecs` (samostatný súbor), `config/NpcConfig` (`realms_economy-npc.toml`), `world/NpcService` (dávka po CB a banke), obrazovka `client/CityScreen` + payloady `CityRequest`/`CitySnapshot`, tlačidlo „Ekonomika mesta“ v pokladni CB, TxType `NPC_*`, scéna snímok `REVIEW_SCENE=npc`.
**Testy:** JUnit 47/47 (nové `NpcEconomyTest` 8: súčet = 0, rok stability, presun vkladov, trhový index, vznik a krach firmy, uloženie), GameTesty 14/14 (nový `npc_city_economy`), build OK.
**Ďalší krok:** po zlúčení PR 6 napojiť NPC firmy na register firiem a spoločné TxType; trh napojiť cez `MarketPort`.

## 2026-12-21 – Fáza 1, míľnik 3: trh v meste, trhovisko, mestská nástenka (vetva `claude/project-thread-vm5jx5`)
**Stav:** schválené zakladateľom 21.12. a zlúčené do main (PR #8), vrátane cenníka v celých eurách, dotácie mesta 600 000 €, smaragdu ako 13. tovaru a bankoviek € ([návod na test](test-milnik-3.md)). Rozhodnutia a návrhy: [docs/economy/27](../economy/27-milnik-3-trh.md). Míľnik 2 bol schválený a zlúčený (PR #2–#4).
**Implementované:** `core/CityMarket` – 12 tovarov (config `market.goods`), cena mesta podľa zásoby (pružnosť, rozpätie predaj/kúpa), denná dávka (spotreba obyvateľov, dodávka NPC, návrat k rovnováhe), trhovisko hráčov: okamžitý nákup/predaj (najlepšia ponuka z knihy alebo od mesta), objednávky s limitom ceny (peniaze/tovar v úschove, vypršanie po 7 dňoch, max 10), poplatok 1 % platí predávajúci do pokladnice mesta, sklad trhoviska (kúpený tovar čaká, vyzdvihnutie). Pokladnica mesta `city:city` (rovnaký účet ako firmy v PR #6) si pri nedostatku požičia od CB do limitu 20 000, prebytok nad rozpočet spláca. Sadzba CB raz za 7 dní podľa inflácie košíka cien (`RateRules`). Bloky Trhovisko a Mestská nástenka (dvojbloky, recepty), obrazovka trhu a nástenka (cenník s grafom 14 dní, sadzba CB s vysvetlením a indexom košíka). Udalosti `market_daily`, `market_order_expired`, `cb_rate` pre nástenku/noviny. Schéma uloženia 3.
**Testy:** JUnit 51/51 (nový `CityMarketTest` 12), GameTesty 18/18 (5 nových trhových), build OK, snímanie SK + EN 25 snímok bez chýb a bez skrátených textov (obrazovky trhu/nástenky hlásia skrátený text do logu).
**2. kolo (21.12., pripomienky zakladateľa):** nástenka = tabuľa 3×3 bloky (`NoticeBoardBlock` s `part` 0–8, model len v strednej časti), stánok s majiteľom (`MarketStallBlockEntity`, `MarketStallRenderer`: meno na štíte nad markízou, ponúkaný tovar na pulte), farba markízy a vlajky farbivom (`StallColor`, 6 farieb), ceny ako v reálnom svete v celých eurách aj pri pohybe trhu (CityMarket.EURO, chlieb 6 €, robotník 80 €/deň), cena objednávky sa píše v celých eurách. Snímky SK/EN 27/27 vrátane radu 5 stánkov. Celý cenník a dotácia mesta čakajú na schválenie (artefakt).
**Konflikty pri zlučovaní:** PR #6 (rovnaký `AccountKind.CITY`, nové `TxType`) a vlákno meny € (spoločné kľúče „zl.“, smaragd ako bežný tovar) – vyriešiť pri zlučovaní poradím.
**Ďalší krok:** po schválení zlúčiť; potom firmy (PR #6) a NPC domácnosti nakupujúce na trhu (`CityMarket.buyNow/sellNow`, `referencePrice` pre fondy).

## 2026-12-21 – mena € a bankovky (vetva `claude/project-thread-hm1lly`)
**Stav:** hotové a otestované automaticky, screenshoty SK aj EN. Čaká na schválenie PR.
**Zadanie:** zakladateľ najprv chcel diamantový štandard, potom ho zrušil: mena € bez krytia, žiadne mince. Karta = „Karta“/„Card“.
**Zmeny:** bankovky 1/10/100 € (`BanknoteItem`, `Denomination` ONE/TEN/HUNDRED, alias starých mincí v registri), textúry bankoviek, texty SK/EN (€, hotovosť, bankovky). Pravidlá CB z míľnika 1 sa nemenia. Dokument [25](../economy/25-mena-euro.md).
**Testy:** JUnit 39/39, GameTesty 13/13 (nová kontrola aliasu mincí), build OK, snímanie SK + EN bez chýb.
**Ďalší krok:** po schválení zlúčiť; ostatné vlákna používajú € a bankovky.

## 2026-12-21 – Firmy, 2. kolo (register v2)
**Stav:** blok registra je dvojblok; obrazovka prerobená na záložky (Moje firmy / Register mesta), založenie v 3 krokoch a firmu so 4 záložkami (docs/economy/24, časť „Úprava po spätnej väzbe“). Snapshot nesie register mesta, výpis firmy a trend zisku.
**Testy:** `./gradlew build` OK, GameTesty 16/16, snímky `REVIEW_SCENE=firmy` SK aj EN po 20, bez skrátených textov (grep „[review] skrátený text“).
**Ďalší krok:** schválenie zakladateľom; zjednotenie s UI systémom Economy; cenník po schválení.

## 2026-12-21 – Fáza 1, míľnik Firmy (vetva `claude/project-thread-5nlgm7`, PR #6)
**Stav:** hotové a otestované automaticky, screenshoty SK aj EN. Čaká na schválenie zakladateľa. Rozhodnutia a návrhy: [docs/economy/24](../economy/24-milnik-firmy.md).
**Zmeny:** `api/CompanyApi`, `core/company/*` (register, pravidlá, výkaz), `world/CompanyService`, `world/CompanyCodecs`, `menu/CompanyMenu`, `client/CompanyScreen`, `content/CompanyContent` + `CompanyRegistryBlock`, `net/CompanyRequest` + `CompanySnapshot`, terminál firmy v `BankService.pay`, nové TxType (COMPANY_CAPITAL, COMPANY_WITHDRAWAL, WAGE, REGISTRY_FEE, LOAN, LOAN_REPAYMENT, INTEREST, DIVIDEND), AccountKind.CITY, config `companies`, scéna snímok `REVIEW_SCENE=firmy`.
**Testy:** JUnit OK (`CompanyModelTest`, `CompanyRegistryTest` 7), GameTesty 16/16 (nové `company_found_register`, `company_terminal_revenue`, `company_wages_close`), build OK, snímanie SK + EN bez chýb.
**Ďalší krok:** po schválení zlúčiť PR #6; potom banka hráča (firma typu BANK, `banks_enabled`).

## 2026-12-21 – míľnik 2, 2. kolo pripomienok (vetva `claude/project-thread-fi98at`, PR #4)
**Stav:** zapracované a otestované automaticky, screenshoty SK aj EN. Čaká na schválenie; potom návrh budovy CB.
**Zmeny:** oprava ikony bankomatu (model predmetu v rozsahu −16..32 + JUnit kontrola), `content/CardColor` a farba v `CardData` (6 farieb, `custom_model_data` + select model), prepážka bez hotovosti (karta, prefarbenie, terminál, ohlásený výber, podmienky banky), hotovosť len v bankomate, terminál len napísaná cena.
**Testy:** JUnit OK, GameTesty 13/13, build OK.
**Ďalší krok:** návrh budovy CB zo základného kameňa na schválenie; po schválení zlúčiť PR #2, #3, #4.

## 2026-12-21 – míľnik 2, pripomienky zakladateľa (vetva `claude/project-thread-fi98at`, PR #4)
**Stav:** zapracované a otestované automaticky, screenshoty SK aj EN. Čaká na schválenie zakladateľa.
**Zadanie:** bankomat na dva bloky, dlhší výpis, sumu napísať (nie len klikať), bloky „bez duše“.
**Zmeny:** `content/AtmBlock` (dvojblok ako dvere, loot len zo spodnej polovice), nové modely a textúry cez `tools/art/bank_models.py` + headless Blockbench (každá stena vlastná kresba, `parent: block/block`, modely `atm_lower`/`atm_upper`, model predmetu bankomatu s oboma polovicami). Políčko na sumu (`client/AmountInput`, paket `net/AmountRequest` klient → server, server overuje ako tlačidlá): výber, vklad z inventára s vydaním drobných (`BankService.depositFromInventory`), ohlásenie napísanej sumy, cena terminálu. Celý výpis cez okno (50 pohybov, config `records.bank_statement_lines`, posúvanie, zostatok po pohybe). Nové odmietnutie `NOT_ENOUGH_COINS`. GUI pobočky a bankomatu prerobené.
**Testy:** JUnit OK, GameTesty 13/13 (nové `bank_typed_amounts`, `bank_atm_two_blocks`), build OK, snímanie SK + EN bez chýb.
**Ďalší krok:** po schválení zlúčiť PR #2, #3, #4; potom míľnik 3 (trh v meste, trhovisko, nástenka).

## 2026-12-20 – Fáza 1, míľnik 2: Mestská banka, bankomat, terminál (vetva `claude/project-thread-fi98at`)
**Stav:** hotové a otestované automaticky, screenshoty z hry v SK aj EN. Čaká sa na vizuálne schválenie a herný test zakladateľa ([návod](test-milnik-2.md)). Rozhodnutia a návrhy sú v [docs/economy/21](../economy/21-milnik-2-banka.md). Vetva stojí nad PR #2 a #3.

**Implementované:** Mestská banka (jedna NPC banka, účty `bank:city` a `bank:city:orders` v jednej knihe). Prepážka (blok): vklad, výber z trezoru do 500 zl., vydanie karty (5 zl.) a terminálu (25 zl.), ohlásený výber 1 000 zl. s vyzdvihnutím na druhý deň a zrušením. Trezor s dennou objednávkou mincí od CB. Bankomat (blok): len s platnou kartou, limit 300 zl. na kartu a deň, vklad. Platobná karta (kópia záznamu; nová zneplatní starú, cudzí hráč ju nepoužije). Platobný terminál (blok s BE; položí ho len majiteľ, pri rozbití vypadne s údajmi). Majiteľ nastaví cenu, zákazník zaplatí kartou, poplatok 1 % platí obchodník, zmena ceny počas platby sa odmietne, na jedno otvorenie prejde jedna platba. Pokladňa CB už len vykupuje (vklad a výber sú v banke). Nové udalosti pre nástenku a noviny. Config `city_bank`. Schéma uloženia 2 s migráciou sveta z míľnika 1. Modely cez headless Blockbench (`tools/art/gen_bank_assets.py`), JAR `realms_economy-0.0.2-dev.jar`.

**Testy:**
- JUnit 38/38 (`CommercialBankTest` 13: karty, terminály, platby, odmietnutia, trezor, bankomat a limit, ohlásený výber, uloženie a migrácia, poplatky).
- GameTesty 11/11: prepážka, bankomat s kartou a bez nej, stará a cudzia karta, terminál (platba, dvojklik, zmena ceny, rozbitie s údajmi), uloženie a načítanie banky. Pôvodné testy sú upravené pre pokladňu bez hotovosti.
- `./gradlew build` OK. Screenshoty: `tools/review/capture.sh economy "sk_sk en_us"` bez chýb.

**Známe obmedzenia:** terminál prijíma len kartu (platba mincami a cudzia banka prídu s druhou bankou). Trezor je spoločný pre prepážku aj bankomaty. Ohlásený výber má jednu pevnú sumu (1 000 zl.). Platbu terminálom si sám v singleplayeri nevyskúšaš (sám sebe nezaplatíš), treba druhého hráča cez LAN.

**Ďalší krok:** po schválení míľnik 3 Fázy 1, teda trh v meste a trhovisko (17, bod 2) a mestská nástenka (cenník, sadzba).

## 2026-12-20 – vizuálne schvaľovanie bez spúšťania hry (vetva `claude/project-thread-9mmaof`)
**Stav:** hotové. Zakladateľ zrušil samostatnú „Review Studio“ aplikáciu; ostáva len artefakt v Claude ([postup](review-workflow.md)).
**Zmeny:** `client/review/ReviewCapture.java` (automatické screenshoty z reálneho klienta, len s `realms.review.capture`), run `reviewCapture` + `tools/review/capture.sh` (Xvfb), `tools/review/artifact.py`, `economy/review/ids.json`, `ReviewDataExportTest` (čísla výkupu a scenár hráča), GameTest XML report, predvolené pravidlá výkupu presunuté do `BuybackRule` (config ich len používa).
**Testy:** JUnit 25/25, GameTest 7/7, snímanie 20 screenshotov bez chýb.
**Opravené podľa screenshotov (pripomienka zakladateľa „text netextuje“):** kratšie texty výkupu, tlačidiel výberu a odmietnutí, tlačidlá výberu posunuté pod nadpis, správa o výsledku len v ľavom stĺpci; každý dynamický text sa pri nedostatku miesta skráti s „…“ (`CounterScreen.text`).
**Doplnené:** lapis vyradený z výkupu (zlúčené z PR #2); anglické texty – mena „fl.“ (florin), percentá podľa jazyka, kratšie texty; screenshoty v SK aj EN. Zakladateľ: „inak som spoko“ – míľnik 1 vizuálne schválený.
**Ďalší krok:** zlúčiť PR #2 a #3, potom míľnik 2 podľa zadania.

## 2026-12-20 – Fáza 1, míľnik 1: peniaze a finančný základ (vetva `claude/project-thread-4krjzk`)
**Stav:** hotové a otestované automaticky; čaká na herný test zakladateľa ([návod](test-milnik-1.md)). Rozhodnutia a návrhy: [docs/economy/20](../economy/20-milnik-1-peniaze.md).

**Implementované:** mena zlatý (zl.); mince 1/10/100 zl. (originálne textúry); jedna podvojná účtovná kniha s históriou, ID požiadaviek a invariantom súčet = 0; účty hráča (automaticky), firmy/banky/domácnosti pripravené; centrálna banka (emisný účet, hotovosť v obehu, pokladnica sveta, sadzba, úvery bankám ako API); výkup diamantov a smaragdov (lapis zakladateľ zamietol 20.12.) s limitom na 7 dní a klesajúcou cenou; pokladňa CB (blok cez headless Blockbench, recept, obrazovka: zostatok, výpis, vklad, výber, výkup); SavedData s verziou schémy; denník ekonomických udalostí + `EconomicEventPosted` pre budúcu nástenku/noviny; serverový config s ilustračnými hodnotami.

**Testy:**
- JUnit 23/23 (kniha, CB, výkup a limity, falošné mince, úvery, denná/7-dňová dávka, NBT uloženie/načítanie, aktíva a preklady).
- GameTesty 7/7 (`./gradlew :economy:runGameTestServer`): výkup → výber → vklad, neúspešné transakcie, odmietnutie nevydaných mincí, menu pokladne (dvojklik, vrátenie predmetu, mimo dosahu), uloženie na disk a nové načítanie.
- `./gradlew build` OK, JAR `economy/build/libs/realms_economy-0.0.1-dev.jar`.
- Neoverené automaticky: vykreslenie obrazovky na klientovi (v cloude nie je displej) – overí zakladateľ.

**Známe obmedzenia:** sadzba CB sa zatiaľ nemení (chýba trh/košík); hotovosť sa vyberá priamo v pokladni CB (dočasne, kým nevzniknú banky a bankomaty); mince získané mimo hry (/give) sa dajú vložiť, kým nepresiahnu hotovosť v obehu.

**Ďalší krok:** po hernom teste míľnik 2 Fázy 1 (podľa zadania zakladateľa – napr. NPC banka, pobočka, bankomat, terminál).

## 2026-12-20 – príprava cloudového prostredia (vetva `setup/cloud-dev-env`)
**Stav:** prostredie pripravené a otestované. Ekonomické mechaniky sa neimplementovali (čaká sa na finálne zadanie Fázy 1).

**Overené verzie:** Minecraft 26.1.2 (Mojang: Java 25), NeoForge 26.1.2.130 (najnovšia stabilná pre 26.1.2), ModDevGradle 2.0.151, Gradle 9.2.1 (wrapper overený SHA-256), Temurin JDK 25.0.5.1+2. Pozn.: existuje MC 26.4.1 s NeoForge 26.4.1.x-beta – cieľová verzia sa nemení bez súhlasu.

**Testy:**
- `./gradlew build` – OK, JAR `realms_economy-0.0.1-dev.jar`.
- JUnit `AssetIntegrityTest` – 1/1 OK.
- `./gradlew :economy:runGameTestServer` – „All 2 required tests passed“. Negatívna kontrola: zámerne zlý test zhodil build s exit 1.
- Blockbench headless MCP – 23 nástrojov, model vytvorený, validovaný, exportovaný. `bbmodel_render` v cloude nefunguje (WebGPU/npm cez proxy) → náhľad cez `tools/art/preview_model.py`.
- jdtls 1.64.0 – LSP initialize + go-to-definition OK.
- Context7 – server odpovedá, anonymná kvóta vyčerpaná. Zakladateľ nechce zakladať kľúč → **odstránený**; náhrada: zdrojové kódy Minecraft/NeoForge (sources jar) + docs.neoforged.net (WebFetch, overené dostupné).
- Context Mode 2.2.22 – MCP server v Node 24 funguje, exit kód zachová; **vypnutý** (hooky na všetky nástroje kolidujú s `trim-build.sh`, rýchlo sa meniaci kód, licencia ELv2). Alternatíva: hook + deny pravidlá.
- `trim-build.sh` – opravený, exit kód Gradle sa zachová (otestované 0 aj 1).

**Zmeny:** Gradle multiprojekt + `economy/` kostra, skúšobná pokladnička (`art/economy/`), 4 externé skills (Jahrome907/minecraft-agent-skills @ 24db50c, MIT), 4 projektové skills, `.mcp.json`, `.claude/settings.json`, `scripts/cloud-setup.sh`, `.github/workflows/build.yml`.

**Ďalší krok:** finálne zadanie Fázy 1 → míľnik 1 (mince, účet, účtovná kniha, CB) v novej session.

## 2026-12-23 (PR 27) – zamerania miest a stavebné bloky miest
- Stav: 108 blokov `city_*` v mode (CityContent), 36 stavieb zameraní so snímkami a kontrolou; zápis docs/civilization/15. Čaká na Šimonove pripomienky k vzhľadu.
- Testy: kompilácia a snímky z hry prešli; JUnit a GameTesty beží CI.
- Zmeny: tools/art/civ (zamerania.py, kontrola.py, bloky_mod.py, minecolonies.py), economy content/CityContent + CityParts, zdroje blokov.
- Ďalší krok: ručne opraviť 6 označených stavieb, funkčné bloky v C2, preladiť banky do palety finančného mesta.

## 2026-12-25 – Elite, zakladateľ 1. časť (vetva `claude/project-thread-stx4jl`)
- Stav: nový mod `elite/` (`realms_elite`). Mory a motýle vo svete, premena hmyzu dotykom, palica na 3 kusy, premena zakladateľa v kŕdli, dve magické podoby s plášťom, okno zakladateľa, tajná kapitola sprievodcu. Popis a rozhodnutia: docs/elite/02.
- Testy: JUnit 4/4, GameTesty Elite 5/5 (spolu s Economy 76/76), snímky z klienta 19 bez chýb.
- Zmeny mimo Elite: `Guide.secret` + `Guide.chapters(hráč)` a `HubService.secret` v Economy; `settings.gradle`, CI.
- Ďalší krok: chov (hlbší), dimenzia podľa obrázka zakladateľa (farba podľa člena, Sieň siedmich, trezor), potom Autorita s ultrakumou.

## 25. 12. Prerábka, druhá časť (vetva claude/project-thread-jyna91)
- Detaily na domoch osady: `tools/art/civ/detaily.py` (debničky pod oknami, drevo a seno na dvore), 444 detailov na 98 plánoch, docs/civilization/28.
- Siluety ľudí: zvonové sukne, tuniky, nadýchané rukávy v `PersonModel`, docs/economy/50.
- Testy: Civilization GameTesty prešli, snímky `praca` a `ludia` bez chýb.
- Ďalej: vojaci Governance, budovy podnikov, modely zo zoznamu docs/dev/kontrola-modelov.md, krok sprievodcu pre stranu Trh.

## 2026-12-25 – Elite, Astrál a nový hmyz (vetva `claude/project-thread-stx4jl`)
- Stav: dimenzia Astrál s palácom, sieňou siedmich, trezorom a skleníkom, vstup z okna Elity, smrť zakladateľa na trón (docs/elite/04). Dvanásť druhov hmyzu s novými siluetami z mála kociek (docs/elite/02, časť 9).
- Testy: GameTesty Elite vrátane `elite_astral`, `elite_throne`, `elite_vault`; snímky `astral`, `hmyz`, `okno`, `premena` bez chýb.
- Tri astrálne podoby zakladateľa (Tieň, Hvezdár, Hmla), vidno ich len v Astráli.
- Ďalší krok: hlbší chov, ovládanie jedného človeka, Esencia, Supreme.

## 25. 12. Vlastné domy osady (vetva claude/project-thread-jyna91)
- 12 vlastných domov (`tools/art/civ/domy.py`, docs/civilization/29), staré plány v `stavby/stare.txt` pre už postavené domy.
- Testy: Civilization GameTesty 193/193, snímky `REVIEW_SCENE=domy`.
- Ďalej: ostatné stavby osady v rovnakom štýle, potom budovy podnikov.
