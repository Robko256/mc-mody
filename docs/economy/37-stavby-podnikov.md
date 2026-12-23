# 37 – Stavby pre podniky hráča (návrh, 23. 12. 2026)

## Dohodnuté (zakladateľ 23. 12.)
- Návrhy stavieb pre **poisťovňu, investičnú spoločnosť a komerčnú banku**, od normálnych pobočiek po korporáty, najviac 15.
- Hráč si budovu vyberie a podnik sa mu vopred postaví sám.

## Návrh (čaká na schválenie vzhľadu, v mode nie je nič)

| Podnik | Stavba | Pôdorys | Výška | Postavenie | Funkčné bloky |
|---|---|---|---|---|---|
| Komerčná banka | Rohová pobočka | 11 × 9 | 18 | 14 000 € | 1 pobočka banky, 1 bankomat |
| Komerčná banka | Meštianska banka | 11 × 15 | 26 | 35 000 € | 1 pobočka banky, 2 bankomaty |
| Komerčná banka | Arkádová banka | 23 × 21 | 22 | 41 000 € | 2 pobočky banky, 4 bankomaty, 1 zmluvný stôl |
| Komerčná banka | Banka s kupolou | 27 × 21 | 33 | 52 000 € | 3 pobočky banky, 6 bankomatov, 1 zmluvný stôl, 1 úverový register |
| Komerčná banka | Banková centrála | 25 × 21 | 64 | 79 000 € | 4 pobočky banky, 6 bankomatov, 1 zmluvný stôl, 1 úverový register, 1 strom holdingu |
| Poisťovňa | Poisťovacia kancelária | 9 × 11 | 18 | 11 000 € | 1 mapový stôl, 1 značka poisťovne |
| Poisťovňa | Strážna poisťovňa | 17 × 13 | 36 | 28 000 € | 1 zmluvný stôl, 1 mapový stôl, 1 značka poisťovne |
| Poisťovňa | Námorná poisťovňa | 19 × 15 | 26 | 36 000 € | 1 mapový stôl, 1 značka poisťovne, 1 obchodná tabuľa |
| Poisťovňa | Palác poisťovne | 35 × 25 | 33 | 81 000 € | 2 zmluvné stoly, 1 úverový register, 2 mapové stoly, 1 značka poisťovne |
| Poisťovňa | Veža poisťovne | 31 × 23 | 61 | 137 000 € | 2 zmluvné stoly, 1 úverový register, 1 strom holdingu, 1 mapový stôl, 1 značka poisťovne |
| Investičná spoločnosť | Maklérska kancelária | 11 × 10 | 20 | 14 000 € | 1 kurzová tabuľa |
| Investičná spoločnosť | Presklená pasáž | 13 × 19 | 17 | 18 000 € | 1 zmluvný stôl, 1 kurzová tabuľa |
| Investičná spoločnosť | Klub investorov | 23 × 17 | 26 | 44 000 € | 2 zmluvné stoly, 1 kurzová tabuľa, 1 presýpacie hodiny fondu, 1 šachový stôl |
| Investičná spoločnosť | Obchodná hala | 25 × 33 | 34 | 77 000 € | 3 zmluvné stoly, 3 kurzové tabule, 1 váhy dvoch miest |
| Investičná spoločnosť | Dvojvežové sídlo | 33 × 21 | 59 | 110 000 € | 2 zmluvné stoly, 1 strom holdingu, 3 kurzové tabule, 1 presýpacie hodiny fondu |

- **Cena** = materiál × 3 za prácu, rovnaké pravidlo ako hodnota bloku v poisťovni (docs/economy/31), zaokrúhlené na tisíce. Doladí audit čísel.
- **Výber** v obrazovke podniku (obrázok, rozmer, cena, funkčné bloky), pred stavbou obrys na pozemku a otočenie. Postupná samostavba ako pri budove CB (docs/economy/23).
- **Značka:** na tabuli meno firmy hráča, farba podľa hráča. V návrhoch má banka zelenú, poisťovňa bordovú, investičná spoločnosť petrolejovú.
- Vlastná stavba hráča zostáva možná, hotová budova nie je podmienka.
- Prepážky, trezory, zvony a nábytok sú v návrhu dekorácia. Čo z nich bude funkčné, sa určí pri implementácii podľa budovy CB.

## Technika
- Generátor `tools/art/podniky/` (`main.py <priečinok> [stavby]`) stojí na stavebnici `tools/art/cb/`. Na snímky používa resource pack na nepoužitých múrikoch, do JAR-u nepridáva nič.
- Snímky: `REVIEW_SCENE=podniky tools/review/capture.sh economy sk_sk`.
- Pri implementácii pozor na počet tvarov (až 3 000 na jednu stavbu): treba merať pamäť a FPS na MacBooku a spoločné tvary zdieľať medzi stavbami.
