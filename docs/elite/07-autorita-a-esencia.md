# Zakladateľ: Autorita, Esencia, presun a projekcia

> **Zmena 25. 12.:** stvorenie bytostí (Esencia) nahradilo `08-pav-a-mora.md`.

Kód `sk.realms.elite.reign`, dáta `core/Reign`, modely `tools/art/elite/vox/{agents,forms}.mjs`. Vychádza z konceptu `01-concept.md`, kapitola 12.

## Čo je v hre
- **Kláves G** (alebo hlavné menu) otvorí okno Autorita a Esencia: Ľudia, Ponuka moci, Služobníci, Stvorenie. Kláves X je presun.
- **Ľudia**: vyhľadá človeka kdekoľvek na svete podľa mena, miesta alebo pocitu (napísané „hnev“). Od neho sa dá vojsť do Astrálu, presunúť sa k nemu, zjaviť sa mu alebo mu ponúknuť moc.
- **Ponuka moci** (len magická podoba, stojí moru): okno vopred ukáže, či človek prijme a prečo nie. Odmietnuť môže iba pred premenou. Zlomená vôľa = 7 dní úplnej oddanosti.
- **Dvanásť totožností**: Herold, Kadidlár, Prach, Nákaza (pôsobia na mysle ľudí), Fatamorgána, Kolos, Lovec, Strážca, Roj, Búrkar, Zvonár, Priechodník.
- **Rozkazy**: ži, nasleduj, stráž, choď k, zaútoč, použi moc. Kto má aspoň 50 % vlastnej vôle, neublíži tomu, koho má rád, a vybavuje si vlastné účty. Velenie sa dá zveriť inému hráčovi.
- **Prevzatie tela agenta**: V použije jeho moc, V v zakrádaní vráti zakladateľa. Vlastné telo stojí na mieste a dá sa zraniť. Smrteľný úder dostane agent.
- **Ultrakuma**: porazenému agentovi vypadne; zničená alebo stratená = 3 minúty do konca. Človek vždy prežije.
- **Koniec spojenia**: mora zahynie, zakladateľ určí, ktoré spomienky ostanú, zmiznú alebo budú snom.
- **Esencia** (aj v civile, stojí motýľa): človek, obor, pes alebo havran; povaha, vôľa, veľkosť, dĺžka života a ľubovoľné z dvanástich mocí. Bytosť v boji nezomrie, zanikne so svojím **amokom** a motýľ odletí.
- **Presun**: X na miesto pohľadu do 64 blokov; k ľuďom, služobníkom a domov z okna. Len v magickej podobe.
- **Astrálna projekcia**: nezraniteľná, nič nezdvihne ani nerozbije; zakladateľ volí, kto ju vidí (nikto, Elita, každý).

## Predpoklady (návrh, nepotvrdil zakladateľ)
- Čísla mocí, oddychy, zdravie a strop 40 služobníkov kvôli výkonu.
- Agent, ktorý si ultrakumu sám zdvihne alebo ju dostane späť, odpočet zastaví.
- Premeniť sa dajú len ľudia sveta, nie skutoční hráči. Hráča možno vtiahnuť do Astrálu.
- V cudzom tele ostáva zakladateľovi jeho inventár.

## Technicky
- Pravdu má záznam `Reign.Servant`, telo `FormEntity` sa neukladá a vznikne pri hráčovi. Mimo dohľadu záznam cestuje a moci mysle pôsobia; útok bez hráča nablízku neprebieha.
- `Folk.first` dáva služobníkom prednosť pred pôvodným záznamom, `Minds.away` bráni druhému telu človeka.
- Kreslenie agenta: hra kreslí každý `AvatarRenderState` kresličom hráča, preto podoba ide cez `registerEntityModifier`.

## Nie je hotové
Zvyšných 18 totožností, moc nad Elitou, Supreme, premena hráčov.
