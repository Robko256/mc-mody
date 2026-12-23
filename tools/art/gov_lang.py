"""Texty modu Governance (sk_sk, en_us) a jeho správy v novinách a na nástenke Economy.
Každý riadok = kľúč: (slovensky, anglicky). Spustenie: python3 tools/art/gov_lang.py"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
G = "realms_governance."
T = {
    "itemGroup.realms_governance.governance": ("REALMS Governance", "REALMS Governance"),
    "block.realms_governance.state_desk": ("Štátny stôl", "State Desk"),
    "block.realms_governance.judge_bench": ("Sudcovský stolec", "Judge's Bench"),
    "block.realms_governance.charter_stand": ("Stojan s ústavou", "Constitution Stand"),
    "block.realms_governance.state_flag": ("Štátna vlajka", "State Flag"),
    "item.realms_governance.state_seal": ("Štátna pečať", "State Seal"),
    "container.realms_governance.desk": ("Štátny stôl", "State Desk"),
    "container.realms_governance.court": ("Sudcovský stolec", "Judge's Bench"),
    "container.realms_governance.charter": ("Stojan s ústavou", "Constitution Stand"),
    "container.realms_governance.seal": ("Štátna pečať", "State Seal"),
}
def put(prefix, table):
    for k, v in table.items(): T[G + prefix + k] = v if isinstance(v, tuple) else (v, v)

put("", {
    "border.enter": ("Vstupuješ do štátu %s", "You are entering %s"),
    "border.leave": ("Opúšťaš štát %s", "You are leaving %s"),
    "court.outside": ("Súd tu nevznikne: postav stolec na území svojho štátu.", "No court here: place the bench on your state's land."),
    "court.placed": ("Súd štátu %s odteraz zasadá tu.", "The court of %s now sits here."),
    "open.overworld": ("Štát sa dá založiť len v obyčajnom svete.", "A state can only be founded in the Overworld."),
    "open.outside": ("Stôl stojí mimo tvojho štátu. Druhý štát založiť nemôžeš.", "This desk is outside your state. You cannot found a second one."),
    "open.no_state": ("Na tomto mieste nie je žiadny štát.", "There is no state here."),
    "open.seal_empty": ("Pečať je bez znaku: najprv založ štát pri štátnom stole.", "The seal is blank: found a state at a State Desk first."),
    "break.not_head": ("Štátne bloky tu smie zbúrať len hlava štátu.", "Only the head of state may break state blocks here."),
})
put("tab.", {"form": ("Vláda", "Rule"), "power": ("Systém", "System"), "flag": ("Vlajka", "Flag"), "found": ("Založiť", "Found"),
             "state": ("Štát", "State"), "constitution": ("Ústava", "Charter"), "offices": ("Úrady", "Offices"), "council": ("Rada", "Council")})
put("", {
    "sub.founding": ("Založenie štátu, krok %s zo %s", "Founding a state, step %s of %s"),
    "sub.constitution": ("%s. verzia, platí od dňa %s", "Version %s, in force since day %s"),
    "field": ("Pole na písanie", "Text field"),
    "next": ("Ďalej", "Next"), "found": ("Založiť štát za %s", "Found the state for %s"),
    "found.text": ("Vklad sa nestratí: prejde z tvojho účtu do štátnej pokladnice. Stred štátu bude tento stôl.",
                   "The deposit is not lost: it moves from your account to the state treasury. This desk becomes the centre of the state."),
    "name_hint": ("Napíš názov štátu", "Name your state"),
    "who_decides": ("Kto rozhoduje", "Who decides"), "next_head": ("Nová hlava", "Next head"),
    "model": ("Hospodárstvo", "Economy"), "regime": ("Režim hry", "Play mode"), "form": ("Forma vlády", "Form of rule"),
    "market": ("trh %s %%", "market %s%%"), "state_name": ("Názov štátu", "Name of the state"),
    "head_title": ("Titul hlavy", "Head's title"), "council_name": ("Názov rady", "Name of the council"), "names": ("Vlastné názvy", "Custom names"),
    "names.text": ("Prázdne pole znamená bežný názov podľa formy vlády.", "An empty field keeps the usual name for this form of rule."),
    "council": ("Rada", "Council"), "none": ("žiadna", "none"), "territory": ("Územie", "Territory"), "blocks": ("%1$s × %1$s blokov", "%1$s × %1$s blocks"),
    "people": ("Obyvatelia", "Population"), "deposit": ("Vklad", "Deposit"), "your_account": ("Tvoj účet", "Your account"),
    "treasury": ("Pokladnica", "Treasury"), "centre": ("Stred", "Centre"), "founded_day": ("Založený", "Founded"), "day": ("deň %s", "day %s"),
    "chronicle": ("Kronika", "Chronicle"), "older": ("Staršie zápisy", "Older entries"), "newest": ("Späť na najnovšie", "Back to the newest"),
    "rename": ("Premenovať", "Rename"), "amend": ("Zmeniť ústavu", "Amend"), "propose": ("Navrhnúť zmenu", "Propose"), "discard": ("Zahodiť", "Discard"),
    "appoint": ("Vymenovať", "Appoint"), "nominate": ("Navrhnúť do úradu", "Nominate"), "withdraw": ("Stiahnuť", "Withdraw"),
    "force": ("Presadiť", "Force through"), "force_sure": ("Naozaj presadiť?", "Really force it?"), "raise": ("Vyvesiť vlajku", "Raise the flag"),
    "amend_pending": ("O zmene ústavy sa už hlasuje.", "An amendment is awaiting its vote."),
    "appoint_pending": ("O tomto úrade sa už rozhoduje.", "This office is already being decided."),
    "decides": ("Rozhoduje: %s", "Decided by: %s"),
    "vacant": ("neobsadený", "vacant"),
    "vacant.text": ("Úrad je prázdny. Kým sa neobsadí, rozhoduje zaň hlava štátu.", "The office is vacant. Until it is filled, the head of state decides in its place."),
    "office.chancellor": ("Kancelár", "Chancellor"), "office.judge": ("Sudca", "Judge"), "since": ("od dňa %s", "since day %s"),
    "chancellor.text": ("Kancelár vedie vládu a rozhoduje tam, kde to ústava dáva vláde.", "The chancellor decides on behalf of the government."),
    "court.desk": ("Súd zasadá pri štátnom stole, kým nepostavíš sudcovský stolec.", "The court sits at the State Desk until you place a Judge's Bench."),
    "court.at": ("Súd zasadá na mieste %s, %s, %s.", "The court sits at %s, %s, %s."),
    "candidates": ("Uchádzači", "Candidates"), "candidates.new": ("Noví uchádzači: %s", "New candidates: %s"),
    "candidate.a": ("Schopnosť %s %%, poctivosť %s %%", "Skill %s%%, honesty %s%%"),
    "candidate.b": ("Pevná ruka %s %%, trh %s %%", "Firm hand %s%%, market %s%%"),
    "trait.skill": ("Schopnosť", "Skill"), "trait.honesty": ("Poctivosť", "Honesty"), "trait.loyalty": ("Oddanosť", "Loyalty"),
    "trait.order": ("Pevná ruka", "Firm hand"), "trait.market_view": ("Voľný trh", "Free market"),
    "no_council": ("Štát nemá radu. Zriadiš ju v ústave.", "The state has no council. Set one up in the charter."),
    "seats": ("Kreslá: %s, oddaných hlave %s %%", "Seats: %s, loyal to the head %s%%"),
    "renewal": ("Nové zloženie: %s", "New members: %s"),
    "motions": ("Návrhy", "Motions"), "motions.none": ("Zatiaľ žiadny návrh.", "No motions yet."),
    "motions.text": ("Keď navrhneš zmenu ústavy alebo človeka do úradu a ústava to nedáva hlave štátu, rozhodne sa o tom na začiatku ďalšieho dňa. Tu uvidíš odhad, výsledok aj hlavný dôvod.",
                     "When you propose an amendment or an appointment that is not yours to decide, the vote takes place at the start of the next day. The estimate, the result and the main reason appear here."),
    "motion.amend": ("Zmena ústavy", "Amendment"), "motion.chancellor": ("Kancelár: %s", "Chancellor: %s"), "motion.judge": ("Sudca: %s", "Judge: %s"),
    "decided_by": ("Rozhoduje", "Decided by"), "needed": ("Treba súhlas", "Needed"), "estimate": ("odhad súhlasu", "expected support"), "in_favour": ("hlasov za", "in favour"),
    "changes": ("Čo sa zmení", "What changes"), "change": ("%s: %s", "%s: %s"), "changes.more": ("a ďalšie zmeny: %s", "and more changes: %s"),
    "why": ("Za hlasovali najmä pre: %s", "Main reason for: %s"), "why_not": ("Proti hlasovali najmä pre: %s", "Main reason against: %s"),
    "vote_tomorrow": ("Rozhodne sa na začiatku ďalšieho dňa.", "It will be decided at the start of the next day."),
    "status.open": ("Čaká na hlasovanie", "Awaiting the vote"), "status.passed": ("Prijatý", "Passed"), "status.rejected": ("Zamietnutý", "Rejected"),
    "status.forced": ("Presadený mocou", "Forced through"), "status.withdrawn": ("Stiahnutý", "Withdrawn"),
    "status.passed.text": ("Návrh platí.", "The motion is in force."), "status.rejected.text": ("Návrh neprešiel. Môžeš ho upraviť a podať znova.", "The motion failed. You can change it and submit it again."),
    "status.forced.text": ("Zakladateľ návrh presadil proti pravidlám ústavy. V kronike to ostane.", "The founder forced the motion through against the charter. The chronicle remembers."),
    "status.withdrawn.text": ("Návrh bol stiahnutý pred hlasovaním.", "The motion was withdrawn before the vote."),
    "flag.layout": ("Rozloženie", "Layout"), "flag.emblem": ("Znak", "Emblem"),
    "flag.a": ("Prvá", "First"), "flag.b": ("Druhá", "Second"), "flag.c": ("Tretia", "Third"), "flag.mark": ("Znak", "Emblem"),
    "flag.text": ("Vlajka štátu. Meniť ju môže len hlava štátu; na stožiaroch sa zmení sama.", "The flag of the state. Only the head of state may change it; flagpoles update on their own."),
})
put("form.", {
    "absolute_monarchy": ("Absolútna monarchia", "Absolute monarchy"), "constitutional_monarchy": ("Konštitučná monarchia", "Limited monarchy"),
    "presidential_republic": ("Prezidentská republika", "Presidential republic"), "parliamentary_republic": ("Parlamentná republika", "Parliamentary republic"),
    "aristocracy": ("Aristokracia", "Aristocracy"), "plutocracy": ("Plutokracia", "Plutocracy"), "merchant_republic": ("Kupecká republika", "Merchant republic"),
    "meritocracy": ("Meritokracia", "Meritocracy"), "dictatorship": ("Diktatúra", "Dictatorship"), "theocracy": ("Teokracia", "Theocracy"),
    "church_state": ("Cirkevný štát", "Church state"), "necrocracy": ("Nekrokracia", "Necrocracy")})
put("form.short.", {k[len(G + "form."):]: v for k, v in list(T.items()) if k.startswith(G + "form.") and not k.startswith(G + "form.short")} | {
    "absolute_monarchy": ("Absol. monarchia", "Abs. monarchy"), "constitutional_monarchy": ("Konšt. monarchia", "Limited monarchy"),
    "presidential_republic": ("Prezidentská rep.", "Presidential rep."), "parliamentary_republic": ("Parlamentná rep.", "Parliamentary rep."),
    "merchant_republic": ("Kupecká rep.", "Merchant rep.")})
put("form.", {
    "absolute_monarchy.text": ("Panovník rozhoduje o všetkom sám a hneď. Nikto ho nebrzdí, ale ani nekryje.", "The monarch decides everything alone and at once. Nobody slows them down, nobody shares the blame."),
    "constitutional_monarchy.text": ("Panovník reprezentuje, zákony a dane schvaľuje parlament a krajinu riadi vláda.", "The monarch represents, parliament passes laws and taxes, the government runs the country."),
    "presidential_republic.text": ("Silný prezident riadi štát, kongres drží zákony a dane. Ústavu menia občania.", "A strong president runs the state, congress holds laws and taxes. Citizens change the charter."),
    "parliamentary_republic.text": ("Hlavné slovo má parlament. Vláda hospodári a menuje, prezident dohliada.", "Parliament has the main say. The government spends and appoints, the president oversees."),
    "aristocracy.text": ("Vládnu staré rody cez snem. Hlava štátu menuje a jedná s cudzinou.", "Old houses rule through the diet. The head of state appoints and deals with foreigners."),
    "plutocracy.text": ("Rozhodujú najbohatší. Zákony píše zbor boháčov, peniaze drží jeho predseda.", "The richest decide. Their assembly writes the laws, its chair holds the money."),
    "merchant_republic.text": ("Kupci vedú štát ako dobrý obchod. Dóža jedná s cudzinou, senát drží zvyšok.", "Merchants run the state like good business. The doge deals abroad, the senate holds the rest."),
    "meritocracy.text": ("Úrady patria najschopnejším. Riadi vláda odborníkov, radu tvoria učenci.", "Offices belong to the ablest. A government of experts runs the state, scholars sit in council."),
    "dictatorship.text": ("Vodca drží všetku moc silou a nástupcu určí tiež sila. Rada neexistuje.", "The leader holds all power by force, and force will pick the successor. There is no council."),
    "theocracy.text": ("Štát vedie viera. Zákony vykladá najvyšší kňaz, financie spravuje vláda.", "Faith leads the state. The high priest interprets the law, the government handles money."),
    "church_state.text": ("Štátom je sama cirkev. Zákony dáva patriarcha, dane a ústavu stráži konzistórium.", "The church is the state. The patriarch gives laws, the consistory guards taxes and the charter."),
    "necrocracy.text": ("Vládne večný mŕtvy vládca, nástupca sa nehľadá. Bežné výdavky robí vláda.", "An eternal dead ruler reigns and no successor is sought. The government handles daily spending."),
})
put("title.", {"absolute_monarchy": ("Panovník", "Monarch"), "constitutional_monarchy": ("Panovník", "Monarch"), "presidential_republic": ("Prezident", "President"),
    "parliamentary_republic": ("Prezident", "President"), "aristocracy": ("Knieža", "Prince"), "plutocracy": ("Predseda", "Chair"), "merchant_republic": ("Dóža", "Doge"),
    "meritocracy": ("Prvý občan", "First citizen"), "dictatorship": ("Vodca", "Leader"), "theocracy": ("Najvyšší kňaz", "High priest"), "church_state": ("Patriarcha", "Patriarch"), "necrocracy": ("Večný vládca", "Eternal ruler")})
put("assembly.", {"absolute_monarchy": ("Kráľovská rada", "Royal council"), "constitutional_monarchy": ("Parlament", "Parliament"), "presidential_republic": ("Kongres", "Congress"),
    "parliamentary_republic": ("Parlament", "Parliament"), "aristocracy": ("Snem", "Diet"), "plutocracy": ("Zbor boháčov", "Wealth assembly"), "merchant_republic": ("Senát", "Senate"),
    "meritocracy": ("Rada učencov", "Scholars"), "dictatorship": ("Poradný zbor", "Advisory body"), "theocracy": ("Rada kňazov", "Priests"), "church_state": ("Konzistórium", "Consistory"), "necrocracy": ("Rada tieňov", "Shadow council")})
put("power.", {
    "laws": ("Zákony", "Laws"), "taxes": ("Dane", "Taxes"), "budget": ("Rozpočet", "Budget"), "appoint": ("Menovanie", "Appointments"), "treaties": ("Zmluvy", "Treaties"), "amend": ("Zmena ústavy", "Amendments"),
    "laws.text": ("Kto schvaľuje, mení a ruší zákony štátu.", "Who passes, changes and repeals the laws of the state."),
    "taxes.text": ("Kto určuje, aké dane sa platia a koľko.", "Who sets which taxes are paid and how much."),
    "budget.text": ("Kto rozhoduje, na čo pôjdu peniaze z pokladnice.", "Who decides what the treasury is spent on."),
    "appoint.text": ("Kto schvaľuje kancelára a sudcu.", "Who approves the chancellor and the judge."),
    "treaties.text": ("Kto uzatvára zmluvy s inými štátmi.", "Who signs treaties with other states."),
    "amend.text": ("Kto smie zmeniť ústavu. Rada, vláda aj občania potrebujú 60 % hlasov.", "Who may change the charter. Council, government and citizens need 60% of votes."),
})
put("holder.", {
    "head": ("Hlava štátu", "Head of state"), "government": ("Vláda", "Government"), "council": ("Rada", "Council"), "people": ("Občania", "Citizens"),
    "head.text": ("Platí hneď, bez hlasovania.", "Takes effect at once, without a vote."),
    "government.text": ("Rozhodne kancelár podľa svojej povahy. Bez kancelára rozhoduje hlava štátu.", "The chancellor decides by their own character. With no chancellor, the head of state decides."),
    "council.text": ("Hlasuje sa na začiatku ďalšieho dňa. Každý má vlastný názor.", "The vote is at the start of the next day. Each member has their own view."),
    "people.text": ("Ľudové hlasovanie na začiatku ďalšieho dňa. Účasť je vždy 100 %.", "A referendum at the start of the next day. Turnout is always 100%."),
})
put("council.", {"text": ("Rada hlasuje o tom, čo jej ústava dá. Má 1 kreslo na každých 20 obyvateľov, vždy nepárny počet a najviac 149.", "The council votes on what the charter gives it. One seat per 20 people, always an odd number, at most 149."),
    "yes": ("Štát má radu", "The state has a council"), "no": ("Štát je bez rady", "The state has no council")})
put("choice.", {
    "inherit": ("dedičstvo", "inheritance"), "people": ("voľby", "elections"), "council": ("voľba rady", "council vote"), "wealth": ("majetok", "wealth"),
    "merit": ("zásluhy", "merit"), "faith": ("viera", "faith"), "force": ("sila", "force"), "eternal": ("nikdy", "never"),
    "inherit.text": ("Po hlave štátu nastúpi dedič.", "An heir follows the head of state."), "people.text": ("Novú hlavu štátu zvolia občania.", "Citizens elect the next head."),
    "council.text": ("Novú hlavu štátu zvolí rada.", "The council elects the next head."), "wealth.text": ("Nastúpi najbohatší občan.", "The richest citizen takes over."),
    "merit.text": ("Nastúpi najschopnejší človek v úrade.", "The ablest official takes over."), "faith.text": ("Nástupcu určí cirkev.", "The church names the successor."),
    "force.text": ("Nastúpi ten, kto moc udrží.", "Whoever can hold power takes over."), "eternal.text": ("Vládca je večný, nástupca nebude.", "The ruler is eternal; there is no successor."),
})
put("model.", {
    "capitalism": ("Kapitalizmus", "Capitalism"), "mercantilism": ("Merkantilizmus", "Mercantilism"), "mixed": ("Zmiešané", "Mixed"),
    "feudalism": ("Feudalizmus", "Feudalism"), "socialism": ("Socializmus", "Socialism"), "communism": ("Komunizmus", "Communism"),
    "capitalism.text": ("Trh rozhoduje takmer o všetkom. Štát vyberá málo a málo aj dáva.", "The market decides nearly everything. The state takes little and gives little."),
    "mercantilism.text": ("Štát podporuje vlastných obchodníkov a vývoz, dovoz brzdí.", "The state backs its own merchants and exports and holds imports back."),
    "mixed.text": ("Súkromné firmy popri štátnych službách. Zlatá stredná cesta.", "Private firms next to public services. The middle road."),
    "feudalism.text": ("Pôda patrí pánom, ľud im odvádza časť úrody a práce.", "Land belongs to lords; people give them part of their crops and work."),
    "socialism.text": ("Hlavné odvetvia riadi štát, drobné podnikanie ostáva ľuďom.", "The state runs the main industries, small business stays with the people."),
    "communism.text": ("Všetko patrí všetkým a rozdeľuje štát. Trh nerozhoduje.", "Everything belongs to everyone and the state shares it out. The market does not decide."),
})
put("regime.", {
    "sovereign": ("Suverénny", "Sovereign"), "sandbox": ("Podľa pravidiel", "By the rules"),
    "sovereign.text": ("Zakladateľ môže presadiť aj návrh, ktorý neprešiel. Zapíše sa to do kroniky.", "The founder may force through even a rejected motion. The chronicle records it."),
    "sandbox.text": ("Ústava platí aj pre teba. Čo neprejde, to sa nestane.", "The charter binds you too. What does not pass does not happen."),
})
put("reason.", {"loyalty": ("vzťah k hlave štátu", "loyalty to the head"), "power": ("rozdelenie moci", "balance of power"), "regime": ("režim hry", "the play mode"),
    "economy": ("hospodárstvo", "the economy"), "tradition": ("úcta k tradícii", "respect for tradition"), "council": ("osud rady", "fate of the council"),
    "skill": ("schopnosti človeka", "the person's skill"), "honesty": ("poctivosť človeka", "the person's honesty"), "view": ("názory človeka", "the person's views")})
put("record.", {
    "founded": ("Vznikol štát %s. Zakladateľom je %s.", "The state of %s was founded by %s."), "judge": ("Nová tvár súdu: %s.", "New face of the court: %s."),
    "chancellor": ("Nová tvár vlády: %s.", "New face of the government: %s."), "flag": ("Štát má novú vlajku.", "The state has a new flag."),
    "court": ("Súd dostal vlastné sídlo.", "The court has a seat of its own."), "council": ("Zasadla nová rada, kresiel: %s.", "A new council convened, seats: %s."),
    "rejected": ("Návrh neprešiel, za bolo %s %%.", "A motion failed with %s%% in favour."),
    "motion.amend": ("Podaný návrh na zmenu ústavy.", "An amendment was proposed."), "motion.chancellor": ("Návrh na kancelára: %s.", "Nominated as chancellor: %s."), "motion.judge": ("Návrh na sudcu: %s.", "Nominated as judge: %s."),
    "amended.head": ("Hlava štátu zmenila ústavu, platí %s. verzia.", "The head of state amended the charter, version %s."),
    "amended.government": ("Vláda schválila %s. verziu ústavy.", "The government approved charter version %s."),
    "amended.council": ("Rada schválila %s. verziu ústavy.", "The council approved charter version %s."),
    "amended.people": ("Občania schválili %s. verziu ústavy.", "Citizens approved charter version %s."),
    "amended.forced": ("Zakladateľ mocou presadil %s. verziu ústavy.", "The founder forced through charter version %s."),
})
put("refusal.", {"name": ("Napíš názov, aspoň 2 znaky.", "Enter a name of 2 or more letters."), "name_taken": ("Taký štát už existuje.", "That name is taken."), "has_state": ("Svoj štát už máš.", "You already have a state."),
    "overlap": ("Územie zasahuje do iného štátu.", "The land overlaps another state."), "money": ("Na účte nemáš dosť peňazí.", "Not enough money in your account."),
    "not_head": ("Smie to len hlava štátu.", "Only the head of state may do this."), "not_found": ("To už neplatí.", "This is no longer available."), "same": ("Nič sa nezmenilo.", "Nothing has changed."),
    "pending": ("O tom sa už rozhoduje.", "This is already being decided."), "not_sovereign": ("Režim hry to nedovoľuje.", "The play mode forbids it.")})
put("done.", {"founded": ("Štát vznikol.", "The state is founded."), "proposed": ("Návrh čaká na hlasovanie.", "The motion awaits the vote."), "rename": ("Štát má nový názov.", "The state has a new name."),
    "flag": ("Vlajka je vyvesená.", "The flag is raised."), "amend": ("Nová ústava platí.", "The new charter is in force."), "chancellor": ("Kancelár je v úrade.", "The chancellor is in office."),
    "judge": ("Sudca je v úrade.", "The judge is in office."), "withdraw": ("Návrh je stiahnutý.", "The motion is withdrawn."), "force": ("Návrh je presadený.", "The motion is forced through.")})
put("configuration.", {"title": ("REALMS Governance", "REALMS Governance")})

# Noviny a nástenka sú v Economy, preto sú tam aj ich texty.
E = {
    "board.news.state_founded": ("Vznikol nový štát: %s.", "A new state is born: %s."), "board.news.state_constitution": ("%s má novú ústavu.", "%s has a new constitution."),
    "news.state_founded.title": ("Vznikol nový štát", "A new state is born"), "news.state_founded.sub": ("%s má ústavu aj vlajku", "%s has a charter and a flag"),
    "news.state_founded.body": ("Štát %s dnes prijal prvú ústavu. Pokladnica dostala prvý vklad a súd prvého sudcu.", "The state of %s adopted its first charter today. The treasury received its first deposit and the court its first judge."),
    "news.state_founded.why": ("Prečo: niekto sa rozhodol vládnuť.", "Why: somebody decided to rule."),
    "news.state_constitution.title": ("Nová ústava", "A new constitution"), "news.state_constitution.sub": ("%s mení pravidlá", "%s changes the rules"),
    "news.state_constitution.body": ("V štáte %s odo dneška platí nová ústava.", "A new constitution is in force in %s from today."),
    "news.state_constitution.why": ("Prečo: moc sa rozdeľuje nanovo.", "Why: power is being divided anew."),
}
for i, lang in enumerate(("sk_sk", "en_us")):
    p = ROOT / f"governance/src/main/resources/assets/realms_governance/lang/{lang}.json"; p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps({k: v[i] for k, v in T.items()}, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    p = ROOT / f"economy/src/main/resources/assets/realms_economy/lang/{lang}.json"; s = p.read_text(encoding="utf-8"); old = json.loads(s)
    add = {f"realms_economy.{k}": v[i] for k, v in E.items() if f"realms_economy.{k}" not in old}
    if add:
        body = ",\n".join(f"  {json.dumps(k)}: {json.dumps(v, ensure_ascii=False)}" for k, v in add.items())
        p.write_text(s.rstrip()[:-1].rstrip() + ",\n" + body + "\n}\n", encoding="utf-8"); json.loads(p.read_text(encoding="utf-8"))
print(len(T), "textov")
