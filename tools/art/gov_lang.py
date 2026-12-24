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
    "block.realms_governance.ballot_box": ("Volebná urna", "Ballot Box"),
    "block.realms_governance.state_flag": ("Štátna vlajka", "State Flag"),
    "block.realms_governance.treasury": ("Štátna pokladnica", "State Treasury"),
    "item.realms_governance.state_seal": ("Štátna pečať", "State Seal"),
    "container.realms_governance.desk": ("Štátny stôl", "State Desk"),
    "container.realms_governance.court": ("Sudcovský stolec", "Judge's Bench"),
    "container.realms_governance.charter": ("Stojan s ústavou", "Constitution Stand"),
    "container.realms_governance.ballot": ("Politika", "Politics"),
    "container.realms_governance.treasury": ("Financie štátu", "State Finances"),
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
    "coalition.appoints": ("Kancelárom je predseda najsilnejšej vládnej strany. Vládu zostavuje parlament po voľbách; padne, keď jej rada vysloví nedôveru.", "The chancellor is the leader of the strongest governing party. Parliament forms the government after elections; it falls when the council votes no confidence."),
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
    "motion.law": ("Zákon: %s", "Law: %s"), "motion.confidence": ("Nedôvera vláde", "No confidence"), "proposed_by": ("Navrhuje", "Proposed by"),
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
    "laws.text": ("Kto schvaľuje a mení zákony štátu.", "Who passes, changes and repeals the laws of the state."),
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
    "law": ("vzťah k slobode a poriadku", "views on freedom and order"), "mood": ("nálada v štáte", "the public mood"), "government": ("vzťah k vláde", "stance on the government"), "party": ("línia strany", "the party line"),
    "skill": ("schopnosti človeka", "the person's skill"), "honesty": ("poctivosť človeka", "the person's honesty"), "view": ("názory človeka", "the person's views")})
