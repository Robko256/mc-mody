# Míľnik G2 – politika
23. 12. 2026. Nadväzuje na [04](04-milnik-g1-stat-a-ustava.md). Čísla sú návrh na testovanie.

## Čo sa dá v hre
1. **Volebná urna** (nový blok) otvorí okno Politika: Strany, Voľby, Vláda, Zákony, Občania. Tlačidlom sa prepína na správu štátu a späť; politiku tak otvorí aj štátny stôl a pečať.
2. **Občianstvo:** deň pobytu sa ráta, keď je hráč na začiatku dňa na území. Po 28 dňoch sa môže stať občanom. Zakladateľ je občan hneď.
3. **Strany:** päť NPC strán pokrýva všetky smery (Ľudový zväz, Strana práce, Kupecká únia, Strana poriadku, Slobodný spolok). Občan vstúpi do strany alebo založí vlastnú: názov, farba a program kliknutím na mapu (pevná ruka – sloboda, štát – trh).
4. **Voľby:** každých 28 dní, kreslá pomerne (D'Hondt), účasť 100 %. Pri remíze o posledné kreslo druhé kolo ďalší deň. Voliči pozerajú na program, predsedu, kampaň a pri vládnych stranách na náladu. Hráč hlasuje sám; ak nehlasuje, hlas dostane jeho strana.
5. **Hlava štátu:** ak ju podľa ústavy volia občania alebo rada a hrá sa podľa pravidiel, zakladateľ môže prehrať, ísť do opozície a vrátiť sa. V suverénnom režime ostáva.
6. **Kampaň:** člen strany platí zo svojho účtu domácnostiam mesta. Každé ďalšie euro pomáha menej (najviac 16 bodov príťažlivosti).
7. **Vláda:** najsilnejšia strana zostaví koalíciu s najbližšími, jej predseda je kancelár. Hráč kancelár prizýva a vyraďuje strany. Opozícia môže navrhnúť nedôveru.
8. **Šesť zákonov** s okamžitým účinkom: tlač, politické strany, kampaň, právo navrhovať, predčasné voľby, spôsob hlasovania. Predseda strany určí svojim ľuďom v rade Za alebo Proti; hlava štátu a kancelár rozhodujú hneď tam, kde im to dáva ústava.
9. **NPC** raz za týždeň samy navrhnú zákon a pri zlej nálade nedôveru; v ústave sa to dá vypnúť.
10. **Verejná mienka** v % s vývojom a príčinami: zásobovanie a práca z Economy, zákony, program vlády, rozdelenie moci, presadenie silou.
11. **Nové články ústavy:** zloženie rady (voľby, určí hlava, rody, bohatstvo, schopnosti, viera), kto volí, čakacia doba, vek, dĺžka obdobia, hranica do rady, návrhy NPC.
12. Voľby, nová vláda, pád vlády, hlava štátu a zákony idú na nástenku, do novín a občanom do četu. Cenzúra zamlčí pád vlády a výhry opozície.

## Predpoklady (návrh)
- Oprávnení voliči NPC = obyvatelia, ktorí tu žijú dosť dlho × podiel dospelých (pri 18 rokoch 66 %) × okruh voličov. Hlasuje vzorka 500 povah prepočítaná na skutočný počet, preto výkon nezávisí od veľkosti mesta.
- Hráč bez strany, ktorý nehlasuje, sa medzi voličov neráta; účasť tak ostáva 100 %.
- Hlava štátu potrebuje nadpolovičnú väčšinu, inak druhé kolo dvoch najsilnejších.
- Návrh, ktorý čaká na hráča, po týždni bez odpovede padá.
- Zakladateľ v suverénnom režime môže presadiť aj zamietnutý návrh, kým k tej istej veci nepríde novší.
- Presadenie proti pravidlám uberie 10 bodov dôvery, bod sa vracia za deň.
- Hospodárstvo mesta cíti len najstarší štát, kým mestá nerozdelí Civilization.
- Úložisko z G1 sa doplní samo: strany a zákony vzniknú prvý deň, voľby na konci bežiaceho obdobia.

## Čo ešte nič nerobí
Dedičstvo, majetok, zásluhy, viera a sila ako spôsob výberu hlavy štátu (G6, Religion). Dane, rozpočet a účinok hospodárskeho modelu (G3). Zmluvy (G5).

## Technika
Pravidlá `core/Politics`, `core/Realm`, zákony `core/Law`; okno `client/PoliticsScreen` nad spoločným `StateScreen`. Klient nedostane hlasy iných hráčov. Testy `PoliticsTest` a GameTesty `gov_*`.
