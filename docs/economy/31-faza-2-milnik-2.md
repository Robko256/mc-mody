# 31 – Fáza 2, míľnik 2: poisťovňa, holding, úverový register, obchod medzi mestami

> Zmenené 22. 12. 2026, platí [36](36-uzavretie-economy.md): limity úveru bez zástavy 60 000 / 25 000 / 10 000 €, spoločné pre hráča a jeho firmy.

**Dohodnuté:** návrhy schválil zakladateľ 22. 12. 2026 („ok to to schvaľujem“) vrátane všetkých štyroch odporúčaní nižšie. Základné rozhodnutia sú v [30](30-faza-2.md). Časť „Ako je to urobené“ rozhodlo vlákno, zakladateľ schválil druhý náhľad 22. 12. 2026. Ceny sa teraz neladia, prejde ich neskorší audit.

## Dohodnuté štyri otázky
1. Úvery hráčom a ich firmám so zástavou sú súčasťou míľnika.
2. Licencia poisťovne: imanie 150 000 €, licencia 15 000 €.
3. Tunelovanie je riskantné len pri dcére s inými vlastníkmi alebo veriteľmi; trest = vrátiť sumu + 50 %.
4. Cudzie mestá sú zatiaľ dáta a mapa, vo svete až s modom World.

## Dohodnuté po prvom náhľade (22. 12. 2026)
- Obhliadka musí mať výrazné čiary; mapa musí fungovať aj pri 150 domoch; grafika sa nesmie osekať oproti schválenému konceptu. Mapa medzimestského obchodu ostáva.
- V hre nikde zlomky ani slová ako „tretina“, všade percentá.

## Ako je to urobené (rozhodlo vlákno)

### Poisťovňa
- **Mapový stôl** (hlavný blok), **zápisník obhliadky** (dva rohy zóny kliknutím; hrubé farebné rámy cez steny so štítkom druhu a prirážky v %, vidí ich len držiteľ), **značka** pri dverách, poistka ako papier.
- **Mapa** (prvá záložka, aj na celú obrazovku): terén vlastného mesta s poistenými domami, ťahanie, približovanie, zhlukovanie pri veľkom počte, legenda = filter podľa stavu; druhý pohľad je štvrť klientov vlastnej poisťovne. Okná ukazujú náčrt domu z jeho skutočných blokov (zničené červené, opravené zelené).
- Po škode stoja pred domom trosky, páska a likvidátor, počas opravy lešenie, materiál a stavbári. Len dekorácia pri hráčovi, po oprave zmizne.
- Najviac 200 domácností v jednej poisťovni.
- Zmluva môže mať viac častí (väčší dom). Cena = základná sadzba z hodnoty × prirážky za drevo, tmu, lávu a predchádzajúce škody, zľava za vodu. Hodnota bloku = cena materiálu × 3 (práca).
- Kryté: oheň, blesk, výbuch, príšery, iný hráč. Vlastná škoda nie. Poistné každých 7 dní, spoluúčasť podľa poisťovne.
- Zničené bloky v poistenej zóne nevypadnú, inak by oprava bloky duplikovala. Stavbári ich vracajú po jednom do stavu z poslednej obhliadky, len v načítaných chunkoch; hráč v ceste ich zastaví. **Obsah zničenej truhlice vypadne na zem a neuhrádza sa.**
- Prestavba: nová obhliadka tej istej časti upraví zmluvu, škody z minulosti sa prenášajú (jedna sa zabudne po 28 dňoch).
- Poisťovňa hráča (a.s.) si určí sadzbu, prirážky, spoluúčasť a spôsob plnenia (oprava, peniaze, oboje). Domácnosti sú klienti len ako záznamy. Zaistenie: 40 % poistného za 40 % škôd; neplatí pre dom samotného majiteľa.

### Holding
- a.s., bez licencie. **Zlatý strom** (5×4 bloky, 8 vetiev = 8 dcér, erb s menom firmy, listy podľa výsledku; rovnaký strom je v okne) a **portrét s trezorom**.
- Dcéra od 51 %, najviac 8. Manažér 1–5 za 300 / 560 / 1 050 / 1 750 / 2 800 € za týždeň, ciele Expanzia, Zisk, Rast, Udržať. Predaj, ľudí, dividendy a úvery si vie vlastník nechať pre seba. Manažér predáva domácnostiam; ak si predaj určuje vlastník, tovar ide do jeho skladu.
- Presuny v skupine bez poplatku. Tri spôsoby tunelovania (služby, lacný predaj majetku, drahá pôžička) zvyšujú podozrenie, CB kontroluje raz za týždeň. Z podozrenia sa nedá utiecť vyčlenením dcéry.

### Úverový register a úvery
- Kartotéka vedie CB, nahliadnutie 5 € ide mestu a platí 7 dní; overený sa to dozvie. Poplatok je v konfigurácii, neskôr ho určí vláda.
- Známka A–E: 28 dní bez meškania = o stupeň lepšia, zápis zmizne 56 dní po splatení.
- Úver: bez zástavy podľa známky (firme najviac 2 týždne tržieb), so zástavou tovaru zo skladu do 60 % ceny alebo akcií do 50 % hodnoty podľa výsledkov. Splátky týždenne. Nový úver len pri prepážke banky.
- Meškanie: upomienka po 1., 3. a 7. dni (list na dverách pri mieste oživenia a kópia v inventári), po 14 dňoch zástava. List prezradí dlh, nie sumu. Banka hráča posiela upomienky sama alebo ručne a určuje poplatok za tretiu.

### Obchod medzi mestami
- **Tabuľa príchodov, voz, smerovník.** Prístavné (3 dni) a Horné mesto (4 dni), pracovné mená. Vyváža len firma hráča.
- Doprava 4 %, platba cez banku 1 %, poistenie nákladu 1,5 %, riziko straty 2 %, v búrke 5 % a deň navyše. Platba vopred o 5 % menej. Veľká dodávka zrazí cenu v cieli. Nedostatok, prebytok a búrka sú aj na nástenke.
- Doma sa porovnáva s predajom na trhovisku, takže zisk navyše je hneď vidieť.

## Vedome vynechané
- Nastavenie poplatku registra v hre (len konfigurácia), poistenie zásielok a úverov hráčskou poisťovňou, synergie holdingu, NPC holdingy, karavány vo svete.

## Technika
Jadro `finance/` (`InsuranceBook`, `HoldingBook`, `CreditBook`, `TradeBook`, `FinanceRules`) bez závislosti na Minecrafte, raz za herný deň po NPC a burze. Svet: `world/FinanceService`, `FinanceWorld`, `FinanceSavedData` (`finance.dat`; dlhý JSON sa delí cez `LongText`, lebo jeden text v NBT unesie len 65 535 bajtov). Rámy obhliadky: `net/SurveyOverlay` + `client/SurveyRenderer`. Texty na blokoch: `client/FinanceSignRenderer`. Obrazovky dedia `client/FinanceScreen`. Nastavenia: `serverconfig/realms_economy-financie.toml`. Modely: `tools/art/finance_models.py`.

## Testy
JUnit `FinanceTest`; GameTesty `finance_*` (8); snímky `REVIEW_SCENE=m2 tools/review/capture.sh economy "sk_sk en_us"` (scéna `tools/review/m2_scene.py`).
