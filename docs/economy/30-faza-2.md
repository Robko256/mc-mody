# 30 – Fáza 2 Economy: rozhodnutia a míľniky

> Zmenené 22. 12. 2026, platí [36](36-uzavretie-economy.md): peniaze zo vstupu na burzu dostane firma, strop mzdy, polovičné výnosy fondov.

Fáza 2 sa robí vo veľkých míľnikoch, jeden PR na míľnik:
1. **Burza, investičná spoločnosť, 5 fondov, vstup hráčskych firiem na burzu, zmena právnej formy** (tento dokument, hotové).
2. Poisťovňa, holding, úverový register, obchod medzi mestami (dohodnuté nižšie, kód ešte nie je).

## Dohodnuté (Šimon, 22.12.2026)
### Burza a hráčske firmy
- Hráčska firma môže ísť na burzu, keď splní podmienky: a.s., základné imanie aspoň 50 000 €, aspoň 3 zo 4 posledných týždenných výkazov ziskové, do predaja aspoň 5 % akcií (viac si určí hráč), poplatok 10 000 €. Podmienky sú v nastaveniach, neskôr ich môže určovať vláda (Governance).
- Banka berie akcie ako zábezpeku najviac do 50 % hodnoty podľa výsledkov firmy, nie podľa burzovej ceny. Úvery hráčom proti zábezpeke zatiaľ v kóde nie sú, pravidlo sa použije s nimi.

### Kurzová tabuľa a makléri (22.12. večer)
- Burza nemá byť len blok. Šimon súhlasil s návrhom: veľká kurzová tabuľa vo svete a maklérska kniha do ruky.
- Maklér je dôvod, prečo má investičná spoločnosť existovať: na diaľku sa obchoduje cez ňu.

### Zmena právnej formy
- Hore: živnosť → s.r.o. → a.s. Poplatok 150 €, na a.s. 1 000 €, a doplatok imania na minimum novej formy (5 000 / 25 000 €).
- Prenáša sa všetko: meno, účet, ľudia, terminály aj výkazy (rátajú sa na burzu). Staré dlhy živnosti ostávajú majiteľovi osobne do splatenia (firmy hráčov dnes úvery nemajú, takže sa nič neprenáša).
- Dole len a.s. → s.r.o., mimo burzy a so súhlasom vlastníkov. Späť na živnosť sa nedá.
- Imanie sa dá kedykoľvek zvýšiť.

### Poisťovňa (míľnik 2, [31](31-faza-2-milnik-2.md))
- Prirážky a výluky si naceňuje majiteľ poisťovne, nie hra. Spôsob plnenia (oprava blokov alebo peniaze) volí poisťovňa v zmluve.
- Väčší dom: viac zón v jednej zmluve (návrh).

### Holding (míľnik 2, [31](31-faza-2-milnik-2.md))
- Vedie ho NPC manažér podľa cieľa, ktorý nastaví vlastník (expanzia, zisk, rast…); niektoré veci si vlastník určí sám. Lepší manažér stojí viac (výchova na univerzitách neskôr, Civilization).
- Holding nemá byť drahý, ale musí mať jasný účel. Šimon: „na tunelovanie“ – teda možné, ale s rizikom odhalenia. Nelegálne tunelovanie ako širšia herná mechanika príde neskôr.

### Úverový register (míľnik 2, [31](31-faza-2-milnik-2.md))
- Vedie ho centrálna banka, poplatok za nahliadnutie určuje mesto (neskôr štát). Banka vie posielať upomienky.

### Obchod medzi mestami (míľnik 2, [31](31-faza-2-milnik-2.md))
- Dve vzdialené NPC mestá s vlastným trhom.

