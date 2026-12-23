# Míľnik G1 – štát a ústava
23. 12. 2026. Mod `realms_governance` v `governance/`, potrebuje Economy (účtovná kniha a rámec obrazoviek). Čísla sú návrh na testovanie.

## Čo sa dá v hre
1. **Štátny stôl** v obyčajnom svete otvorí založenie: forma vlády, hospodárstvo a režim hry, vlajka, názov. Vklad 1 000 € prejde z účtu hráča do štátnej pokladnice.
2. **Ústava:** pri šiestich právomociach (zákony, dane, rozpočet, menovanie, zmluvy, zmena ústavy) sa určí, kto rozhoduje: hlava štátu, vláda, rada alebo občania. Forma vlády je len šablóna, všetko sa dá zmeniť. Každá verzia ostáva v histórii.
3. **Hlasovanie:** ak nerozhoduje hlava štátu, návrh sa rozhodne na začiatku ďalšieho dňa. Zmena ústavy potrebuje 60 %, menovanie 51 %. NPC hlasujú podľa povahy a hra ukáže odhad aj hlavný dôvod za a proti.
4. **Režim:** suverénny (zakladateľ môže presadiť aj zamietnutý návrh, kronika to zapíše) alebo podľa pravidiel.
5. **Úrady:** kancelár a povinný sudca, traja uchádzači, noví raz za 7 dní.
6. **Rada:** kreslá podľa [03](03-pravidla-a-milniky.md), nové zloženie raz za 28 dní.
7. **Sudcovský stolec** určí sídlo súdu, **stojan s ústavou** ju ukáže každému, **štátna vlajka** na stožiari sa mení sama, **štátna pečať** otvorí správu štátu odkiaľkoľvek.
8. Oznam pri prechode hranice; založenie štátu a nová ústava idú na nástenku a do novín.

## Predpoklady (návrh)
- Územie je štvorec 257 × 257 blokov so stredom v stole, štáty sa neprekrývajú, jeden hráč má jeden štát. Nový štát je mestský štát; federácia, impérium a protektorát prídu s G5 a G7.
- Mesto z Economy patrí najstaršiemu štátu: obyvatelia = domácnosti × 3, kým ich nedodá Civilization (`GovernanceApi.setPopulationSource`). Ďalšie štáty majú zatiaľ 0 obyvateľov a 1 kreslo.
- Prvého sudcu vyberie hra: najpoctivejší uchádzač.
- Neobsadený úrad alebo prázdnu radu zastúpi hlava štátu. O novom kancelárovi nerozhoduje starý.
- Štátne bloky na území smie rozbiť len hlava štátu. Iné bloky ani majetok hráčov štát nechráni ani neberie.

## Čo ešte nič nerobí
Hospodársky model, výber ďalšej hlavy štátu a právomoci zákony, dane, rozpočet a zmluvy sa zatiaľ len zapisujú; účinok dostanú v G2, G3 a G5. Zo štátnej pokladnice sa do G3 nedá platiť. Súd zatiaľ nevedie spory. Hlavou štátu ostáva zakladateľ, kým neprídu voľby.

## Technika
Pravidlá v `core/` bez Minecraftu, svet v `world/GovService`, uloženie `GovSavedData` (JSON), peniaze len v účtovnej knihe Economy (`state:<id>`). Denná dávka raz za herný deň. Texty `tools/art/gov_lang.py`, modely `tools/art/gov_models.py`, snímky `tools/review/capture.sh governance "sk_sk en_us"`, náhľad `tools/review/gov_artifact.py`.
