# 54 – Trezor, prepážky a súvislé predmety (25. 12. 2026)

## Dohodnuté (zakladateľ)
- Prepážky bánk sa prekrývali s tabuľou, treba ich prerobiť. Centrálna banka mala byť prestavaná.
- Nechce PIN na železných dverách, chce prepracovaný trezor v duchu modu SecurityCraft.
- Z väčšieho bloku (lis, pult, tabuľa, novinový stánok…) smie padnúť len jeden kus.

## Návrh (predpoklady, dajú sa zmeniť)
- „Security mode“ čítame ako mod SecurityCraft. Prevzaté sú len nápady, žiadny kód ani textúry.
- **Trezorové dvere** (`vault_door`, 3 × 3, recept: 4 bloky železa, 3 železné a 1 zlatý ingot, redstone): koleso sa pretočí a krídlo sa odklopí.
  - Majiteľ a pustení ľudia prejdú bez kódu, cudzí potrebuje štvorciferný kód. Zvnútra sa dá vždy vyjsť.
  - Časový zámok: kód platí stále, len od 7:00 do 19:00, alebo nikdy.
  - Uzavretú miestnosť za dverami hra premeria (najviac 24 blokov na dĺžku a 2 000 voľných blokov). Jej steny, podlahu a strop cudzí nerozbije, neodstrelí
    ani neodsunie piestom. Obyčajné dvere sa za stenu nepočítajú.
  - Senzor pohybu hlási každého, kto je dnu bez práva alebo kódu. Tri zlé kódy zablokujú zámok na 30 sekúnd. Zvon a správa majiteľovi sa dajú vypnúť.
  - Zatvoria sa samy po 5, 10 alebo 30 sekundách. Záznam drží posledných 40 udalostí.
  - Nastavenie: hneď po položení, neskôr klik v podrepe. Je to to isté okno ako správa budovy (`BuildingMenu.Target`).
- **Sejf** v budovách má to isté nastavenie bez miestnosti a senzora (klik v podrepe). Majiteľ už kód nezadáva.
- **PIN zámok** sa už nedá vyrobiť a nie je v kreatíve. V starých svetoch funguje ďalej.
- **Prepážky**: rám končí na 48 px, tabuľa stojí na ňom. Mreže nahradilo sklo s okienkom. Platí pre CB, Mestskú banku, pobočku hráča aj budovy podnikov;
  tvary v plánoch sa vymenili na mieste, takže sa zmenia aj v už postavených budovách.
- **Centrálna banka**: nový lev, nové textúry (kov, mramor, drevo, látka) a prepážky. Silueta budovy ostáva, zakladateľ ju schválil. V existujúcich svetoch sa
  prestavia sama.
- **Jeden obrys**: lev, stĺp, prepážka, tabuľa, trezor a ostatné väčšie predmety majú pod mierením spoločný obrys (`client/ObjectOutline`). Druh predmetu
  drží `central_bank/parts.txt` (riadky `O`), pri podnikoch blok a funkcia nábytku.
- **Jeden kus**: `PanelBlock.getDrops` vydá predmet raz bez ohľadu na to, čo tabuľu zničilo.

## Kód
`content/VaultDoorBlock`, `content/VaultEntity`, `world/VaultService`, `client/VaultRenderer`, `client/BuildingScreen`, model `tools/art/vault.py`.
Testy: GameTest `vault_door`, `big_blocks_drop_once` (všetky bloky všetkých modov). Snímky: `REVIEW_SCENE=trezor` a `cb`.

## Neurobené
- Kamery a lasery zo SecurityCraftu.
- Ochranu stien neberú do úvahy bytosti, ktoré menia bloky (enderman, wither).
