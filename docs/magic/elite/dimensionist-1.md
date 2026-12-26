# Dimenzionista v hre – 1. časť: moci, brány a kotva

> **Novšie (26. 12.)**: klávesy, čakania a účinok na obyčajné tvory platia podľa `docs/elite/15-clenovia.md`; „raz za deň“ a „len ľudia“ v tomto zápise už neplatia.
25. 12. 2026. Koncept: [dimensionist.md](dimensionist.md) (zakladateľ ho schválil o 03:16). Kód: `elite/`, balík `sk.realms.elite.dimen`.

## Dohodnuté
- Moci sú jeho, nie z predmetu. Astroláb je len mapa siete.
- Nevytvára nové dimenzie, spája svety, ktoré už existujú (aj z iných modov).
- Zakladateľa sa jeho moci nedotknú. Zakladateľ prejde každou bránou a pravým klikom ju zapečatí alebo uvoľní.
- Bloky sveta moci nikdy nemenia.

## Ako sa hrá
1. Určí ho operátor `/elita dimenzionista <hráč>` (uvoľní `/elita dimenzionista uvolni`), alebo sa naň zakladateľ prepne v okne Členovia Elity (kláves N).
2. Krátke R použije vybranú moc, podržané R otvorí koleso ôsmich mocí; v jeho strede je okno siete. Zakrádanie moc obráti.
3. Brána: prvé použitie postaví jeden koniec, druhé (aj v inom svete) ho spojí. Potrebuje miesto 3 × 3 a pevnú zem.
4. V okne sa brána premenuje, určí sa, kto smie prejsť (ja, Elita, všetci), a mýto v €. Mýto ide z účtu na účet, hosť ho potvrdí tým, že v bráne chvíľu postojí.
5. Priestorovú kotvu (obsidián, železo, oko Endu) vyrobí ktokoľvek; v jej okolí sa neskáče a brány mlčia.

## Čísla (môj návrh, meniteľné v `Dimen.Power`)
| Moc | Čakanie | Trvanie | Dosah | Účinok |
|---|---|---|---|---|
| Skok | 5 s | – | 24 | na bytosť: výmena miest; zakrádanie: pritiahne ju |
| Oddialenie | 25 s | 6 s | 12 | spredu 88 % pomalší, strely padajú |
| Skladanie | 20 s | 30 s | 64 | dočasná brána pre všetkých, neberie silu siete |
| Rez | 8 s | sústredenie 1 s | 10 | 9 bodov zdravia, neobíde bloky, pretne klietku |
| Stlačenie | 30 s | – | 20 | okruh 4, 6 bodov; zakrádanie: výbuch okolo neho, 3 body |
| Smer | 12 s | 5 s | 20 | uchopí a hodí; zakrádanie pribije na 4 s; do prázdna vracia strely |
| Klietka | 60 s | 10 s | 20 | okruh 3, von sa nedá ani perlou |
| Brána | 3 s | sústredenie 2 s | 5 | trvalá |

Sila siete 10, so strážcami z jeho kultu najviac 15 (návrh Claude, `docs/religion/05`): súkromná brána 1, verejná o 1 viac, do iného sveta o ďalšiu 1. Kotva 16 blokov. Bossovia nad 200 zdravia sa nedajú uchopiť ani zavrieť.

## Poistky
- Pravdu má záznam `Dimen.Gate`; blok je len telo a bez záznamu zmizne sám.
- Obraz v bráne je kresba, cudzí svet sa kvôli nej nenačítava. Cieľ sa načíta až pri prechode hráča; zviera alebo vec prejdú len do načítaného miesta.
- Hosť prejde len do sveta, kde už sám bol. Príšery a armáda Nekromanta neprejdú nikdy.
- Astrál: bránu v ňom postaví len zakladateľ (napríklad keď skúša Dimenzionistu) a prejde ňou len člen Elity.
- Prechod čaká na voľné miesto; mýto sa strhne až potom. Zásah preruší Rez aj Bránu. PvP pravidlá servera platia.

## Ešte nie je
Doména (vlastná oblasť s pravidlami), Hranica zóny, rezidencia v Astráli, logistika pre podniky, členstvo cez podniky.
