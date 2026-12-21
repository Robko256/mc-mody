# Návod na herné testovanie – míľnik 2 (banka, bankomat, terminál)

JAR: `realms_economy-0.0.2-dev.jar` → priečinok `mods` (Minecraft 26.1.2 + NeoForge 26.1.2.130, Java 25). Svet v **survival** režime. Funguje aj svet z míľnika 1: zostatky ostanú a pribudne banka.

1. **Peniaze:** postav pokladňu CB a predaj diamanty alebo smaragdy (ako v míľniku 1). Pokladňa už nevydáva mince.
2. **Prepážka banky (služby):** vyrob ju z 3× železných mreží, knihy, truhly, knihy a 3× dosiek. Polož ju a klikni pravým. Hotovosť tu nie je, tá je v bankomate.
   - Vpravo hore sú podmienky banky (limit bankomatu, poplatok za terminál a za platbu kartou).
   - Vyber farbu karty a stlač „Vydať kartu“ (5 zl.). Keď už kartu máš, klik na inú farbu ju zadarmo prefarbí. „Vydať terminál“ (25 zl.).
   - Napíš sumu nad 500 (napr. 1200) a stlač „Ohlásiť“: suma zmizne zo zostatku. „Vyzdvihnúť“ ide až na druhý herný deň (20 minút hrania, spánok ho neposunie). „Zrušiť výber“ vráti peniaze.
   - „Celý výpis“ ukáže posledných 50 pohybov so zostatkom po každom. Posúvaj kolieskom, zatvor „Zavrieť“ alebo Esc.
3. **Bankomat (hotovosť):** vyrob ho z kamenných tehál, zlatého ingotu, železa a truhly. Je vysoký dva bloky (nad ním musí byť voľno). Bez karty nevydá nič. S kartou: výber 10/20/50/100 zl. alebo napíš sumu (napr. 37) a „Vybrať“; napíš 25 a „Vložiť“ (vezme mince z inventára, vráti drobné), alebo vlož mince do slotu. Za deň najviac 300 zl., potom hlási limit. Rozbi hornú polovicu: zmizne celý a padne jeden bankomat (aj ikona v inventári musí byť bankomat, nie fialová kocka).
4. **Nová karta:** vydaj si druhú kartu. Stará karta už v bankomate nefunguje (hlási neplatnú kartu).
5. **Terminál:** polož terminál a klikni naň. Ako majiteľ napíšeš cenu a stlačíš „Nastaviť“. Platbu skúsiš len s druhým hráčom (LAN), lebo sám sebe nezaplatíš: druhý hráč si vydá kartu a klikne na terminál, potom „Zaplatiť kartou“. Tebe pribudne cena mínus 1 % poplatku banke.
6. **Rozbitie terminálu:** rozbi ho sekerou. Vypadne s tvojím menom a číslom a znova ho môžeš položiť. Iný hráč ho nepoloží.
7. **Uloženie:** ulož a znovu načítaj svet. Karta, terminál s cenou, ohlásený výber, zostatok a denný limit bankomatu musia ostať.

Čo hlásiť: zlé číslo (zostatok, poplatok, limit), text mimo okna, nečitateľné farby, chybný model alebo textúra, pád hry (pošli `logs/latest.log`).
Nastavenia (poplatky, limity, zásoba trezoru): `saves/<svet>/serverconfig/realms_economy-server.toml`, sekcia `city_bank`.
