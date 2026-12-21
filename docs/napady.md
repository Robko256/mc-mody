# Nápady naprieč modmi (backlog)
Zoznam nápadov zakladateľa, ktoré zatiaľ **nie sú schválenou mechanikou** ani súčasťou žiadneho míľnika. Slúži ako pamäť, aby sa nestratili. Pred implementáciou treba návrh a súhlas zakladateľa. Starší nápad o novinách je v [roadmape](00-roadmap.md#nápad-do-backlogu-noviny-a-spravodajstvo-20-12-2026).

## Krajina „iba boháčov“ (21. 12. 2026)
**Stav:** nápad, neschválené. Patrí do Governance + Civilization s napojením na Economy.

**Otázka zakladateľa:** štát po čase (keď budú dane a ďalšie mody) rozhodne, že chce mať v krajine iba bohatých občanov. Ako by to fungovalo?

**Východisko:** „iba boháči“ ide len relatívne. Niekto musí piecť chlieb a stavať domy, takže prácu musí robiť niekto iný alebo sa krajina musí vedieť zaplatiť. Tri cesty podľa reálnych krajín, dajú sa kombinovať:

1. **Robotníci zvonka** (Luxembursko, Monako, Katar). Bohatí občania žijú v krajine, nízko platenú prácu robia NPC z okolitých osád, ktoré dochádzajú alebo majú pracovné povolenie. Časť miezd odchádza s nimi domov (odliv peňazí z krajiny).
2. **Štát ako rentier** (Nórsko, Emiráty). Štát má príjem z daní, ciel alebo surovín, ukladá ho do štátneho fondu a občanom vypláca dividendu. Občania potom nemusia robiť nízko platenú prácu.
3. **Daňový raj** (Švajčiarsko, Singapur). Nízke dane a stabilná banka pritiahnu bohatých NPC a firmy z iných krajín, chudobnejší odídu za lacnejším bývaním. Zloženie obyvateľstva sa zmení samo migráciou.

**Cena (aby to bola hra, nie trik):**
- vyššie ceny tovaru a drahé bývanie,
- nedostatok pracovnej sily a vyššie mzdy za bežnú prácu,
- závislosť od susedných osád a krajín (pracovníci, potraviny, suroviny),
- pri kríze môžu cudzí pracovníci odísť a služby v krajine sa zastavia.

**Závislosti (čo musí existovať skôr):**
- Civilization: dobrovoľná medzimestská migrácia NPC podľa miezd, cien, bývania a daní ([plán M4](civilization/11-implementation-roadmap.md)), dochádzanie za prácou a pracovný trh.
- Governance: dane, clá, občianstvo, pracovné povolenia a politiky štátu ([dizajn](governance/01-design.md)).
- Economy: triedy domácností (chudobní, stredná, bohatí) z [NPC ekonomiky](economy/16-npc-ekonomika.md) už rozlíšenie unesú; štátny fond a dividenda občanom by stavali na fondoch ([14](economy/14-investicna-spolocnost.md), [22](economy/22-burza-a-fondy-koncept.md)).

**Otvorené:** ktorá cesta (alebo kombinácia) bude hlavná, ako meriať „bohatstvo krajiny“ (podiel tried domácností, priemerné úspory), či má štát nástroje aj na reštrikcie (napr. limit pracovných povolení).
