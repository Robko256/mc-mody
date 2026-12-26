# Nekromant v hre – 1. časť: Kosa, duše a armáda

> **Novšie (26. 12.)**: klávesy, čakania a účinok na obyčajné tvory platia podľa `docs/elite/15-clenovia.md`; „raz za deň“ a „len ľudia“ v tomto zápise už neplatia.
25. 12. 2026. Koncept: [necromancer.md](necromancer.md). Kód: `elite/`, balík `sk.realms.elite.necro`.

## Dohodnuté
- Farba je na výber člena: karmínová alebo tyrkysová. Zelená sa neponúka.
- Vojaci nemajú myseľ. Obyvateľ, politik ani hráč sa vojakom nestane.
- Osobne najviac 24 bodov armády, spolu na serveri 60.

## Ako sa hrá
1. Nekromanta určí operátor: `/elita nekromant <hráč>`, uvoľní ho `/elita nekromant uvolni`. Neskôr to nahradí členstvo cez podniky.
2. Zabije niečo do 32 blokov od Nekromanta a nad mŕtvym ostane 10 sekúnd duša. Vidí ju len on.
3. Pravý klik dušu uloží do zásoby. Zakrádanie a pravý klik z nemŕtveho spraví vojaka; spotrebuje sa len jeho vlastná duša.
4. Pravý klik na nepriateľa pošle celú armádu, zakrádanie a klik na vojaka ho odvolá.
5. Podržané pravé tlačidlo otvorí koleso: nasleduj, bráň ma, stráž miesto, voľno, odvolať, okno.
6. Klik predmetom na vojaka ho vyzbrojí. Pri odvolaní ostane výzbroj s ním, pri páde vypadne raz.

## Čísla (môj návrh, meniteľné)
| Vec | Hodnota |
|---|---|
| Váha: zombie / kostlivec, utopenec, kôň / fantóm / wither kostlivec | 1 / 2 / 3 / 4 |
| Padlý vojak odpočíva | 1 herný deň, alebo ho zobudia 3 duše |
| Úplné vyliečenie v zálohe | 6000 tikov (5 minút) |
| Klietka Kosy | 3 vzácne duše (hráč, obyvateľ, boss, pomenovaná bytosť), rozpustená dá 10 obyčajných |
| Stratená Kosa | nové privolanie raz za herný deň, stará sa rozpadne |
| Najviac vojakov v evidencii | 100 |

Stropy sú v `realms_elite-nekromant.toml`: `personal`, `server`, `busy_ms` (keď tik trvá dlhšie, nový vojak nevstane).

## Poistky
- Vojak je záznam, telo má poradové číslo. Staré telo z neuloženého kusa sveta sa do hry nevráti a výzbroj odovzdá najviac raz.
- Vojak si cieľ nevyberá sám, na zakladateľa, Nekromanta a hráča s vypnutým súbojom nezaútočí. Nezmení sa na iný druh a nedáva korisť ani skúsenosti.
- Ciele sa rozdeľujú raz za pol sekundy pre celú armádu naraz. Žiadne vynútene načítané kusy sveta.
- Po odpojení alebo smrti Nekromanta sa armáda vráti do zálohy.

## Ešte nie je
Podsvetie so sochami, rezidencia a väzenie, hráči ako väzni, podniky a členstvo, vlastná postava Nekromanta (robí ju vlákno so skúšaním členov).
