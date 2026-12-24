# MAGNÁT Economy – inštalácia na Mac a čo skúšať

## Inštalácia (raz)
1. **Java 25** (len na spustenie inštalátora): adoptium.net → Temurin 25, macOS, aarch64, `.pkg`. Hra má vlastnú.
2. V Minecraft Launcheri raz spusti čistý **Minecraft 26.1.2** a zavri ho.
3. Stiahni inštalátor NeoForge:
   https://maven.neoforged.net/releases/net/neoforged/neoforge/26.1.2.130/neoforge-26.1.2.130-installer.jar
   Otvor ho, nechaj „Install client“. Ak ho Mac zablokuje: Nastavenia → Súkromie a bezpečnosť → Aj tak otvoriť.
4. Finder → Cmd+Shift+G → `~/Library/Application Support/minecraft`. Do priečinka `mods` (ak chýba, vytvor ho) daj `realms_economy-0.0.3-dev.jar`. **Starý JAR modu zmaž.**
5. **Ak si mod už niekedy mal:** v priečinku `config` zmaž všetky súbory `realms_economy-….toml`. Inak ostanú staré ceny a limity.
6. V launcheri vyber profil NeoForge a hraj. Založ **nový svet**, survival.

## Dobré vedieť
- Herný deň = 20 minút hrania. **Spánok ekonomiku posunie o prespaný čas**, `/pretoc 7` pretočí 7 dní za 7 sekúnd (len majiteľ sveta). Firmy, banku a kartu otvorí odkiaľkoľvek kláves **B**. Výplaty a výkazy sú raz za 7 dní, teda asi za 2 h 20 min.
- Recepty všetkých blokov sú v knihe receptov na ponku (hľadaj podľa názvu).
- Príkaz `/pecat` ti ako majiteľovi sveta dá **Cisársku pečať**. Vieš ňou meniť čísla mesta a spustiť udalosti. Hodí sa na rýchle skúšanie.
- Na rýchle peniaze pri skúšaní: svet so zapnutými príkazmi a `/give @s minecraft:diamond 32`. CB vykúpi najviac 32 diamantov a 32 smaragdov za 7 dní.

## Poradie
1. **Prvé peniaze.** Pokladňa centrálnej banky: 32 diamantov + 32 smaragdov = asi 1 350 €. Trhový stánok: železo, chlieb, drevo… mesto kúpi hneď.
2. **Banka.** Prepážka Mestskej banky → karta za 10 €. Bankomat → výber, najviac 300 € denne.
3. **Živnosť.** Register firiem → Založiť → Remeslá a výroba → pekáreň, živnosť. Zápis 150 €, imanie môže byť 0 €.
4. **Predajňa.** Pult predajne → Otvoriť predajňu → Sklad → dať chlieb na pult, nastaviť cenu. Na druhý deň pozri Zákazníkov.
5. **Ľudia.** Vo firme záložka Ľudia: predavač 80 € denne. **Účtovník 120 € denne sa oplatí až väčšej firme**, denne ťa varuje pred stratou a dlhom.
6. **Nástenka a kurzová tabuľa.** Ceny mesta, akcie, fondy. Skús kúpiť pár akcií a počkaj na dividendu.
7. **Úver.** V prepážke; nový klient má známku C, teda do 10 000 € bez zástavy.
8. **Väčšie veci, keď máš peniaze:** s. r. o. 5 000 €, a. s. 25 000 €, vstup na burzu (imanie 50 000 €, poplatok 10 000 €), obchod medzi mestami, investičná spoločnosť 55 000 €, poisťovňa 165 000 €, noviny, holding, banka hráča 550 000 €. Bloky banky hráča položíš až s vlastnou bankou.

## Čo si mám všimnúť
Zarábaš príliš rýchlo alebo pomaly? Nudí ťa čakanie na 7. deň? Kde si nevedel, čo ďalej? Stačí snímka a jedna veta.

## Overené a neoverené
**Overené:** 184 testov pravidiel, 53 testov v hre bez zlyhania. V skutočnom klientovi (Linux) som vyrobil všetkých 29 receptov a prešiel kroky 1 až 5. Hotový JAR sa načítal na čistom serveri NeoForge.
**Neoverené:** beh na Macu, dvaja hráči naraz, viachodinové hranie. Tempo zarábania je odhad zo simulácií.
