# 32 – Zvyšok Economy: návrhy (fáza 3 a odložené veci)

**Stav 22. 12. 2026, 19:00: míľnik 3 (firmy a trh) SCHVÁLENÝ zakladateľom so zmenou „zákazníci nevyberajú len podľa ceny“. Míľniky 4 a 5 upravené podľa jeho pripomienok, čakajú na schválenie. Nič nie je naprogramované.** Čísla na obrazovkách sú ukážkové, ladia sa v audite. Kde sa tento dokument líši od [14](14-investicna-spolocnost.md), [16](16-npc-ekonomika.md), [18](18-imperator.md) a [19](19-vydavatelstvo.md), platí tento.

## Dohodnuté so zakladateľom (22. 12.)
1. **Cena nesmie byť jediný dôvod nákupu.** Hra učí postaviť firmu tak, aby k nej ľudia chodili aj pri vyššej cene a aby si tú cenu obhájila. Platí pre všetky firmy vrátane novín (najčítanejšie a najrozšírenejšie noviny môžu stáť viac). Hra hráčovi neradí zlacniť.
2. **Výnos z fondu** je na účte do 3 herných hodín, nie raz za 7 dní.
3. **Názvy:** firma sa všade volá svojím názvom, nie menom hráča.
4. **Magazín sa ruší.** Rebríček je strana v novinách. Každé mesto má jedny štátne (mestské) noviny, ďalšie zakladajú len hráči.
5. **Ťahy magnátov sú náhodné**, nie raz za 7 dní.
6. **Šachový stôl** môže mať každý hráč, ale len ukazuje jeho postavenie na trhu. Zasahovať do trhu môže **len operátor**, nikto iný.
7. **Private equity neukazuje dopredu výsledok** ani dnešnú hodnotu firmy. Hráč má podnik spoznať a rozhodnúť sa správne.
8. **Cudzie meny** (perla, groš, zmenáreň) až s modom Governance.
9. **Audítor** schválený.
10. Všetky mody sa pripravujú na podvody a ich odhalenie: [02-podvody-a-odhalenie](../02-podvody-a-odhalenie.md).

11. **Nikde žiadne zlomky, všade percentá.** Pomer sa píše ako 40 %, nie „2 z 5“ ani „tretina“. Platí pre všetky mody (pravidlo v [28](28-ui-system.md)).
12. **Operátor mení aj konkrétne čísla a určí, ako sa čo vyvinie**, nielen udalosti.

## Poradie
| Míľnik | Obsah | Závisí od |
|---|---|---|
| 3 Firmy a trh (schválené) | predajňa so zákazníkmi, súkromné trhovisko, udalosti na trhu, dodávka vopred, zmluvný stôl hráčov, výplata výnosov z fondov, strop vplyvu 20 % | míľnik 2 dokončený |
| 4 Noviny, magnáti, postavenie | mestské noviny, vydavateľstvo hráča, plagáty, holubia pošta, 3 magnáti, prevzatie, šachový stôl, cisárska pečať operátora | míľnik 3 |
| 5 Fondy a dlhy | private equity, hedge, infraštruktúra, dlhopisy, nebankovka, exekútor, audítor | míľniky 2 a 4 |

## Ako si zákazníci vyberajú (návrh k bodu 1, pre míľnik 3)
Rovnaký princíp ako výber banky v [16](16-npc-ekonomika.md): trhové podiely, nie víťaz berie všetko. Každá trieda domácností hodnotí firmu podľa šiestich vecí:

| Vec | Z čoho vzniká | Čo to stojí |
|---|---|---|
| Kvalita | suroviny, zručnosť zamestnancov, vybavenie predajne | drahšie suroviny, vyššie mzdy |
| Dobré meno | spokojné nákupy; rastie pomaly, padá rýchlo | čas |
| Vždy na sklade | zásoba a dosť predavačov | peniaze viazané v tovare |
| Blízko domova | počet predajní (sieť) | nájom, predavači |
| Reklama | inzeráty a plagáty | platba vydavateľstvu |
| Cena | hráč | marža |

- Chudobní dávajú najväčšiu váhu cene, stredná trieda pomeru ceny a kvality, bohatí kvalite a menu. Lacná cesta teda ostáva možná, ale nie je jediná.
- Domácnosť porovná cenu s tým, čo za ňu dostane. Vyššia cena drží, kým ju kvalita a meno unesú; pri zhoršení kvality pri rovnakej cene meno padá.
- Každá výhoda stojí peniaze, aby nestačilo len zdražieť. Domácnosti stále míňajú len to, čo majú.
- Rovnaký vzorec používajú aj NPC firmy a pri novinách je „sieť“ počet stánkov a „kvalita“ rýchlosť a dôvera. Drahší je potom aj inzerát.
- Obrazovka ukazuje fakty (kto kúpil, čo hovoria, porovnanie s priemerom), nie radu, čo urobiť.

