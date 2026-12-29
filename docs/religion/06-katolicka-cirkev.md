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

## Môj predpoklad (zakladateľ neurčil)
Meno „Úsvit“, všetky čísla a sumy, 3. úroveň pre nátlak, mená a povahy pápežov, rúcha.

## Čo chýba
Časti 4 a 5, štyria pomocníci pápeža (prídu s 4. časťou). Kláštor nemá vlastnú budovu, jezuiti školu ani úradníkov (politika v 4. časti). „Vystrašenie“ exorcistu je zatiaľ len úder. Kázeň nemá vlastné gesto ani slová. Neoverené: hranie rukou, viac hráčov, vyváženie videní (odhadom vyše 10 týždňov po prvé vyslovenie mena).

Kód: `religion/.../core/Church`, `church/`, `client/ChurchScreen`. Testy `ChurchTest`, `realms_religion:church` (`-PvsetkyMody`). Snímky `REVIEW_SCENE=cirkev`.
