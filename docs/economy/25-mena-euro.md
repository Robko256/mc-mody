# Mena euro a bankovky (21. 12. 2026)

## Dohodnuté (zakladateľ, 21. 12. 2026)
- Mena je **euro (€)** v SK aj EN („120 €“). Názov „zlatý (zl.) / florin (fl.)“ zanikol; staré sumy platia 1 : 1.
- **Žiadne mince.** Hotovosť sú len **bankovky 1 €, 10 € a 100 €** (nominály navrhol Claude ako najmenší počet, ktorý pokryje celé eurá; zakladateľ ich môže zmeniť).
- **Mena nie je ničím krytá.** Diamantový štandard, o ktorom sa v ten deň rozhodovalo (parita, rezerva, výmena za diamanty), zakladateľ zrušil: „Budú len € a nebudú ničím kryté.“
- Vznik a zánik peňazí ostáva podľa míľnika 1 (docs/economy/04, 20): výkup diamantov a smaragdov CB s limitom a klesajúcou cenou, úvery CB bankám.
- Podľa schváleného cenníka v reálnych eurách: karta 10 €, terminál 300 € (`BankRules.DEFAULTS`, config `city_bank`).
- Predmet karty sa volá **Karta** (EN **Card**), nie „Platobná karta“.

## Implementácia
- Predmety `banknote_1`, `banknote_10`, `banknote_100` (`content/BanknoteItem`, `core/Denomination` ONE/TEN/HUNDRED). Staré `copper_coin`, `silver_coin`, `gold_coin` majú v registri alias na bankovku rovnakej hodnoty, takže sa v starých svetoch zmenia samé.
- Textúry: `tools/art/gen_economy_textures.py` (funkcia `note`), farby 1 € zelená, 10 € modrá, 100 € zlato-hnedá.
- Texty SK/EN: „hotovosť“ a „bankovky“ namiesto „mince“.

## Návrh (neschválené)
- Ak budú ceny v reálnych eurách vysoké (dotácia mesta v státisícoch), doplniť bankovku 500 €.