## Pravidlá
- **Zásada pre všetky rozhodnutia:** hra ukáže fakty a stopy, nie výsledok vopred. Platí pre private equity, hedge, infraštruktúru aj pôžičky.
- **Fondy:** výnos sa počíta v dennej dávke, na účet príde do 3 herných hodín.
- **Súkromné trhovisko:** jedna spoločná kniha objednávok s mestom, poplatok ide trhovisku, kde bola objednávka zadaná; vlastník určí poplatok 0–3 %, nájom, skladné a kto smie predávať.
- **Udalosti na trhu:** náhodné, menia zásobu v `CityMarket`, náznak deň vopred na nástenke.
- **Dodávka vopred:** záloha 10 % z oboch strán, porušenie = prepadnutie. **Zmluvný stôl:** výmena jednou transakciou; zmena ponuky zruší obe pečate.
- **Strop 20 %:** obchody jedného hráča nad 20 % objemu sa do zložky fondu nerátajú, opakovanie zverejní CB.
- **Noviny:** správy vždy pravdivé, komentár označený. Mestské noviny patria mestu, sú lacné a základné; hráč si cenu svojich určuje sám. Magnáti noviny nezakladajú. Holubia pošta sa v rozhraní nespomína.
- **Magnáti:** každý herný deň v náhodnú hodinu hodí hra za každého kockou. Šanca závisí od povahy, peňazí a príležitosti; môže urobiť dva ťahy za deň, alebo dva týždne nič. Výpočet ostáva v dennej dávke. Nad 30 % akcií povinná ponuka všetkým, na obranu 7 dní; mimo burzy prevziať nemôžu. Pri krachu dražba firiem.
- **Šachový stôl:** figúrky = podiely hráča a súperov, história, dôvod zmeny. Body vplyvu sa rušia, nikto ich nezbiera.
- **Pečať, Čísla:** každá hodnota v Economy sa dá prepísať (trh, banky, firmy, burza, ľudia, mesto). Po zmene ju operátor pustí späť trhu, drží zvolený počet dní, alebo zamkne. Pôvodná hodnota ostane v denníku a dá sa vrátiť. Vypočítané hodnoty (zisk, cena akcie) dostanú pevnú hodnotu navrch výpočtu. Peniaze na účte sa menia len zápisom v účtovnej knihe („zásah operátora“, vydá alebo stiahne CB), aby kniha vždy sedela.
- **Pečať, Vývoj:** cieľová hodnota, počet dní, cesta (rovno, kolísať, skokom), istota (určite alebo šanca v %) a dôvod do novín. Rovnako sa určí výsledok jednorazovej veci: kto vyhrá prevzatie, čo spraví magnát, či dlžník zaplatí, či firma skrachuje. Plán sa dá zrušiť; prepočet ostáva v dennej dávke.
- **Cisárska pečať:** len operátor (v hre pre jedného hráča majiteľ sveta). Nedá sa vyrobiť, kúpiť ani vidieť v ponukách. Zásahy idú do denníka.
- **Private equity** (56 dní, malý vklad zamknutý do konca): každá firma má skrytý pravý problém, všetky stopy (výkazy, sklad, ľudia) naň sedia. Preverenie stojí peniaze a odkryje ďalšie stopy. Dopad kroku ukáže až ďalší výkaz; na konci hra vysvetlí, čo bol problém a čo rozhodnutie spôsobilo.
- **Hedge:** ceny z iných miest v €, so zdržaním správy; zisk si hráč počíta sám. **Infraštruktúra** zatiaľ ako záznam (kratšia cesta na mape obchodu, závora pri stanici).
- **Exekútor:** len zástava, lehota 3 dni; nikdy inventár hráča. **Audítor:** známka firmy, lacnejšie dlhopisy, vyššia šanca odhaliť podvod.

## Čaká na iné mody
- **Civilization:** pozemky, developer, hypotéky a realitný fond na domoch, budovy firiem a magnátov, fyzické mosty, výroba zamestnancov, skutočné postavy obyvateľov.
- **Governance:** cudzie meny a zmenáreň, štátna mena, tlak na mesto, monopol, lobing, dane, súd, verejná mienka.
- **World a Maritime:** navštíviteľné mestá, karavány s prepadnutím, prístavy, lode.
- Budova CB ostáva odložená.

## Ukážka
Náhľad: https://claude.ai/artifact/938cCujf9k3eS98Rrh52DY. `python3 tools/art/concept_m3.py .` (modely a scény, pomôcky v `concept_kit.py`) a `REVIEW_SCENE=navrhy3 tools/review/capture.sh economy sk_sk`. Obrazovky kreslí `client/review/RestConceptScreen` (len snímky), nové vzhľady v `Skin`: PRESS, INFLUENCE, SHOP (FX a scéna zmenárne počkajú na Governance). Vetva je len ukážka a do main sa nezlučuje celá.
