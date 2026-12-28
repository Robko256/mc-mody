# 60 Podnikanie bez papierov (26. 12. 2026) – schválené a v hre

## Dohodnuté (slová zakladateľa, 26. 12.)
- Economy je „strašná byrokracia“ a nebaví. Chce predajne a podniky, ktoré hráčov učia podnikať.
- Cisárska pečať neplní účel a zavadzia.
- Po návrhu 1 (15:37 UTC): podniky majú ostať **rozmanité ako doteraz**, pri každom má byť jasné, čo a ako sa dá robiť. **Vlastné ceny a čísla ostávajú.**
- **Nič sa nezamyká na neskôr**: predavači, reklama, banka, karta, úver, poistenie, burza, fondy, noviny, holding aj vlastná banka sú dostupné hneď.
- Formy a presúvanie peňazí hráč/firma preč. Zakladanie nemusí ostať. Účtovník a audítor dostanú inú úlohu, terminál môže ostať.
- Moc podľa kategórií je lepšia než pečať, ale má jej byť viac a prepracovanejšej.
- CB, banka a ostatné inštitúcie sú priveľmi zložité. Nemajú byť triviálne (vynášajú najviac), ale nastaviť impérium musí byť výrazne ľahšie.
- Po návrhu 2 (15:49 UTC): **poisťovňa preč úplne**, je zbytočná. Banka má mať viac nastavení než tri, ale jednoduchších než dnes; nastavenie „komu požičiaš“ zamietnuté. Fondy lepšie spracovať. Podoba moci namiesto pečate je „konečne použiteľná“. Účtovník v poriadku. Audítor **nemá byť detektív**. Terminál sa kupuje **v banke** a pridá sa podniku **automaticky ako vylepšenie** (na pult aj inde), nie je to blok.

- Návrh 3 **schválený** (15:54 UTC) so zmenami: v banke žiadne hotové štýly („vyvážená“ a podobne preč), **CB je digitálna appka, nie budova**. Úvery aj fondy v poriadku.

## V hre
- **Podnik** (`ShopScreen`, `commerce/ShopLive`, `Trades`, `Wares`): 26 druhov hneď, výber z kariet a jedna cena otvorenia. Peniaze podniku sú peniaze majiteľa. Ceny presným číslom alebo +/−; zákazník platí hneď pri pulte; večerná karta (`Evening`) ukáže zisk, jednu lekciu a jednu voľbu. Hotel, klinika, stráž, stavebná firma a developer majú vlastnú prácu.
- **Účtovník** ráno zaplatí mzdy, napíše, ktorý tovar ide pod cenu nákladov, a objedná tovar. Berie podľa veľkosti podniku: plnú mzdu až pri piatich ľuďoch, sólo podnik šestinu (`CompanyService.accountantWage`, prepočet každý deň). O strate napíše raz za týždeň.
- **Audítor** dá na požiadanie známku A až E (`AuditBook`): lacnejší alebo drahší úver a cena akcií. **Terminál** sa kupuje v banke a pridá sa podniku ako vylepšenie (`BankService.buyTerminal`); blok terminálu ostal len pre staré svety.
- **Banka hráča** (`PlayerBankScreen`): deväť čísel na jednom okne, pri každom hodnota v meste. **Fondy** (`FundDeskScreen`): všetkých osem na jednom okne. **CB** (`CentralScreen`): appka v hlavnom menu; budova sa v nových svetoch nestavia.
- **Impérium**: všetky podniky na jednej obrazovke, riaditeľ s cieľom aj pre banku a fondy (`DirectorBook`).
- **64 mocí v 8 skupinách** namiesto pečate: `power/Might` (zoznam), `power/MightBook` (čo platí, vrátenie), `world/MightService` (čo urobí), `client/MightScreen`, čísla účinkov `core/Tuning`. Vrátenie nikdy neprepíše novší zásah do toho istého čísla. Nová moc = položka v `Might`, vetva v `MightService`, texty `might.*`; stráži to `MightTest`.
- **Burza v novom svete**: akcia sa otvorí až po prvom skutočnom výkaze (predtým za 1 € a rástla 10 % denne), stráži `FirstPriceTest`.
- **Vyradené, v starých svetoch funguje ďalej:** blok terminálu, šachový a zmluvný stôl, stôl poisťovne (bez receptu, mimo záložky). Poisťovňa hráča zanikne a imanie sa vráti majiteľovi. Dodávka vopred nemá záložku.

## Namerané pred prerábkou (kód a `REVIEW_SCENE=hrac`)
- Po prvý predaj: 5 okien (stánok, banka, register, firma, pult), asi 30 klikov a polí, poplatok za založenie 450 €.
- Domácnosti nakupujú raz za deň v dávke (`ShopBook.onNewDay`). Postavy pred pultom (`ShopRenderer`) sú len obraz včerajška; hráč nikdy nevidí, že mu niekto platí.
- Skript s jedným predavačom a účtovníkom (360 € za deň) a jednorazovou zásobou 64 chlebov: po 7 dňoch dlh na mzdách 3 080 €, pult pritom ukazoval mzdy 0 € a stratu 30 € za deň.

