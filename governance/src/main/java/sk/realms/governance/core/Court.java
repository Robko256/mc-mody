package sk.realms.governance.core;

import java.util.List;
import java.util.Random;
import java.util.UUID;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.Transaction;
import sk.realms.economy.core.TxType;
import sk.realms.economy.npc.NpcFirm;

/** Súd štátu: dôkazy číta z účtovnej knihy, rozhoduje sudca podľa schopnosti a poctivosti. Hráč nikdy nejde do väzenia. */
public final class Court {
    public static final int DAYS = 3, KEEP = 40, HISTORY = 28, FEE = 5, MIN_FEE = 10, MIN = 10, MAX = 1_000_000;

    private Court() {
    }

    /** Súdny poplatok: 5 % zo žiadanej sumy, najmenej 10 €. */
    public static long fee(long claim) { return Math.max(MIN_FEE, claim * FEE / 100); }

    /** Hráč žaluje hráča o vrátenie peňazí. Dôkaz je to, čo mu za posledných 28 dní naozaj zaplatil. */
    static Realm.Refusal sue(State s, Fiscal.Env e, UUID by, UUID against, long claim) {
        Citizen a = s.citizens.get(by), b = s.citizens.get(against);
        if (a == null || b == null || by.equals(against)) return Realm.Refusal.NOT_FOUND;
        if (claim < MIN || claim > MAX) return Realm.Refusal.AMOUNT;
        if (s.suits.stream().anyMatch(x -> x.status == Suit.Status.OPEN && x.plaintiffId.equals(by.toString()) && x.defendantId.equals(against.toString()))) return Realm.Refusal.PENDING;
        String from = "player:" + by, to = "player:" + against;
        if (!e.ledger().hasAccount(from) || !e.ledger().hasAccount(to)) return Realm.Refusal.NOT_FOUND;
        if (e.balance(from) < fee(claim)) return Realm.Refusal.MONEY;
        long paid = 0;
        for (Transaction t : e.ledger().recent(e.day() - HISTORY)) {
            if (t.type() == TxType.FINE) continue;
            for (Leg l : t.legs()) {
                if (l.from().equals(from) && l.to().equals(to)) paid += l.amount();
                if (l.from().equals(to) && l.to().equals(from)) paid -= l.amount();
            }
        }
        if (!e.pay(TxType.FEE, List.of(new Leg(from, s.account(), fee(claim))), "court")) return Realm.Refusal.MONEY;
        Fiscal.today(s, e.day()).other += fee(claim);
        Suit x = open(s, Suit.Kind.REFUND, a.name, from, b.name, to, claim, (int) Math.max(0, Math.min(80, 80 * paid / claim)), e.day());
        x.plaintiffId = by.toString();
        x.defendantId = against.toString();
        return Realm.Refusal.NONE;
    }

    private static Suit open(State s, Suit.Kind kind, String a, String from, String b, String to, long claim, int evidence, long day) {
        Suit x = new Suit();
        x.id = s.nextSuit++;
        x.kind = kind;
        x.plaintiff = a;
        x.plaintiffAccount = from;
        x.defendant = b;
        x.defendantAccount = to;
        x.claim = claim;
        x.evidence = evidence;
        x.day = day;
        x.due = day + DAYS;
        s.suits.add(x);
        while (s.suits.size() > KEEP) {
            Suit old = s.suits.stream().filter(o -> o.status != Suit.Status.OPEN).findFirst().orElse(s.suits.getFirst());
            s.suits.remove(old);
        }
        return x;
    }

    /** Obžaloba z korupcie; dôkazy sú tým slabšie, čím viac ich páchateľ zametal. */
    static Suit accuse(State s, Deal d, long day) {
        Suit x = open(s, Suit.Kind.GRAFT, s.name, s.account(), d.by, d.account, Math.max(MIN, d.gain * Graft.CLAIM / 100), Math.max(45, 85 - 8 * d.covers), day);
        x.defendantId = d.byId;
        return x;
    }

    static Realm.Refusal answer(State s, UUID who, int id, boolean admit) {
        Suit x = s.suits.stream().filter(o -> o.id == id && o.status == Suit.Status.OPEN && o.defendantId.equals(who.toString())).findFirst().orElse(null);
        if (x == null) return Realm.Refusal.NOT_FOUND;
        x.admitted = admit;
        return Realm.Refusal.NONE;
    }

