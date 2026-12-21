# Economy – míľnik 3: mestský trh, trhovisko, mestská nástenka (implementácia)

Stav k 2026-12-21. Vetva `claude/project-thread-vm5jx5`. Čísla sú ilustračné a konfigurovateľné (`serverconfig/realms_economy-server.toml`, sekcie `market` a `central_bank`).

## Dohodnuté (zo schválenej koncepcie 05, 08, 17 a 19, len implementované)
- Cena v meste sa mení podľa **zásob a spotreby obyvateľov** (05, bod 1). Udalosti (neúroda, požiar skladu) prídu neskôr.
- **Trhovisko** s okamžitými a limitnými objednávkami (17, bod 2). Dodávka vopred (termínový obchod) z 05, bod 3 je mimo Fázy 1 a nie je implementovaná.
- **Kúpený tovar čaká v sklade trhoviska**, odkiaľ sa vyzdvihne alebo znovu predá (05, bod 4).
- Mesto má základné trhovisko a **poplatky idú do rozpočtu mesta** (05, bod 5). Súkromné trhovisko hráča príde neskôr.
- **Cenník s históriou cien (graf) na nástenke** (05, bod 6). **Mestská nástenka zadarmo: cenník a sadzba** (19). Verejné sú len cenník a sadzba (08).
- **Sadzba CB podľa inflácie košíka cien** (04, 17 bod 1): doteraz sa len oznamovala, lebo trh nebol.

## Návrh Claude (platí, ak zakladateľ nenamietne)
0. **Ceny ako v reálnom svete, v celých eurách, bez centov a bez krytia** (zakladateľ 21.12.: „ideme na cash a €, žiadne mince, nič nekryté“ a „premietnime to do reálneho sveta, nikde nemať centy“). Stredná cena, predaj a výkup mesta aj ceny objednávok sú vždy celé eurá; rozpätie mesta ±10 % zaokrúhlené na celé eurá (lacný tovar do 4 € má predaj = výkup). Základné ceny: pšenica 2, chlieb 6, mrkva 2, zemiak 2, dubový kmeň 4, dlažobný kameň 1, tehly 8, sklo 3, železný ingot 12, uhlie 3, biela vlna 5, koža 10 €, smaragd 50 €. **Schválené zakladateľom 21.12.:** reálne ceny v celých eurách; mzdy 80 / 150 / 400 € za deň všade (NPC aj firmy), imanie s.r.o. 5 000 €, a.s. 25 000 € (ako v SR); dotácia mesta pri založení **600 000 € a viac nie** (domácnosti 360 000, banky 2 × 60 000, firmy 95 000, pokladnica mesta 25 000); ceny sa vyvíjajú podľa hospodárstva mesta („buď Luxembursko, alebo Rumunsko“). Mzdy sa **vyplácajú týždenne** (každých 7 herných dní; robotník 560 €), denná sadzba je len jednotka cenníka – implementujú vlákna Firiem a NPC. Artefakt „Cenník REALMS a dotácia mesta“. Rozpočet pokladnice mesta 25 000 €, limit dlhu u CB 250 000 €. Smaragd je 13. tovar: pri viac ako 12 tovaroch má mriežka trhu na poslednom mieste prepínač strán „»“ a cenník nástenky riadok „Ďalšie tovary » strana x/y“.
1. **12 tovarov** v troch skupinách spotreby: jedlo (pšenica, chlieb, mrkva, zemiaky), stavby (dubové drevo, dlažobný kameň, tehly, sklo), výroba (železo, uhlie, biela vlna, koža). Pri každom: základná cena, cieľová zásoba mesta, spotreba za deň. Katalóg je v configu (`market.goods`), dá sa rozšíriť bez kódu.
2. **Cena mesta** = základná × (cieľová zásoba / zásoba)^0,7, najmenej 30 %, najviac 300 % základnej. Mesto predáva o 10 % drahšie a vykupuje o 10 % lacnejšie (rozdiel je jeho marža). Pri zásobe nad 300 % cieľa mesto nevykupuje.
3. **Denná dávka:** obyvatelia spotrebujú svoju dennú spotrebu, okolití NPC výrobcovia dodajú 80 % spotreby a zásoba sa pomaly (5 % rozdielu denne) vracia k cieľu. Bez hráčov sa zásoba ustáli mierne pod cieľom, takže tovar je o niečo drahší – dodávať mestu sa oplatí.
4. **Ceny po kusoch v stotinách** (napr. 1,35 za pšenicu). Do knihy ide vždy celá suma: pri kúpe zaokrúhlená nahor, pri predaji nadol.
5. **Kúpiť/predať hneď:** obchod ide k najlepšej ponuke – lacnejší predávajúci (mesto alebo hráč), drahší kupujúci (mesto alebo hráč). S napísanou cenou je to limit (kúpi najviac za ňu, predá najmenej za ňu). Predaj berie tovar najprv zo skladu, potom z inventára. Predáva sa len čistý tovar (nie pomenovaný ani očarovaný).
6. **Objednávky:** „Objednať kúpu“ zablokuje peniaze na účte zábezpek mesta, „Ponúknuť na predaj“ presunie tovar do objednávky. Čo sa dá, vykoná sa hneď, zvyšok čaká. Najviac 10 otvorených objednávok, po 7 dňoch vyprší (peniaze a tovar sa vrátia). Vlastnú objednávku si hráč nekúpi.
7. **Poplatok trhoviska 1 %** z obchodu medzi hráčmi, platí predávajúci, ide do pokladnice mesta. Obchod s mestom je bez poplatku.
8. **Pokladnica mesta** (`city:city`, rovnaký účet ako register firiem): príjem z predaja a poplatkov, platí výkup. Keď nestačí, mesto si požičia od CB (nové peniaze, limit dlhu 20 000) a prebytok nad rozpočtom 2 000 spláca. Raz za 7 dní platí z dlhu úrok podľa základnej sadzby. Nad limitom dlhu mesto prestane vykupovať.
9. **Sadzba CB** raz za 7 dní: nová = stará + (inflácia košíka − cieľ) / 2, najviac ±0,50 b. naraz, v rozsahu 0,50–20 %. Cieľ je +0,20 % za 7 dní (mierna inflácia). Rozhodnutie je verejné na nástenke s vysvetlením.
10. **Bloky** (dvojbloky ako bankomat, ovládajú sa z oboch polovíc):
    - **Trhový stánok** (recept: červená vlna – biela vlna – červená vlna, plot – nič – plot, doska – truhla – doska): dubový pult s výplňami a pruhom, debny, mosadzné váhy, pruhovaná markíza s lemom. Zakladateľ 21.12.: v rade 10 stánkov musí byť jasné, čí je ktorý → stánok patrí hráčovi, ktorý ho položil; **štít s menom majiteľa nad markízou**, **vlajka a markíza vo farbe majiteľa** (6 farieb, prefarbí sa farbivom, len majiteľ), **na pulte stojí tovar, ktorý majiteľ práve ponúka** (obnova raz za 5 s z kníh trhu). Stánok bez majiteľa = „Mestský stánok“. Otvorenie cudzieho stánku predvyberie prvý tovar majiteľa, názov okna „Stánok: meno“.
    - **Mestská nástenka** (recept: 3× smreková doska, papier – doska – papier, plot – dlažobný kameň – plot): zakladateľ 21.12.: „musí byť podstatne väčšia“ → **tabuľa 3×3 bloky**: kamenné pätky, dva stĺpy, rám s korkovou tabuľou, erbová hlavička, cenník, graf, oznam CB, vyhlášky, šindľová strecha. Položí sa na spodný stred, potrebuje voľné miesto 3 široké a 3 vysoké; rozbitie ktorejkoľvek časti odstráni celú tabuľu a padne jedna nástenka.

