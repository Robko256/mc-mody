# 32 – Zvyšok Economy: návrhy (fáza 3 a odložené veci)

**Stav 22. 12. 2026: NÁVRH, čaká na schválenie zakladateľa. Žiadna herná logika nie je naprogramovaná.** Schválené rozhodnutia sú v [14](14-investicna-spolocnost.md), [16](16-npc-ekonomika.md), [18](18-imperator.md), [19](19-vydavatelstvo.md), [30](30-faza-2.md); tu je len to, čo navrhlo vlákno. Čísla na obrazovkách sú ukážkové, ladia sa v audite.

## Poradie (návrh)
| Míľnik | Obsah | Závisí od |
|---|---|---|
| 3 Firmy a trh | predajňa s NPC zákazníkmi, súkromné trhovisko, udalosti na trhu, dodávka vopred, zmluvný stôl hráčov, výplata výnosov z fondov, strop vplyvu 20 % | nič |
| 4 Noviny, magnáti, vplyv | vydavateľstvo, magazín, plagáty, holubia pošta, 3 magnáti, prevzatie, vplyv, cisárska pečať | míľnik 3 (udalosti) |
| 5 Fondy, meny, dlhy | private equity, hedge, infraštruktúra, zmenáreň, dlhopisy, nebankovka, exekútor, audítor | míľnik 2 (obchod medzi mestami), 4 (magnáti) |

## Otázky na zakladateľa (s odporúčaním)
1. Poradie troch míľnikov vyššie – áno.
2. NPC obyvatelia nakupujú vo firmách hráča (dnes firma zarába len terminálom od hráčov, zamestnanci len stoja peniaze, [24](24-milnik-firmy.md) bod 6) – áno, ako prvé.
3. Magnát smie útočiť na hráča – áno; prevziať môže len firmu na burze, ponuka trvá 7 dní.
4. Private equity: malý vklad cez banku alebo investičnú spoločnosť, peniaze zamknuté do konca fondu; hedge a infraštruktúra len vysoký vklad.
5. Perla (Prístavné) a groš (Horné mesto) už teraz, ale len ako cudzie bankovky na kúpu a predaj; účty, mzdy a ceny doma ostávajú v €. Účtovná kniha ostane v jednej mene.

## Podoba vo svete
Pult s tovarom a zákazníkmi · brána trhoviska so stánkami · prázdne debny a tabuľa pri neúrode, vlajky pri sviatku · stôl s dvoma pečaťami · tlačiarenský lis, stánok Kuriér, plagátová plocha, holubník · koč magnáta pri registri firiem · šachový stôl (figúrky = inštitúcie) · presýpacie hodiny PE fondu, arbitrážne váhy, mýtna závora · zmenáreň s mrežou a kurzovou tabuľou · pečať exekútora na dverách.

## Navrhnuté pravidlá
- **Predajňa:** dopyt sektora sa delí medzi NPC firmy a hráča rovnako ako dnes medzi NPC firmy (cena, kapacita); kapacitu dávajú predavači. Služby predávajú miesta.
- **Súkromné trhovisko:** jedna spoločná kniha objednávok s mestom, poplatok ide trhovisku, kde bola objednávka zadaná; vlastník určí poplatok 0–3 %, nájom, skladné a kto smie predávať.
- **Udalosti:** menia zásobu v `CityMarket`, náznak deň vopred na nástenke.
- **Dodávka vopred:** záloha 10 % z oboch strán, porušenie = prepadnutie.
- **Zmluvný stôl:** výmena jednou transakciou; zmena ponuky zruší obe pečate.
- **Strop 20 %:** obchody jedného hráča nad 20 % objemu sa do zložky fondu nerátajú, opakovanie zverejní CB.
- **Noviny:** správy vždy pravdivé, klamať sa dá len v označenom komentári. Holubia pošta sa v rozhraní nespomína; holubník je pre ostatných ozdoba.
- **Magnáti:** nad 30 % akcií povinná ponuka všetkým; pri krachu dražba firiem.
- **Vplyv:** zásah je anonymný, kým ho neodhalia; posun ceny najviac 8 % na 3 dni.
- **PE** trvá 56 dní; **hedge** len arbitráž; **infraštruktúra** zatiaľ ako záznam (kratšia cesta na mape obchodu, závora pri stanici).
- **Exekútor:** len zástava, lehota 3 dni; nikdy inventár hráča.

## Čaká na iné mody
- **Civilization:** pozemky, developer, hypotéky a realitný fond na domoch, budovy firiem a magnátov, fyzické mosty, výroba zamestnancov, skutočné postavy obyvateľov.
- **Governance:** tlak na mesto, monopol, lobing, dane, súd, štátna mena, verejná mienka.
- **World a Maritime:** navštíviteľné mestá, karavány s prepadnutím, prístavy, lode, ďalšie meny.
- Budova CB ostáva odložená.

## Ukážka
`python3 tools/art/concept_m3.py .` (modely a scény, pomôcky v `concept_kit.py`) a `REVIEW_SCENE=navrhy3 tools/review/capture.sh economy sk_sk`. Obrazovky kreslí `client/review/RestConceptScreen` (len snímky), nové vzhľady v `Skin`: PRESS, INFLUENCE, FX, SHOP. Vetva je len ukážka a do main sa nezlučuje celá.
