# Elite – noviny (Siedma strana)

**Stav 25. 12. 2026: obrázkový koncept, čaká na názor zakladateľa. V kóde nič.** Zadanie: „noviny pre elitu potrebujem vyriešiť“ (25. 12. 02:58).

![Siedma strana](img/siedma-strana.jpg)

## Dohodnuté skôr (z čoho koncept vychádza)
- Bežné noviny už existujú, druhý novinový systém sa nerobí. Elita dostane rozšírenie s účinkom na pocity a názory NPC (`01-concept.md` 12.49 a 12.50).
- Výhody vo financiách má len zakladateľ (`03-integracia.md`).
- Schopnosti Elity bez náhody, len s limitmi. Mory sú fialové, motýle ružové.
- Správy v novinách sú vždy pravdivé (`docs/economy/34`).

## Návrh (nič z toho zakladateľ ešte nepotvrdil)
- **Siedma strana:** člen Elity vidí v každých novinách záložku VII: pravda za titulkou, zajtrajšie správy a jedno hlásenie od každého člena. Server ju posiela len členom. Správy o bankách a burze sú iba vo výtlačku zakladateľa.
- **Atrament:** v noci pred vydaním vyberie zakladateľ v okne (záložka Noviny, „Nočná redakcia“) jednu správu a pocit. Mora z palice dá strach alebo hnev, motýľ pokoj alebo nadšenie. Hmyz sa minie.
- **Rozdiel oproti záložke Svet:** tam hmyz zasiahne jedno miesto na 7 dní. Noviny zasiahnu všetkých čitateľov vo všetkých mestách, kde sa predávajú, ale len na 2 dni, do ďalšieho čísla.
- **Podmienka:** len vydavateľstvo, ktoré vlastní člen Elity. Dosah je podiel čitateľov.
- **Cena:** dôvera čitateľov −5 %, ten istý atrament dvakrát po sebe zaberie na 50 %, jeden atrament na číslo.
- **Stopa:** pri zafarbenej titulke je drobná mora. Kto si ju všimne, začne šíriť fámu.
- **Sedem atramentov**, o použití rozhoduje zakladateľ:

| Člen | Atrament | Účinok |
|---|---|---|
| Zakladateľ | Pocit | strach, hnev, pokoj, nadšenie |
| Sudca | Obvinenie | zverejní, kto porušil zmluvu, ľudia s ním prestanú obchodovať |
| Dimenzionista | Všade naraz | číslo vyjde naraz vo všetkých mestách |
| Prízrak | Lož | jedna nepravdivá správa, po odhalení dôvera −20 % |
| Nekromant | Parte | 2 dni nikto nezačne bitku ani vzburu |
| Architekt mysle | Myšlienka | čitatelia o nej snívajú a prijmú ju za svoju |
| Vládca svorky | Výstraha | ľudia sa vyhnú vybranému lesu |

- Prízrakova lož je výnimka z pravidla pravdivých správ, treba ju výslovne schváliť.
- Nový blok: nočný lis (Signature, vzhľad schvaľuje zakladateľ).

## Kde sa to napojí
`economy/power/PressBook` a `NewsDesk` (vydanie, čitatelia, dôvera), `PaperScreen` (záložka VII cez háčik, Economy o Elite nevie), `elite/world/Influence` a `economy/mind/Minds` (pocity). Prvá časť výroby: siedma strana a atrament zakladateľa; atramenty ostatných až keď bude ich člen hrateľný.

Obrázky a zdroje: `/mnt/project-files/elite/noviny/`, scény aj v `art/elite/koncepty/noviny/`.