    static void day(State s, Fiscal.Env e, Random r) {
        for (Citizen c : s.citizens.values()) {
            if (c.officeBan <= e.day()) c.officeBan = 0;
            if (c.businessBan <= e.day()) c.businessBan = 0;
        }
        for (Suit x : List.copyOf(s.suits)) if (x.status == Suit.Status.OPEN && x.due <= e.day()) decide(s, e, x, r);
        if (!e.city()) return;
        List<NpcFirm> firms = e.npc().activeFirms();
        if (firms.size() < 2) return;
        // Raz za čas sa dostanú pred súd dve firmy; pri veľkých únikoch daní aj štát proti firme.
        if (r.nextInt(6) == 0) {
            NpcFirm a = firms.get(r.nextInt(firms.size())), b = firms.get(r.nextInt(firms.size()));
            if (a != b) open(s, Suit.Kind.FIRMS, name(e, a), a.accountId(), name(e, b), b.accountId(), 100 + r.nextInt(12) * 100L, 25 + r.nextInt(70), e.day());
        }
        FiscalDay last = s.fiscal.isEmpty() ? null : s.fiscal.getLast();
        if (last != null && last.evaded > 0 && r.nextInt(100) < 4 + Fiscal.guard(s)) {
            NpcFirm f = firms.get(r.nextInt(firms.size()));
            open(s, Suit.Kind.TAX, s.name, s.account(), name(e, f), f.accountId(), Math.max(100, last.evaded * 2), 40 + 2 * Fiscal.guard(s) + r.nextInt(20), e.day());
        }
    }

    private static String name(Fiscal.Env e, NpcFirm f) { return e.companies().company(f.accountId().substring(sk.realms.economy.core.company.Company.ACCOUNT_PREFIX.length())).map(c -> c.name()).orElse("#" + f.nameKey()); }

    /** Dôkazy + odpoveď žalovaného + povaha sudcu; od 50 bodov súd žalobe vyhovie. */
    private static void decide(State s, Fiscal.Env e, Suit x, Random r) {
        Person judge = s.judge;
        int score = x.evidence;
        x.why = "evidence";
        x.judge = judge == null ? "" : judge.name;
        if (x.admitted != null) score += x.admitted ? 100 : -18;
        else if (!x.defendantId.isEmpty()) score += 10;
        if (Boolean.TRUE.equals(x.admitted)) x.why = "admitted";
        else if (judge != null) {
            int slip = (int) Math.round(r.nextGaussian() * (100 - judge.skill) / 4), lean = 0;
            // Nepoctivý sudca počúva bohatšieho.
            if (judge.honesty < 45) lean = e.balance(x.plaintiffAccount) > e.balance(x.defendantAccount) ? 15 : -15;
            boolean before = score >= 50;
            score += slip + lean;
            if (before != score + x.lean >= 50) x.why = Math.abs(lean) > Math.abs(slip) ? "bias" : "mistake";
        }
        score += x.lean;
        x.status = score >= 50 ? Suit.Status.UPHELD : Suit.Status.DISMISSED;
        if (x.status == Suit.Status.UPHELD) {
            x.awarded = pay(s, e, x, x.plaintiffAccount, x.claim);
            // Kto popieral, čo kniha jasne ukazuje, zaplatí štátu pokutu.
            if (Boolean.FALSE.equals(x.admitted) && x.evidence >= 70) x.fine = pay(s, e, x, s.account(), Math.max(1, x.claim / 10));
        }
        s.record(e.day(), "suit." + (x.status == Suit.Status.UPHELD ? "upheld" : "dismissed"), x.plaintiff, x.defendant);
    }

    /** Hráč, ktorý nemá, ostane dlžný; firma NPC zaplatí najviac polovicu toho, čo má. */
    private static long pay(State s, Fiscal.Env e, Suit x, String to, long amount) {
        boolean npc = x.defendantId.isEmpty();
        long have = e.balance(x.defendantAccount), now = Math.min(amount, npc ? have / 2 : have);
        if (now > 0 && e.pay(TxType.FINE, List.of(new Leg(x.defendantAccount, to, now)), "court")) {
            if (to.equals(s.account())) Fiscal.today(s, e.day()).other += now;
        } else now = 0;
        if (npc) return now;
        Fiscal.debt(s, x.defendantAccount, to, x.defendantId, amount - now, e.day());
        return amount;
    }
}
