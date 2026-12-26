# Hrdinovia proti Elite (koncept, 26. 12.)

> **Stav 26. 12.:** zakladateľ koncept schválil a povedal programovať, krátko nato prácu **pozastavil**. Pokračovať len na jeho slovo. Kód hrdinov ešte neexistuje.
> Scénu s obrazovkou v sieni zamietol: čo robí on v základni a ako zasahuje, sa tu nerieši (iná práca). Časť o jeho zásahu nižšie neplatí.
> Pri pokračovaní: vlastný balík `sk.realms.elite.hero`, `Reign.Servant` nemeniť, samostatná trieda v `elite/api` povie, ktorý služobník prehráva (id, miesto, súper, zdravie v %).

Len návrh s obrázkami, v kóde nič nie je. Zdroje obrázkov: `art/elite/koncepty/hrdinovia` ; platná podoba je v `gecko/` (`hrd.mjs` modely, `hs.js` scény), staršie `pary.js`, `pary-sceny.js`, `jablko.js` už neplatia.

## Dohodnuté (zakladateľ)
- Zakladateľ hrdinov netvorí, bojuje s nimi. Časom idú proti všetkým členom Elity.
- Dvaja hlavní, ďalší môžu prísť neskôr. Jeden má tvorenie, druhý ničenie a **nič iné**, aby spolu vedeli vrátiť veci do poriadku.
- Moc im požičiavajú skutoční grécki bohovia po všetkých vojnách (výklad: Olympania). Hrdinovia sami bohmi nie sú. Nadväzuje na Religion.
- Sú to náhodní ľudia mesta so skrytou totožnosťou, zakladateľ ich odhaľuje. Mimoriadne inteligentné NPC, nie útočníci ako pillageri.
- V boji sa nezrania. Ako tím sú silnejší, nie neporaziteľní.
- Vzhľad aj okná jednoduchšie ako Elita. Žiadne šperky, žiadne vtáky.
- Ich moc Supreme neovláda a chce ju spútať; môže zakladateľa od Supreme oslobodiť.
- **Hlavná dvojica sú Persefona a Hádes** (vybrané 26. 12., 15:43).
- **Sedem zrniek** (16:09): zakladateľ ich zbiera postupne, jedno za každú porážku dvojice, lebo Elita má sedem členov. Po porážke si bohovia vyberú iných ľudí, takže ich musí poraziť sedemkrát.
- **Učia sa a stále sa vyvíjajú** (16:09), hoci sú to NPC bez AI.
- **Podoba dvojice, sedem zrniek a učenie schválené** (16:26). K dvojici sa majú pridávať **ďalší hrdinovia**, aby ich neporážal prirýchlo. Artemis, Hermes a Dionýzos zamietnutí (16:32, „iných použi“).
- **Nemesis áno, Proteus nie, namiesto neho Erínye** (16:42). Po siedmej dvojici príde **finálny boss s mocou nad časom** a až jeho porážka dá siedme zrnko.
- **Zakladateľ ostáva vo svojej základni** (16:51). Bojujú jeho akumovia a amoky, on zasiahne, až keď zlyhávajú. Erínye ho nemajú prenasledovať, ich boj má byť zaujímavejší. **Psyché vymeniť.**
- Zakladateľ sa kreslí len v platnom kostýme (palica a vejár, moci-hlbka/verzia5), nie v starom.

## Návrh: porovnanie dvojíc (vybraná je pravá)
| | Afrodita a Ares | Persefona a Hádes |
|---|---|---|
| Tvorenie | dotykom oživí sochy a domy | kde vkročí, rastú kvety a z nich, čo treba |
| Ničenie | čo zasiahne, je jedným úderom preč | otvorí zem a stiahne to do podsvetia |
| Návrat mesta | chytia sa za ruky: Harmónia, raz za premenu | ona vráti stiahnuté ako jar |
| Slabina | po Harmónii sú bez sily; počas nej stoja; dajú sa oddeliť | dajú sa oddeliť, bez druhého vedia len polovicu |
| V civile | susedia, ktorí sa neznášajú, pod maskou zaľúbení | stretnú sa len občas, spoločné stretnutie je stopa |

## Návrh: sedem zrniek a učenie (čaká na zakladateľa)
- **Porážka:** nezrania sa. Keď im zakladateľ trikrát prekazí plán, zoslabnú a vezme im zrnko.
- **Noví vyvolení:** iní ľudia, iné odtiene kostýmu, rovnaká moc. Hľadanie totožnosti začína odznova.
- **Supreme:** so siedmimi zrnkami sa jeho reťaze roztrhnú. Dovtedy moc má a postupne si všimne, že ich zakladateľ zbiera.
- **Učenie bez AI:** vedú si záznam bojov (jeho ťahy, vlastná odpoveď, výsledok), hádajú ďalší ťah podľa toho, čo zvykne robiť po posledných ťahoch, a volia odpoveď, ktorá zabrala. Pamäť zdedia ďalší vyvolení. Skúsenosťami sa odomykajú ďalšie pripravené schopnosti; úplne nové si nevymyslia. Dajú sa oklamať zmenou zvyku. Ukážka výpočtu je na stránke konceptu.
- **Nekromant:** Hádes je skutočný pán podsvetia, Nekromant mu berie mŕtvych, preto sú nepriatelia.
- **Stopy:** po Persefone lupene, po Hádovi námraza. Okno „Kto je Hádes?“ zbiera stopy k ľuďom; falošné obvinenie prezradí, že ho zakladateľ hľadá.

## Návrh: pomocníci (čaká na zakladateľa)
Zrnko nedávajú, porazený na čas vypadne a boh vyberie iného človeka. Modely `gecko/pomocnici.mjs`.
| Po zrnku | Boh | Moc | Slabina |
|---|---|---|---|
| 2. | Eris, svár | zlaté jablko, o ktoré sa akumovia pobijú medzi sebou | na jedného bojovníka neplatí |
| 4. | Erínye, tri sestry trestajúce vinu | ohnivý kruh okolo bojovníka: bič drží zbraň, reťaz nohy, pochodeň lieta; zraniteľná je len tá, čo ju drží, každé prehodenie kruh zúži | zachytiť pochodeň v lete |
| 6. | Nemesis, odplata | koleso vráti úder tomu, kto ho dal | len jeden úder, potom sa koleso dotáča |

**Zásah zakladateľa:** boj vidí v sieni. Keď bojovník zlyháva: druhý cit (ultrakuma), prevzatie tela, alebo osobný príchod. Pri osobnom sa hrdinovia učia priamo jeho ťahy. Kronos zastaví akumov aj amoky v čase, preto je jediný boj, kde zakladateľ musí bojovať sám.

**Kronos (boss, výklad želania „mal by čas“):** titan, ktorého po vojne uväznili a neskôr prepustili, preto sedí k „po všetkých vojnách“. Zrnko má v hodinách na hrudi, zdedil pamäť všetkých dvojíc. Keď prehráva, vráti boj na začiatok; trikrát, potom mu dôjde piesok. Starý postup už druhý raz nezaberie. Odlíšiť od Overtime (ten berie ľuďom roky) a od Kosy Nekromanta (Kronos má srp).

Tempo: tri plány dvojice sú v rôzne dni, po porážke sa noví vyvolení pár dní skrývajú; aspoň týždeň hry na dvojicu.

Neplatí už: šesť zrniek ako šesť použití moci.

## Zamietnuté
Úlomky a štvorica, ihla a nožnice, živé tiene, Origin a Finis, Aegis a Havoc, Hefaistos s Areom.