## Pripravené pre ďalšie moduly
- **Fondy (docs/economy/22, zmiešaný fond):** `CityMarket.referencePrice(tovar, 7)` = 7-dňový priemer strednej ceny; denný záznam `DayStat` obsahuje aj objem a najväčší objem jedného obchodníka (pre strop vplyvu 20 %). Dno ceny = výkupná cena CB (napojí sa pri fonde).
- **NPC domácnosti a firmy:** `buyNow` / `sellNow` / `placeOrder` / `cancel` s ľubovoľným vlastníkom (`npc:...`, `company:...`) a jeho účtom; `takeFromWarehouse` na spotrebu, `addToWarehouse` na výrobu. Ceny: `ask`, `bid`, `mid`, `quoteBuy`, `quoteSell`.
- **Noviny a nástenka:** verejné udalosti `market_daily` (stredné ceny, index košíka) a `cb_rate` (sadzba, predchádzajúca, inflácia).

## Technika
- `core/CityMarket`, `MarketGood`, `MarketRules`, `RateRules` (bez Minecraftu, JUnit). Uloženie: `city_market` v `EconomySavedData` a história sadzby v CB, schéma 3. Svet z míľnika 1–2 dostane trh so zásobou v rovnováhe.
- `world/MarketService` (inventár ↔ sklad v jednom serverovom kroku), `menu/MarketMenu`, `menu/BoardMenu`, pakety `MarketRequest`, `MarketSnapshot`, `BoardSnapshot`.
- Modely: `tools/art/market_models.py` + `tools/art/gen_market_assets.py` (headless Blockbench).
