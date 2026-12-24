# Návod na herné testovanie – míľnik 3 (trh v meste, trhovisko, nástenka)

JAR: `realms_economy-0.0.3-dev.jar` → priečinok `mods` (Minecraft 26.1.2 + NeoForge 26.1.2.130, Java 25). Svet v **survival** režime. Funguje aj svet z míľnika 2: zostatky a banka ostanú, trh pribudne.

1. **Peniaze:** predaj diamanty v pokladni CB alebo si vyber z banky. Na trhu sa platí zo zostatku účtu.
2. **Trhovisko:** vyrob ho z 2× červenej vlny, bielej vlny, 2× plota, 2× dosiek a truhly (vlna hore, ploty v strede, dosky a truhla dole). Je vysoké dva bloky. Stánok je tvoj: nad markízou je štít s tvojím menom. Klikni naň farbivom (červené, oranžové, žlté, zelené, modré, fialové) a markíza aj vlajka zmenia farbu. Cudzí hráč ho prefarbiť nemôže. Klikni pravým bez farbiva.
   - Hore je 12 tovarov. Klikni na tovar: vpravo uvidíš, za koľko mesto predáva a kupuje a aká je zásoba mesta.
   - Napíš počet kusov (napr. 16) a „Kúpiť hneď“. Tovar čaká v sklade trhoviska, „Vyzdvihnúť zo skladu“ ho dá do inventára.
   - „Predať hneď“ predá kusy zo skladu aj z inventára. Mesto kupuje lacnejšie, ako predáva.
   - Kúp veľa jedného tovaru: cena mesta stúpne, zásoba klesne. Predaj veľa: cena klesne.
3. **Tovar na pulte:** keď ponúkneš tovar na predaj („Ponúknuť na predaj“), do 5 sekúnd sa objaví na pulte tvojho stánku (najviac 3 druhy). Postav viac stánkov vedľa seba: každý má meno, farbu a svoj tovar.
4. **Objednávky:** napíš počet aj cenu za kus a „Objednať kúpu“ alebo „Ponúknuť na predaj“. Peniaze alebo tovar sa odložia. „Moje objednávky“ ukáže zoznam, „Zrušiť“ všetko vráti. Bez druhého hráča sa objednávka nevyplní; po 7 herných dňoch vyprší a vráti sa.
5. **Druhý hráč (LAN, nepovinné):** jeden ponúkne tovar lacnejšie ako mesto, druhý stlačí „Kúpiť hneď“ a kúpi od hráča. Predávajúci zaplatí poplatok 1 %.
6. **Mestská nástenka:** je to tabuľa 3×3 bloky, potrebuje voľné miesto 3 široké a 3 vysoké. Vyrob ju z 3× smrekových dosiek (slab), 2× papiera, dosiek, 2× plota a dlažobného kameňa. Karta „Cenník“: ceny všetkých tovarov a zmena za 7 dní; klik na riadok ukáže graf. Karta „Sadzba CB“: sadzba, posledné rozhodnutie a vysvetlenie. Sadzba sa mení raz za 7 herných dní podľa cien.
7. **Deň:** po 20 minútach hrania sa ceny mesta posunú (obyvatelia spotrebúvajú, dodávatelia dovážajú). Spánok deň posunie (docs/economy/43).
8. **Uloženie:** ulož a znovu načítaj svet. Sklad, objednávky, ceny, história, majiteľ a farba stánku musia ostať.

Čo hlásiť: zlé číslo (cena, poplatok, zostatok), text mimo okna alebo skrátený, chybný model, pád hry (pošli `logs/latest.log`).
Nastavenia (tovary, ceny, poplatok, limity): `saves/<svet>/serverconfig/realms_economy-server.toml`, sekcia `market`.
