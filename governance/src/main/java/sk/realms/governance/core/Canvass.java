package sk.realms.governance.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.npc.HouseholdClass;

/**
 * Ovplyvňovanie volieb (docs/governance/11). Dve čisté cesty (kampaň, sľuby) a tri špinavé (očiernenie súpera, kúpené hlasy,
 * sfalšované sčítanie). Špinavé nechávajú stopu ako každá iná korupcia, viď {@link Graft}. Peniaze sa len presúvajú.
 */
public final class Canvass {
    public enum Move {
        /** Plagáty, mítingy a letáky pre stranu. */
        ADS(false),
        /** Predseda sľúbi ľuďom viac, než sa dá splniť; po výhre za to zaplatí dôverou. */
        PROMISE(false),
        /** Zaplatené články proti strane. */
        SMEAR(true),
        /** Hlasy kúpené od voličov. */
        BUY(true),
        /** Kúpená volebná komisia pripíše strane hlasy. */
        RIG(true);

        public final boolean dirty;

        Move(boolean dirty) { this.dirty = dirty; }
    }

    /** Zaplatený zásah do najbližších volieb; {@code amount} = body, hlasy alebo % podľa druhu. */
    public static final class Act {
        public String by = "";
        public Move move = Move.BUY;
        public int party, amount;
        public long paid;
    }

    /** Ceny pri dnešnej cenovej hladine: jeden hlas a jedno % pri sčítaní. */
    public record Prices(long vote, long point) {
    }

    /** Koľko % hlasov sa dá najviac kúpiť a pripísať, koľko sľubov unesie jedna kampaň a čo jeden urobí. */
    public static final int BUY_MAX = 35, RIG_MAX = 25, PROMISES = 3, PROMISE = 4, BROKEN = 8;
    /** Pri tajnom hlasovaní časť zaplatených voličov hodí do urny, čo chce. */
    public static final int SECRET = 80;
    private static final int SMEAR_MAX = 16;

    private Canvass() {
    }

    public static Prices prices(State s) { return new Prices(PriceLevel.live(40), Math.max(PriceLevel.live(300), s.electorate * PriceLevel.live(60) / 100)); }

    /** Volí sa niečo, čo sa dá ovplyvniť? Hlavu volenú radou presviedčajú úplatky v Zákulisí. */
    public static boolean open(State s) { return Politics.active(s); }

    private static int sum(State s, Move move, int party) { return s.acts.stream().filter(a -> a.move == move && a.party == party).mapToInt(a -> a.amount).sum(); }

    private static long paid(State s, Move move, int party) { return s.acts.stream().filter(a -> a.move == move && a.party == party).mapToLong(a -> a.paid).sum(); }

    private static int slur(State s, long paid) { return (int) Math.round(SMEAR_MAX * paid / (paid + Math.max(100, s.electorate * 2.0))); }

    /** Čo sa za sumu dostane: € kampane, body proti strane, hlasy alebo %. Nula = na nič to nestačí. */
    public static int amount(State s, Prices p, Move move, int party, long money) {
        return (int) switch (move) {
            case ADS -> Math.min(money, Integer.MAX_VALUE);
            case PROMISE -> 1;
            case SMEAR -> slur(s, paid(s, move, party) + money) - slur(s, paid(s, move, party));
            case BUY -> Math.max(0, Math.min(money / p.vote, Math.max(1, s.electorate * BUY_MAX / 100) - sum(s, move, party)));
            case RIG -> Math.max(0, Math.min(money / p.point, RIG_MAX - sum(s, move, party)));
        };
    }

    /** Skutočná cena; čo sa už kúpiť nedá, ostane hráčovi. */
    public static long cost(Prices p, Move move, int amount, long money) { return move == Move.PROMISE ? 0 : move == Move.BUY ? amount * p.vote : move == Move.RIG ? amount * p.point : money; }

    /** Koľko % dôkazov ostane hneď. */
    public static int trail(State s, Move move, int amount) {
        return switch (move) {
            case ADS, PROMISE -> 0;
            case SMEAR -> 4 + amount;
            // Každý kúpený volič je svedok.
            case BUY -> Math.min(60, 5 + 100 * amount / Math.max(1, s.electorate) * 3 / 2);
            case RIG -> Math.min(70, 15 + 2 * amount);
        };
    }

    // ------------------------------------------------------------------ zásah

