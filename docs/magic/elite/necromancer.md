# REALMS Magic – Elita: Nekromant (Boh smrti a duší)
Dátum: 25. 12. 2026. Stav: koncepčný dizajn; nič z tohto záznamu sa neoznačuje za implementované.

## Rozhodnutia zakladateľa
- Nekromant (Boh smrti a duší) má vlastné Podsvetie, kde môže zhromažďovať duše a nemŕtvych, a samostatnú rezidenciu v spoločnom Astrále Elity. Podsvetie nie je spoločný Astrál.
- Oživuje a ovláda existujúce typy minecraftových nemŕtvych (zombie, kostlivci a podobné bytosti). Neoživuje obyvateľov Civilization ani nevytvára paralelnú NPC civilizáciu.
- Armády a entity všetkých členov Elity musia byť regulované kvôli výkonu servera. Žiadne neobmedzené fyzicky aktívne armády.
- Väzenie duší má byť výraznou, samostatne rozpracovanou mechanikou, nie len predmetom v inventári.
- **Hlavný božský artefakt je Kosa smrti (Death Scythe), nie žezlo.** Má byť navrhnutá ako originálna plnohodnotná 3D kosa podľa spoločných pravidiel vizuálnej kvality REALMS.

## Herný návrh
Domény: smrť, duše, nemŕtvi. Vojenská a nadprirodzená moc, nie neobmedzené entity.
- Necromancy: ovládanie, oživovanie a privolávanie existujúcich typov nemŕtvych; odoslanie do Podsvetia. Pracovný zoznam: zombie, skeleton, wither skeleton, phantom, drowned, skeleton horse. Skupinové príkazy: nasledovať, brániť, strážiť, napadnúť označený cieľ, rozpustiť formáciu, vrátiť sa. Výzbroj používa skutočné predmety a nesmie sa duplikovať.
- Dátové rezervy armády v Podsvetí, fyzické jednotky len v povolenom rozsahu. Navrhovaný vážený rozpočet, osobný aj spoločný serverový limit, lokálna ochrana proti preťaženiu, žiadny vynútený chunk loading. Konkrétne hodnoty až po testoch na cieľovom HW; 24 bodov v brainstormingu bolo iba príkladom. Bez vytvárania ďalšej populácie, AI pracovných miest, rodín ani ekonomiky.
- Duše: zrak smrti, zachytenie duše porazenej bytosti, presun do Podsvetia/kryštálu/väzenia, uvoľnenie, využitie esencie bežných duší, dočasné privolanie ducha, spektrálna projekcia. Bežné duše agregované, významné individuálne evidované; nie permanentne aktívne entity. Nezavádzať automatické vzkriesenie Civilization NPC.
- Väzenie duší: fyzické cely, magické bariéry, strážcovia, kryštály, centrálna evidencia, kontrola prístupu, prepustenie/výmena/záchrana. Navrhované zajatie porazeného hráča do Podsvetia iba pri splnení definovaných podmienok a s rešpektovaním PvP/SMP pravidiel, s mechanizmom úniku, odvolania/uvoľnenia a časovým limitom proti blokovaniu hry. Žiadna druhá fyzická kópia hráča. Odpojenie, smrť, reset, uloženie a zrušenie schopnosti musia mať bezpečný návrat a zachovaný inventár. Zajatie člena Elity osobitne regulované; Zakladateľ môže zajatie ukončiť. Presné podmienky otvorené.
- Podsvetie: prestaviteľný palác, rieka duší, nekropola, zhromaždisko rezerv armád, väzenie, archív, trónna sieň, brána. Tieto zóny nemusia byť povinné funkčné budovy; môžu byť zoskupené. Atmosféra veľkého množstva duší najmä vizuálne, s obmedzenými efektmi. Bez permanentne načítanej dimenzie.
- Boj: forma prízraku (dočasná nehmotnosť), vysávanie života, znamenie smrti (oslabenie/označenie pre zajatie), brána Podsvetia, popretie smrti (obmedzený návrat do vlastnej dimenzie). Presné trvania, výnimky, ceny a cooldowny otvorené; bezpečný výstup z blokov pri ukončení formy.
- Kosa smrti: hlavný predmet a ovládanie armád, duší a brány. Vizuálny pracovný smer: dlhá tmavá násada, tvarovaná skutočná čepeľ, kovaný kov, originálna geometria, ohraničená spektrálna energia; výrazná silueta aj v inventári, správny úchop, vlastný model aj textúry. Finálne farby, proporcie, materiály, animácie a dizajn schváli zakladateľ po náhľade.
- Hranice: Nekromant sa špecializuje na svoju dimenziu a duše, Dimenzionista na všeobecnú kontrolu priestoru/dimenzií; Zakladateľ je autorita Elity, Supreme je mimo bežnej hierarchie. Religion eviduje uctievanie, Magic vykonáva schopnosti.

## Hospodárske využitie Nekromanta (doplnenie schválené zakladateľom 25. 12. 2026)
Nekromant nemusí vlastniť samostatný hospodársky sektor ani mať monopol. Jeho hlavnou silou zostáva kontrola smrti, duší, Podsvetia a regulovaných nemŕtvych. Schválené rozšírenie podnikateľského využitia:
- **Pohrebníctvo:** pohrebné služby, obrady, správa krýpt a pamätníkov; využitie existujúcej cirkevnej/spoločenskej infraštruktúry bez povinných ďalších budov. Religion spravuje obrady, Civilization fyzické stavby a evidenciu úmrtí a Economy obchodné služby a úhrady podľa existujúcich rozhraní.
- **Bezpečnostné služby:** ochrana zvereného majetku a priestorov regulovanými nemŕtvymi strážcami, v súlade s oprávneniami a Governance. Žiadne neobmedzené permanentne načítané stráže.
- **Vojenské služby:** zmluvný prenájom obmedzených skupín nemŕtvych jednotiek na obranu a vojenské zákazky. Rovnaké osobné, lokálne a celoserverové limity; prenájmom, zmenou vlastníka či rozdelením do firiem sa nesmú obchádzať kapacity Elity. Mimo aktívnej oblasti len povolená abstraktná evidencia, nie trvalý spawn/chunk loading.
- Platby a vlastníctvo spravuje Economy, fyzické jednotky a ich schopnosti Magic, právne pravidlá a vojenské zmluvy Governance. Nezavádzať druhú ekonomiku ani neobmedzenú bezplatnú pracovnú silu. Nekromant neoživuje Civilization NPC. Presné komerčné ceny, zmluvné podmienky a integračné API doladiť pred implementáciou.

## Pred implementáciou
Uzavrieť pravidlá kapacity a PvP zajatia, bezpečnostný model, perzistenciu a ochranu pred duplikovaním koristi/XP/výstroja; žiadne trvalé vynucovanie chunkov. Vizuálny návrh Kosy smrti schváliť v existujúcom review workflow. Detaily v sekcii Herný návrh sú pracovné návrhy, ak nie sú výslovne uvedené v rozhodnutiach zakladateľa.