## Ako je urobený míľnik 1 (rozhodnuté vláknom, čaká na schválenie náhľadu)
- **Kurzová tabuľa** 5×3 bloky (`ExchangeBlock`, spoločný základ s nástenkou `PanelBlock`) nahradila pôvodný dvojblok. Živo ukazuje ceny, denné zmeny a vývoj burzy, v kríze sčervenie, v rozmachu zozelenie. Pri viac ako 8 firmách sa strany striedajú po 8 sekundách. Záložky: Akcie, Fondy, Portfólio, Moja firma, Moje fondy. Obchod je hneď a bez makléra.
- **Maklérska kniha** (predmet: kniha, zlatý ingot, papier) otvorí odkiaľkoľvek Akcie, Fondy, Portfólio a Makléra. Nákup a predaj akcií je pokyn, ktorý sa vykoná po prepočte cien ďalšieho dňa. Najviac 10 čakajúcich pokynov, peniaze sa vopred neblokujú; keď chýbajú, pokyn prepadne. Fondy fungujú z knihy hneď. Vstup firmy na burzu, dividenda a správa fondov sú len pri tabuli.
- **Maklér** je Mestská investičná (1 %, nastavenie `brokers.city_fee_bps`) alebo ktorákoľvek činná investičná spoločnosť hráča (predvolene 0,5 %, sama si určí 0 až 3 %). Poplatok ide na jej účet. Ak zanikne, pokyny prevezme Mestská investičná.
- **Akcie:** každá firma má 1 000 akcií. Cena sa mení raz za deň, najviac o 10 %; rozpätie 1 % na každú stranu. Cena za kus je na centy, platí sa v celých eurách. Obchoduje sa od prvého týždenného výkazu.
- **NPC firmy** na burze sú tie isté firmy, ktoré v meste skutočne predávajú. Na začiatku je v predaji 30 % každej. Dividendu dostane hráč od firmy priamo na účet každý týždeň.
- **Udalosti a krízy menia skutočný dopyt** v meste, zisky firiem sa teda menia naozaj, nielen cena na tabuli. Náznak udalosti je deň vopred na nástenke (záložka Burza), kríza ani rozmach náznak nemajú.
- **Protistrana** je účet NPC investorov `market:city`. Smie ísť do mínusu, takže zisky hráčov z burzy môžu vytvárať nové peniaze. V hráčskej firme smie trh držať najviac toľko, koľko má firma na účte – inak by sa dali nafúknutými ziskami tlačiť peniaze.
- **Firma na burze** vypláca zisk len dividendou všetkým akcionárom. Vybrať peniaze, zmeniť formu alebo firmu zatvoriť sa dá až po stiahnutí z burzy, keď majiteľ kúpi späť všetky akcie. Zvýšiť imanie sa dá aj na burze.
- **Fondy:** peňažný (sadzba CB), dlhopisový (mesto a firmy), zmiešaný (dlhopisy, akcie, suroviny, zaistenie), akciový (celá burza, pravidlo odbor/typ/najlepších N, alebo vlastný výber; zvyšok svetový trh), realitný (stavebné firmy a nájmy). Sadzba CB = výnos za 28 dní. Od začiatku existuje päť fondov Mestskej investičnej (NPC).
- **Investičná spoločnosť** hráča: typ v registri, plná licencia, **50 000 € imanie a 5 000 € licencia** (Dohodnuté 22.12.: znížené z 500 000 a 50 000 €, banka ostáva na pôvodných sumách; config `companies.min_capital_investment`, `investment_license_fee`). Otvorí ktorýkoľvek z piatich fondov a nastaví poplatky: vstup 0–5 %, správa 0–3 % za 28 dní, z výnosu 0–20 %, výstup 0–3 %. Peniaze klientov sú na účte `fund:<id>` oddelene od majetku spoločnosti.
- **Domácnosti ako klienti** (`NpcInvestors`): raz za 7 dní stredná vrstva chce mať vo fondoch asi 25 % majetku a bohatá asi 55 %, upravené povahou (chamtivý viac, opatrný menej), v kríze o 30 % menej. Povaha určí druh fondu, spoločnosť vyberie výnos po poplatkoch; mladý fond sa posudzuje podľa rovnakého fondu Mestskej investičnej. Presunie sa najviac štvrtina rozdielu za týždeň. Každá skupina zadá aj jeden pokyn na akcie cez makléra vybraného podľa poplatku. Hráčske firmy nekupujú (inak by sa nedali stiahnuť z burzy) a z každej NPC firmy nechajú aspoň 20 % na burze pre hráčov. Vypnúť alebo zosilniť sa to dá v `funds.npc_invest_bps`.
- **Nastavenia:** `serverconfig/realms_economy-burza.toml`.

### Vedome vynechané z konceptu [22](22-burza-a-fondy-koncept.md)
- Strop 20 % vplyvu jedného hráča na dáta fondov a pokuta CB (zatiaľ ich chráni 7-dňový priemer a denný strop surovín), výkupná cena CB ako dno surovín.

## Testy
JUnit `InvestMarketTest`; GameTesty `exchange_trade`, `exchange_listing`, `exchange_save_reload`, `exchange_broker_book`; snímky `REVIEW_SCENE=burza tools/review/capture.sh economy "sk_sk en_us"`.
