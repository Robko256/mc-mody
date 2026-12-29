# Katolícka cirkev v hre

## Dohodnuté (zakladateľ 29. 12.)
- Cirkev je krajná protiváha Argosa: on ťaží z krivdy, strachu a hnevu, cirkev ich lieči. Kult ju má ako protiklad; cirkev je väčšia, kult môže byť silnejší vplyvom.
- Pápež je médium s darom od protipólu Supreme. Konkláve musí byť krátke. Vatikán nie je, grécka cirkev nebude.
- Kardináli, arcibiskupi, biskupi, rehole, exorcista (nahrádza hrdinov), relikvie ako sedem zrniek, omše, krsty, sobáše, pohreby, spoveď, škandály (aj rodiny duchovných), noviny, majetok, politika, rozmanité pôvody.
- Stavia sa po častiach: 1) hierarchia, dar, konkláve, 2) obrady, 3) rehole a exorcista, 4) škandály, noviny, majetok, politika, 5) zrnká.

## V hre (1. časť)
- **Úrady**: seminarista (povolanie dostane obyvateľ mesta), farár, biskup (každé mesto), arcibiskup (každý štát), 12 kardinálov, pápež. Zomierajú vekom (nad 72, raz za týždeň), miesto sa zaplní zdola.
- **Dar Úsvitu**: sila rastie s počtom veriacich (bojovný pápež vidí ostrejšie). Raz za týždeň videnie posunie, ako blízko je k menu zakladateľa (vidí to len zakladateľ). Pri 100 % ho pápež vysloví, ľudia miest stratia k nemu dôveru a ukazovateľ klesne na 60 %.
- **Konkláve**: deň po smrti pápeža tri kolá. Treba dve tretiny, v treťom kole stačí väčšina z dvoch najsilnejších. Meno pápeža podľa jeho povahy.
- **Nátlak**: s kultom od 3. úrovne sa medzi kolami dá zatlačiť na jedného bojazlivého kardinála. Peniaze nerozhodujú; kúpa biskupa kultom bola zrušená.
- **Povahy pápeža**: milosrdný (všetky dary chudobným, spokojnejšie mestá), spravodlivý (dvakrát viac spovedí), bojovný (ostrejší dar).
- Z prvej verzie ostáva: priazeň biskupa za dar, kázne, hlasy v štáte, uznanie hlavy štátu.

## V hre (2. časť: obrady)
- **Omša**: každú siedmu dopoludňu zvonia zvony, až 24 ľudí si sadne do lavíc, farár stojí pri oltári. Nálada +4, zlé pocity −20 %, zbierka 2 € z vreciek na účet farnosti (z neho ide milodar).
- **Viera chráni**: kto bol na omši za posledných 7 dní, tomu sa zlá emócia vnúti len napoly (`Minds.addWard`). Platí pre všetko, čo ide cez `Minds.impose`.
- **Sobáš**: v kostole (bez kostola na námestí ako doteraz), potom hostina v krčme. Platby podnikom prídu v 4. časti.
- **Krst**: po narodení dieťa dostane krstných rodičov (muž a žena); tí ho ako sirotu prijmú prednostne.
- **Pohreb**: s farárom sa smútok skráti na polovicu.
- **Spoveď**: vyspovedaný príde do kostola a zlé pocity mu klesnú o 40 %.
- Záložka **Obrady**: ďalšia nedeľa, koľko ľudí chodí, posledné obrady.

## V hre (3. časť: rehole a exorcista)
- **Rehole** prichádzajú po jednej (prvá hneď, ďalšia o 2 dni), každá má dom v jednom meste s kostolom. Rehoľník v rúchu svojej rehole stojí v kostole.
  - **Benediktíni**: kostol je ich kláštor. Človeka so zlým pocitom od 40 % prijmú na 7 dní (3 cely), pocit mu denne klesá a Argos sa k nemu nedostane (`EliteApi.addSanctuary`, odmietnutie `SHELTERED`).
  - **Františkáni**: denne pomôžu piatim najubolenejším v meste.
  - **Dominikáni**: keď je v ich meste niekto z Argosových služobníkov, blíži sa dar k menu (+10), zakladateľ dostane správu a druh akumy sa zapíše exorcistom.
  - **Jezuiti**: obyvateľom ich mesta sa nedá zlomiť vôľa (`SCHOOLED`, aj ultrakuma).
