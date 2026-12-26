# 08 – Páv a mora: moci zakladateľa (25. 12.)

Nahrádza stvorenie bytostí z docs/elite/07 a chov z docs/elite/04. Koncept schválil zakladateľ 25. 12. (správy 12:44 až 16:35).

> **Zmena 26. 12.:** chov a virárium sú zrušené, pierok je neobmedzene (`16-dom-a-rezidencia.md`).

## Dohodnuté
- **Farby**: mora a kostým fialové, páv kráľovsky modrý, zlaté doplnky. Prostredie nie je fialové. Hviezda Čepele je znak Elity, nikto ju nenosí.
- **Palica na útok, vejár na bránenie.** Moci na jednom kolese: vľavo mora, vpravo páv.
- **Noc môr** nesie toto meno. Mora a pierko sa smú spojiť na jednom človeku.
- **Sentimonštrá**: pierko ide do predmetu, kto má predmet, velí. Zakladateľ je vždy nad ním a zruší ich odkiaľkoľvek. Miznú len na jeho príkaz, žiadna časová životnosť. Dostanú jeden rozkaz, alebo údel. Je ich presne pätnásť, pätnáste je Dvojník hocikoho.
- **Chov bez grindu**: prvý je jeden biely páv, z neho ďalšie, všetky rovnaké. Z jedného pierka ktorékoľvek z pätnástich. Pierko sa minie, keď sentimonštrum žije; viac pávov, viac sentimonštier naraz.

## Ako to funguje v hre
| Vec | Ovládanie | Pravidlo |
|---|---|---|
| Palica | ľavý klik | skrytá čepeľ zasiahne všetkých pred ním, bez čakania |
| Vejár | pravý klik (drž) | zastaví rany a účinky spredu, otvorený do 0,4 s ranu vráti, po piatich ranách sa na 10 s zavrie |
| Koleso | drž R | výber moci, stred otvorí okno moci (G) |
| Moc | krátko R | použije zvolenú moc; v zakrádaní pri pohľade na sentimonštrum ho zruší |

| Moc | Čakanie | Dosah | Účinok |
|---|---|---|---|
| Pierko | 30 s | – | koleso pätnástich |
| Vytrhnutie | 60 s | 3 | cit von a pierko navyše; členovi Elity na minútu zhasne moc |
| Sto očí | 90 s | 20 | 8 s: kto sa pozrie, stojí |
| Dvojník | 3 dni | 8 | kópia človeka, pravý v kukle |
| Akuma | 20 s | 48 | totožnosť určí najsilnejší cit |
| Kŕdeľ | 25 s | 24 | oslepí, zdvihne a pustí troch |
| Kukla | 60 s | 20 | väzenie; kto akumu odmietol, vyjde premenený |
| Noc môr | 7 dní | mesto | plný strop kukiel; všetci s rovnakým citom |

Pravidlo, údel a slabina každého sentimonštra sú v texte hry (`realms_elite.senti.*`) a v okne G na záložke Sentimonštrá. Slabina ho len zastaví, kým ho zakladateľ nezobudí.

**Virárium** (Dvor Siedmich, skleník): denná polovica pávov, nočná môr. Prvé vajce dostane klikom cit zakladateľa. Prvé modré vajce príde o deň, ďalšie z citov, ktoré sentimonštrá berú ľuďom (`Flock.drawn`). Mory sa vypustia raz a množia sa samy. Osobná vec človeka (klik v zakrádaní prázdnou rukou) nakŕmi húsenicu a jej mora ho nájde kdekoľvek.

**Skaza a obnova** (26. 12., želanie zakladateľa): čo v meste zborí jeho sentimonštrum, sa zapamätá aj s obsahom truhlíc, bankomatov a obchodov. Keď ho zruší, zastaví alebo mu vezme údel, na záložke Sentimonštrá je tlačidlo **Obnoviť**; dom sa zloží odspodu nahor. Zborené bloky nevypadnú ako predmety, inak by po obnove boli dvakrát. Kde medzitým niekto staval, tam jeho stavba ostane a pôvodný blok vypadne ako predmet. Nenačítané miesta počkajú. Správca môže obnovu spustiť aj príkazom `/elita obnova`. Obrazy a rámčeky na zborenej stene sa nevracajú, vypadnú.

**Skutoční hráči**: nikdy nie sú trvalo vzatí. Kukla a držanie najviac 8 s, pohltenie najviac minútu, premena na hráča neplatí.

## Návrh (zakladateľ ešte nepotvrdil)
- Čísla mocí, zdravia a sily sentimonštier; najviac 12 kukiel, 12 môr a 4 húsenice; 10 citov na vajce.
- Rozdiely oproti textu konceptu: Umieráčika vytrhne ten, kto v tomto svete ani raz nezomrel. Klamstvo pre Nevinka je kniha v ruke. Hosťa Útulne vyvolá menom ktokoľvek. Mená sa hovoria v čete.

## Čo ešte nie je
- Hráč nevie dobrovoľne prijať akumu, Dvojník sa robí len z obyvateľov.
- Nikto zoberie človeka zo sveta, ale jeho firma a úrad ostávajú, ako boli.

## Kód
- Pravda: `core/Flock` (pávy, mory, prestávky), `core/Senti` (pätnásť), `core/Reign.Servant.senti`.
- Pravidlá: `reign/Plumes` (moci, palica, vejár), `reign/Sentis` (sentimonštrá, údel, slabiny), `reign/PlumeEvents`, `reign/Props` (kvety, koruna, kukly), `astral/Nursery` (virárium).
- Skaza a obnova: `reign/Ruins` a uložená pamäť `reign/RuinsData`. **Každá moc, ktorá búra, musí ísť cez `Ruins.smash`**, nikdy cez `destroyBlock` (platí aj pre pripravovaného Behemotha).
- Klient: `reign/client/{PlumeClient,PlumeWheel,PlumeHud}`, záložka v `ReignScreen`.
- Modely: `tools/art/elite/vox/pav.mjs`, skleník `tools/art/elite/astral/rooms.py`. Sídlo má verziu 4, staré svety sa prestavia samy (`IslandUpgrade`, len kocky, na ktoré hráč nesiahol).
- Testy: `reign_create`, `reign_fifteen`, `reign_plumes`, `reign_ruins`, `elite_brood`, `FlockTest`. Snímky: `REVIEW_SCENE=pav`.
