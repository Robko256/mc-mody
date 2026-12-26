# Štátny dom (25. 12.)

## Dohodnuté
- Zakladateľ chce vo všetkých modoch detaily a stavby, nielen okná (25. 12., 22:13).

## Predpoklad (zmeniť sa dá kedykoľvek)
- Štát má jeden Štátny dom. Stojí 15 000 € pri počiatočnej mzde a platí ho štátna pokladnica, peniaze idú mestu.
- Dá ho postaviť hlava štátu, celý pozemok musí ležať na území štátu.
- Tvar vychádza z našej radnice v štýle Hlavné mesto, dnu je súd, voľby, pokladnica, archív, glóbus, mapa a poplašný zvon.

## Ako to funguje v hre
1. Okno štátu, riadok **Postaviť Štátny dom**. Hráč dostane stavebný plán.
2. Klik na zem ukáže obrys, klik do obrysu zaplatí a stavba začne, v kľaku sa obrys otočí (rovnako ako budova firmy).
3. Hotový dom otvorí každé okno štátu pri svojom bloku. Súd sa doň presťahuje, ak ešte nemá vlastné miesto.
4. Dom má úradníka, návštevníkov, otváracie hodiny a prístup ako budovy firiem, spravuje ho vždy súčasná hlava štátu.
5. Hotový dom sa dá v tom istom riadku **zbúrať**. Prvý klik sa spýta, druhý búra. Peniaze sa nevracajú, dom sa potom dá postaviť inde. Truhlice vysypú obsah, súd sa vráti k Štátnemu stolu.
- Sprievodca má krok „Postav Štátny dom“.

## Kód
- `governance/world/StateHouse` je stavebník (`economy/world/VenueSponsor`), stavia `VenueSite`. Ďalší mod sa pripojí rovnako: `VenueSponsor.ALL.put(druh, …)` a plán s týmto druhom v `podniky/stavby.txt`.
- Plán vyrába `tools/art/podniky/stat.py`. Bloky Governance sú v ňom napísané menom; bez modu ostanú miesta prázdne.
- Test `gov_state_house`, snímky `REVIEW_SCENE=dom`.