- **Exorcista**: najviac jeden na mesto, biskup ho vymenuje, keď sa v meste objaví akuma. Príde k nemu a modlí sa 60 s (druh, ktorý už pozná, 30 s), potom je akuma vyhnaný a hostiteľ voľný. Úder Argosa modlitbu preruší a pridá 20 pochybnosti (denne −5). Od 60 ho Argos po premene ovládne klikom; nový príde po 28 dňoch.
- Záložka **Rehole**.

## V hre (4. časť: škandály, noviny, pomocníci)
- **Škandály** (`core/Gazette`): asi v tretine týždňov sa biskupovi stane tajná rodina, vzťah dvoch mužov, nechcená svadba alebo zmiznuté peniaze. Skryté vidí len zakladateľ s kultom. Keď vyjde, odpovie pápež podľa povahy: milosrdný prizná (povesť −10), spravodlivý potrestá (−15, biskup odíde), bojovný zatají (−20).
- **Povesť** 0 až 100 (začína 80, +3 týždenne): určuje, koľko ľudí príde na omšu.
- **Posol Úsvitu** vychádza v nedeľu: priznania a tresty, odhalenia, exorcizmy, nové rehole, omša; pri podozrení od 60 varuje pred kultom a ľudia miest strácajú k zakladateľovi dôveru.
- **Ťahy zakladateľa** (záložka Posol): rozšíriť skrytý škandál (kult 1), vymyslieť nový (kult 3; dominikáni ho po 2 dňoch odhalia, povesť +20), kúpiť tlačiara (číslo nevyjde) alebo podstrčiť nezmysel (povesť −10), po 5 000 €.
- **Pomocníci pápeža**: štyria najsmelší kardináli sú štátny sekretár, prefekt učenia, almužník a komorník. Účinok má zatiaľ len prefekt (videnia o 2 rýchlejšie), ostatní prídu s 5. časťou.

## V hre (5. časť: majetok, politika, sviatky)
- **Majetok** (`church/Treasury`): pri vzniku 2 % úspor mesta, potom týždenne zbierky, závety, nájmy a kláštorné dielne; platí duchovných a opravy. Bez peňazí zatvára kláštory. Nové peniaze nevznikajú.
- **Sviatky** (`core/Estate`): dni 14 a 42 roka sprievod, deň 28 jubileum (pútnici, mestá zarobia), deň 49 synoda (svadby rozvedených a rovnakého pohlavia, manželstvo kňazov; čo povolí, už nie je škandál). Týždeň pred sviatkom vykupuje chlieb, sviečky a lesné plody.
- **Politika:** biskup odporučí kandidáta pred voľbami; uznaný vládca podpíše zmluvu o školách a daniach; keď pápež tuší meno a zmluva niet, arcibiskup káže proti kasínu (o 30 % menej hostí).
- **Vylúčenie:** keď pápež vysloví meno alebo dominikáni odhalia tvoju lož. Pokánie stojí 10 000 €.
- **Pomocníci:** almužník teší mestá, komorník zvyšuje príjmy, sekretár zmluvu so štátom, prefekt pátra.

## V hre (6. časť: sedem zrniek)
`core/Grain`, záložka Cirkev, len zakladateľ. Útecha: v noci pri kostole. Milosť: dar 10 000 € u františkánov. Pokoj: prázdny kláštor, v noci. Pravda: 3. úroveň kultu u dominikánov. Odvaha: zlomený exorcista. Múdrosť: počas konkláve. Nádej: ostatných šesť a uznanie alebo tvoj pápež. Všetkých sedem: Supreme už nič neuspí.

## Môj predpoklad (zakladateľ neurčil)
Meno „Úsvit“, všetky čísla a sumy, 3. úroveň pre nátlak, mená a povahy pápežov, rúcha.

## Čo chýba
Tovar reholí nie je priamo na trhu vedľa hráčových výrobkov (len ako príjem cirkvi), pokladnica nemá účty v bankách, duchovní nemajú vlastné postavy rodín, zrnká nemajú 3D model. Videá sviatkov a sprievodu nie sú; hranie rukou neoverené.

Kód: `religion/.../core/Church`, `church/`, `client/ChurchScreen`. Testy `ChurchTest`, `realms_religion:church` (`-PvsetkyMody`). Snímky `REVIEW_SCENE=cirkev`.
