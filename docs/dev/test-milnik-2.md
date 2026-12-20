# Návod na herné testovanie – míľnik 2 (banka, bankomat, terminál)

JAR: `realms_economy-0.0.2-dev.jar` → priečinok `mods` (Minecraft 26.1.2 + NeoForge 26.1.2.130, Java 25). Svet v **survival** režime. Funguje aj svet z míľnika 1: zostatky ostanú a pribudne banka.

1. **Peniaze:** postav pokladňu CB a predaj diamanty alebo smaragdy (ako v míľniku 1). Pokladňa už nevydáva mince.
2. **Prepážka banky:** vyrob ju z 3× železných mreží, knihy, truhly, knihy a 3× dosiek. Polož ju a klikni pravým.
   - Výber 10/50/100/500 zl. vydá mince. Vlož mince do slotu a stlač „Vložiť mince“.
   - Klikni na „Vydať kartu“ (5 zl.) a „Vydať terminál“ (25 zl.). Predmety dostaneš do inventára.
   - Klikni na „Ohlásiť 1 000 zl.“ (potrebuješ aspoň 1 000 zl.): suma zmizne zo zostatku. „Vyzdvihnúť“ ide až na druhý herný deň (20 minút hrania, spánok ho neposunie). „Zrušiť“ vráti peniaze.
3. **Bankomat:** vyrob ho z kamenných tehál, zlatého ingotu, železa a truhly. Bez karty nevydá nič. S kartou vyberieš najviac 300 zl. za deň, potom hlási limit. Vklad mincí ide tiež.
4. **Nová karta:** vydaj si druhú kartu. Stará karta už v bankomate nefunguje (hlási neplatnú kartu).
5. **Terminál:** polož terminál a klikni naň. Ako majiteľ nastavíš cenu tlačidlami +/−. Platbu skúsiš len s druhým hráčom (LAN), lebo sám sebe nezaplatíš: druhý hráč si vydá kartu a klikne na terminál, potom „Zaplatiť kartou“. Tebe pribudne cena mínus 1 % poplatku banke.
6. **Rozbitie terminálu:** rozbi ho sekerou. Vypadne s tvojím menom a číslom a znova ho môžeš položiť. Iný hráč ho nepoloží.
7. **Uloženie:** ulož a znovu načítaj svet. Karta, terminál s cenou, ohlásený výber, zostatok a denný limit bankomatu musia ostať.

Čo hlásiť: zlé číslo (zostatok, poplatok, limit), text mimo okna, nečitateľné farby, chybný model alebo textúra, pád hry (pošli `logs/latest.log`).
Nastavenia (poplatky, limity, zásoba trezoru): `saves/<svet>/serverconfig/realms_economy-server.toml`, sekcia `city_bank`.
