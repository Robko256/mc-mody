# Návod na herné testovanie – míľnik 2 (banka, bankomat, terminál)

JAR: `realms_economy-0.0.2-dev.jar` → priečinok `mods` (Minecraft 26.1.2 + NeoForge 26.1.2.130, Java 25). Svet v **survival** režime. Funguje aj svet z míľnika 1: zostatky ostanú a pribudne banka.

1. **Peniaze:** postav pokladňu CB a predaj diamanty alebo smaragdy (ako v míľniku 1). Pokladňa už nevydáva mince.
2. **Prepážka banky:** vyrob ju z 3× železných mreží, knihy, truhly, knihy a 3× dosiek. Polož ju a klikni pravým.
   - Výber 10/50/100/500 zl. vydá mince. Vlož mince do slotu a stlač „Vložiť mince“.
   - Napíš sumu do políčka (napr. 37) a stlač „Vybrať“. Napíš 25 a stlač „Vložiť“: banka si vezme mince z inventára a ak treba, vráti drobné.
   - Klikni na „Vydať kartu“ (5 zl.) a „Vydať terminál“ (25 zl.). Predmety dostaneš do inventára.
   - Napíš sumu nad 500 (napr. 1200) a stlač „Ohlásiť“: suma zmizne zo zostatku. „Vyzdvihnúť“ ide až na druhý herný deň (20 minút hrania, spánok ho neposunie). „Zrušiť“ vráti peniaze.
   - „Celý výpis“ ukáže posledných 50 pohybov so zostatkom po každom. Posúvaj kolieskom, zatvor „Zavrieť“ alebo Esc.
3. **Bankomat:** vyrob ho z kamenných tehál, zlatého ingotu, železa a truhly. Je vysoký dva bloky (nad ním musí byť voľno). Bez karty nevydá nič. S kartou vyberieš najviac 300 zl. za deň (aj napísanú sumu), potom hlási limit. Vklad mincí ide tiež. Rozbi hornú polovicu: zmizne celý a padne jeden bankomat.
4. **Nová karta:** vydaj si druhú kartu. Stará karta už v bankomate nefunguje (hlási neplatnú kartu).
5. **Terminál:** polož terminál a klikni naň. Ako majiteľ nastavíš cenu tlačidlami +/− alebo ju napíšeš a stlačíš „Nastaviť“. Platbu skúsiš len s druhým hráčom (LAN), lebo sám sebe nezaplatíš: druhý hráč si vydá kartu a klikne na terminál, potom „Zaplatiť kartou“. Tebe pribudne cena mínus 1 % poplatku banke.
6. **Rozbitie terminálu:** rozbi ho sekerou. Vypadne s tvojím menom a číslom a znova ho môžeš položiť. Iný hráč ho nepoloží.
7. **Uloženie:** ulož a znovu načítaj svet. Karta, terminál s cenou, ohlásený výber, zostatok a denný limit bankomatu musia ostať.

Čo hlásiť: zlé číslo (zostatok, poplatok, limit), text mimo okna, nečitateľné farby, chybný model alebo textúra, pád hry (pošli `logs/latest.log`).
Nastavenia (poplatky, limity, zásoba trezoru): `saves/<svet>/serverconfig/realms_economy-server.toml`, sekcia `city_bank`.
