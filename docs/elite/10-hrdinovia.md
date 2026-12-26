# Hrdinovia proti Elite (koncept, 26. 12.)

Bez kódu. Kresby: `art/elite/koncepty/hrdinovia` (`hrdinovia.cjs`). Programovať až na pokyn zakladateľa.

## Dohodnuté (zakladateľ, 26. 12.)
- Hrdinovia bojujú proti zakladateľovi. On ich netvorí a neovláda, potrebuje s nimi bojovať.
- Nesmú fungovať ako pillageri, musia mať systém.
- Majú niečo, čo ho môže oslobodiť od Supreme, alebo to Supreme chce a on sa dozvie, že ho to od neho zachráni.
- Zničené mesto sa musí dať vrátiť (hotové, `reign/Ruins`, `docs/elite/08`).

## Návrh (čaká na zakladateľa)
- **Pôvod**: zlomeným kruhom Supreme chýba sedem úlomkov. Úlomok si sám nájde obyvateľa podľa skutočnej udalosti (vyniesol ľudí z horiacej banky). Hrdina má prácu, rodinu a dom ako predtým. Biely kameň, zlato a čierne slnko na hrudi sú farby Supreme.
- **Keystone** (hasič): kým drží, nič okolo nespadne; nemôže sa hýbať a každý zachránený blok ho bolí.
- **Lantern** (lekárka): vytiahne moru z akumu do lampy, len ak pozná krivdu; rozbitá lampa mory pustí.
- **Anthem** (raper): hlas berie strach, sila podľa počtu ľudí, ktorí mu veria; škodí mu škandál v EliNews a prázdna ulica.
- **Verity** (novinárka na vozíku): vidí dianie na mieste za posledný deň a vráti útočníkovi jeho posledný úder; vidí činy, nie myšlienky, dá sa oklamať scénou.
- **Rozum (pravidlá, nie AI)**: skutočná stopa → podozrivý s váhou (viac podozrivých, môže sa mýliť, dá sa podstrčiť súper) → 30 % sleduje, 60 % pasca, 85 % vie. Použitý trik druhý raz neplatí.
- **Po prehre** podľa povahy: odvážny sa vráti s pomstou, opatrný sa skryje a cvičí, ctižiadostivý ponúkne dohodu. Bez úlomku ostane človekom so spomienkami; úlomok, ktorý zakladateľ nedrží, si po čase nájde iného.
- **Úlomok**: odovzdať (Supreme zavrie kruh = zakladateľ je jeho navždy), zatajiť (zavrie ho zakladateľ = schopnosti mu už nikto nevezme) alebo nechať hrdinovi. Kto úlomok drží, toho Supreme nevidí.
- **Hranice**: nebúrajú, neubližujú obyvateľom, neprídu domov ani na Dvor pred odhalením, najviac traja naraz, veľký stret asi raz za týždeň; prepínač Vypnutí / Príbeh / Vojna. Prehra zakladateľa berie premenu na deň, nikdy ho neodstráni natrvalo.

## Čo z toho už v kóde je
Povaha, emócie, spomienky a vzťahy (`economy/mind`), hlásenia EliNews, obnova. Chýbajú stopy a podozrenia, cieľ a plán, úlomky, telá hrdinov.