    static Realm.Refusal act(State s, Fiscal.Env e, UUID by, Move move, int party, long money) {
        Citizen c = s.citizens.get(by);
        Party p = s.party(party);
        if (c == null || !c.citizen()) return Realm.Refusal.NOT_CITIZEN;
        if (p == null) return Realm.Refusal.NOT_FOUND;
        if (!open(s)) return Realm.Refusal.NO_ELECTION;
        if (move == Move.PROMISE) {
            if (!by.equals(p.leader.player)) return Realm.Refusal.LEADER;
            if (p.promises >= PROMISES) return Realm.Refusal.UNBOUGHT;
            p.promises++;
            return Realm.Refusal.NONE;
        }
        if (money <= 0) return Realm.Refusal.AMOUNT;
        if (move == Move.ADS && s.law(Law.CAMPAIGN) > 0) {
            if (s.law(Law.CAMPAIGN) == 2) return Realm.Refusal.LAW_FORBIDS;
            if (p.paid + money > Law.CAP) return Realm.Refusal.CAP;
        }
        // Cenzúra článok proti vláde nepustí.
        if (move == Move.SMEAR && s.law(Law.PRESS) == 2 && Politics.ruling(s, p)) return Realm.Refusal.LAW_FORBIDS;
        Prices prices = prices(s);
        int amount = amount(s, prices, move, party, money);
        if (amount <= 0) return move == Move.BUY && money < prices.vote || move == Move.RIG && money < prices.point ? Realm.Refusal.AMOUNT : Realm.Refusal.UNBOUGHT;
        long cost = cost(prices, move, amount, money);
        if (!Graft.pay(e, move.dirty ? TxType.BRIBE : TxType.TRANSFER, "player:" + by, Graft.home(e, move == Move.RIG ? HouseholdClass.RICH : HouseholdClass.MIDDLE), cost, move.dirty ? "bribe" : "campaign"))
            return Realm.Refusal.MONEY;
        if (move == Move.ADS) {
            p.campaign += cost;
            p.paid += cost;
        } else if (move == Move.SMEAR) p.smear = Math.min(20, p.smear + amount);
        Act a = new Act();
        a.by = by.toString();
        a.move = move;
        a.party = party;
        a.amount = amount;
        a.paid = cost;
        s.acts.add(a);
        if (move.dirty) Graft.election(s, by, move, p.name, cost, trail(s, move, amount), e.day());
        return Realm.Refusal.NONE;
    }

    // ------------------------------------------------------------------ výsledok

    /** Kúpené a pripísané hlasy sa vezmú ostatným pomerne k ich sile; súčet sa nezmení. */
    static void apply(State s, Map<Integer, Integer> votes, List<Act> acts) {
        int total = votes.values().stream().mapToInt(Integer::intValue).sum();
        for (Act a : acts) {
            Integer has = votes.get(a.party);
            if (has == null || a.move != Move.BUY && a.move != Move.RIG) continue;
            int want = a.move == Move.RIG ? total * a.amount / 100 : s.law(Law.BALLOT) == 1 ? a.amount : a.amount * SECRET / 100, left = total - has, take = Math.min(want, left);
            if (take <= 0) continue;
            Map<Integer, Integer> others = new java.util.LinkedHashMap<>(votes);
            others.remove(a.party);
            Politics.scale(others, left - take).forEach(votes::put);
            votes.put(a.party, has + take);
        }
    }

    /** Výsledok volieb v %, ako ho vidí ten, kto vie o vlastných zásahoch; {@code move} = skúšobný zásah navyše. */
    public static Map<Integer, Integer> forecast(State s, boolean head, List<Act> own, @Nullable Move move, int party, int amount) {
        Party p = s.party(party);
        long campaign = p == null ? 0 : p.campaign;
        int smear = p == null ? 0 : p.smear, promises = p == null ? 0 : p.promises;
        List<Act> all = new java.util.ArrayList<>(own);
        if (p != null && move != null) switch (move) {
            case ADS -> p.campaign += amount;
            case SMEAR -> p.smear = Math.min(20, p.smear + amount);
            case PROMISE -> p.promises = Math.min(PROMISES, p.promises + 1);
            default -> {
                Act a = new Act();
                a.move = move;
                a.party = party;
                a.amount = amount;
                all.add(a);
            }
        }
        try {
            Map<Integer, Integer> votes = new HashMap<>(Politics.expected(s, head));
            if (!(head && s.constitution.choice == Choice.COUNCIL)) apply(s, votes, all);
            return Politics.scale(votes, 100);
        } finally {
            if (p != null) {
                p.campaign = campaign;
                p.smear = smear;
                p.promises = promises;
            }
        }
    }

    /** Po voľbách do rady: kto sľuboval a vládne, sklamal; ostatným sa sľuby zabudnú. */
    static void after(State s) {
        for (Party p : s.parties) {
            if (p.promises > 0 && s.coalition.contains(p.id)) s.distrust += p.promises * BROKEN;
            p.promises = 0;
        }
    }
}
