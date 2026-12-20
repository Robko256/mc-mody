# Návod na herné testovanie – míľnik 1 (peniaze)

JAR: `realms_economy-0.0.1-dev.jar` → priečinok `mods` inštancie s Minecraft 26.1.2 + NeoForge 26.1.2.130 (Java 25). Svet v **survival** režime.

1. **Pokladňa CB:** vyrob v pracovnom stole: hore 3× železné mreže, v strede kniha – zlatý ingot – kniha, dole 3× ľubovoľné dosky. Polož ju a klikni pravým.
2. **Výkup:** vlož diamanty, smaragdy alebo lapis do slotu. Pod slotom uvidíš, koľko kusov CB vezme a za koľko. Stlač „Predať CB“. Zostatok stúpne, výpis ukáže „Výkup CB“.
   - Skús železo alebo zlato – slot ich neprijme (CB ich nevykupuje).
   - Predaj viac ako 32 diamantov – vykúpi sa 32, zvyšok ostane v slote, ďalší pokus hlási vyčerpaný limit. Cena každého ďalšieho kusu klesá (riadok „Výkup CB“).
3. **Výber:** tlačidlá „Vybrať 1/10/100/1000 zl.“ – dostaneš mince (medená 1, strieborná 10, zlatá 100). Bez peňazí sú tlačidlá neaktívne.
4. **Vklad:** vlož mince do slotu, stlač „Vložiť na účet“ – mince zmiznú, zostatok stúpne o ich hodnotu.
5. **Zatvorenie:** nechaj predmet v slote a zatvor okno – vráti sa do inventára.
6. **Uloženie:** zapamätaj si zostatok, ulož a ukonči svet, znovu ho načítaj a otvor pokladňu – zostatok, výpis aj limit výkupu musia sedieť.
7. **Rozbitie:** pokladňu rozbi sekerou – vypadne ako predmet, peniaze na účte ostanú.

Čo hlásiť: chyba v čísle (zostatok, cena), text mimo okna alebo prekrytý, nečitateľná farba, pád hry. Pri páde pošli `logs/latest.log`.
Nastavenia (ceny, limity, sadzba): `saves/<svet>/serverconfig/realms_economy-server.toml`.