- Hotel, klinika, strážna služba, stavebná firma a developer hráča nemajú vlastnú prácu: `CompanyType` ich pozná, ale žiadna mechanika podniku ich nepoužíva (nemajú pult ani blok, `CompanyService.kit`).
- Nastavenia: banka 12 čísel (`BankProducts`), poisťovňa 7 čísel + spôsob plnenia + zaistenie, investičná spoločnosť poplatky a zloženie pri každom fonde, CB 6 okienok.

## Návrh 3 (ako bol predložený)
1. **26 podnikov hneď** (dnešných 27 bez poisťovne). Klik na pult, výber zo skupín, karta „Čo tu robíš“ a jedna cena otvorenia. Podnik má peniaze spoločné s majiteľom. Podniky bez práce ju dostanú (hotel izby, klinika liečenie, stráž ochrana, stavebná firma zákazky, developer pozemky).
2. **Jedno okno podniku:** ceny presným číslom alebo +/−, odhad kupujúcich a zisku pri susedných cenách, predavači, reklama, kvalita, terminál, účtovník, pobočka. Zlé číslo hra dovolí, len ukáže následok.
   **Zatvoriť podnik** (28. 12.) je vlastný riadok okna a ide vždy: tovar na pulte nebráni (vlastný sa vráti do batohu, zvyšok prepadne), dlh sa doplatí z účtu, zamestnanci odídu, vklady v banke hráča prejdú do inej banky. Budovu si hráč nechá prázdnu (na pulte môže otvoriť iný podnik), alebo ju dá zbúrať. Bráni len dlh, na ktorý nie sú peniaze, a okno povie, koľko chýba.
3. **Predaj naživo a večerná karta** z návrhu 1 ostávajú (zákazník platí hneď; večer zisk, jedna lekcia, jedna voľba).
4. **Peňažné inštitúcie:**
   - **Banka:** jedno okno, tri hotové štýly a deväť čísel v troch skupinách: Účty (úrok sporenia, poplatok, najmenší vklad), Pôžičky (úrok, najviac požičia, splácanie), Karty (cena karty, cena terminálu, podiel z platby). Pri každom hodnota v meste, pod nimi následok zmeny, vedľa rozpis, z čoho banka žije. Žiadosti sa neschvaľujú po jednej, rozhoduje hranica. Sankciu za výber, podiel splátky, limit bankomatu a povinné rezervy drží hra.
   - **Fondy:** osem fondov (päť bežných, oprava firmy = private equity, obchod medzi mestami = hedge, cesty a mosty = infraštruktúra) s jasným rizikom. Pri fonde zloženie po percentách, štyri poplatky, graf proti mestskému fondu, ľudia a správa z burzy s voľbou dokúpiť/nechať/predať.
   - **CB:** jeden pult – peniaze sú lacné/bežné/drahé, predaj diamantov, výmena bankoviek, trezor, pomoc vlastnej banke. Hráč na nej nič nenastavuje; sadzbu mení len cisárska moc.
5. **Impérium na jednej obrazovke**, riaditeľ s cieľom pre každý podnik vrátane banky a fondov (dnes ich holding viesť nevie).
6. **64 mocí v 8 skupinách** (Podnik, Človek, Trh, Banky, Burza, Mesto, Obloha, Osud) namiesto pečate: namieriť, vybrať z kolesa, sila alebo presné číslo, trvanie, čo uvidia hráči; čísla sa dajú vrátiť. Časť jadra už je v `power/Numbers` a `SealBook`.
7. **Účtovník** stráži mzdy, povie, na čom majiteľ prerába, a objedná tovar. **Audítor** dá firme na požiadanie známku A až D; dobrá známka = lacnejšia pôžička a drahšie akcie (dnešné jadro `AuditBook`). **Terminál** je vylepšenie z banky, bez bloku, v ktoromkoľvek podniku.
8. **Zmizne:** poisťovňa, zakladanie v troch krokoch, formy, licencie, presuny peňazí, tabuľky pečate, zmluvný a šachový stôl, dodávka vopred, zamykanie.

Jadro (účtovná kniha, trh, NPC ekonomika) ostáva pod povrchom, používajú ho Civilization, Governance a Elite. Staré svety: existujúca firma sa zmení na podnik. Staré svety s poisťovňou: zmluvy sa ukončia, imanie sa vráti majiteľovi, budova ostane. Ceny otvorenia a čísla v obrázkoch sú na ukážku.

Obrázky a zdroj: projektový priečinok `economy/zjednodusenie` (`navrh-3`), pozadia `REVIEW_SCENE=podnikanie`.