put("record.", {
    "law": ("Nové znenie. %s: %s.", "New wording. %s: %s."), "second_round": ("Nerozhodlo sa, zajtra je druhé kolo.", "No decision; a second round follows tomorrow."),
    "election": ("Voľby vyhráva %s, %s %% hlasov.", "%s wins the election with %s%% of votes."), "head": ("Novou hlavou štátu je %s, %s %% hlasov.", "The new head of state is %s, %s%% of votes."),
    "head_stays": ("Hlavou štátu ostáva %s, %s %% hlasov.", "%s remains head of state, %s%% of votes."), "government": ("Vládu vedie %s, %s.", "%s leads the government, %s."),
    "fallen": ("Vláda padla. Viedol ju: %s.", "The government fell. Its leader was %s."), "early": ("Vypísané predčasné voľby.", "Early elections were called."),
    "citizen": ("Občianstvo získava %s.", "%s became a citizen."), "party": ("Vznikla strana %s, vedie ju %s.", "The party %s was founded, led by %s."),
    "party_leader": ("Strana %s má nové vedenie: %s.", "The party %s has a new leader: %s."), "coalition_in": ("Do vlády vstúpila strana %s.", "%s joined the government."),
    "coalition_out": ("Z vlády odišla strana %s.", "%s left the government."), "motion.law": ("Podaný návrh zákona: %s.", "A law was proposed by %s."), "motion.confidence": ("Návrh na nedôveru vláde: %s.", "No confidence motion by %s."),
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
put("refusal.", {"not_citizen": ("Smie to len občan.", "Only citizens may do this."), "too_soon": ("Ešte tu nežiješ dosť dlho.", "You have not lived here long enough."),
    "law_forbids": ("Zákon to nedovoľuje.", "The law forbids it."), "cap": ("Prekročíš strop kampane.", "This exceeds the campaign cap."), "full": ("Viac strán sa už nezmestí.", "There is no room for more parties."),
    "unwilling": ("Strana do vlády nechce.", "The party refuses to join."), "campaign_on": ("Počas kampane sa program nemení.", "The programme is fixed during a campaign."),
    "no_election": ("O tomto sa tu nevolí.", "There is no such election here."), "coalition": ("Kancelára určuje koalícia.", "The coalition picks the chancellor."),"name": ("Napíš názov, aspoň 2 znaky.", "Enter a name of 2 or more letters."), "name_taken": ("Taký štát už existuje.", "That name is taken."), "has_state": ("Svoj štát už máš.", "You already have a state."),
    "overlap": ("Územie zasahuje do iného štátu.", "The land overlaps another state."), "money": ("Na účte nemáš dosť peňazí.", "Not enough money in your account."),
    "not_head": ("Smie to len hlava štátu.", "Only the head of state may do this."), "not_found": ("To už neplatí.", "This is no longer available."), "same": ("Nič sa nezmenilo.", "Nothing has changed."),
    "pending": ("O tom sa už rozhoduje.", "This is already being decided."), "not_sovereign": ("Režim hry to nedovoľuje.", "The play mode forbids it.")})
put("done.", {"citizen": ("Si občan štátu.", "You are a citizen."), "party": ("Strana vznikla.", "The party is founded."), "join": ("Si v strane.", "You joined the party."), "leave": ("Nie si už v strane.", "You left the party."),
    "program": ("Program je zmenený.", "The programme is changed."), "campaign": ("Kampaň je zaplatená.", "The campaign is paid."), "vote": ("Tvoj hlas je zapísaný.", "Your vote is recorded."), "vote_head": ("Tvoj hlas je zapísaný.", "Your vote is recorded."),
    "law": ("Zákon platí.", "The law is in force."), "line": ("Rozhodnutie je zapísané.", "The decision is recorded."), "confidence": ("O dôvere sa bude hlasovať.", "A confidence vote will follow."),
    "coalition": ("Vládna koalícia sa zmenila.", "The coalition has changed."), "call": ("Voľby budú o týždeň.", "Elections are in a week."), "switch": ("Hotovo.", "Done."),"founded": ("Štát vznikol.", "The state is founded."), "proposed": ("Návrh čaká na hlasovanie.", "The motion awaits the vote."), "rename": ("Štát má nový názov.", "The state has a new name."),
    "flag": ("Vlajka je vyvesená.", "The flag is raised."), "amend": ("Nová ústava platí.", "The new charter is in force."), "chancellor": ("Kancelár je v úrade.", "The chancellor is in office."),
    "judge": ("Sudca je v úrade.", "The judge is in office."), "withdraw": ("Návrh je stiahnutý.", "The motion is withdrawn."), "force": ("Návrh je presadený.", "The motion is forced through.")})
put("", {
    "to_politics": ("Politika", "Politics"), "to_state": ("Štát", "State"), "to_finance": ("Financie", "Finance"), "sure": ("Naozaj?", "Really?"),
    "articles.politics": ("Ďalej: systém, voľby a občania", "Next: system, elections, citizens"), "articles.power": ("Späť: rozdelenie moci", "Back: who holds power"),
    "seating": ("Zloženie rady", "Council seats"), "suffrage": ("Kto volí", "Who votes"), "wait": ("Občianstvo po", "Citizenship after"), "age": ("Vek voliča", "Voting age"), "years": ("%s rokov", "%s years"),
    "term": ("Voľby každých", "Elections every"), "threshold": ("Hranica do rady", "Entry threshold"), "initiative": ("Návrhy NPC", "NPC motions"), "initiative.on": ("povolené", "allowed"), "initiative.off": ("vypnuté", "off"),
    "initiative.text": ("Povolené: NPC strany raz za týždeň samy navrhnú zákon a pri zlej nálade aj nedôveru vláde. Vypnuté: navrhujú len hráči.", "Allowed: once a week NPC parties propose a law, and in bad times a no confidence vote. Off: only players propose."),
    "wait.text": ("Koľko dní musí hráč aj prisťahovaný obyvateľ žiť v štáte, kým sa stane občanom a smie voliť.", "How many days a player or newcomer must live in the state before becoming a citizen with a vote."),
    "age.text": ("Čím vyšší vek, tým menej voličov. Hráč sa vždy ráta ako dospelý.", "The higher the age, the fewer voters. Players always count as adults."),
    "term.text": ("Dĺžka volebného obdobia. Po ňom sa obnoví rada a v režime podľa pravidiel aj hlava štátu.", "The length of a term. After it the council is renewed and, when playing by the rules, so is the head of state."),
    "threshold.text": ("Strana s menším podielom hlasov nedostane kreslo. Vyššia hranica znamená menej strán a stabilnejšiu vládu.", "A party with a smaller share gets no seat. A higher threshold means fewer parties and steadier governments."),
    "next_election": ("Najbližšie voľby: %s", "Next election: %s"), "vote.yes": ("Za", "For"), "vote.no": ("Proti", "Against"), "waits_for": ("Čaká na rozhodnutie: %s. Bez odpovede návrh po týždni padá.", "Awaiting: %s. Without an answer the motion lapses in a week."),
    "party": ("Strana", "Party"), "party.none": ("bez strany", "no party"), "party.new": ("Založiť vlastnú stranu", "Found your own party"), "party.new.text": ("Vyber farbu a program.", "Pick a colour and a programme."),
    "party.name_hint": ("Názov strany", "Party name"), "party.found": ("Založiť stranu", "Found the party"), "party.join": ("Vstúpiť do strany", "Join the party"), "party.leave": ("Odísť", "Leave"), "party.program": ("Zmeniť program", "Set programme"),
    "party.leader": ("Predseda", "Leader"), "party.players": ("Hráči v strane", "Player members"), "seats.short": ("Kreslá v rade", "Council seats"), "program": ("Program", "Programme"),
    "parties.none": ("V štáte sa nevolí, preto tu nie sú strany. Vzniknú, keď ústava zavedie voľby.", "There are no elections here, so there are no parties. They appear once the charter introduces elections."),
    "parties.text": ("Strany súperia o kreslá v rade. Voliči vyberajú tú, ktorá má k ich názorom najbližšie, a pozerajú aj na kampaň, predsedu a na to, ako sa im žije.", "Parties compete for council seats. Voters pick the one closest to their views and also weigh the campaign, the leader and how life is going."),
    "map.order": ("Pevná ruka", "Firm hand"), "map.market": ("Voľný trh", "Free market"), "map.edit": ("Vyber kliknutím na mapu.", "Click the map to choose."), "map.text": ("Ostatné body sú súperi.", "Other dots are rivals."),
    "elections.none": ("V tomto štáte sa nevolí.", "There are no elections in this state."), "elections.text": ("Voľby zavedieš v ústave: rada zložená z volieb, alebo voľba hlavy štátu občanmi.", "Introduce elections in the charter: an elected council, or a head of state elected by citizens."),
    "elections.next": ("Najbližšie voľby", "Next election"), "elections.voters": ("Voliči", "Voters"), "elections.council": ("Rada", "Council"), "elections.head": ("Hlava štátu", "Head of state"), "poll": ("Prieskum", "Poll"),
    "election.call": ("Vypísať predčasné voľby", "Call early elections"),
    "vote.cast": ("Dať svoj hlas", "Cast your vote"), "vote.text": ("Hlas môžeš meniť až do volieb.", "You can change your vote until election day."), "vote.yours": ("Toto je tvoj hlas.", "This is your vote."),
    "vote.default": ("Je to tvoja strana. Dostane tvoj hlas, aj keď nič neurobíš.", "This is your party. It gets your vote even if you do nothing."), "vote.not_citizen": ("Voliť smú len občania. Občianstvo nájdeš v záložke Občania.", "Only citizens vote. See the Citizens tab."),
    "vote.by_council": ("Hlavu štátu volí rada, nie občania.", "The council elects the head of state, not the citizens."), "independent": ("Kandiduje bez strany.", "Runs without a party."),
    "campaign.strength": ("Kampaň", "Campaign"), "campaign.amount": ("Prispieť na kampaň", "Pay for the campaign"), "campaign.pay": ("Zaplatiť", "Pay"), "campaign.text": ("Platíš zo svojho účtu ľuďom v meste.", "Paid from your account to people in the city."), "campaign.cap": ("Zákon ešte dovolí minúť %s.", "The law still allows %s."),
    "results": ("Voľby do rady", "Council election"), "results.head": ("Voľba hlavy štátu", "Election of the head"), "results.show": ("Výsledky volieb", "Election results"), "results.none": ("Ešte sa nevolilo.", "No election has been held yet."),
    "results.first": ("prvé kolo", "first round"), "results.second": ("druhé kolo", "second round"), "results.votes": ("Hlasy", "Votes"), "results.share": ("Hlasy", "Votes"), "results.seats": ("Kreslá", "Seats"), "results.open": ("Nerozhodlo sa, volí sa znova ďalší deň.", "Undecided, voting repeats the next day."), "results.older": ("Staršie výsledky", "Older results"),
    "government": ("Vláda", "Government"), "government.none": ("Rada tu nevzniká z volieb, preto nie je ani koalícia. Vládu vedie kancelár, ktorého nájdeš v správe štátu.", "The council is not elected here, so there is no coalition. The chancellor leads the government; see the state administration."),
    "government.majority": ("Vládna koalícia", "Governing coalition"), "government.share": ("%s %% kresiel", "%s%% of seats"), "government.text": ("Najsilnejšia strana vládne s najbližšími stranami.", "The strongest party governs with its closest allies."),
    "government.head": ("Vládu tu menuje hlava štátu, strany v rade rozhodujú o zákonoch.", "The head of state appoints the government here; council parties decide on laws."),
    "coalition": ("Vládne strany", "Governing parties"), "coalition.role": ("Postavenie", "Role"), "coalition.in": ("vo vláde", "in government"), "coalition.out": ("opozícia", "opposition"), "coalition.will": ("Ochota vládnuť spolu", "Will to govern together"),
    "coalition.invite": ("Prizvať do vlády", "Invite to government"), "coalition.end": ("Ukončiť spojenectvo", "End the alliance"), "confidence": ("Navrhnúť nedôveru", "Propose no confidence"), "confidence.open": ("O dôvere vláde sa hlasuje na začiatku ďalšieho dňa.", "The confidence vote is at the start of the next day."),
    "law.enact": ("Zmeniť zákon", "Change the law"), "law.propose": ("Navrhnúť zákon", "Propose the law"), "law.voting": ("hlasuje sa", "voting"), "law.open": ("Hlasuje sa o znení: %s. Odhad súhlasu %s %%.", "Voting on: %s. Expected support %s%%."),
    "mood": ("Verejná mienka", "Public mood"), "mood.why": ("Čo ju ovplyvňuje", "What drives it"), "mood.none": ("Nálada sa počíta od ďalšieho dňa.", "The mood is counted from the next day."),
    "mood.supply": ("Zásobovanie domácností", "Household supplies"), "mood.jobs": ("Práca", "Jobs"), "mood.laws": ("Zákony", "Laws"), "mood.government": ("Program vlády", "Government programme"), "mood.power": ("Rozdelenie moci", "Balance of power"), "mood.distrust": ("Presadené silou", "Forced decisions"),
    "citizenship": ("Občianstvo", "Citizenship"), "citizen.you": ("Ty", "You"), "citizen.status": ("Občan", "Citizen"), "citizen.since": ("od dňa %s", "since day %s"), "citizen.become": ("Stať sa občanom", "Become a citizen"),
    "citizen.left": ("Do občianstva ostáva", "Left until citizenship"), "citizen.text": ("Smieš voliť, vstúpiť do strany alebo založiť vlastnú.", "You may vote, join a party or found your own."),
    "citizen.wait": ("Deň sa ráta, keď si na jeho začiatku na území štátu.", "A day counts when you are on the state's land as it begins."),
})
put("tab.", {"parties": ("Strany", "Parties"), "elections": ("Voľby", "Votes"), "government": ("Vláda", "Cabinet"), "laws": ("Zákony", "Laws"), "citizens": ("Občania", "People")})
put("notice.", {"election": ("Voľby v štáte %s vyhráva %s.", "Election in %s won by %s."), "head": ("Hlava štátu %s po voľbách: %s.", "Head of state of %s after the election: %s."), "government": ("Vládu štátu %s vedie %s.", "The government of %s is led by %s."),
    "crisis": ("Vláda štátu %s padla. Viedol ju: %s.", "The government of %s fell. Its leader was %s."), "campaign": ("V štáte %s sa začala kampaň, voľby sú o týždeň.%s", "The campaign has begun in %s; elections are in a week.%s")})
put("seating.", {
    "election": ("voľby", "elections"), "head": ("určí hlava", "head's choice"), "birth": ("staré rody", "old houses"), "wealth": ("bohatstvo", "wealth"), "merit": ("schopnosti", "merit"), "faith": ("viera", "faith"),
    "election.text": ("Kreslá sa delia medzi strany podľa hlasov. Z väčšiny vzíde vláda.", "Seats are shared among parties by votes. The majority forms the government."), "head.text": ("Radcov si vyberá hlava štátu, preto sú jej oddaní.", "The head of state picks the members, so they are loyal."),
    "birth.text": ("V rade sedia staré rody. Majú radi poriadok a tradíciu.", "Old houses hold the seats. They like order and tradition."), "wealth.text": ("V rade sedia najbohatší. Chránia trh.", "The richest hold the seats. They protect the market."),
    "merit.text": ("V rade sedia najschopnejší.", "The ablest hold the seats."), "faith.text": ("V rade sedí duchovenstvo. Je poctivejšie a prísnejšie.", "The clergy hold the seats. They are more honest and stricter.")})
put("suffrage.", {
    "all": ("všetci občania", "all citizens"), "owners": ("majetní", "property owners"), "wealthy": ("najbohatší", "the richest"), "learned": ("vzdelaní", "the educated"),
    "all.text": ("Hlas má každý dospelý občan.", "Every adult citizen has a vote."), "owners.text": ("Volí polovica občanov s väčším majetkom. Prídu si na svoje strany blízke trhu.", "The better-off half of citizens votes. This helps parties close to the market."),
    "wealthy.text": ("Volí len najbohatších 10 % občanov.", "Only the richest 10% of citizens vote."), "learned.text": ("Volí najvzdelanejších 30 % občanov.", "The most educated 30% of citizens vote.")})
put("law.", {
    "press": ("Tlač", "Press"), "press.text": ("Čo smú písať noviny o štáte.", "What newspapers may write about the state."), "press.0": ("slobodná", "free"), "press.1": ("pod dohľadom", "supervised"), "press.2": ("cenzúra", "censorship"),
    "press.0.text": ("Noviny píšu o všetkom, aj o páde vlády.", "Newspapers report everything, even the fall of a government."), "press.1.text": ("Noviny píšu o všetkom, ale úrady ich sledujú. Ľuďom s láskou k slobode to prekáža.", "Newspapers report everything but officials watch them. Freedom lovers mind."),
    "press.2.text": ("O pádoch vlády a výhrach opozície sa nepíše, kampaň opozície má polovičnú silu.", "Falls of governments and opposition wins go unreported; opposition campaigns have half the strength."),
    "parties": ("Politické strany", "Political parties"), "parties.text": ("Kto smie založiť stranu a kandidovať.", "Who may found a party and run."), "parties.0": ("slobodné", "free"), "parties.1": ("žiadne nové", "no new ones"), "parties.2": ("jediná strana", "single party"),
    "parties.0.text": ("Stranu smie založiť každý občan.", "Any citizen may found a party."), "parties.1.text": ("Kandidujú len strany, ktoré už existujú.", "Only existing parties may run."), "parties.2.text": ("Vo voľbách je len strana hlavy štátu alebo najsilnejšia vládna strana.", "Only the head's party or the strongest governing party is on the ballot."),
    "campaign": ("Volebná kampaň", "Election campaign"), "campaign.text": ("Koľko smie strana minúť pred voľbami.", "How much a party may spend before elections."), "campaign.0": ("bez limitu", "no limit"), "campaign.1": ("strop 500 €", "cap of €500"), "campaign.2": ("zakázaná", "banned"),
    "campaign.0.text": ("Kto má peniaze, má väčší hlas.", "Money speaks louder."), "campaign.1.text": ("Hráči smú za jednu stranu zaplatiť najviac 500 € na jedny voľby.", "Players may spend at most €500 per party per election."), "campaign.2.text": ("Nikto neagituje, rozhodujú programy a nálada.", "Nobody campaigns; programmes and the mood decide."),
    "petition": ("Právo navrhovať", "Right to propose"), "petition.text": ("Kto okrem hlavy štátu a kancelára smie podať návrh zákona alebo ústavy.", "Who may propose laws or amendments besides the head and the chancellor."), "petition.0": ("každý občan", "any citizen"), "petition.1": ("predsedovia strán", "party leaders"), "petition.2": ("nikto ďalší", "nobody else"),
    "petition.0.text": ("Návrh môže podať každý hráč, ktorý je občanom.", "Any player who is a citizen may propose."), "petition.1.text": ("Návrh môže podať len predseda strany.", "Only party leaders may propose."), "petition.2.text": ("Zákony navrhuje len moc.", "Only those in power propose laws."),
    "early": ("Predčasné voľby", "Early elections"), "early.text": ("Kedy sa volí skôr ako na konci obdobia.", "When voting happens before the term ends."), "early.0": ("po páde vlády", "when government falls"), "early.1": ("aj pri zlej nálade", "also in bad times"), "early.2": ("nikdy", "never"),
    "early.0.text": ("Keď vláda padne alebo ich vypíše hlava štátu, volí sa o týždeň.", "When the government falls or the head calls them, voting is in a week."), "early.1.text": ("Voľby vyvolá aj týždeň s verejnou mienkou pod 25 %.", "A week of public mood below 25% also triggers elections."), "early.2.text": ("Po páde vlády skúsi zostaviť novú iná strana.", "After a fall another party tries to form a government."),
    "ballot": ("Hlasovanie", "Voting"), "ballot.text": ("Či je vidno, kto koho volí.", "Whether votes can be seen."), "ballot.0": ("tajné", "secret"), "ballot.1": ("verejné", "public"),
    "ballot.0.text": ("Každý volí podľa seba.", "Everyone votes freely."), "ballot.1.text": ("Ľudia sa boja ukázať nesúhlas, preto vládne strany získajú viac hlasov.", "People fear to show dissent, so governing parties gain votes."),
})
# ---------------------------------------------------------------- G3: financie, súd, Political Imperator
put("tab.", {"treasury": ("Príjmy", "Income"), "taxes": ("Dane", "Taxes"), "budget": ("Rozpočet", "Budget"), "court": ("Súd", "Court"), "imperator": ("Imperátor", "Imperator")})
put("tax.", {
    "income": ("Daň z príjmu", "Income tax"), "profit": ("Daň zo zisku", "Profit tax"), "sales": ("Daň z predaja", "Sales tax"), "land": ("Daň z pozemkov", "Land tax"),
    "income.text": ("Strhne sa každý deň zo mzdy, podielov na zisku a úrokov. Platia ju obyvatelia aj hráči.", "Taken daily from wages, dividends and interest. Paid by residents and players."),
    "profit.text": ("Firmy ju platia raz za 7 dní zo zisku. Kto je v strate, neplatí nič.", "Companies pay it every 7 days from profit. Those at a loss pay nothing."),
    "sales.text": ("Firmy ju pridajú k cenám, takže ju zaplatí každý, kto nakupuje.", "Companies add it to prices, so every shopper pays it."),
    "land.text": ("Raz za 7 dní z hodnoty domov a podnikov. Chudobní ju neplatia, bohatí najviac.", "Every 7 days from the value of homes and businesses. The poor are exempt, the rich pay most."),
    "valid": ("platí dnes", "in force"), "change": ("namiesto %s %%", "instead of %s%%"), "effect": ("Čo to spraví", "What it does"), "mood": ("Dane v nálade ľudí", "Taxes in the mood"), "hidden": ("Zatajená daň", "Hidden tax"),
    "brought": ("Vynieslo za 7 dní", "Raised in 7 days"), "rules": ("Pravidlá daní", "Tax rules"), "enact": ("Zmeniť daň", "Change the tax"), "propose": ("Navrhnúť daň", "Propose the tax"), "today": ("Dnešná sadzba", "Current rate")})
put("spend.", {
    "welfare": ("Sociálne dávky", "Welfare"), "services": ("Školy a lekári", "Schools, doctors"), "works": ("Stavby a cesty", "Public works"), "support": ("Pomoc firmám", "Aid to firms"), "order": ("Stráže a úrady", "Guards, offices"),
    "welfare.text": ("Peniaze dostanú najchudobnejšie domácnosti a hneď ich minú na jedlo.", "The poorest households get the money and spend it on food at once."),
    "services.text": ("Platy učiteľov a lekárov. Ľudí poteší zo všetkého najviac.", "Wages of teachers and doctors. Pleases people the most."),
    "works.text": ("Zákazky pre remeselné firmy, teda aj práca pre ich ľudí.", "Contracts for craft companies, and so jobs for their people."),
    "support.text": ("Peniaze pre tri najslabšie firmy v meste, aby neskrachovali.", "Money for the three weakest companies so they do not go under."),
    "order.text": ("Stráže a výber daní. Čím viac dostanú, tým menej daní sa zatají a tým viac podvodov skončí na súde.", "Guards and tax collectors. The more they get, the less tax is hidden and the more frauds end in court.")})
put("budget.", {"rest": ("Ostane v pokladnici", "Kept in the treasury"), "over": ("Rozdal si navyše", "Over the limit"), "income": ("Priemerný denný príjem", "Average daily income"), "share": ("Z toho každý deň", "Of that every day"),
    "mood": ("Služby v nálade ľudí", "Services in the mood"), "enact": ("Zmeniť rozpočet", "Change the budget"), "propose": ("Navrhnúť rozpočet", "Propose the budget")})
put("treasury.", {"in": ("Príjem za 7 dní", "Income in 7 days"), "out": ("Výdavky za 7 dní", "Spending in 7 days"), "other": ("Pokuty a poplatky", "Fines and fees"), "chart": ("Príjem a výdavky, 28 dní", "Income and spending, 28 days"),
    "evasion": ("Zatajené dane", "Hidden taxes"), "hoard": ("Peniaze mesta v pokladnici", "City money held here"), "debt": ("Tvoj dlh", "Your debt"), "give": ("Vložiť", "Deposit"),
    "warning": ("V pokladnici leží priveľa peňazí. Mestu chýbajú, preto ľudia menej nakupujú a firmy krachujú. Pridaj do rozpočtu.", "Too much money lies in the treasury. The city lacks it, so people buy less and companies fail. Raise the budget."),
    "text": ("Čo rozpočet nerozdelí, ostane tu. Do pokladnice môže prispieť každý.", "Whatever the budget does not spend stays here. Anyone may contribute."),
    "no_city": ("Dane mesta vyberá najstarší štát. Tento štát žije z vkladov.", "The oldest state collects the city's taxes. This state lives on deposits.")})
put("", {"money.open": ("Hlasuje sa. %s. Odhad súhlasu %s %%.", "Voting now. %s. Expected support %s%%."), "grant": ("Jednorazovo na tento účel", "One-off payment for this"), "grant.send": ("Poslať", "Send"),
    "motion.tax": ("%s: %s %%", "%s: %s%%"), "motion.budget": ("Nový rozpočet", "New budget"), "mood.taxes": ("Dane", "Taxes"), "mood.services": ("Služby štátu", "Public services"),
    "reason.taxes": ("vzťah k daniam", "views on taxes"), "reason.budget": ("na čo idú peniaze", "where the money goes"),
    "pardon": ("Udeliť milosť", "Grant a pardon"), "who.debt": ("dlh %s", "owes %s"), "who.banned": ("zákaz", "banned"),
    "court.text": ("Hráč môže žiadať späť peniaze, ktoré inému zaplatil. Dôkazom je účtovná kniha. O tri dni rozhodne sudca podľa dôkazov, svojich schopností a poctivosti.", "A player may claim back money paid to another. The ledger is the evidence. After three days the judge decides by evidence, skill and honesty.")})
put("suits.", {"none": ("Súd zatiaľ nič nerieši.", "The court has no cases yet.")})
put("suit.", {
    "refund": ("Vrátenie peňazí", "Refund"), "tax": ("Zatajené dane", "Hidden taxes"), "firms": ("Spor dvoch firiem", "Company dispute"), "upheld": ("vyhovené", "upheld"), "dismissed": ("zamietnuté", "dismissed"),
    "new": ("Podať žalobu", "File a suit"), "file": ("Podať, poplatok %s", "File, fee %s"), "plaintiff": ("Žaluje", "Plaintiff"), "defendant": ("Žalovaný", "Defendant"), "claim": ("Žiada", "Claim"), "evidence": ("Dôkazy", "Evidence"),
    "answer": ("Odpoveď", "Answer"), "answer.firm": ("rozhodne súd", "up to the court"), "answer.none": ("mlčí", "silent"), "answer.yes": ("uznáva", "admits"), "answer.no": ("popiera", "denies"),
    "admit": ("Uznať", "Admit"), "deny": ("Poprieť", "Deny"), "you": ("Žaloba smeruje na teba. Kto poprie, čo účtovná kniha jasne ukazuje, zaplatí aj pokutu.", "You are being sued. Denying what the ledger clearly shows costs an extra fine."),
    "open": ("Sudca váži dôkazy a odpoveď žalovaného.", "The judge weighs the evidence and the defendant's answer."), "awarded": ("Priznané", "Awarded"), "fine": ("Pokuta pre štát", "Fine to the state"),
    "nobody": ("Štát zatiaľ nepozná iného hráča. Žalovať sa dá ten, kto býva na jeho území.", "The state knows no other player yet. Only players who live on its land can be sued."),
    "against": ("Koho", "Whom"), "more": ("Ďalší ľudia", "More people"), "amount": ("Koľko žiadaš späť", "Amount to return"), "rules": ("Pomôže ti, čo si mu za 28 dní zaplatil.", "What you paid them in 28 days counts.")})
put("verdict.", {"evidence": ("Rozhodli dôkazy.", "The evidence decided."), "admitted": ("Žalovaný sa priznal.", "The defendant admitted it."), "bias": ("Dôkazy hovorili inak. Sudca nadŕžal bohatšiemu.", "The evidence said otherwise. The judge favoured the richer side."),
    "mistake": ("Dôkazy hovorili inak. Sudca sa zmýlil.", "The evidence said otherwise. The judge made a mistake.")})
put("imperator.", {
    "off": ("Vypnuté. Hráš podľa pravidiel štátu.", "Off. You play by the rules of the state."),
    "text": ("Vedomé podvádzanie pre zakladateľa, oddelené od bežnej politiky. Zapneš udržanie pri moci, okamžité návrhy, víťaza volieb, náladu ľudí aj peniaze z ničoho. Každé použitie ostane navždy v kronike.",
             "Deliberate cheating for the founder, kept apart from ordinary politics: staying in power, instant motions, picking the election winner, the public mood and money from nothing. Every use stays in the chronicle forever."),
    "enable": ("Zapnúť Imperátora", "Enable Imperator"), "disable": ("Vypnúť Imperátora", "Disable Imperator"), "guard": ("Ostanem hlavou štátu", "I stay head of state"), "instant": ("Moje návrhy platia hneď", "My motions pass at once"),
    "winner": ("Voľby vyhrá", "Election winner"), "mood": ("Nastaviť náladu", "Set the mood"), "mood.set": ("Nastaviť na %s", "Set to %s"), "money": ("Peniaze z ničoho", "Money from nothing"), "mint": ("Do pokladnice", "To treasury"),
    "chronicle": ("Každý zásah uvidia ostatní v kronike štátu.", "Others see every use in the chronicle of the state.")})
put("law.", {
    "scale": ("Typ dane z príjmu", "Income tax type"), "scale.text": ("Či všetci platia rovnaké percento.", "Whether everyone pays the same share."), "scale.0": ("rovnaká", "flat"), "scale.1": ("progresívna", "progressive"),
    "scale.0.text": ("Chudobný aj bohatý platí rovnaké percento.", "Rich and poor pay the same percentage."), "scale.1.text": ("Chudobní platia polovicu sadzby, bohatí o polovicu viac.", "The poor pay half the rate, the rich half as much again."),
    "food": ("Jedlo", "Food"), "food.text": ("Či sa daň z predaja platí aj z jedla.", "Whether sales tax applies to food."), "food.0": ("zdanené", "taxed"), "food.1": ("bez dane", "tax free"),
    "food.0.text": ("Jedlo je zdanené ako ostatný tovar.", "Food is taxed like other goods."), "food.1.text": ("Jedlo je lacnejšie, ľudia sú spokojnejší, štát vyberie menej.", "Food is cheaper and people happier, but the state collects less.")})
put("record.", {
    "motion.tax": ("Podaný návrh dane: %s.", "A tax change was proposed by %s."), "motion.budget": ("Podaný návrh rozpočtu: %s.", "A budget was proposed by %s."),
    "tax.income": ("Daň z príjmu je %s %%.", "Income tax is now %s%%."), "tax.profit": ("Daň zo zisku je %s %%.", "Profit tax is now %s%%."), "tax.sales": ("Daň z predaja je %s %%.", "Sales tax is now %s%%."), "tax.land": ("Daň z pozemkov je %s %%.", "Land tax is now %s%%."),
    "budget": ("Nový rozpočet rozdeľuje %s %% príjmu.", "The new budget spends %s%% of income."), "bailiff": ("Exekútor vymáha dlh, %s: %s €.", "The bailiff collects a debt, %s: €%s."), "banned": ("Zákaz úradu a podnikania: %s.", "Banned from office and business: %s."),
    "pardon": ("Milosť dostáva %s.", "%s was pardoned."), "suit.upheld": ("Súd vyhovel žalobe. %s proti %s.", "The court upheld a suit. %s v %s."), "suit.dismissed": ("Súd zamietol žalobu. %s proti %s.", "The court dismissed a suit. %s v %s."),
    "deposit": ("Do pokladnice prispieva %s: %s €.", "%s gave the treasury €%s."), "grant": ("Mimoriadny výdavok štátu: %s €.", "Extraordinary state spending: €%s."),
    "cheat.on": ("Zakladateľ zapol Political Imperator.", "The founder enabled Political Imperator."), "cheat.off": ("Zakladateľ vypol Political Imperator.", "The founder disabled Political Imperator."), "cheat.guard": ("Imperátor: zmena udržania pri moci.", "Imperator: staying in power changed."),
    "cheat.instant": ("Imperátor: zmena okamžitých návrhov.", "Imperator: instant motions changed."), "cheat.winner": ("Imperátor: zásah do volieb.", "Imperator: election tampering."), "cheat.mood": ("Imperátor: zásah do nálady ľudí.", "Imperator: the mood was set."), "cheat.mint": ("Imperátor: z ničoho vzniklo %s €.", "Imperator: €%s came from nothing.")})
put("refusal.", {"amount": ("Táto suma sa nedá použiť.", "This amount cannot be used."), "budget": ("Rozpočet nesmie prekročiť 100 %.", "The budget cannot exceed 100%."), "banned": ("Máš zákaz zastávať úrad.", "You are banned from office."), "cheats_off": ("Political Imperator je vypnutý.", "Political Imperator is off.")})
put("done.", {"tax": ("Nová daň platí.", "The new tax is in force."), "budget": ("Nový rozpočet platí.", "The new budget is in force."), "grant": ("Peniaze sú vyplatené.", "The money is paid out."), "deposit": ("Pokladnica prijala vklad.", "The treasury got your deposit."),
    "sue": ("Žaloba je podaná.", "The suit is filed."), "answer": ("Súd pozná tvoju odpoveď.", "The court has your answer."), "pardon": ("Milosť je udelená.", "The pardon is granted."), "cheat": ("Vykonané, zapísané v kronike.", "Done and recorded."), "mint": ("Peniaze sú v pokladnici.", "The money is in the treasury.")})
put("notice.", {"tax_up": ("Štát %s zvyšuje daň. %s.", "%s raises a tax: %s."), "tax_down": ("Štát %s znižuje daň. %s.", "%s lowers a tax: %s.")})
put("configuration.", {"title": ("REALMS Governance", "REALMS Governance")})

# Noviny a nástenka sú v Economy, preto sú tam aj ich texty.
# ---------------------------------------------------------------- G4: korupcia, lobing a vyšetrovanie
put("", {"to_shadow": ("Zákulisie", "Shadows"), "mood.scandal": ("Škandály", "Scandals"), "reason.lobby": ("lobing", "lobbying")})
T["block.realms_governance.archive"] = ("Spisová skriňa", "Case Cabinet")
T["container.realms_governance.archive"] = ("Zákulisie", "Backstage")
put("tab.", {"lobby": ("Lobing", "Lobbying"), "bribes": ("Úplatky", "Bribes"), "contracts": ("Zákazky", "Contracts"), "cases": ("Vyšetrovanie", "Cases")})
put("shadow.", {"no_motions": ("Teraz sa o ničom nehlasuje. Keď niekto podá návrh, tu ho vieš ovplyvniť.", "Nothing is being voted on. When a motion is proposed, you can influence it here."),
    "decides": ("Rozhoduje: %s", "By: %s"), "suit": ("Tvoj spor", "Your suit"), "estimate": ("Odhad súhlasu, treba %s %%", "Expected support, %s%% needed")})
put("lobby.", {"text": ("Lobing je legálny. Zaplatíš kampaň za návrh alebo proti nemu a zmeníš názor tých, čo rozhodujú. Každé ďalšie peniaze pomáhajú menej.", "Lobbying is legal. You pay for a campaign for or against a motion and sway those who decide. Every further euro helps less."),
    "yes": ("Podporiť", "Support"), "no": ("Zastaviť", "Oppose"), "for": ("Lobing za", "Lobbying for"), "against": ("Lobing proti", "Lobbying against"), "amount": ("Koľko dáš na lobing", "How much to spend"),
    "law.0": ("Lobing je voľný. Nikto sa nedozvie, kto platil.", "Lobbying is free. Nobody learns who paid."), "law.1": ("Platí verejný register. Tvoje meno bude v kronike a účinok je polovičný.", "There is a public register. Your name goes into the chronicle and the effect is halved."),
    "law.2": ("Lobing je zakázaný zákonom.", "Lobbying is banned by law.")})
put("bribe.", {"text": ("Úplatkom kúpiš hlasy v rade alebo vláde a pri vlastnom spore aj sudcu. Hlas je istý, ale ostanú dôkazy a tie časom rastú.", "A bribe buys votes in the council or government, and the judge in your own suit. The vote is certain, but evidence remains and grows."),
    "yes": ("Kúpiť za", "Buy for"), "no": ("Kúpiť proti", "Buy against"), "judge": ("Podplatiť sudcu", "Bribe the judge"), "price": ("Cena", "Price"), "heads": ("Kúpiť ľudí: %s z %s", "People to buy: %s of %s"), "trail": ("Dôkazy hneď", "Evidence at once"),
    "risk": ("Najlacnejší sú nepoctiví. Čím viac ľudí o tom vie, tým skôr sa to prevalí.", "The crooked come cheapest. The more people know, the sooner it comes out."),
    "loud": ("Priveľa svedkov. Zajtra o tom budú písať noviny.", "Too many witnesses. It will be in the papers tomorrow."),
    "done": ("Hlasy sú kúpené. Vo Vyšetrovaní vidíš, koľko dôkazov už je.", "The votes are bought. See Cases for the evidence so far."),
    "people": ("Rozhoduje referendum. Všetkých ľudí kúpiť nevieš, skús lobing alebo kampaň.", "A referendum decides. You cannot buy everyone; try lobbying."),
    "nobody": ("Tu nie je koho kúpiť. Rozhoduje poctivý človek, hráč, alebo už niekto platil.", "Nobody can be bought here: an honest person or a player decides, or someone has already paid."),
    "judge.text": ("Kúpený sudca rozhodne v tvoj prospech. Poctivý sudca peniaze odmietne a úplatok ohlási.", "A bought judge rules in your favour. An honest judge refuses the money and reports you.")})
put("contract.", {"firms": ("Štátna zákazka pre moju firmu", "State contract for my company"), "none": ("Nemáš vlastnú firmu. Založíš ju v registri firiem.", "You own no company. Found one at the company register."),
    "no": ("O výdavkoch štátu nerozhoduješ ty. Rozhoduje: %s.", "You do not decide state spending. It is decided by: %s."), "worth": ("Skutočná cena práce", "Real price of the work"), "markup": ("Prirážka navyše", "Extra markup"),
    "bill": ("Štát zaplatí", "The state pays"), "work": ("Práca a ľudia", "Work and people"), "profit": ("Firme ostane", "The company keeps"), "sign": ("Zadať zákazku", "Award the contract"),
    "fair": ("Poctivá cena. Dôkazy rastú, len lebo firma je tvoja.", "A fair price. Evidence grows only because it is your company."), "text": ("Prirážka je korupcia. Čím je vyššia, tým skôr príde súd.", "A markup is corruption. The higher it is, the sooner the trial.")})
put("skim.", {"label": ("Z pokladnice", "From the treasury"), "row": ("Peniaze pre seba", "Money for myself"), "text": ("Vezmeš si zo štátneho na vlastný účet. Naraz najviac 20 %. Je to najrýchlejší zisk aj najrýchlejšie rastúce dôkazy.", "You move state money to your own account, 20% at most at once. The fastest profit and the fastest evidence."),
    "no": ("Kľúč od pokladnice má len hlava štátu a kancelár.", "Only the head of state and the chancellor hold the key."), "share": ("Koľko z pokladnice", "Share of the treasury"), "sum": ("Vezmeš si", "You take"), "take": ("Vziať peniaze", "Take the money")})
put("cases.", {"none": ("O žiadnej korupcii sa nevie. To neznamená, že nie je.", "No corruption is known. That does not mean there is none."),
    "text": ("Tu uvidíš vlastné tajné obchody a cudzie prípady, o ktorých už píšu noviny. Vyšetrovateľ nájde dôkazy aj na tých, o ktorých nikto nevie.", "Your own secret deals and others' cases once the papers report them. A detective also finds evidence on those nobody knows about.")})
put("deal.", {"bribe": ("Kúpené hlasy", "Bought votes"), "judge": ("Kúpený sudca", "Bought judge"), "contract": ("Predražená zákazka", "Inflated contract"), "skim": ("Peniaze z pokladnice", "Treasury money"), "mine": ("tvoj obchod", "your deal"),
    "hidden": ("nikto nevie", "unknown"), "rumour": ("píšu noviny", "in the papers"), "charged": ("na súde", "in court"), "punished": ("odsúdené", "convicted"), "cleared": ("oslobodené", "cleared"), "confessed": ("priznané", "confessed"),
    "by": ("Podozrenie", "Suspect"), "with": ("S kým", "With"), "gain": ("Zisk", "Gain"), "day": ("Stalo sa", "Happened"), "days": ("Na súd príde", "Goes to court"),
    "hidden.text": ("Nikto nič netuší.", "Nobody suspects anything."), "rumour.text": ("Noviny píšu o podozrení. Pri 100 % ide vec na súd. Pomôže vyšetrovateľ.", "The papers report a suspicion. At 100% it goes to court. A detective helps."), "charged.text": ("Rozhodne súd. Spor nájdeš vo Financiách na záložke Súd.", "The court will decide. See the Court tab in Finances."),
    "punished.text": ("Peniaze sa vrátili štátu, páchateľ má zákaz úradu na 28 dní.", "The money went back to the state; the culprit is barred from office for 28 days."), "cleared.text": ("Súd nemal dosť dôkazov.", "The court lacked evidence."), "confessed.text": ("Páchateľ sa priznal a peniaze vrátil.", "The culprit confessed and returned the money.")})
put("case.", {"cover": ("Zahladiť", "Cover up"), "confess": ("Priznať sa", "Confess"), "text": ("Zahladené stopy sa vrátia rýchlejšie.", "Covered tracks return faster.")})
put("", {"probe.pay": ("Vyšetrovateľ za %s", "Detective for %s"), "suit.graft": ("Korupcia", "Corruption")})
put("law.", {"watch": ("Vyšetrovanie", "Prosecution"), "watch.text": ("Kto hľadá korupciu a či smie aj na vládu.", "Who looks for corruption and whether they may touch the government."), "watch.0": ("nezávislé", "independent"), "watch.1": ("pod vládou", "under government"), "watch.2": ("žiadne", "none"),
    "watch.0.text": ("Dôkazy rastú každému rovnako rýchlo, aj hlave štátu.", "Evidence grows equally fast for everyone, even the head of state."), "watch.1.text": ("Vláda je takmer v bezpečí, ostatní nie.", "The government is nearly safe, others are not."), "watch.2.text": ("Korupcia sa preukáže len zriedka. Pokladnica to pocíti.", "Corruption is rarely proven. The treasury will feel it."),
    "lobby": ("Lobing", "Lobbying"), "lobby.text": ("Či smú ľudia a firmy platiť za ovplyvnenie zákonov.", "Whether people and companies may pay to influence laws."), "lobby.0": ("voľný", "free"), "lobby.1": ("verejný register", "public register"), "lobby.2": ("zakázaný", "banned"),
    "lobby.0.text": ("Bohatí majú silnejší hlas a nikto nevie, kto platil.", "The rich have a louder voice and nobody knows who paid."), "lobby.1.text": ("Mená sú v kronike, účinok je polovičný.", "Names are in the chronicle, the effect is halved."), "lobby.2.text": ("Peniaze zákon legálne neovplyvnia. Ostanú úplatky.", "Money cannot legally sway a law. Bribes remain.")})
put("record.", {"lobby": ("Register lobingu, %s: %s €.", "Lobbying register, %s: €%s."), "contract": ("Štátna zákazka pre firmu %s za %s €.", "State contract for %s worth €%s."), "confessed": ("Ku korupcii sa priznáva %s.", "%s confessed to corruption."), "rumour": ("Noviny píšu o korupcii: %s.", "The papers report corruption: %s."),
    "charged": ("Obžaloba z korupcie: %s.", "Charged with corruption: %s."), "cleared": ("Súd oslobodil z korupcie: %s.", "Cleared of corruption: %s."), "guilty": ("Odsúdenie za korupciu, zákaz úradu: %s.", "Convicted of corruption, barred from office: %s."), "jailed": ("Za korupciu ide do väzenia %s.", "%s goes to prison for corruption.")})
put("notice.", {"rumour": ("Noviny v štáte %s píšu o korupcii. Podozrenie padá na meno %s.", "Papers in %s report corruption. The suspect is %s."), "charged": ("Súd v štáte %s dostal obžalobu z korupcie: %s.", "A court in %s received a corruption charge: %s."), "guilty": ("Rozsudok v štáte %s, vina za korupciu: %s.", "Verdict in %s, guilty of corruption: %s.")})
put("refusal.", {"unbought": ("Toto sa už kúpiť nedá.", "This cannot be bought."), "honest": ("Sudca odmieta a úplatok ohlási.", "The judge refuses and reports the bribe."), "clean": ("Vyšetrovateľ nič nenašiel.", "The detective found nothing.")})
put("done.", {"lobby": ("Lobing je zaplatený.", "The lobbying is paid for."), "bribe": ("Hlasy sú tvoje.", "The votes are yours."), "bribe_judge": ("Sudca peniaze vzal.", "The judge took the money."), "contract": ("Firma dostala zákazku.", "The company got the contract."),
    "skim": ("Peniaze sú na tvojom účte.", "The money is in your account."), "cover": ("Časť dôkazov zmizla.", "Some evidence is gone."), "confess": ("Peniaze sú vrátené, súd nebude.", "Money returned, no trial."), "probe": ("Vyšetrovateľ našiel nové dôkazy.", "The detective found new evidence.")})

# ---------------------------------------------------------------- G5: svet, zmluvy, spolky a majetok štátu
put("", {"to_world": ("Svet", "World"), "mood.abroad": ("Zahraničie", "Abroad"), "reason.relation": ("vzťah", "relations"), "reason.market": ("obchod", "trade"), "reason.order": ("pevná ruka", "order"), "treasury.abroad": ("Clá a spolok", "Customs and league")})
T["block.realms_governance.globe"] = ("Glóbus", "Globe")
T["container.realms_governance.globe"] = ("Svet", "World")
put("tab.", {"lands": ("Krajiny", "Countries"), "treaties": ("Zmluvy", "Treaties"), "league": ("Spolok", "League"), "property": ("Majetok", "Property")})
put("now.", {"duty": ("Zmeniť clo", "Set duty"), "treaty": ("Ponúknuť zmluvu", "Offer the treaty"), "league": ("Založiť spolok", "Found the league"), "rules": ("Zmeniť pravidlá", "Change the rules")})
put("propose.", {"duty": ("Navrhnúť clo", "Propose duty"), "treaty": ("Navrhnúť zmluvu", "Propose the treaty"), "league": ("Navrhnúť spolok", "Propose the league"), "rules": ("Navrhnúť pravidlá", "Propose rules")})
put("land.", {"ruler": ("Vládne", "Ruler"), "relation": ("Vzťah k nám %s %%", "Relations with us %s%%"), "closed": ("Hranica je zavretá, tovar neprejde.", "The border is closed, no goods pass."), "player": ("Štát iného hráča. Clá sa zatiaľ týkajú len obchodu s cudzími mestami.", "Another player's state. Duties so far apply only to trade with foreign towns."),
    "their_duty": ("Ich clo na náš tovar", "Their duty on us"), "our_duty": ("Naše clo, platí %s %%", "Our duty, now %s%%"), "free": ("Obchodujete bez cla.", "You trade duty-free."), "duty_text": ("Clo platí obchodník štátu. Vyššie clo oplatia rovnakým.", "Merchants pay it to the state. A higher duty is returned in kind.")})
put("tie.", {"start": ("Základ", "Base"), "relation": ("Vzťah", "Relations"), "likeness": ("Podobná politika", "Similar politics"), "treaties": ("Zmluvy", "Treaties"), "league": ("Spoločný spolok", "Shared league"), "duty": ("Clo", "Duty"), "embargo": ("Embargo", "Embargo"), "favour": ("Dary", "Gifts"), "grudge": ("Krivdy", "Grudges"), "scandal": ("Škandály", "Scandals"),
    "market": ("Záujem o obchod", "Interest in trade"), "order": ("Podobná vláda", "Similar rule"), "fee": ("Príspevok", "Fee"), "war": ("Vojna", "War"), "border": ("Spor o hranicu", "Border dispute")})
put("embargo.", {"on": ("Embargo", "Embargo"), "off": ("Zrušiť embargo", "Lift embargo")})
put("treaty.", {"with": ("S kým", "With whom"), "what": ("O čom", "About what"), "pact": ("Neútočenie", "Non-aggression"), "trade": ("Voľný obchod", "Free trade"), "alliance": ("Spojenectvo", "Alliance"), "active": ("platí", "in force"), "offered": ("ponúknuté", "offered"),
    "pact.text": ("Krajiny sľúbia, že na seba nezaútočia.", "Both countries promise not to attack."), "trade.text": ("Tovar prejde hranicu bez cla oboma smermi. Štát príde o clo, obchodníci zarobia viac.", "Goods cross the border duty-free both ways. The state loses duties, merchants earn more."), "alliance.text": ("Spojenec príde na pomoc, keď ťa niekto napadne.", "An ally comes to help when you are attacked."),
    "will": ("Odhad ich súhlasu, treba 50 %", "Their likely consent, 50% needed"), "holds": ("Zmluva platí. Výpoveď skončí o 7 dní a vzťah utrpí málo. Porušenie platí hneď, ale krajina si to bude dlho pamätať.", "The treaty is in force. Notice ends it in 7 days with little harm. Breaking it works at once, but the country will long remember."),
    "ending": ("Zmluva je vypovedaná, skončí %s.", "Notice was given, the treaty ends %s."), "waits": ("Druhá strana odpovie na ďalší deň.", "The other side answers the next day."), "notice": ("Vypovedať", "Give notice"), "break": ("Porušiť", "Break")})
put("gift", {"": ("Dar", "Gift"), ".text": ("Peniaze z pokladnice zlepšia vzťah. Vďačnosť každý deň slabne.", "Treasury money improves relations. Gratitude fades every day."), ".amount": ("Koľko pošleš", "How much to send"), ".effect": ("Vzťah sa zlepší až o", "Relations improve by up to"), ".send": ("Poslať dar", "Send the gift")})
put("league.", {"none": ("Tvoj štát nie je v žiadnom spolku. Spolok začína ako obchodná dohoda a môže prerásť až do politickej únie.", "Your state is in no league. A league starts as a trade deal and may grow into a political union."),
    "level.0": ("Obchodný spolok", "Trade league"), "level.1": ("Spoločná pokladnica", "Common treasury"), "level.2": ("Politická únia", "Political union"),
    "short.0": ("obchod bez cla", "duty-free trade"), "short.1": ("aj spoločné peniaze", "shared money too"), "short.2": ("aj spoločná obrana", "common defence too"),
    "level.0.text": ("Členovia medzi sebou neplatia clo.", "Members pay no duties to each other."), "level.1.text": ("Členovia platia príspevok z príjmu. Raz za týždeň sa pokladnica rozdelí rovným dielom, takže bohatí platia chudobnejším.", "Members pay a share of income. Once a week the treasury is split equally, so the rich support the poor."), "level.2.text": ("Navyše spoločná obrana. Kto napadne jedného člena, napadne všetkých.", "Common defence on top. Whoever attacks one member attacks all."),
    "found": ("Založ spolok a pozvi doň susedov. Meno uvidia všetci.", "Found a league and invite your neighbours. Everyone will see its name."), "name": ("Meno spolku", "Name of the league"), "hint": ("napr. Spolok miest", "e.g. League of Towns"), "members": ("Členovia: %s", "Members: %s"), "outside": ("Pozvať", "Invite"), "all": ("Všetci susedia sú v spolku.", "All neighbours are in a league."),
    "invite": ("Pozvať do spolku", "Invite to the league"), "invite.text": ("Pozvánka do spolku %s. Odpovie na ďalší deň.", "An invitation to %s. They answer the next day."), "fee": ("Príspevok %s %% z príjmu", "Fee %s%% of income"), "leave": ("Odísť", "Leave"), "vote": ("Potom hlasujú členovia, treba nadpolovičnú väčšinu.", "Members then vote, a majority is needed.")})
put("property.", {"0": ("Akcie", "Shares"), "1": ("Fond", "Fund"), "2": ("Dlhopisy", "Bonds"), "no_city": ("Tento štát nemá mesto s burzou. Majetok v Economy spravuje najstarší štát.", "This state has no town with an exchange. The oldest state manages property in Economy.")})
put("share.", {"own": ("štát má %s", "state owns %s"), "free": ("voľných %s", "%s for sale"), "state": ("Štát má", "State owns"), "count": ("%s, teda %s", "%s, that is %s"), "market": ("Na predaj", "For sale"), "dividend": ("Posledná dividenda", "Last dividend"), "amount": ("Koľko akcií", "How many shares"), "buy": ("Kúpiť", "Buy"), "sell": ("Predať", "Sell")})
put("seize", {"": ("Znárodniť celú firmu, náhrada", "Nationalise the firm, compensation"), ".cost": ("Majitelia dostanú", "Owners receive"), ".do": ("Znárodniť firmu", "Nationalise"), ".wait": ("Ďalšie znárodnenie %s", "Next one %s"), ".harm.0": ("Ľudí aj susedov to nahnevá.", "People and neighbours will be furious."), ".harm.1": ("Časť ľudí to nahnevá.", "Some people will be angry."), ".harm.2": ("Majitelia prídu len o firmu.", "Owners lose only the firm.")})
put("trust.", {"text": ("Štátny fond vkladá prebytok pokladnice, aby zarábal aj v dňoch bez daní.", "The state fund invests the surplus so it earns even on days without taxes."), "total": ("Spolu vo fondoch", "Total in funds"), "value": ("Štát má vo fonde", "State holds"), "growth": ("Výnos fondu", "Fund return"), "from_start": ("%s od začiatku", "%s since start"), "amount": ("Suma", "Amount"), "in": ("Vložiť", "Invest"), "out": ("Vybrať", "Withdraw")})
put("bond.", {"none": ("Štát nemá žiadny dlh. Dlhopisom si požičia od ľudí a fondov.", "The state has no debt. A bond borrows from people and funds."), "rate": ("úrok %s %%", "interest %s%%"), "default": ("nesplácané", "in default"), "amount": ("Koľko si štát požičia", "How much to borrow"), "interest": ("Úrok za 28 dní", "Interest per 28 days"), "term": ("Splatnosť", "Repaid in"), "issue": ("Vydať dlhopis", "Issue the bond"),
    "text": ("Čím vyšší úrok, tým viac ľudí požičia. Nesplatený dlhopis zničí dôveru.", "The higher the interest, the more people lend. A default ruins trust.")})
put("motion.", {"treaty": ("Zmluva", "Treaty"), "duty": ("Clo, %s %s %%", "Duty, %s %s%%"), "embargo": ("Embargo", "Embargo"), "league": ("Spolok", "League"), "treaty.0": ("Vypovedať: %s, %s", "End: %s, %s"), "treaty.1": ("%s, %s", "%s, %s"), "treaty.2": ("Porušiť: %s, %s", "Break: %s, %s"), "embargo.0": ("Koniec embarga, %s", "Lift embargo, %s"), "embargo.1": ("Embargo, %s", "Embargo, %s"),
    "league.1": ("Založiť spolok %s", "Found league %s"), "league.2": ("Vstúpiť do spolku %s", "Join league %s"), "league.3": ("Odísť zo spolku %s", "Leave league %s"), "league.4": ("Pozvať do spolku, %s", "Invite to league, %s"), "league.5": ("Pravidlá spolku %s", "Rules of league %s")})
put("record.", {"motion.treaty": ("Podaný návrh zmluvy.", "A treaty was proposed."), "motion.duty": ("Podaný návrh cla.", "A duty was proposed."), "motion.embargo": ("Podaný návrh embarga.", "An embargo motion was filed."), "motion.league": ("Podaný návrh o spolku.", "A league motion was filed."),
    "treaty.offer.pact": ("Ponuka neútočenia, %s.", "Non-aggression offered to %s."), "treaty.offer.trade": ("Ponuka voľného obchodu, %s.", "Free trade offered to %s."), "treaty.offer.alliance": ("Ponuka spojenectva, %s.", "Alliance offered to %s."),
    "treaty.pact": ("Platí zmluva o neútočení, %s.", "Non-aggression treaty with %s."), "treaty.trade": ("Platí voľný obchod, %s.", "Free trade with %s."), "treaty.alliance": ("Platí spojenectvo, %s.", "Alliance with %s."),
    "treaty.refused.pact": ("Neútočenie odmietnuté, %s.", "Non-aggression refused, %s."), "treaty.refused.trade": ("Voľný obchod odmietnutý, %s.", "Free trade refused, %s."), "treaty.refused.alliance": ("Spojenectvo odmietnuté, %s.", "Alliance refused, %s."),
    "treaty.end.pact": ("Koniec zmluvy o neútočení, %s.", "Non-aggression ended, %s."), "treaty.end.trade": ("Koniec voľného obchodu, %s.", "Free trade ended, %s."), "treaty.end.alliance": ("Koniec spojenectva, %s.", "Alliance ended, %s."),
    "treaty.notice.pact": ("Vypovedané neútočenie, %s.", "Notice on non-aggression, %s."), "treaty.notice.trade": ("Vypovedaný voľný obchod, %s.", "Notice on free trade, %s."), "treaty.notice.alliance": ("Vypovedané spojenectvo, %s.", "Notice on the alliance, %s."),
    "treaty.leaves.pact": ("%s vypovedá neútočenie.", "%s gives notice on non-aggression."), "treaty.leaves.trade": ("%s vypovedá voľný obchod.", "%s gives notice on free trade."), "treaty.leaves.alliance": ("%s vypovedá spojenectvo.", "%s gives notice on the alliance."),
    "duty": ("Nové clo, %s: %s %%.", "New duty, %s: %s%%."), "embargo": ("Embargo, %s.", "Embargo on %s."), "embargo.end": ("Koniec embarga, %s.", "Embargo lifted, %s."), "embargo.by": ("%s nám zatvára hranicu.", "%s closes its border to us."),
    "league": ("Založený spolok %s.", "League %s founded."), "league.in": ("%s vstupuje do spolku %s.", "%s joins the league %s."), "league.out": ("%s odchádza zo spolku %s.", "%s leaves the league %s."), "league.refused": ("%s odmieta spolok %s.", "%s declines the league %s."), "league.no": ("Členovia spolku %s nové pravidlá odmietli.", "Members of %s rejected the new rules."),
    "league.rules.0": ("%s je obchodný spolok.", "%s is a trade league."), "league.rules.1": ("%s má spoločnú pokladnicu, príspevok %s %%.", "%s has a common treasury, fee %s%%."), "league.rules.2": ("%s je politická únia, príspevok %s %%.", "%s is a political union, fee %s%%."), "gift": ("Dar pre krajinu %s: %s €.", "Gift to %s: €%s."),
    "shares.buy": ("Štát kupuje akcie, %s: %s ks za %s €.", "State buys shares, %s: %s for €%s."), "shares.sell": ("Štát predáva akcie, %s: %s ks za %s €.", "State sells shares, %s: %s for €%s."), "seized": ("Znárodnená firma %s, náhrada %s %%.", "%s nationalised, compensation %s%%."), "trust.in": ("Do štátneho fondu ide %s €.", "€%s goes into the state fund."), "trust.out": ("Zo štátneho fondu prišlo %s €.", "€%s came from the state fund."), "bond": ("Štátny dlhopis: %s €, úrok %s %%, %s dní.", "State bond: €%s, interest %s%%, %s days.")})
put("notice.", {"treaty": ("%s podpisuje zmluvu, %s.", "%s signs a treaty with %s."), "treaty_end": ("Štátu %s sa končí zmluva, %s.", "%s sees a treaty end, %s."), "embargo": ("Hranica štátu %s je zavretá, %s.", "The border of %s is closed, %s."), "embargo_end": ("Hranica štátu %s je znova otvorená, %s.", "The border of %s is open again, %s."), "league": ("%s je v spolku %s.", "%s is in the league %s."), "nationalised": ("%s znárodňuje firmu %s.", "%s nationalises %s.")})
put("refusal.", {"league": ("Krajina už v spolku je.", "Already in a league."), "not_yet": ("Znárodniť sa dá raz za 28 dní.", "Only once every 28 days."), "market": ("Burza teraz nemá záujem.", "The exchange has no interest now.")})
put("done.", {"treaty": ("Vybavené, zapísané v kronike.", "Done and recorded."), "duty": ("Nové clo platí.", "The new duty applies."), "embargo": ("Hranica je zmenená.", "The border has changed."), "league": ("Vybavené.", "Done."), "gift": ("Dar je odoslaný.", "The gift is sent."), "shares": ("Obchod prebehol.", "The trade went through."), "seize": ("Firma patrí štátu.", "The firm belongs to the state."), "trust": ("Fond je upravený.", "The fund is updated."), "bond": ("Peniaze sú v pokladnici.", "The money is in the treasury.")})

# ---------------------------------------------------------------- G6: krízy, prevraty, tajná služba, podsvetie a rody
put("", {"to_unrest": ("Stabilita", "Stability"), "unrest": ("Napätie v štáte", "Tension in the state"), "calm": ("Pokoj v štáte", "Peace in the state"), "plots": ("Sprisahania", "Conspiracies"), "plots.none": ("nič nevieš", "none known"),
    "calm.text": ("Nikto sa nebúri. Keď napätie prekročí %s %%, môže prísť štrajk, protest alebo povstanie. Vľavo vidíš, čo napätie zvyšuje a čo ho drží dole.", "Nobody is rising up. Above %s%% tension a strike, protest or revolt may come. On the left you see what raises it and what holds it down."),
    "tie.intel": ("Tajné správy", "Secret reports")})
T["block.realms_governance.alarm_bell"] = ("Poplašný zvon", "Alarm Bell")
T["container.realms_governance.bell"] = ("Stabilita štátu", "State Stability")
put("tab.", {"crisis": ("Krízy", "Crises"), "agency": ("Služba", "Agency"), "mob": ("Podsvetie", "Mob"), "houses": ("Rody", "Houses")})
put("unrest.", {"mood": ("Verejná mienka", "Public mood"), "scandal": ("Škandály", "Scandals"), "distrust": ("Presadené silou", "Forced decisions"), "power": ("Priveľa moci u hlavy štátu", "Too much power at the top"), "press": ("Cenzúra", "Censorship"),
    "gangs": ("Podsvetie", "Underworld"), "nobles": ("Nespokojné rody", "Unhappy houses"), "guards": ("Stráže a služba", "Guards and agency")})
put("crisis.", {"none": ("Žiadna kríza", "No crisis"), "past": ("Doterajšie krízy", "Past crises"), "day": ("deň %s, %s", "day %s, %s"),
    "strike": ("Štrajk", "Strike"), "protest": ("Protest", "Protest"), "revolt": ("Povstanie", "Revolt"), "coup": ("Prevrat", "Coup"),
    "strike.text": ("Ľudia prestali pracovať. Firmy vyrábajú menej, kým sa nedohodnete.", "People have stopped working. Firms produce less until you agree."),
    "protest.text": ("Ulice sú plné. Ak sa nič nestane, prerastie to do povstania.", "The streets are full. If nothing happens it will grow into a revolt."),
    "revolt.text": ("Ľud chce zvrhnúť vládu. Ak vydrží sedem dní, moc sa zmení.", "The people want the rulers gone. After seven days power changes hands."),
    "coup.text": ("Ozbrojení ľudia idú po vládu. Rozhodne sa na ďalší deň.", "Armed men are coming for power. It will be decided the next day."),
    "coup.do": ("Zasiahni hneď, alebo sa spoľahni na obranu štátu.", "Strike now, or trust the state's defence."), "watch": ("O odpovedi štátu rozhoduje hlava štátu a kancelár.", "The head of state and the chancellor decide the answer."),
    "leader": ("Na čele", "Leader"), "strength": ("Sila krízy", "Strength of the crisis"), "stopped": ("Výroba firiem", "Firms' output"), "voting": ("Ustúpili ste. Ľudia čakajú, ako dopadne hlasovanie.", "You gave in. People await the outcome of the vote."),
    "chance.talk": ("Šanca vyjednávania", "Chance of talks"), "chance.pay": ("Cena upokojenia", "Price of calm"), "chance.crush": ("Šanca zásahu", "Chance of force"),
    "accept": ("Ustúpiť", "Give in"), "leave": ("Vzdať sa moci", "Step down"), "talk": ("Vyjednávať", "Negotiate"), "pay": ("Zaplatiť", "Pay"), "crush": ("Zasiahnuť", "Use force"),
    "status.open": ("trvá", "ongoing"), "status.settled": ("dohoda", "settled"), "status.crushed": ("potlačené", "crushed"), "status.faded": ("vyprchalo", "faded"), "status.won": ("zmena moci", "power changed")})
put("want.", {"tax": ("Žiadajú: %s najviac %s %%.", "They demand: %s at most %s%%."), "law": ("Žiadajú zákon: %s, %s.", "They demand a law: %s, %s."), "budget": ("Žiadajú aspoň %s %% rozpočtu na dávky.", "They demand at least %s%% of the budget for welfare."),
    "election": ("Žiadajú nové voľby.", "They demand new elections."), "power": ("Žiadajú odchod vládcu.", "They demand the ruler leaves.")})
put("plot.", {"defence": ("Obrana štátu", "Defence of the state"), "support": ("Tvoja podpora", "Your support"), "trace": ("Stopy, ktoré má štát", "Traces the state has"), "amount": ("Koľko dáš na získanie ľudí", "How much to win people over"), "gain": ("Podpora", "Support"),
    "rally": ("Získať ľudí", "Win people"), "launch": ("Spustiť", "Launch"), "arrest": ("Zatknúť vodcu", "Arrest the leader"), "alone": ("koná sám za seba", "acting alone"), "house": ("stojí za tým rod %s", "backed by house %s"),
    "text": ("Moc sa dá vziať aj silou. Podpora musí prekonať obranu štátu. Keď to nevyjde, prídeš o právo na úrad.", "Power can be taken by force. Support must beat the state's defence. If it fails you lose the right to office."),
    "state": ("Tu sú sprisahania, o ktorých štát vie. Skryté nájde tajná služba. Obranu dvíhajú stráže, dobrá nálada a verné rody.", "Conspiracies the state knows about. The secret agency finds hidden ones. Guards, a good mood and loyal houses raise the defence."),
    "outside": ("Prevrat môže pripravovať len občan štátu.", "Only a citizen can prepare a coup.")})
put("agency.", {"secret": ("Čo tajná služba robí a či vôbec je, vie len hlava štátu a kancelár.", "Only the head of state and the chancellor know what the agency does, or whether it exists."),
    "text": ("Tajná služba hľadá sprisahania, oslabuje podsvetie a pôsobí v cudzích krajinách. Úroveň rastie pomaly podľa toho, koľko z príjmu štátu dostáva.", "The secret agency hunts conspiracies, weakens the mob and works abroad. Its level grows slowly with its share of state income."),
    "none": ("Štát tajnú službu nemá. Vyber, koľko % príjmu bude dostávať, a založ ju.", "The state has no secret agency. Choose its share of income and found it."),
    "funding": ("Podiel z príjmu štátu: %s %%", "Share of state income: %s%%"), "level": ("Úroveň služby", "Agency level"), "chief": ("Riaditeľ", "Director"), "missions": ("Úlohy a šanca na úspech", "Missions and chance of success"), "reports": ("Posledné správy", "Latest reports"),
    "found": ("Založiť za %s", "Found for %s"), "fund": ("Zmeniť podiel", "Change the share"), "close": ("Zrušiť službu", "Close the agency"), "send": ("Vyslať za %s", "Send for %s")})
put("mission.", {"plots": ("Nájsť sprisahanie", "Find conspiracies"), "gangs": ("Rozložiť podsvetie", "Weaken the mob"), "smear": ("Poškodiť stranu", "Smear a party"), "spy": ("Vyzvedať v krajine", "Spy on a country"), "turn": ("Zmeniť vládcu krajiny", "Change a ruler abroad"),
    "plots.text": ("Zistí, či niekto chystá prevrat, a odhalí vodcu.", "Finds out whether a coup is being prepared and exposes the leader."), "gangs.text": ("Najsilnejšia skupina príde o 25 % sily.", "The strongest gang loses 25% of its strength."),
    "smear.text": ("Strana príde o časť voličov a polovicu kampane. Keď sa to prevalí, je z toho korupčný prípad.", "The party loses voters and half its campaign. If exposed, it becomes a corruption case."),
    "spy.text": ("Na 28 dní budeš vedieť, čo krajina chce, a zmluvy pôjdu ľahšie. Pri neúspechu sa urazí.", "For 28 days you will know what the country wants and treaties come easier. Failure offends it."),
    "turn.text": ("Pomôže k moci niekomu, kto ti praje. Pri neúspechu si to krajina bude dlho pamätať.", "Helps a friend of yours to power. If it fails the country will remember for long."),
    "chance": ("Šanca", "Chance"), "days": ("Trvanie", "Duration"), "running": ("Práve prebieha: %s. Výsledok príde %s.", "Under way: %s. Result %s."), "party": ("Ktorá strana", "Which party"), "no_party": ("V štáte nie sú strany.", "There are no parties."), "land": ("Ktorá krajina", "Which country")})
put("report.", {"none": ("Služba nič nezistila.", "The agency found nothing."), "plots": ("%s chystá prevrat, podpora %s %%.", "%s prepares a coup, support %s%%."), "plots.clean": ("Prevrat nikto nechystá.", "Nobody is preparing a coup."),
    "gangs": ("Skupina %s je slabšia. Kryje ju: %s.", "%s is weaker. Covered by: %s."), "gangs.free": ("Skupina %s je slabšia, nikto ju nekryje.", "%s is weaker; nobody covers it."), "smear": ("%s prichádza o voličov.", "%s is losing voters."), "smear.no": ("Zásah proti strane %s sa prevalil.", "The move against %s was exposed."),
    "spy": ("Máme správy, %s.", "We have reports from %s."), "spy.no": ("Agenta chytili, %s.", "Our agent was caught, %s."), "turn": ("%s, novým vládcom je %s.", "%s, the new ruler is %s."), "turn.no": ("Zásah zlyhal, %s.", "The operation failed, %s.")})
put("gang.", {"racket": ("výpalné", "protection racket"), "smuggling": ("pašovanie", "smuggling"), "gambling": ("herne a úžera", "gambling and usury"),
    "racket.text": ("Firmy jej každý týždeň platia za to, že im nechá výklady celé.", "Firms pay it every week to keep their windows whole."), "smuggling.text": ("Prevádza tovar mimo úradov. Štát vyberie menej na daniach.", "Moves goods past the officials. The state collects less tax."),
    "gambling.text": ("Berie peniaze najchudobnejším v herniach a na úžerníckych pôžičkách.", "Takes money from the poorest through gambling and usury.")})
put("mob.", {"text": ("Podsvetie rastie, keď je v štáte napätie a málo stráží. Oslabia ho stráže v rozpočte, razie a tajná služba.", "The mob grows when there is tension and few guards. Guards in the budget, raids and the agency weaken it."),
    "strength": ("Sila skupiny", "Strength of the gang"), "weekly": ("Chce za týždeň", "Wants per week"), "taken": ("Naposledy vzala", "Last taken"), "chance": ("Šanca razie", "Chance of a raid"), "raid_cost": ("Cena razie", "Cost of a raid"),
    "raid": ("Razia", "Raid"), "cover": ("Kryť", "Cover"), "drop": ("Prestať kryť", "Stop covering"), "yours": ("kryješ ju", "you cover it"), "cover_cost": ("Kryť ju stojí", "Covering it costs"), "share": ("Tvoj podiel", "Your share"),
    "risk": ("Dostaneš 50 % z výnosu, ale dôkazy rastú.", "You get 50% of the take, but evidence grows."), "mine": ("Dôkazy vidíš v Zákulisí, Vyšetrovanie.", "See the evidence in Shadows, Cases.")})
put("title.", {"none": ("bez titulu", "no title"), "knight": ("Rytier", "Knight"), "baron": ("Barón", "Baron"), "count": ("Gróf", "Count"), "duke": ("Vojvoda", "Duke")})
put("house.", {"title": ("Rod %s", "House %s"), "leader": ("Hlava rodu", "Head"), "rank": ("Titul", "Title"), "prestige": ("Prestíž", "Prestige"), "loyalty": ("Vernosť vládcovi", "Loyalty to the ruler"), "prestige.short": ("sláva %s %%", "fame %s%%"), "loyalty.short": ("vernosť %s %%", "loyalty %s%%"),
    "rival": ("Neznáša rod", "Rival house"), "bond": ("Sobáš s rodom", "Married into"), "heirs": ("Dedičia", "Heirs"), "no_heirs": ("Rod nemá dediča.", "The house has no heir."),
    "new": ("Založiť vlastný rod", "Found your own house"), "own": ("Tvoj rod: %s", "Your house: %s"), "name": ("Meno rodu", "Name of the house"), "hint": ("napr. Horskí", "e.g. Highmoor"), "found": ("Založiť za %s", "Found for %s"),
    "found.text": ("Vlastný rod ti dá prestíž, sobáše s inými rodmi a dedičov. Ak vládneš, môžeš vládu odovzdať dedičovi a ako hlava rodu si ju vziať späť.", "Your own house brings prestige, marriages with other houses and heirs. If you rule, you may hand power to an heir and take it back as head of the house."),
    "up": ("Vyšší titul", "Raise title"), "down": ("Vziať titul", "Strip title"), "wed": ("Dohodnúť sobáš", "Arrange a marriage"), "feast": ("Hostina", "Feast"), "hand": ("Odovzdať vládu", "Hand over"), "back": ("Vziať vládu", "Take back"),
    "feast.amount": ("Koľko dáš na hostinu", "How much for the feast"), "feast.gain": ("Prestíž", "Prestige"), "no_law": ("Zákon tituly nepozná.", "The law knows no titles."), "top": ("Vyšší titul už nie je.", "There is no higher title."),
    "needs": ("%s: treba prestíž %s %%.", "%s: needs %s%% prestige."), "wait": ("Ďalší titul udelíš %s.", "Next title %s.")})
put("law.", {"nobility": ("Šľachta", "Nobility"), "nobility.text": ("Či majú staré rody tituly a výhody.", "Whether old houses hold titles and privileges."), "nobility.0": ("rovnosť", "equality"), "nobility.1": ("tituly", "titles"), "nobility.2": ("tituly aj výsady", "titles, privileges"),
    "nobility.0.text": ("Všetci sú si rovní. Slávnym rodom sa to nepáči.", "All are equal. Famous houses dislike it."), "nobility.1.text": ("Hlava štátu udeľuje tituly. Rod je vernejší, jeho rival závidí.", "The head of state grants titles. The house grows loyal, its rival envious."),
    "nobility.2.text": ("Rody sú vernejšie, ale bohatí platia len polovicu dane z príjmu.", "Houses are more loyal, but the rich pay only half the income tax.")})
put("deal.", {"gang": ("Krytie podsvetia", "Covering the mob"), "smear": ("Špina na stranu", "Smear campaign")})
put("record.", {"crisis.strike": ("Začal sa štrajk, vedie ho %s.", "A strike began, led by %s."), "crisis.protest": ("Začal sa protest, vedie ho %s.", "A protest began, led by %s."), "crisis.revolt": ("Vypuklo povstanie, vedie ho %s.", "A revolt broke out, led by %s."), "crisis.coup": ("Pokus o prevrat, na čele je %s.", "A coup attempt led by %s."),
    "crisis.talk": ("Vyjednávanie pomohlo.", "The talks helped."), "crisis.talk.no": ("Vyjednávanie zlyhalo.", "The talks failed."), "crisis.pay": ("Na upokojenie ľudí išlo %s €.", "€%s was paid to calm people."), "crisis.crush": ("Stráže krízu potlačili.", "Guards crushed the crisis."), "crisis.crush.no": ("Zásah stráží zlyhal.", "The guards failed."),
    "crisis.end.settled": ("Kríza sa skončila dohodou.", "The crisis was settled."), "crisis.end.crushed": ("Kríza sa skončila zásahom.", "The crisis ended by force."), "crisis.end.faded": ("Kríza vyprchala.", "The crisis faded away."), "crisis.loot": ("Z pokladnice zmizlo %s €.", "€%s vanished from the treasury."),
    "plot.known": ("Odhalené sprisahanie: %s.", "Conspiracy exposed: %s."), "plot.arrest": ("Zatknutie pre sprisahanie: %s.", "Arrested for conspiracy: %s."), "jailed": ("Do väzenia ide %s.", "%s goes to prison."), "banned": ("Zákaz úradu za prevrat: %s.", "Barred from office over a coup: %s."),
    "survived": ("Vláda padla, hlavou štátu ostáva %s.", "The government fell; %s remains head."), "toppled.coup": ("Prevrat vyhral. Vládne %s, nie %s.", "The coup won. %s rules instead of %s."), "toppled.revolt": ("Povstanie vyhralo. Vládne %s, nie %s.", "The revolt won. %s rules instead of %s."),
    "agency": ("Vznikla tajná služba, vedie ju %s.", "A secret agency was founded, led by %s."), "agency.end": ("Tajná služba bola zrušená.", "The secret agency was closed."), "agency.caught": ("Štát špinil stranu %s.", "The state smeared the party %s."), "agency.abroad": ("%s chytá nášho agenta.", "%s catches our agent."),
    "raid": ("Razia uspela: %s.", "Raid succeeded: %s."), "raid.no": ("Razia zlyhala: %s.", "Raid failed: %s."),
    "title.none": ("Bez titulu ostáva rod %s.", "House %s lost its title."), "title.knight": ("Rytiersky titul má rod %s.", "House %s is knighted."), "title.baron": ("Barónsky titul má rod %s.", "House %s is now baronial."), "title.count": ("Grófsky titul má rod %s.", "House %s is now comital."), "title.duke": ("Vojvodský titul má rod %s.", "House %s is now ducal."),
    "house": ("Vznikol rod %s, vedie ho %s.", "House %s was founded by %s."), "feast": ("Veľkú hostinu dáva rod %s.", "House %s holds a great feast."), "wedding": ("Sobáš spojil rody %s a %s.", "A marriage joined houses %s and %s."), "reclaimed": ("Vládu si späť berie %s.", "%s takes power back."),
    "heir": ("Vládu preberá %s.", "%s takes over."), "born": ("Rod %s má potomka: %s.", "House %s has a child: %s."), "died": ("Zomrela hlava rodu: %s, %s.", "Head of a house has died: %s, %s.")})
put("notice.", {"strike": ("V štáte %s je štrajk. Vedie ho %s.", "There is a strike in %s, led by %s."), "protest": ("V štáte %s sa protestuje. Na čele je %s.", "There are protests in %s, led by %s."), "revolt": ("V štáte %s vypuklo povstanie. Na čele je %s.", "A revolt broke out in %s, led by %s."),
    "coup": ("V štáte %s prebieha prevrat! Na čele je %s. Zajtra sa rozhodne.", "A coup is under way in %s, led by %s! It will be decided tomorrow."), "calm": ("Kríza v štáte %s sa skončila. Na čele: %s.", "The crisis in %s is over. In charge: %s."), "toppled": ("Štát %s má nového vládcu: %s.", "%s has a new ruler: %s."),
    "plot": ("V štáte %s sa odhalilo sprisahanie. Vodcom je %s.", "A conspiracy was exposed in %s. Its leader is %s."), "raid": ("Stráže štátu %s uspeli v razii: %s.", "Guards of %s raided a gang: %s.")})
put("refusal.", {"failed": ("Nepodarilo sa.", "It did not work."), "prestige": ("Rod na to nemá dosť prestíže.", "The house lacks the prestige.")})
put("done.", {"accept": ("Štát ustúpil.", "The state gave in."), "talk": ("Vyjednávanie pomohlo.", "The talks helped."), "appease": ("Peniaze ľudí upokojili.", "The money calmed people."), "crush": ("Stráže krízu potlačili.", "Guards crushed the crisis."), "rally": ("Podpora rastie, aj stopy.", "Support grows, and so do the traces."), "launch": ("Prevrat sa začal.", "The coup has begun."),
    "arrest": ("Vodca je zatknutý.", "The leader is arrested."), "agency": ("Tajná služba má nové pokyny.", "The agency has new orders."), "mission": ("Agenti sú na ceste.", "The agents are on their way."), "raid": ("Razia uspela.", "The raid succeeded."), "patron": ("Dohodnuté.", "Agreed."),
    "title": ("Titul je zmenený.", "The title has changed."), "house": ("Tvoj rod vznikol.", "Your house is founded."), "feast": ("Hostina sa vydarila.", "The feast was a success."), "wed": ("Rody spojil sobáš.", "The houses are joined."), "hand_over": ("Vláda zmenila ruky.", "Power has changed hands.")})

# ---------------------------------------------------------------- G7: mapa, provincie, vojsko a vojna
put("", {"to_map": ("Mapa", "Map"), "claim": ("Zabrať za %s", "Claim for %s"), "sector": ("%s sektor", "%s sector"), "sectors_few": ("%s sektory", "%s sectors"), "sectors": ("%s sektorov", "%s sectors"),
    "tie.war": ("Vojna", "War"), "tie.border": ("Spoločná hranica", "Shared border"), "mood.war": ("Vojna", "War"), "unrest.war": ("Vojna", "War"), "unrest.provinces": ("Nespokojné provincie", "Restless provinces"),
    "motion.war": ("Vojna, %s", "War, %s"), "record.motion.war": ("Podaný návrh na vojnu.", "War was proposed.")})
T["block.realms_governance.map_table"] = ("Mapový stôl", "Map Table")
T["container.realms_governance.map"] = ("Mapa a vojsko", "Map and Army")
put("tab.", {"map": ("Mapa", "Map"), "provinces": ("Provincie", "Provinces"), "army": ("Vojsko", "Army"), "war": ("Vojna", "War")})
put("map.", {"ours": ("My", "Ours"), "relation": ("Vzťah k nám", "Relation to us"), "free": ("Voľná zem", "Free land"), "ground": ("Povrch", "Terrain"), "defence": ("Obranca je silnejší", "Defender's bonus"), "next": ("Ďalší záber", "Next claim"),
    "free.text": ("Voľnú zem pri vlastnej hranici si štát môže zabrať. Zaplatí za vymeranie a cesty.", "The state may claim free land next to its border. It pays for surveying and roads."),
    "province": ("Provincia", "Province"), "core": ("srdce krajiny", "heartland"), "held": ("Obsadená, drží ju", "Occupied by"), "sectors": ("Územie v sektoroch", "Land in sectors"), "men": ("Vojakov v sektore", "Soldiers here"), "layer": ("Čo mapa ukazuje", "What the map shows")})
put("ground.", {"plains": ("pláne", "plains"), "forest": ("les", "forest"), "hills": ("hory", "hills"), "water": ("voda", "water"), "desert": ("piesok", "sand"), "snow": ("sneh", "snow"), "marsh": ("močiar", "marsh")})
put("layer.", {"political": ("Krajiny", "Countries"), "provinces": ("Provincie", "Provinces"), "military": ("Vojsko", "Army"), "relations": ("Vzťahy", "Relations")})
put("province.", {"home": ("Stred krajiny", "Heartland"), "new": ("Nová provincia", "New province"), "hint": ("napr. Horná Zem", "e.g. Upper March"), "name": ("Meno provincie", "Name of the province"), "found": ("Založiť provinciu", "Create the province"),
    "home.text": ("Stred krajiny riadi vláda priamo. Zem mimo neho môže mať vlastnú správu, čo ju drží vernejšiu.", "The government runs the heartland directly. Land beyond it can have its own rule, which keeps it more loyal."),
    "new.text": ("Vyber na mape sektor mimo srdca krajiny a daj provincii meno. Ďalšie sektory pridáš potom.", "Pick a sector outside the heartland on the map and name the province. You can add more later."),
    "where": ("Najprv klikni na vlastný sektor na mape.", "First click your own sector on the map."), "click": ("Klikni na sektor na mape a potom ho tlačidlom pričleň k vybranej časti krajiny.", "Click a sector on the map, then use the button to add it to the chosen part of the country."),
    "assign": ("Pričleniť", "Add sector"), "replace": ("Nový správca", "New governor"), "governor": ("Správca", "Governor"), "angry": ("Odtrhne sa", "Will secede")})
put("rule.", {"central": ("Riadi ju vláda", "Run by the government"), "local": ("Samospráva, 10 % daní", "Self-rule, 10% of taxes"), "autonomy": ("Autonómia, 25 % daní", "Autonomy, 25% of taxes")})
put("bond.", {"mood": ("Nálada v štáte", "Mood in the state"), "governor": ("Schopnosti správcu", "Skill of the governor"), "rule": ("Vlastná správa", "Own rule"), "distance": ("Ďaleko od hlavného mesta", "Far from the capital"), "resist": ("Odpor po dobytí", "Resistance after conquest"), "garrison": ("Vojsko v provincii", "Garrison")})
put("army.", {"men": ("Vojakov", "Soldiers"), "of": ("%s z %s", "%s of %s"), "upkeep": ("Žold za deň", "Pay per day"), "new": ("Naverbovať", "Recruit"), "recruit": ("Naverbovať", "Recruit"), "power": ("Bojová sila", "Fighting strength"), "morale": ("Morálka", "Morale"), "training": ("Výcvik", "Training"),
    "goal": ("V cieli", "Arrives"), "order": ("Rozkaz", "Orders"), "stands": ("stráži miesto", "hold ground"), "disband": ("Rozpustiť oddiel", "Disband"), "amount": ("Koľko mužov", "How many men"), "gear": ("výzbroj %s", "gear %s"), "wage": ("žold %s za deň", "pay %s a day"),
    "click": ("Klikni na mapu a oddiel tam pôjde. Obsadená zem má pásy.", "Click the map and the unit will march there. Occupied land is striped."), "home": ("Noví vojaci čakajú v hlavnom meste. Doma sa cvičia každý deň.", "New soldiers wait in the capital. At home they train every day."),
    "closed": ("Vojsku velí hlava štátu a kancelár.", "The head of state and the chancellor command the army.")})
put("soldier", {"": ("%s, %s", "%s, %s"), ".engine": ("Katapult", "Catapult")})
T["entity.realms_governance.soldier"] = ("Vojak", "Soldier")
put("corps.", {"militia": ("Domobrana", "Militia"), "infantry": ("Pechota", "Infantry"), "cavalry": ("Jazda", "Cavalry"), "siege": ("Obliehanie", "Siege"), "militia.text": ("Lacná, ale slabá.", "Cheap but weak."), "infantry.text": ("Základ každého vojska.", "The core of any army."),
    "cavalry.text": ("Rýchla a silná v poli.", "Fast and strong in the field."), "siege.text": ("Láme hradby miest.", "Breaks city walls.")})
put("war.", {"now": ("vojna", "at war"), "threat": ("hrozí vojnou %s", "threatens war %s"), "truce": ("prímerie, %s", "truce, %s"), "none": ("mier", "peace"), "unknown": ("nevieme", "unknown"), "men": ("%s vojakov", "%s soldiers"), "ours": ("Naše vojsko", "Our army"), "with": ("Vojna, %s", "War, %s"),
    "threat.text": ("Zaútočí %s, ak sa vzťah nezlepší. Pomôže dar alebo zmluva v okne Svet.", "It will attack %s unless relations improve. A gift or a treaty in World helps."), "aim": ("Za čo sa ide bojovať", "What the war is for"), "declare": ("Vyhlásiť vojnu", "Declare war"),
    "score": ("Ako vojna stojí", "How the war stands"), "weary": ("Únava, my a oni", "Weary, us and them"), "battles": ("Vyhraté bitky, my a oni", "Battles won, us and them"), "won": ("Výhra, deň %s", "Won, day %s"), "lost": ("Prehra, deň %s", "Lost, day %s"), "losses": ("padlo %s a %s", "fell %s and %s")})
put("aim.", {"land": ("O územie", "For land"), "tribute": ("O náhradu", "For tribute"), "honour": ("Za krivdy", "For past wrongs"), "land.text": ("Porazený ľahšie odovzdá obsadenú zem.", "The loser gives up occupied land more easily."),
    "tribute.text": ("Porazený ľahšie zaplatí.", "The loser pays more easily."), "honour.text": ("Vlastní ľudia vojnu lepšie znesú.", "Your own people bear the war better.")})
put("", {"peace": ("Ponuka mieru a šanca", "Peace offer and chance"), "peace.offered": ("Prišla ponuka mieru", "A peace offer has come")})
put("peace.", {"white": ("Návrat k starým hraniciam", "Return to old borders"), "land": ("Necháme si, čo máme", "We keep what we hold"), "tribute": ("Zaplatia nám", "They pay us"), "yield": ("Vzdáme sa", "We surrender"), "waits": ("Ponuka čaká na odpoveď.", "The offer awaits a reply."),
    "white.text": ("Obsadená zem sa vráti.", "Occupied land is returned."), "land.text": ("Získali by sme: %s.", "We would gain: %s."), "tribute.text": ("Dostali by sme %s.", "We would get %s."), "yield.text": ("Zaplatili by sme %s.", "We would pay %s."),
    "accept": ("Prijať", "Accept"), "reject": ("Odmietnuť", "Reject"), "propose": ("Ponúknuť mier", "Offer peace"),
    "in.white": ("Chcú návrat k starým hraniciam.", "They want a return to the old borders."), "in.land": ("Chcú si nechať zem, ktorú obsadili.", "They want to keep the land they occupied."), "in.tribute": ("Chcú od nás %s.", "They want %s from us."), "in.yield": ("Vzdávajú sa a zaplatia nám %s.", "They surrender and will pay us %s.")})
put("reason.", {"war": ("vojna", "war")})
put("law.", {"service": ("Vojenská služba", "Military service"), "service.text": ("Koľko ľudí môže štát povolať do vojska.", "How many people the state may call up."), "service.0": ("dobrovoľníci", "volunteers"), "service.1": ("odvody", "draft"), "service.2": ("povinná pre všetkých", "compulsory"),
    "service.0.text": ("Vo vojsku môžu byť 3 % obyvateľov.", "Up to 3% of people may serve."), "service.1.text": ("Vo vojsku môže byť 8 % obyvateľov.", "Up to 8% of people may serve."), "service.2.text": ("Vo vojsku môže byť 15 % obyvateľov. Slobodomyseľným sa to nepáči.", "Up to 15% of people may serve. Freedom lovers dislike it.")})
put("record.", {"claim": ("Štát zabral novú zem za %s €.", "The state claimed new land for €%s."), "province": ("Vznikla provincia %s.", "The province of %s was created."), "province.central": ("%s: riadi ju vláda.", "%s: run by the government."), "province.local": ("%s: dostala samosprávu.", "%s: granted self-rule."),
    "province.autonomy": ("%s: dostala autonómiu.", "%s: granted autonomy."), "province.governor": ("%s: novým správcom je %s.", "%s: the new governor is %s."), "secede": ("Od štátu sa odtrhla provincia %s.", "The province of %s has seceded."),
    "recruit": ("Naverbovaných vojakov: %s.", "Soldiers recruited: %s."), "disband": ("Rozpustených vojakov: %s.", "Soldiers disbanded: %s."), "unpaid": ("Vojsko nedostalo žold.", "The army was not paid."),
    "war": ("Začala sa vojna, %s.", "War has begun, %s."), "war.threat": ("Hrozba vojny, %s.", "Threat of war, %s."), "war.calm": ("Hrozba vojny pominula, %s.", "The threat of war has passed, %s."), "battle.won": ("Vyhratá bitka, %s.", "Battle won, %s."), "battle.lost": ("Prehratá bitka, %s.", "Battle lost, %s."),
    "tribute.in": ("Náhrada za vojnu priniesla %s €.", "War tribute brought €%s."), "tribute.out": ("Náhrada za vojnu stála %s €.", "War tribute cost €%s."), "peace.refused": ("Mier odmietnutý, %s.", "Peace refused, %s.")})
for _k, _sk, _en in (("white", "staré hranice", "old borders"), ("land", "územie", "land"), ("tribute", "náhrada", "tribute"), ("yield", "kapitulácia", "surrender")):
    put("record.", {f"peace.{_k}": (f"Mier, %s: {_sk}.", f"Peace, %s: {_en}."), f"peace.offer.{_k}": (f"Ponúkli sme mier, %s: {_sk}.", f"We offered peace, %s: {_en}."), f"peace.offered.{_k}": (f"Prišla ponuka mieru, %s: {_sk}.", f"Peace offered to us, %s: {_en}.")})
put("notice.", {"war": ("Štát %s je vo vojne, %s.", "%s is at war, %s."), "peace": ("Štát %s má mier, %s.", "%s has peace, %s."), "threat": ("Štátu %s hrozí vojna, %s.", "%s is threatened with war, %s."), "offer": ("Štát %s dostal ponuku mieru, %s.", "%s received a peace offer, %s."),
    "province": ("Štátu %s sa búri provincia %s.", "In %s the province of %s is restless."), "secede": ("Od štátu %s sa odtrhla provincia %s.", "%s has lost the province of %s.")})
put("refusal.", {"far": ("Tam sa odtiaľto nedá.", "That cannot be reached from here."), "taken": ("Tento sektor už niekto drží.", "Somebody already holds this sector."), "core": ("Srdce krajiny sa nedá oddeliť.", "The heartland cannot be split off."), "men": ("Zákon viac vojakov nedovolí.", "The law allows no more soldiers."),
    "pact": ("Platí zmluva o neútočení alebo spojenectvo. Najprv ju vypovedz.", "A pact or an alliance is in force. End it first."), "truce": ("Po poslednej vojne ešte platí prímerie.", "The truce after the last war still holds."), "at_war": ("Vo vojne už sme.", "We are already at war.")})
put("done.", {"claim": ("Zem je naša.", "The land is ours."), "province": ("Provincia vznikla.", "The province is created."), "assign": ("Sektor je pričlenený.", "The sector is added."), "rule": ("Správa provincie sa mení.", "The province's rule changes."), "governor": ("Provincia má nového správcu.", "The province has a new governor."),
    "recruit": ("Vojaci sú v hlavnom meste.", "The soldiers are in the capital."), "march": ("Oddiel vyráža.", "The unit sets off."), "disband": ("Oddiel je rozpustený.", "The unit is disbanded."), "war": ("Vojna je vyhlásená.", "War is declared."), "peace": ("Ponuka mieru odišla.", "The peace offer is sent."), "answer_peace": ("Odpoveď je na ceste.", "The answer is on its way.")})

E = {
    "news.state_war.title": ("Vojna!", "War!"), "news.state_war.sub": ("%s, na druhej strane: %s", "%s, on the other side: %s"), "news.state_war.body": ("Štát %s je vo vojne. Na druhej strane stojí %s.", "%s is at war. On the other side stands %s."), "news.state_war.why": ("Prečo: reči sa skončili.", "Why: the talking is over."),
    "board.news.state_war": ("%s: začala sa vojna.", "%s: war has begun."),
    "news.state_peace.title": ("Mier je podpísaný", "Peace is signed"), "news.state_peace.sub": ("%s, na druhej strane: %s", "%s, on the other side: %s"), "news.state_peace.body": ("Štát %s má mier. Zmluvu podpísala aj druhá strana: %s.", "%s has peace. The other side signed too: %s."), "news.state_peace.why": ("Prečo: vojna už bola drahá.", "Why: the war had grown costly."),
    "board.news.state_peace": ("%s: je mier.", "%s: there is peace."),
    "news.state_threat.title": ("Hrozba na hranici", "Threat at the border"), "news.state_threat.sub": ("%s, hrozí: %s", "%s, threatened by: %s"), "news.state_threat.body": ("Štátu %s hrozí vojna. Vojsko zbiera %s.", "%s faces war. Gathering an army: %s."), "news.state_threat.why": ("Prečo: vzťahy sú veľmi zlé.", "Why: relations are very bad."),
    "board.news.state_threat": ("%s: hrozí vojna.", "%s: war looms."),
    "news.state_offer.title": ("Ponuka mieru", "Peace offer"), "news.state_offer.sub": ("%s, mier ponúka: %s", "%s, offered by: %s"), "news.state_offer.body": ("Štát %s dostal ponuku mieru. Poslala ju druhá strana: %s.", "%s received a peace offer. It came from: %s."), "news.state_offer.why": ("Prečo: vojna unavuje každého.", "Why: war tires everybody."),
    "board.news.state_offer": ("%s: prišla ponuka mieru.", "%s: a peace offer has come."),
    "news.state_province.title": ("Provincia sa búri", "A restless province"), "news.state_province.sub": ("%s: nepokoj, %s", "%s: unrest, %s"), "news.state_province.body": ("V štáte %s rastie hnev. Odísť chce provincia %s.", "Anger grows in %s. The province of %s wants to leave."), "news.state_province.why": ("Prečo: cíti sa zabudnutá.", "Why: it feels forgotten."),
    "board.news.state_province": ("%s: provincia sa búri.", "%s: a province is restless."),
    "news.state_secede.title": ("Mapa sa mení", "The map changes"), "news.state_secede.sub": ("%s stráca zem: %s", "%s loses land: %s"), "news.state_secede.body": ("Od štátu %s sa odtrhla provincia %s.", "%s has lost the province of %s."), "news.state_secede.why": ("Prečo: vláda ju neudržala.", "Why: the government could not hold it."),
    "board.news.state_secede": ("%s: provincia sa odtrhla.", "%s: a province has seceded."),
    "tx.racket": ("Podsvetie", "Underworld"),
    "news.state_strike.title": ("Ľudia prestali pracovať", "Workers down tools"),
    "news.state_strike.sub": ("%s: štrajk vedie %s", "%s: strike led by %s"),
    "news.state_strike.body": ("V štáte %s stoja dielne. Na čele štrajku je %s.", "Workshops stand still in %s. The strike is led by %s."),
    "news.state_strike.why": ("Prečo: ľuďom sa žije horšie, než čakali.", "Why: people live worse than they expected."),
    "board.news.state_strike": ("%s: ľudia štrajkujú.", "%s: workers are on strike."),
    "news.state_protest.title": ("Plné ulice", "Crowds in the streets"),
    "news.state_protest.sub": ("%s: protest vedie %s", "%s: protest led by %s"),
    "news.state_protest.body": ("V štáte %s ľudia protestujú. Na čele je %s.", "People protest in %s. They are led by %s."),
    "news.state_protest.why": ("Prečo: chcú viac slobody.", "Why: they want more freedom."),
    "board.news.state_protest": ("%s: ľudia protestujú.", "%s: people are protesting."),
    "news.state_revolt.title": ("Povstanie", "Revolt"),
    "news.state_revolt.sub": ("%s: na čele je %s", "%s: led by %s"),
    "news.state_revolt.body": ("V štáte %s vypuklo povstanie. Na čele je %s.", "A revolt has broken out in %s. It is led by %s."),
    "news.state_revolt.why": ("Prečo: trpezlivosť ľudí sa skončila.", "Why: people have lost patience."),
    "board.news.state_revolt": ("%s: vypuklo povstanie.", "%s: a revolt has broken out."),
    "news.state_coup.title": ("Pokus o prevrat", "Coup attempt"),
    "news.state_coup.sub": ("%s: na čele je %s", "%s: led by %s"),
    "news.state_coup.body": ("V štáte %s ide o moc. Prevrat vedie %s.", "Power is at stake in %s. The coup is led by %s."),
    "news.state_coup.why": ("Prečo: mocní ľudia prestali vládcovi veriť.", "Why: the powerful no longer trust the ruler."),
    "board.news.state_coup": ("%s: prebieha prevrat.", "%s: a coup is under way."),
    "news.state_calm.title": ("Pokoj sa vrátil", "Peace returns"),
    "news.state_calm.sub": ("%s po kríze, %s", "%s after the crisis, %s"),
    "news.state_calm.body": ("V štáte %s sa kríza skončila. V správach zaznelo meno %s.", "The crisis in %s is over. The name in the reports was %s."),
    "news.state_calm.why": ("Prečo: strany našli riešenie alebo stratili silu.", "Why: the sides found a solution or lost strength."),
    "board.news.state_calm": ("%s: v štáte je zasa pokoj.", "%s: peace has returned."),
    "news.state_toppled.title": ("Moc sa zmenila", "Power changes hands"),
    "news.state_toppled.sub": ("%s: vládne %s", "%s: ruled by %s"),
    "news.state_toppled.body": ("Štát %s má nového vládcu. Je ním %s.", "%s has a new ruler: %s."),
    "news.state_toppled.why": ("Prečo: stará vláda sa neubránila.", "Why: the old rule could not defend itself."),
    "board.news.state_toppled": ("%s: vládne niekto nový.", "%s: somebody new rules."),
    "news.state_plot.title": ("Odhalené sprisahanie", "Conspiracy exposed"),
    "news.state_plot.sub": ("%s: vodcom je %s", "%s: led by %s"),
    "news.state_plot.body": ("V štáte %s sa chystal prevrat. Vodcom bol %s.", "A coup was being prepared in %s. Its leader was %s."),
    "news.state_plot.why": ("Prečo: stráže mali dosť stôp.", "Why: the guards had enough traces."),
    "board.news.state_plot": ("%s: odhalené sprisahanie.", "%s: a conspiracy was exposed."),
    "news.state_raid.title": ("Razia v podsvetí", "Raid on the underworld"),
    "news.state_raid.sub": ("%s: cieľom bola %s", "%s: the target was %s"),
    "news.state_raid.body": ("Stráže štátu %s zasiahli proti skupine %s.", "Guards of %s moved against the gang %s."),
    "news.state_raid.why": ("Prečo: podsvetie prerástlo únosnú mieru.", "Why: the underworld had grown too strong."),
    "board.news.state_raid": ("%s: razia v podsvetí.", "%s: a raid on the underworld."),
    "tx.customs": ("Clo", "Customs duty"), "tx.state_transfer": ("Platba štátu", "State payment"), "finance.refusal.border_closed": ("Hranica je zavretá pre embargo.", "The border is closed by an embargo."),
    "tradeui.closed": ("Hranica je zavretá. Medzi štátmi platí embargo a tovar neprejde.", "The border is closed. An embargo is in force and no goods pass."), "tradeui.duties": ("Clo vývoz / dovoz", "Duty export / import"), "tradeui.duty": ("Clo %s", "Duty %s"),
    "board.news.state_treaty": ("%s podpisuje zmluvu.", "%s signs a treaty."), "board.news.state_treaty_end": ("%s: zmluva sa skončila.", "%s: a treaty has ended."), "board.news.state_embargo": ("%s: hranica je zavretá.", "%s: the border is closed."), "board.news.state_embargo_end": ("%s: hranica je otvorená.", "%s: the border is open."), "board.news.state_league": ("%s je v novom spolku.", "%s is in a new league."), "board.news.state_nationalised": ("%s znárodňuje.", "%s nationalises."),
    "news.state_treaty.title": ("Nová zmluva", "A new treaty"), "news.state_treaty.sub": ("%s, %s", "%s, %s"), "news.state_treaty.body": ("Štát %s má novú zmluvu. Druhou stranou je %s.", "%s has a new treaty. The other side is %s."), "news.state_treaty.why": ("Prečo: dobrý vzťah sa vypláca obom.", "Why: good relations pay off for both."),
    "news.state_treaty_end.title": ("Zmluva sa skončila", "A treaty has ended"), "news.state_treaty_end.sub": ("%s, %s", "%s, %s"), "news.state_treaty_end.body": ("Štát %s prišiel o zmluvu. Druhou stranou bola krajina %s.", "%s has lost a treaty. The other side was %s."), "news.state_treaty_end.why": ("Prečo: jedna strana už nechcela pokračovať.", "Why: one side no longer wished to go on."),
    "news.state_embargo.title": ("Hranica sa zatvára", "The border closes"), "news.state_embargo.sub": ("%s, %s", "%s, %s"), "news.state_embargo.body": ("Štát %s je v spore. Tovar neprejde, druhou stranou je %s.", "%s is in a dispute. No goods pass; the other side is %s."), "news.state_embargo.why": ("Prečo: vzťahy klesli pod únosnú mieru.", "Why: relations fell too low."),
    "news.state_embargo_end.title": ("Hranica je otvorená", "The border opens"), "news.state_embargo_end.sub": ("%s, %s", "%s, %s"), "news.state_embargo_end.body": ("Štát %s znova obchoduje. Druhou stranou je %s.", "%s trades again. The other side is %s."), "news.state_embargo_end.why": ("Prečo: spor sa upokojil.", "Why: the dispute has calmed."),
    "news.state_league.title": ("Spolok krajín", "A league of countries"), "news.state_league.sub": ("%s: %s", "%s: %s"), "news.state_league.body": ("Štát %s je v spolku s menom %s.", "%s is in a league named %s."), "news.state_league.why": ("Prečo: spolu sa obchoduje lacnejšie.", "Why: trade is cheaper together."),
    "news.state_nationalised.title": ("Štát prevzal firmu", "The state takes a firm"), "news.state_nationalised.sub": ("%s: %s", "%s: %s"), "news.state_nationalised.body": ("Štát %s prevzal všetky akcie firmy %s.", "%s has taken all shares of %s."), "news.state_nationalised.why": ("Prečo: vláda chce mať podnik vo vlastných rukách.", "Why: the government wants the business in its own hands."),
    "tx.tax": ("Daň", "Tax"), "tx.state_spending": ("Výdavok štátu", "State spending"), "company.refusal.banned": ("Máš zákaz podnikať.", "You are banned from business."),
    "news.tax.income": ("daň z príjmu", "income tax"), "news.tax.profit": ("daň zo zisku", "profit tax"), "news.tax.sales": ("daň z predaja", "sales tax"), "news.tax.land": ("daň z pozemkov", "land tax"),
    "board.news.state_tax_up": ("%s zvyšuje daň.", "%s raises a tax."), "board.news.state_tax_down": ("%s znižuje daň.", "%s lowers a tax."),
    "news.state_tax_up.title": ("Dane idú hore", "Taxes go up"), "news.state_tax_up.sub": ("%s: %s, nová sadzba %s", "%s: %s, new rate %s"), "news.state_tax_up.body": ("V štáte %s sa zvyšuje %s. Nová sadzba je %s.", "%s raises the %s. The new rate is %s."), "news.state_tax_up.why": ("Prečo: štát chce viac peňazí na výdavky.", "Why: the state wants more to spend."),
    "news.state_tax_down.title": ("Dane idú dole", "Taxes go down"), "news.state_tax_down.sub": ("%s: %s, nová sadzba %s", "%s: %s, new rate %s"), "news.state_tax_down.body": ("V štáte %s sa znižuje %s. Nová sadzba je %s.", "%s lowers the %s. The new rate is %s."), "news.state_tax_down.why": ("Prečo: ľuďom a firmám má ostať viac.", "Why: people and firms should keep more."),
    "board.news.state_founded": ("Vznikol nový štát: %s.", "A new state is born: %s."), "board.news.state_constitution": ("%s má novú ústavu.", "%s has a new constitution."),
    "board.news.state_election": ("%s má po voľbách novú radu.", "%s has elected a new council."), "board.news.state_head": ("%s: po voľbách je známa hlava štátu.", "%s: the head of state has been decided."),
    "board.news.state_government": ("%s má novú vládu.", "%s has a new government."), "board.news.state_crisis": ("%s je bez vlády.", "%s is without a government."), "board.news.state_law": ("%s mení zákon.", "%s changes a law."),
    "news.state_election.title": ("Rozhodli voľby", "The election is decided"), "news.state_election.sub": ("%s: vyhráva %s", "%s: %s wins"),
    "news.state_election.body": ("V štáte %s získala najviac hlasov strana %s, spolu %s.", "In %s the most votes went to %s, %s in total."), "news.state_election.why": ("Prečo: ľudia hlasujú podľa programu aj podľa toho, ako sa im žije.", "Why: people vote by programme and by how they live."),
    "news.state_head.title": ("Hlava štátu po voľbách", "Head of state elected"), "news.state_head.sub": ("%s: %s", "%s: %s"),
    "news.state_head.body": ("Štát %s povedie %s. Podiel hlasov bol %s.", "%s will be led by %s, with %s of the votes."), "news.state_head.why": ("Prečo: skončilo sa volebné obdobie.", "Why: the term has ended."),
    "news.state_government.title": ("Nová vláda", "A new government"), "news.state_government.sub": ("%s: na čele je %s", "%s: led by %s"),
    "news.state_government.body": ("Vládu v štáte %s zostavil kancelár, ktorým je %s. V rade má podporu %s kresiel.", "The government of %s was formed by %s, with the support of %s of council seats."), "news.state_government.why": ("Prečo: vládne ten, kto si nájde väčšinu.", "Why: whoever finds a majority governs."),
    "news.state_crisis.title": ("Vláda padla", "The government has fallen"), "news.state_crisis.sub": ("%s bez kancelára", "%s without a chancellor"),
    "news.state_crisis.body": ("Rada v štáte %s vyslovila vláde nedôveru. Doteraz ju viedol kancelár, ktorým bol %s.", "The council of %s voted no confidence in the government led by %s."), "news.state_crisis.why": ("Prečo: vláda stratila podporu rady.", "Why: the government lost the council."),
    "news.state_law.title": ("Zákon sa mení", "A law changes"), "news.state_law.sub": ("%s má nové pravidlá", "%s has new rules"),
    "news.state_law.body": ("V štáte %s odo dneška platí nové znenie zákona.", "A new wording of a law is in force in %s from today."), "news.state_law.why": ("Prečo: zmenili sa pomery síl.", "Why: the balance of power has shifted."),
    "news.state_rumour.title": ("Podozrenie z korupcie", "Suspected corruption"), "news.state_rumour.sub": ("%s: padlo meno %s", "%s: the name is %s"),
    "news.state_rumour.body": ("V štáte %s sa hovorí o korupcii. Podozrenie padá na meno %s.", "Corruption is the talk of %s. Suspicion falls on %s."), "news.state_rumour.why": ("Prečo: niekto videl viac, než mal.", "Why: somebody saw more than they should."),
    "news.state_charged.title": ("Korupcia pred súdom", "Corruption in court"), "news.state_charged.sub": ("%s: obžaloba má meno %s", "%s: the charge names %s"),
    "news.state_charged.body": ("Súd v štáte %s dostal obžalobu. Meno na nej je %s.", "The court of %s has received a charge. The name on it is %s."), "news.state_charged.why": ("Prečo: dôkazov už bolo dosť.", "Why: there was enough evidence."),
    "news.state_guilty.title": ("Vinný verdikt", "Guilty verdict"), "news.state_guilty.sub": ("%s: korupcia sa potvrdila, %s", "%s: corruption proven, %s"),
    "news.state_guilty.body": ("Súd v štáte %s uznal vinu za korupciu. V rozsudku je meno %s.", "The court of %s found corruption proven. The verdict names %s."), "news.state_guilty.why": ("Prečo: účtovná kniha nezabúda.", "Why: the ledger does not forget."),
    "board.news.state_rumour": ("%s: noviny píšu o korupcii.", "%s: papers report corruption."), "board.news.state_charged": ("%s: korupcia ide pred súd.", "%s: corruption goes to court."), "board.news.state_guilty": ("%s: padol verdikt za korupciu.", "%s: a corruption verdict."),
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
