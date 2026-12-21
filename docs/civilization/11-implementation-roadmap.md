# Civilization – pracovný plán implementácie
21. 12. 2026. **NÁVRH**, nie schválené termíny, rozpočet, kód ani testy. Zakladateľ schválil hlavné koncepčné oblasti v [01-design.md](01-design.md); podrobnosti a hranice v 02–10. Nezačínať implementáciu pred technickým auditom a súhlasom so zadaním. Economy ostáva prvý modul.

## M0 – technický audit a základ
- Overiť kompatibilitu Minecraft/NeoForge/Javy s aktuálnym Economy buildom a relevantnými existujúcimi modmi. Porovnať legálne použiteľné komponenty (licencie, dostupnosť pre zvolenú verziu, údržba, výkon, pathfinding, štruktúry); samostatný mod vs kompatibilné rozšírenie. Nevytvárať presnú kópiu cudzieho projektu ani jeho aktív. Výsledok: odporúčanie s dôkazmi a reálne dostupnými závislosťami.
- Založiť samostatný Gradle modul až po schválení. Serverová identita civilizácie, sídla, parcely, občana, pracoviska, zásoby, zásielky; perzistencia, verzovanie dát a migrácie. Prepojenie Economy cez rozhranie z reálneho kódu a úzky standalone fallback.
- Definovať simulačný čas a časové prepočty, tick rozpočet a maximálne počty aktívnych entít. Žiadne LLM počas hry. MacBook Air M4 testovacia platforma.

## M1 – prvá živá osada (hrateľný prototyp)
Založiť osadu v survival, radnica + prehľad a prenosný správcovský predmet, dvaja počiatoční obyvatelia, identita, základné bývanie, nábor, práca, potraviny, obmedzený sklad a viditeľná aktivita. Jeden malý originálny dom a funkčná základná stavba. Základ staviteľskej čaty, spotreba zásob a postup. Prvá minimálna hybridná dodávka od skladu k stavbe (nie komplet logistický systém). Zmysluplný loop: prines zdroje, zadaj stavbu, pozoruj vykonanie, zaobstaraj bývanie, prijmi prvých ďalších obyvateľov. Akceptácia: save/reload, bez duplikácie, žiadny povinný admin príkaz ani ručný export/generovanie stavby.

## M2 – samostatne fungujúca ekonomika osady
Rozšírený sklad (jedna používateľská evidencia), pracoviská, automatické zásobovanie a priority, lesníctvo, statok, remeslá, potravinové a materiálové vstupy. Minimálne jeden celý výrobný reťazec od suroviny po stavbu, fyzické aj abstraktné fungovanie bez dvojitého výnosu. Kapacita kuriérov, vozíky/povozy a vplyv cestnej infraštruktúry postupne. Začať hodnotiť prekážky, ploty, dvere, svah a nedostupné pracovisko.

## M3 – rozvoj mesta a občanov
Územie a čiastočné plánovanie ulíc/štvrtí, čaty, registrácia vlastnej budovy, remeselné komplexy, geológia a fyzicky rozširovateľné bane s denným limitom (bez diamantov a smaragdov). Domácnosti, pôrody/úmrtia, migrácia, kvalifikácie, škola, učňovstvo, univerzita a základné zdravie/rekreácia. Mestský dashboard, zrozumiteľné dôvody nedostatkov. Nie všetky budovy naraz; postupné samostatné ukážky.

## M4 – autonómia a viac sídiel
Tri režimy správy a prepínače právomocí, údržba, vlastné a súkromné pracoviská, špecializácia, ďalšie sídla/základne, konkurencia na pracovnom trhu a dobrovoľná medzimestská migrácia. Abstraktná simulácia neaktívnych oblastí. Nether expedície → fyzická pobočka s limitovaným ancient debris neskôr v tomto alebo ďalšom míľniku; End otvorený.

## M5 – integrácia a doladenie
Economy: autoritatívne transakcie, firmy, pracovný trh, fyzické pracoviská a zásoby, kataster, finančné služby, spoločný čas. Pripraviť rozhranie na ďalšie moduly; Governance politické pravidlá; Religion viera; Maritime prístavy, zásielky, lode a cestovanie; Magic magické systémy; World externé civilizácie a druhy. Lode sa neimplementujú do Civilization, ale spoločný logistický tok je kompatibilný. Doladiť pokročilé komplexy, automatické štvrte, vizuálne sety a používateľské rozhranie po základnom prototype.

## Akceptácia naprieč míľnikmi
- Unit testy, serverové GameTests, negatívne testy, save/reload, zlyhania a obnovenie rezervácie bez dvojitého vydania/presunu, stabilné identifikátory. Neobmedzovať sa na úspešný build.
- Benchmark reprezentatívnych populácií (napr. 10/30/50 obyvateľov; následne vyššie). Merať MSPT/FPS oddelene, reálne trvanie stavieb a počet manuálnych oprav; čísla doplniť až po meraní.
- Pre zakladateľa vizuálne artefakty (modely, textúry, GUI, scenáre, výsledky testov) podľa [review-workflow.md](../dev/review-workflow.md). Žiadny nový prezentačný dashboard. Lokálny Minecraft len pri ucelených míľnikoch.
- Každý míľnik rozbiť na malé samostatné implementačné sessions; kapacity, počty, časy a verzie neoznačovať za schválené bez potvrdenia alebo testu.
